package com.ilustris.sagai.features.imagegeneration

import android.graphics.Bitmap
import com.ilustris.sagai.core.ai.ImagenClient
import com.ilustris.sagai.core.ai.StreamingState
import com.ilustris.sagai.core.ai.debug.DebugImageFallbackService
import com.ilustris.sagai.core.ai.model.ImageType
import com.ilustris.sagai.core.ai.model.ManualImageContext
import com.ilustris.sagai.core.file.insetCropBitmap
import com.ilustris.sagai.core.globalshell.GlobalShellService
import com.ilustris.sagai.core.globalshell.ImageGenerationWorkEffect
import com.ilustris.sagai.features.imagegeneration.model.ImageGenerationRequest
import com.ilustris.sagai.features.imagegeneration.model.ImageGenerationUiState
import com.ilustris.sagai.features.imagegeneration.model.ImageTarget
import com.ilustris.sagai.features.imagegeneration.model.ImageTargetState
import com.ilustris.sagai.features.imagegeneration.model.IslandExpansion
import com.ilustris.sagai.features.newsaga.data.model.Genre
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.coroutines.cancellation.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageGenerationService
    @Inject
    constructor(
        private val imagenClient: ImagenClient,
        private val debugImageFallbackService: DebugImageFallbackService,
        private val globalShellService: GlobalShellService,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private companion object {
            // Auto-dismiss reveal after a short time so the queue can't get stuck.
            private const val RevealDismissTimeoutMs = 15_000L

            // Crime's vintage print look makes the model draw a frame and a paper margin around
            // covers, against the full-bleed rule. Measured on sample outputs at 3-5% per edge.
            private const val CrimeCoverInsetFraction = 0.055f

            // How long a target stays Revealing: enough for the screen's blur-to-sharp arrival to play.
            private const val TargetRevealHoldMs = 1_200L
        }

        private val _uiState = MutableStateFlow<ImageGenerationUiState>(ImageGenerationUiState.Idle)
        val uiState: StateFlow<ImageGenerationUiState> = _uiState.asStateFlow()

        private var islandExpansion = IslandExpansion.Compact
        private var revealDismissSignal: CompletableDeferred<Unit>? = null
        private var currentJob: Job? = null
        private var activeRequest: ImageGenerationRequest? = null
        private var activeLabel: String? = null
        private var activeImageType: ImageType? = null

        private var persistentWorkActive: Boolean = false
        private var persistentWorkGenre: Genre? = null
        private var persistentWorkMessage: String = ""

        private val queueMutex = Mutex()
        private val pendingCount = MutableStateFlow(0)

        private val targetStates = MutableStateFlow<Map<ImageTarget, ImageTargetState>>(emptyMap())

        /** What the screen showing [target]'s image should render; changes only on transitions. */
        fun stateOf(target: ImageTarget): Flow<ImageTargetState> =
            targetStates.map { it[target] ?: ImageTargetState.Idle }.distinctUntilChanged()

        /**
         * Runs [block] (the prompt preparation plus the [enqueue] that follows it) with [target]
         * already shown as Queued, so the screen reacts the instant the user taps instead of
         * after the first AI call returns. A [block] that throws leaves the target Failed; one that
         * ends without the queue ever picking the request up (nothing to generate) clears it.
         */
        suspend fun <T> track(
            target: ImageTarget,
            block: suspend () -> T,
        ): T {
            setTargetState(target, ImageTargetState.Queued)
            try {
                return block()
            } catch (e: CancellationException) {
                setTargetState(target, ImageTargetState.Idle)
                throw e
            } catch (e: Exception) {
                setTargetState(target, ImageTargetState.Failed(e.message))
                throw e
            } finally {
                targetStates.update { if (it[target] is ImageTargetState.Queued) it - target else it }
            }
        }

        private fun setTargetState(
            target: ImageTarget?,
            state: ImageTargetState,
        ) {
            if (target == null) return
            targetStates.update { if (state is ImageTargetState.Idle) it - target else it + (target to state) }
        }

        private fun releaseRevealingAfterHold(target: ImageTarget?) {
            if (target == null) return
            scope.launch {
                delay(TargetRevealHoldMs)
                targetStates.update { if (it[target] is ImageTargetState.Revealing) it - target else it }
            }
        }

        private fun setPersistentWorkActive(
            active: Boolean,
            request: ImageGenerationRequest? = null,
        ) {
            if (active) {
                if (persistentWorkActive) return
                persistentWorkActive = true

                if (request != null) {
                    persistentWorkGenre = request.genre
                    persistentWorkMessage = request.label.orEmpty()
                }

                val genre = persistentWorkGenre ?: return
                val message = persistentWorkMessage.ifBlank { "Image generation" }
                globalShellService.post(
                    ImageGenerationWorkEffect(
                        sagaId = 0,
                        sagaTitle = "",
                        genre = genre,
                        message = message,
                        deepLink = "saga://home",
                    ),
                )
            } else {
                if (!persistentWorkActive) return
                persistentWorkActive = false
                persistentWorkGenre = null
                persistentWorkMessage = ""
                globalShellService.dismiss()
            }
        }

        private data class QueuedWork<T>(
            val request: ImageGenerationRequest,
            val onBitmap: suspend (Bitmap) -> T,
            val result: CompletableDeferred<Result<T>>,
        )

        private val workChannel = Channel<QueuedWork<*>>(Channel.UNLIMITED)

        init {
            scope.launch {
                for (work in workChannel) {
                    Timber.d("ImageGenerationService: received work from channel: label=${work.request.label}")
                    @Suppress("UNCHECKED_CAST")
                    processWork(work as QueuedWork<Any?>)
                }
            }
        }

        suspend fun <T> enqueue(
            request: ImageGenerationRequest,
            onBitmap: suspend (Bitmap) -> T,
        ): Result<T> {
            val deferred = CompletableDeferred<Result<T>>()
            pendingCount.update { it + 1 }
            setTargetState(request.target, ImageTargetState.Queued)
            Timber.d(
                "ImageGenerationService: enqueue request label=${request.label} showReveal=${request.showReveal} pending=${pendingCount.value}",
            )
            try {
                if (workChannel.isClosedForSend) {
                    val ex = IllegalStateException("ImageGenerationService: work channel is closed for send")
                    Timber.e(ex)
                    deferred.complete(Result.failure(ex))
                    return deferred.await()
                }
                workChannel.send(QueuedWork(request, onBitmap, deferred))
                Timber.d("ImageGenerationService: enqueued request label=${request.label}")
            } catch (e: Exception) {
                Timber.e(e, "ImageGenerationService: failed to send work to channel")
                deferred.complete(Result.failure(e))
            }

            return deferred.await()
        }

        /**
         * Non-suspending variant of enqueue. Returns a CompletableDeferred that will be
         * completed when work finishes (success/failure). Useful when callers want to
         * fire-and-forget without blocking the calling coroutine while the queue processes.
         */
        fun <T> enqueueAsync(
            request: ImageGenerationRequest,
            onBitmap: suspend (Bitmap) -> T,
        ): CompletableDeferred<Result<T>> {
            val deferred = CompletableDeferred<Result<T>>()
            pendingCount.update { it + 1 }
            setTargetState(request.target, ImageTargetState.Queued)
            Timber.d("ImageGenerationService: enqueueAsync request label=${request.label} pending=${pendingCount.value}")
            val queued = QueuedWork(request, onBitmap, deferred)
            val result =
                try {
                    workChannel.trySend(queued)
                } catch (e: Exception) {
                    Timber.e(e, "ImageGenerationService: enqueueAsync trySend failed")
                    null
                }
            if (result == null || result.isFailure) {
                val ex = IllegalStateException("ImageGenerationService: failed to enqueue work (trySend)")
                Timber.e(ex)
                deferred.complete(Result.failure(ex))
            } else {
                Timber.d("ImageGenerationService: enqueueAsync queued label=${request.label}")
            }

            return deferred
        }

        suspend fun generateSimpleImage(prompt: String): Result<Bitmap> =
            runCatching {
                imagenClient.generateImage(prompt).getSuccess()
                    ?: error("Failed to generate image")
            }

        fun setIslandExpansion(expansion: IslandExpansion) {
            islandExpansion = expansion
            _uiState.update { state ->
                when (state) {
                    is ImageGenerationUiState.Generating -> {
                        state.copy(expansion = expansion)
                    }

                    is ImageGenerationUiState.AwaitingManualFallback -> {
                        state.copy(expansion = expansion)
                    }

                    else -> {
                        state
                    }
                }
            }
        }

        fun dismissReveal() {
            revealDismissSignal?.complete(Unit)
            revealDismissSignal = null
            _uiState.value = ImageGenerationUiState.Idle
            setPersistentWorkActive(false)
        }

        fun cancelCurrent() {
            currentJob?.cancel()
            debugImageFallbackService.cancel()
        }

        fun cancelManualFallback() {
            debugImageFallbackService.cancel()
        }

        private suspend fun <T> processWork(work: QueuedWork<T>) {
            queueMutex.withLock {
                pendingCount.update { (it - 1).coerceAtLeast(0) }
            }

            val request = work.request
            activeRequest = request
            activeLabel = request.label
            activeImageType = request.imageType

            // Auto-expand the island when the request will show the reveal overlay.
            if (request.showReveal) {
                islandExpansion = IslandExpansion.Expanded
            }

            emitGenerating(request, reasoning = null)
            setTargetState(request.target, ImageTargetState.Generating)
            debugImageFallbackService.setContext(ManualImageContext(request.genre, request.imageType))

            val job =
                scope.launch {
                    try {
                        var resultBitmap: Bitmap? = null
                        var error: Throwable? = null

                        val fallbackObserver =
                            launch {
                                debugImageFallbackService.isAwaitingUser.collectLatest { awaiting ->
                                    if (awaiting) {
                                        val prompt = debugImageFallbackService.pendingPrompt.value.orEmpty()
                                        // Auto-expand while waiting for manual fallback.
                                        islandExpansion = IslandExpansion.Expanded
                                        _uiState.value =
                                            ImageGenerationUiState.AwaitingManualFallback(
                                                prompt = prompt,
                                                expansion = islandExpansion,
                                            )
                                        setPersistentWorkActive(true, request)
                                    } else if (_uiState.value is ImageGenerationUiState.AwaitingManualFallback) {
                                        // Manual fallback resolved; collapse back automatically.
                                        islandExpansion = IslandExpansion.Compact
                                        emitGenerating(request, reasoning = null)
                                    }
                                }
                            }

                        imagenClient
                            .generateIntegratedImageStream(
                                genre = request.genre,
                                imageReference = request.imageReference,
                                context = request.context,
                                imageType = request.imageType,
                                variationId = request.variationId,
                            ).collect { state ->
                                when (state) {
                                    is StreamingState.Reasoning -> {
                                        emitGenerating(request, reasoning = state.chunk)
                                    }

                                    is StreamingState.Success -> {
                                        resultBitmap = state.data.data
                                    }

                                    is StreamingState.Error -> {
                                        error = state.throwable ?: Exception(state.message)
                                    }
                                }
                            }

                        fallbackObserver.cancelAndJoin()

                        val generatedBitmap =
                            resultBitmap
                                ?: throw (error ?: IllegalStateException("Image generation produced no bitmap"))

                        val bitmap =
                            if (request.genre == Genre.CRIME && request.imageType == ImageType.COVER) {
                                insetCropBitmap(generatedBitmap, CrimeCoverInsetFraction)
                            } else {
                                generatedBitmap
                            }

                        // Before persisting: the screen composes the new image the moment it is saved,
                        // and must already know to animate its arrival rather than pop in.
                        setTargetState(request.target, ImageTargetState.Revealing)
                        val persisted = work.onBitmap(bitmap)
                        releaseRevealingAfterHold(request.target)

                        if (request.showReveal) {
                            // Keep panel expanded while the reveal is visible (GlobalShellHost
                            // renders it inline, Full-expanded, in the top shell).
                            islandExpansion = IslandExpansion.Expanded
                            _uiState.value =
                                ImageGenerationUiState.Reveal(
                                    bitmap = bitmap,
                                    imageType = request.imageType,
                                    label = request.label,
                                )
                            val dismissSignal = CompletableDeferred<Unit>()
                            revealDismissSignal = dismissSignal
                            val dismissed =
                                withTimeoutOrNull(RevealDismissTimeoutMs) {
                                    dismissSignal.await()
                                }
                            // Safety: if the user never dismisses the overlay, the queue must not block forever.
                            if (dismissed == null) {
                                Timber.w(
                                    "ImageGenerationService: reveal dismiss timed out (%d ms). Auto-dismissing.",
                                    RevealDismissTimeoutMs,
                                )
                                // Unblock the queue for the current request.
                                dismissSignal.complete(Unit)
                                _uiState.value = ImageGenerationUiState.Idle
                                setPersistentWorkActive(false)
                            }
                            // Reveal finished (dismissed by user or timeout). Collapse for next work.
                            islandExpansion = IslandExpansion.Compact
                            revealDismissSignal = null
                        } else {
                            _uiState.value = ImageGenerationUiState.Idle
                            setPersistentWorkActive(false)
                        }

                        work.result.complete(Result.success(persisted))
                    } catch (e: Exception) {
                        Timber.e(e, "ImageGenerationService: job failed")
                        setTargetState(
                            request.target,
                            if (e is CancellationException) ImageTargetState.Idle else ImageTargetState.Failed(e.message),
                        )
                        _uiState.value = ImageGenerationUiState.Idle
                        setPersistentWorkActive(false)
                        work.result.complete(Result.failure(e))
                    } finally {
                        debugImageFallbackService.setContext(null)
                        activeRequest = null
                        activeLabel = null
                        activeImageType = null
                        currentJob = null
                    }
                }

            currentJob = job
            job.join()
        }

        private fun emitGenerating(
            request: ImageGenerationRequest,
            reasoning: String?,
        ) {
            _uiState.value =
                ImageGenerationUiState.Generating(
                    label = request.label,
                    reasoning = reasoning,
                    imageType = request.imageType,
                    queuePosition = pendingCount.value,
                    expansion = islandExpansion,
                )
            setPersistentWorkActive(true, request)
        }
    }
