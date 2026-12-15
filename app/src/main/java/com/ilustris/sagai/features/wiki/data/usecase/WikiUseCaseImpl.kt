package com.ilustris.sagai.features.wiki.data.usecase

import com.ilustris.sagai.core.ai.GemmaClient
import com.ilustris.sagai.core.ai.ModelRequirement
import com.ilustris.sagai.core.ai.prompts.WikiPrompts
import com.ilustris.sagai.core.ai.rag.EmbeddingSourceType
import com.ilustris.sagai.core.ai.rag.SemanticIndexService
import com.ilustris.sagai.core.ai.services.GenreConfigService
import com.ilustris.sagai.core.data.RequestResult
import com.ilustris.sagai.core.data.executeRequest
import com.ilustris.sagai.features.home.data.model.SagaContent
import com.ilustris.sagai.features.home.data.model.SagaMetadata
import com.ilustris.sagai.features.saga.chat.repository.SagaRepository
import com.ilustris.sagai.features.timeline.data.model.Timeline
import com.ilustris.sagai.features.wiki.data.model.MergeWikiGen
import com.ilustris.sagai.features.wiki.data.model.Wiki
import com.ilustris.sagai.features.wiki.data.model.WikiGen
import com.ilustris.sagai.features.wiki.data.model.WikiWithChapter
import com.ilustris.sagai.features.wiki.data.repository.WikiRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import timber.log.Timber
import javax.inject.Inject

class WikiUseCaseImpl
    @Inject
    constructor(
        private val wikiRepository: WikiRepository,
        private val sagaRepository: SagaRepository,
        private val gemmaClient: GemmaClient,
        private val promptService: com.ilustris.sagai.core.ai.services.PromptService,
        private val genreConfigService: GenreConfigService,
        private val semanticIndexService: SemanticIndexService,
    ) : WikiUseCase {
        override suspend fun saveWiki(wiki: Wiki) =
            wikiRepository.insertWiki(wiki).also { indexWiki(it) }

        override suspend fun updateWiki(wiki: Wiki) =
            wikiRepository.updateWiki(wiki).also { indexWiki(it) }

        override suspend fun deleteWiki(wikiId: Int) {
            wikiRepository.deleteWiki(wikiId)
        }

        /** Keeps the RAG index in step with the wiki table — retrieved via semantic search in
         * [com.ilustris.sagai.core.ai.prompts.ChatPrompts.replyMessagePrompt]. */
        private fun indexWiki(wiki: Wiki) {
            semanticIndexService.index(
                sagaId = wiki.sagaId,
                sourceKey = "wiki:${wiki.id}",
                sourceType = EmbeddingSourceType.WIKI,
                text = "${wiki.title}\n${wiki.content}",
            )
        }

        override suspend fun deleteWikisBySaga(sagaId: Int) {
            wikiRepository.deleteWikisBySaga(sagaId)
        }

        override suspend fun generateWiki(
            saga: SagaMetadata,
            event: Timeline,
        ) = executeRequest {
            val sagaContent = sagaRepository.getSagaById(saga.data.id).first() as SagaContent
            val genreConfig = genreConfigService.getGenreConfig(sagaContent.data.genre)
            val splitPrompt =
                WikiPrompts.generateWiki(
                    promptService = promptService,
                    saga = sagaContent,
                    event = event,
                    config = genreConfig,
                )
            gemmaClient
                .generate<WikiGen>(
                    promptSplit = splitPrompt,
                    requirement = ModelRequirement.MEDIUM,
                )!!
                .wikis
        }

        override suspend fun mergeWikis(
            saga: SagaMetadata,
            wikiContents: List<Wiki>,
        ): RequestResult<Unit> =
            executeRequest {
                val prompt =
                    WikiPrompts.mergeWiki(
                        promptService = promptService,
                        wikis = wikiContents,
                    )

                val mergedWikis =
                    gemmaClient
                        .generate<MergeWikiGen>(
                            promptSplit = prompt,
                            requirement = ModelRequirement.MEDIUM,
                        )!!
                        .mergedItems

                val approved =
                    WikiMergeGuard.approve(
                        candidates = mergedWikis,
                        shown = wikiContents,
                        current = saga.wikis,
                    )
                Timber.d("mergeWikis: model proposed ${mergedWikis.size}, guard approved ${approved.size}")

                approved.forEach { merge ->
                    val merged = wikiRepository.updateWiki(merge.merged)
                    indexWiki(merged)
                    wikiRepository.deleteWiki(merge.discard.id)
                    semanticIndexService.removeSource(merge.discard.sagaId, "wiki:${merge.discard.id}")
                }
            }

        override fun getWikisWithChapter(sagaId: Int): Flow<List<WikiWithChapter>> = wikiRepository.getWikisWithChapter(sagaId)

        override fun getWikisBySaga(sagaId: Int): Flow<List<Wiki>> = wikiRepository.getWikisBySaga(sagaId)
    }
