package com.ilustris.sagai.core.ai.debug

import android.graphics.Bitmap
import com.ilustris.sagai.BuildConfig
import com.ilustris.sagai.core.ai.model.ManualImageContext
import com.ilustris.sagai.core.ai.model.ManualImageResult
import com.ilustris.sagai.core.ai.model.ManualImageValidationState
import com.ilustris.sagai.core.ai.services.ManualImageValidationService
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * The hand-off for an image made outside the app: a generation waits here while the player copies
 * the prompt to the Gemini app, then resumes with the image they bring back.
 *
 * Born as a debug-only escape hatch, now available to everyone, because the API route is not: image
 * models are unavailable on a free-tier key, and a spent quota would otherwise dead-end the flow.
 * The name is kept so the many call sites don't move; what changed is that nothing here is gated on
 * the build type, and that an image has to pass [ManualImageValidationService] before it is accepted.
 */
@Singleton
class DebugImageFallbackService
    @Inject
    constructor(
        private val validationService: ManualImageValidationService,
    ) {
        private var pendingContinuation: CancellableContinuation<Bitmap?>? = null

        private val _isAwaitingUser = MutableStateFlow(false)
        val isAwaitingUser: StateFlow<Boolean> = _isAwaitingUser.asStateFlow()

        private val _pendingPrompt = MutableStateFlow<String?>(null)
        val pendingPrompt: StateFlow<String?> = _pendingPrompt.asStateFlow()

        /**
         * Where the check of a submitted image stands. Observed by the app-wide scan dialog, so it
         * survives the island collapsing; the dialog calls [acknowledgeValidation] when it is done.
         */
        private val _validation = MutableStateFlow<ManualImageValidationState>(ManualImageValidationState.Idle)
        val validation: StateFlow<ManualImageValidationState> = _validation.asStateFlow()

        fun acknowledgeValidation() {
            if (_validation.value !is ManualImageValidationState.Scanning) {
                _validation.value = ManualImageValidationState.Idle
            }
        }

        /** Set by the generation queue before it asks for an image, so the check knows the genre and image type. */
        @Volatile
        private var context: ManualImageContext? = null

        fun setContext(context: ManualImageContext?) {
            this.context = context
        }

        suspend fun awaitManualImage(prompt: String): Bitmap? {
            if (pendingContinuation != null) {
                Timber.w("DebugImageFallback: already waiting for manual image, returning null")
                return null
            }

            _pendingPrompt.value = prompt
            _isAwaitingUser.value = true

            return try {
                suspendCancellableCoroutine { continuation ->
                    pendingContinuation = continuation
                    continuation.invokeOnCancellation { clearPending(continuation) }
                }
            } finally {
                _isAwaitingUser.value = false
                _pendingPrompt.value = null
            }
        }

        /**
         * Checks [bitmap] against the pending prompt and, only if it passes, hands it to the waiting
         * generation. A rejected or unchecked image leaves the generation waiting, so the player can
         * try another without losing their place. Returns null when nothing is waiting for an image.
         */
        suspend fun submit(bitmap: Bitmap): ManualImageResult? {
            val prompt = _pendingPrompt.value
            val waiting = pendingContinuation
            if (waiting == null || prompt == null || _validation.value is ManualImageValidationState.Scanning) return null

            // The caller lives in the panel's composition, which leaves when the island collapses.
            // The check and the hand-off must outlive it, or collapsing mid-check cancels the
            // validation and drops an image the player already chose.
            return withContext(NonCancellable) {
                val genre = context?.genre
                _validation.value = ManualImageValidationState.Scanning(bitmap, genre)
                val checked =
                    try {
                        validationService.validate(bitmap, prompt, context)
                    } catch (e: Throwable) {
                        _validation.value = ManualImageValidationState.Idle
                        throw e
                    }
                // In debug a check that could not run must not block testing the flow: the image is kept.
                // A real rejection still stands, so the verdict itself stays testable.
                val result =
                    if (BuildConfig.DEBUG && checked is ManualImageResult.Unavailable) {
                        Timber.w("DebugImageFallback: validation unavailable, accepting the image in debug")
                        ManualImageResult.Accepted
                    } else {
                        checked
                    }

                _validation.value =
                    when (result) {
                        ManualImageResult.Accepted -> ManualImageValidationState.Accepted(bitmap, genre)
                        is ManualImageResult.Rejected -> ManualImageValidationState.Rejected(bitmap, genre, result.reason)
                        is ManualImageResult.Unavailable -> ManualImageValidationState.Unavailable(bitmap, genre)
                    }

                if (result is ManualImageResult.Accepted) {
                    // The wait may have ended (cancelled, replaced by a newer request) while the check ran.
                    if (pendingContinuation !== waiting) return@withContext null
                    clearPending(waiting)
                    waiting.resume(bitmap)
                }
                result
            }
        }

        fun hasPendingRequest(): Boolean = pendingContinuation != null

        fun cancel() {
            val continuation = pendingContinuation ?: return
            clearPending(continuation)
            continuation.resume(null)
        }

        private fun clearPending(continuation: CancellableContinuation<Bitmap?>) {
            if (pendingContinuation === continuation) {
                pendingContinuation = null
            }
            _isAwaitingUser.value = false
            _pendingPrompt.value = null
        }
    }
