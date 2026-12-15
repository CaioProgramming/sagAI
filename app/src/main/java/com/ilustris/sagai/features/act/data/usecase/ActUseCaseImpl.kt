package com.ilustris.sagai.features.act.data.usecase

import com.ilustris.sagai.core.ai.GemmaClient
import com.ilustris.sagai.core.ai.ModelRequirement
import com.ilustris.sagai.core.ai.StreamingState
import com.ilustris.sagai.core.ai.model.GeneratedContent
import com.ilustris.sagai.core.ai.model.GeneratedContentWithLore
import com.ilustris.sagai.core.ai.model.SplitPrompt
import com.ilustris.sagai.core.ai.model.mergeInstructions
import com.ilustris.sagai.core.ai.prompts.ActPrompts
import com.ilustris.sagai.core.ai.services.GenreConfigService
import com.ilustris.sagai.core.ai.services.PromptService
import com.ilustris.sagai.core.ai.services.ReasoningSynthesizerService
import com.ilustris.sagai.core.data.RequestResult
import com.ilustris.sagai.core.data.executeRequest
import com.ilustris.sagai.core.narrative.NarrativeRules
import com.ilustris.sagai.core.services.RemoteConfigService
import com.ilustris.sagai.core.services.getNarrativeRules
import com.ilustris.sagai.core.utils.emptyString
import com.ilustris.sagai.features.act.data.model.Act
import com.ilustris.sagai.features.act.data.model.ActContent
import com.ilustris.sagai.features.act.data.model.UnifiedActUpdate
import com.ilustris.sagai.features.act.data.repository.ActRepository
import com.ilustris.sagai.features.characters.data.model.ArcSourceType
import com.ilustris.sagai.features.characters.data.model.Character
import com.ilustris.sagai.features.characters.data.model.CharacterArc
import com.ilustris.sagai.features.characters.data.usecase.CharacterUseCase
import com.ilustris.sagai.features.geography.data.usecase.WorldLocationUseCase
import com.ilustris.sagai.features.home.data.model.ActMetadata
import com.ilustris.sagai.features.home.data.model.SagaContent
import com.ilustris.sagai.features.home.data.model.SagaMetadata
import com.ilustris.sagai.features.home.data.model.currentActInfo
import com.ilustris.sagai.features.home.data.model.findCharacter
import com.ilustris.sagai.features.home.data.model.getDirectiveKey
import com.ilustris.sagai.features.newsaga.data.model.Genre
import com.ilustris.sagai.features.saga.chat.repository.SagaRepository
import com.ilustris.sagai.features.wiki.data.model.Wiki
import com.ilustris.sagai.features.wiki.data.usecase.WikiUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import timber.log.Timber
import javax.inject.Inject

