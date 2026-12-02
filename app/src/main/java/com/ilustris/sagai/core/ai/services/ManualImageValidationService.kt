package com.ilustris.sagai.core.ai.services

import android.graphics.Bitmap
import com.ilustris.sagai.core.ai.GemmaClient
import com.ilustris.sagai.core.ai.ModelRequirement
import com.ilustris.sagai.core.ai.model.ImageReference
import com.ilustris.sagai.core.ai.model.ManualImageContext
import com.ilustris.sagai.core.ai.model.ManualImageResult
import com.ilustris.sagai.core.ai.model.ManualImageVerdict
import com.ilustris.sagai.core.ai.model.toResult
import kotlinx.coroutines.CancellationException
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Checks an image a player made by hand in the Gemini app before it replaces the one we would have
 * generated: does it fit the prompt, does it fit the genre's look, and is it fit to show.
 *
 * One call on the player's own key, with the image attached. Fails closed: when the check cannot
 * run the image is held back ([ManualImageResult.Unavailable]) rather than accepted unseen.
 */
@Singleton
class ManualImageValidationService
    @Inject
    constructor(
        private val gemmaClient: GemmaClient,
        private val genreConfigService: GenreConfigService,
    ) {
        companion object {
            const val BLUEPRINT_KEY = "manual_image_validation_blueprint"
        }

        suspend fun validate(
            bitmap: Bitmap,
            prompt: String,
            context: ManualImageContext?,
        ): ManualImageResult =
            try {
                val aesthetic = context?.let { runCatching { genreConfigService.aesthetic(it.genre) }.getOrNull() }.orEmpty()
                val verdict =
                    gemmaClient.generateBlueprint<ManualImageVerdict>(
                        remoteConfigKey = BLUEPRINT_KEY,
                        variables =
                            mapOf(
                                "imagePrompt" to prompt,
                                "genre" to context?.genre?.name.orEmpty(),
                                "genreAesthetic" to aesthetic,
                                "imageType" to context?.imageType?.name.orEmpty(),
                            ),
                        references = listOf(ImageReference(bitmap, "Candidate image to check")),
                        temperatureRandomness = 0.1f,
                        requirement = ModelRequirement.MEDIUM,
                        logEnabled = false,
                    )
                if (verdict == null) {
                    ManualImageResult.Unavailable()
                } else {
                    Timber.tag("ManualImageValidation").d("verdict=$verdict")
                    verdict.toResult()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag("ManualImageValidation").e(e, "validation failed")
                ManualImageResult.Unavailable(e)
            }
    }