class ActUseCaseImpl
    @Inject
    constructor(
        private val actRepository: ActRepository,
        private val wikiUseCase: WikiUseCase,
        private val characterUseCase: CharacterUseCase,
        private val sagaRepository: SagaRepository,
        private val gemmaClient: GemmaClient,
        private val remoteConfigService: RemoteConfigService,
        private val promptService: PromptService,
        private val genreConfigService: GenreConfigService,
        private val reasoningSynthesizerService: ReasoningSynthesizerService,
        private val worldLocationUseCase: WorldLocationUseCase,
        private val semanticIndexService: com.ilustris.sagai.core.ai.rag.SemanticIndexService,
    ) : ActUseCase {
        override fun getActsBySagaId(sagaId: Int): Flow<List<Act>> = actRepository.getActsBySagaId(sagaId)

        override suspend fun saveAct(act: Act): Act = actRepository.saveAct(act)

        override suspend fun updateAct(act: Act): Act =
            actRepository.updateAct(act).also { updated ->
                val sagaId = updated.sagaId ?: return@also
                updated.continuitySummary?.let {
                    semanticIndexService.indexContinuitySummary(sagaId, "act:${updated.id}:continuity", it)
                }
            }

        private companion object {
            const val TITLE_REPAIR_TAG = "ActTitleRepair"
            val ACT_OUTPUT_EXCLUSIONS = listOf("id", "sagaId", "currentChapterId", "introduction")
        }

        override suspend fun deleteAct(act: Act) {
            actRepository.deleteAct(act)
        }

        override suspend fun deleteActsForSaga(sagaId: Int) {
            actRepository.deleteActsForSaga(sagaId)
        }

        override suspend fun generateAct(
            saga: SagaMetadata,
            actContent: ActMetadata,
        ): RequestResult<Act> =
            executeRequest {
                val titlePrompt = generateActPrompt(saga)
                val newAct =
                    generateTitledAct(titlePrompt, saga.data.genre)
                        ?: error(BLANK_ACT_TITLE_MESSAGE)

                updateAct(
                    actContent.data.copy(
                        sagaId = saga.data.id,
                        currentChapterId = null,
                        title = newAct.title,
                        content = newAct.content,
                        emotionalReview = newAct.emotionalReview,
                    ),
                )
            }

        override fun generateActStream(
            saga: SagaMetadata,
            actContent: ActMetadata,
        ) = flow {
            try {
                val titlePrompt = generateActPrompt(saga)
                reasoningSynthesizerService
                    .synthesizeReasoning(
                        gemmaClient
                            .generateStreaming<GeneratedContent<Act>>(
                                promptSplit =
                                    titlePrompt.mergeInstructions(
                                        genreConfigService.conversationInstructions(
                                            saga.data.genre,
                                        ),
                                    ),
                                filterOutputFields =
                                    listOf(
                                        "id",
                                        "sagaId",
                                        "currentChapterId",
                                        "introduction",
                                    ),
                            ),
                        "Generating new act...",
                        genre = saga.data.genre,
                    ).collect { state ->
                        when (state) {
                            is StreamingState.Success -> {
                                var generated = state.data!!
                                if (generated.data.title.isBlank()) {
                                    // The stream cannot be replayed; retry once with the sync call.
                                    generated =
                                        generateTitledAct(titlePrompt, saga.data.genre)?.let {
                                            GeneratedContent(it, generated.finalMessage)
                                        } ?: run {
                                            emit(StreamingState.Error(BLANK_ACT_TITLE_MESSAGE))
                                            return@collect
                                        }
                                }
                                val newAct = generated.data
                                val updatedAct =
                                    updateAct(
                                        actContent.data.copy(
                                            sagaId = saga.data.id,
                                            currentChapterId = null,
                                            title = newAct.title,
                                            content = newAct.content,
                                            emotionalReview = newAct.emotionalReview,
                                        ),
                                    )
                                emit(
                                    StreamingState.Success(
                                        GeneratedContent(
                                            updatedAct,
                                            state.data.finalMessage,
                                        ),
                                    ),
                                )
                            }

                            is StreamingState.Error -> {
                                emit(
                                    StreamingState.Error(
                                        state.message,
                                    ),
                                )
                            }

                            is StreamingState.Reasoning -> {
                                emit(
                                    StreamingState.Reasoning(
                                        state.chunk,
                                    ),
                                )
                            }
                        }
                    }
            } catch (e: Exception) {
                emit(StreamingState.Error(e.message ?: "Unknown error"))
            }
        }

        private suspend fun generateTitledAct(
            prompt: SplitPrompt,
            genre: Genre,
        ): Act? =
            generateWithTitle({ it.title }) {
                gemmaClient.generate<Act>(
                    promptSplit =
                        prompt.mergeInstructions(
                            genreConfigService.conversationInstructions(genre),
                        ),
                    filterOutputFields = ACT_OUTPUT_EXCLUSIONS,
                )
            }

        override suspend fun repairBlankActTitles(sagaId: Int): RequestResult<Int> =
            executeRequest {
                val fullSaga = sagaRepository.getSagaById(sagaId).first() as SagaContent
                var repaired = 0
                val broken = fullSaga.acts.filter { it.data.needsTitleRepair() }
                Timber.tag(TITLE_REPAIR_TAG).d("saga $sagaId: ${fullSaga.acts.size} acts, blank-title acts=${broken.map { it.data.id }}")
                broken.forEach { act ->
                    // Instructions come from the act conclusion blueprint; only the title is kept.
                    val prompt =
                        ActPrompts.generateActConclusion(promptService, fullSaga, act, emptyString())
                    val title =
                        generateTitledAct(prompt, fullSaga.data.genre)?.title?.trim()
                    if (title.isNullOrBlank()) {
                        Timber.tag(TITLE_REPAIR_TAG).w("act ${act.data.id}: model returned no usable title")
                        return@forEach
                    }
                    // Re-read so a title written meanwhile is never overwritten.
                    val latest =
                        actRepository.getActsBySagaId(sagaId).first().find { it.id == act.data.id }
                    if (latest != null && latest.needsTitleRepair()) {
                        updateAct(latest.copy(title = title))
                        Timber.tag(TITLE_REPAIR_TAG).i("act ${latest.id}: title repaired to \"$title\"")
                        repaired++
                    }
                }
                repaired
            }.onFailure { Timber.tag(TITLE_REPAIR_TAG).e(it, "repair failed for saga $sagaId") }

        private suspend fun generateActPrompt(sagaMetadata: SagaMetadata): SplitPrompt {
            remoteConfigService.getJson<NarrativeRules>("narrative_rules")!!
            val sagaId = sagaMetadata.data.id
            val fullSaga = sagaRepository.getSagaById(sagaId).first() as SagaContent

            genreConfigService.getGenreConfig(sagaMetadata.data.genre)
            return ActPrompts.generateActConclusion(
                promptService,
                fullSaga,
                fullSaga.acts.find { it.data.id == sagaMetadata.currentActInfo?.data?.id }
                    ?: fullSaga.acts.last(),
                emptyString(),
            )
        }

        override suspend fun generateActIntroduction(
            saga: SagaMetadata,
            act: Act,
        ) = executeRequest {
            saga.acts.isEmpty()

            genreConfigService.getGenreConfig(saga.data.genre)
            val fullSaga = sagaRepository.getSagaById(saga.data.id).first() as SagaContent
            val prompt =
                ActPrompts.actIntroductionPrompt(
                    promptService = promptService,
                    saga = fullSaga,
                    narrativeRules = remoteConfigService.getNarrativeRules(),
                    conversationDirective = emptyString(),
                )
            val actContext = promptService.buildSplitBlueprint(saga.getDirectiveKey(), emptyMap())

            val intro =
                gemmaClient.generate<GeneratedContent<String>>(
                    promptSplit =
                        prompt.mergeInstructions(
                            genreConfigService.conversationInstructions(saga.data.genre),
                            actContext.renderInstructions(),
                        ),
                )!!
            val updatedAct = actRepository.updateAct(act.copy(introduction = intro.data))
            GeneratedContent(updatedAct, intro.finalMessage)
        }

        override fun generateActIntroductionStream(
            saga: SagaMetadata,
            act: Act,
        ) = flow {
            try {
                val fullSaga = sagaRepository.getSagaById(saga.data.id).first() as SagaContent
                val prompt =
                    ActPrompts.actIntroductionPrompt(
                        promptService = promptService,
                        saga = fullSaga,
                        narrativeRules = remoteConfigService.getNarrativeRules(),
                        conversationDirective = emptyString(),
                    )
                val actContext =
                    promptService.buildSplitBlueprint(saga.getDirectiveKey(), emptyMap())

                // Sync call, not generateStreaming — see ChapterUseCaseImpl's own
                // generateChapterIntroductionStream comment for why: one JSON object, no partial
                // text to render, and reasoningSynthesizerService already synthesizes its own
                // loading lines rather than reading the source flow's real Reasoning states.
                val generateFlow =
                    flow {
                        val intro =
                            gemmaClient.generate<GeneratedContent<String>>(
                                promptSplit =
                                    prompt.mergeInstructions(
                                        genreConfigService.conversationInstructions(saga.data.genre),
                                        actContext.renderInstructions(),
                                    ),
                                requireTranslation = true,
                                requirement = ModelRequirement.MEDIUM,
                            )
                        if (intro == null) {
                            emit(
                                StreamingState.Error(
                                    message = "Act introduction generation returned no result",
                                    throwable = IllegalStateException("Act introduction generation failed"),
                                ),
                            )
                        } else {
                            emit(StreamingState.Success(intro))
                        }
                    }
                reasoningSynthesizerService
                    .synthesizeReasoning(
                        generateFlow,
                        "Starting a new act...",
                        genre = saga.data.genre,
                    ).collect { state ->
                        when (state) {
                            is StreamingState.Success -> {
                                val introContent = state.data
                                val updatedAct =
                                    updateAct(act.copy(introduction = introContent!!.data))
                                emit(
                                    StreamingState.Success(
                                        GeneratedContent(
                                            updatedAct,
                                            introContent.finalMessage,
                                        ),
                                    ),
                                )
                            }

                            is StreamingState.Error -> {
                                emit(StreamingState.Error(state.message))
                            }

                            is StreamingState.Reasoning -> {
                                emit(StreamingState.Reasoning(state.chunk))
                            }
                        }
                    }
            } catch (e: Exception) {
                emit(StreamingState.Error(e.message ?: "Unknown error"))
            }
        }

        override fun synthesizeActEvolutionStream(
            saga: SagaContent,
            actContent: ActContent,
        ): Flow<StreamingState<GeneratedContentWithLore<Act>>> =
            flow {
                try {
                    val fullSaga = sagaRepository.getSagaById(saga.data.id).first() as SagaContent

                    val prompt =
                        ActPrompts.actSynthesisPrompt(
                            promptService = promptService,
                            saga = fullSaga,
                            act = actContent,
                            narrativeRules = remoteConfigService.getNarrativeRules(),
                            conversationDirective = emptyString(),
                        )

                    // See generateActIntroductionStream's own comment on the same swap.
                    val generateFlow =
                        flow {
                            val synthesized =
                                generateWithTitle({ it.data.act.title }) {
                                    gemmaClient.generate<GeneratedContent<UnifiedActUpdate>>(
                                        promptSplit =
                                            prompt.mergeInstructions(
                                                genreConfigService.conversationInstructions(saga.data.genre),
                                            ),
                                        requirement = ModelRequirement.HIGH,
                                    )
                                }
                            if (synthesized == null) {
                                emit(
                                    StreamingState.Error(
                                        message = "Act synthesis returned no result or a blank title",
                                        throwable = IllegalStateException("Act synthesis generation failed"),
                                    ),
                                )
                            } else {
                                emit(StreamingState.Success(synthesized))
                            }
                        }
                    reasoningSynthesizerService
                        .synthesizeReasoning(
                            generateFlow,
                            "Finishing story act",
                            genre = saga.data.genre,
                        ).collect { state ->
                            when (state) {
                                is StreamingState.Success -> {
                                    val synthesis = state.data!!.data

                                    // 1. Update Act details & Narrative Guide
                                    val mergedAct = synthesis.act.mergeInto(actContent.data)
                                    val closingCheckpoint =
                                        synthesis.closingCheckpoint?.let {
                                            worldLocationUseCase.resolveCheckpoint(
                                                sagaId = saga.data.id,
                                                generated = it,
                                            )
                                        }
                                    val updatedAct =
                                        updateAct(
                                            mergedAct.copy(
                                                continuitySummary =
                                                    synthesis.continuitySummary
                                                        ?: mergedAct.continuitySummary,
                                                closingCheckpoint = closingCheckpoint ?: mergedAct.closingCheckpoint,
                                            ),
                                        )
                                    closingCheckpoint?.locationId?.let {
                                        worldLocationUseCase.recordVisit(it, chapterId = actContent.data.currentChapterId)
                                    }

                                    // 2. Save Landmark Wikis
                                    val persistedWikis = mutableListOf<Wiki>()
                                    synthesis.landmarkWikis.forEach { wikiUpdate ->
                                        val existingWiki =
                                            fullSaga.wikis.find {
                                                it.title.equals(
                                                    wikiUpdate.title,
                                                    true,
                                                )
                                            }
                                        val wikiToSave =
                                            Wiki(
                                                id = existingWiki?.id ?: 0,
                                                title = wikiUpdate.title,
                                                content = wikiUpdate.content,
                                                type = wikiUpdate.type,
                                                emojiTag = wikiUpdate.emojiTag,
                                                sagaId = saga.data.id,
                                                isFeatured = true,
                                            )
                                        val savedWiki =
                                            if (existingWiki != null) {
                                                wikiUseCase.updateWiki(wikiToSave)
                                            } else {
                                                wikiUseCase.saveWiki(wikiToSave)
                                            }
                                        persistedWikis.add(savedWiki)
                                    }

                                    // 3. Save Character Arcs
                                    val arcCharacters = mutableListOf<Character>()
                                    synthesis.characterArcs.forEach { arcUpdate ->
                                        val character = saga.findCharacter(arcUpdate.characterName)
                                        character?.let {
                                            characterUseCase.insertCharacterArc(
                                                CharacterArc(
                                                    characterId = it.data.id,
                                                    sourceId = actContent.data.id,
                                                    sourceType = ArcSourceType.ACT,
                                                    title = arcUpdate.arcTitle,
                                                    content = arcUpdate.arcContent,
                                                ),
                                            )
                                            arcCharacters.add(it.data)
                                        }
                                    }
                                    synthesis.finalWorldState?.let {
                                        sagaRepository.updateSaga(saga.data.copy(worldState = it))
                                    }

                                    emit(
                                        StreamingState.Success(
                                            GeneratedContentWithLore(
                                                data = updatedAct,
                                                finalMessage = state.data.finalMessage,
                                                wikis = persistedWikis,
                                                characters = arcCharacters,
                                            ),
                                        ),
                                    )
                                }

                                is StreamingState.Error -> {
                                    emit(StreamingState.Error(state.message, state.throwable))
                                }

                                is StreamingState.Reasoning -> {
                                    emit(StreamingState.Reasoning(state.chunk))
                                }
                            }
                        }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) {
                        throw e
                    }
                    emit(StreamingState.Error(e.message ?: "Act synthesis failed", e))
                }
            }
    }
