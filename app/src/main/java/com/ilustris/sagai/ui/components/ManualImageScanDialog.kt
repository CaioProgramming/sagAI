package com.ilustris.sagai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ilustris.sagai.R
import com.ilustris.sagai.core.ai.debug.DebugImageFallbackService
import com.ilustris.sagai.core.ai.model.ManualImageValidationState
import com.ilustris.sagai.ui.theme.SagAITheme
import kotlinx.coroutines.delay

private const val SUCCESS_HOLD_MS = 1400L

/**
 * Full-screen feedback for the check on an image brought back from the Gemini app. Lives in the
 * global host, not the island panel, so collapsing the island never tears it down. Must sit inside
 * [BlurProvider]: it blurs the content behind through [LocalBlurState] while it is open.
 */
@Composable
fun ManualImageScanDialog(service: DebugImageFallbackService) {
    val state by service.validation.collectAsState()
    val showing = state as? ManualImageValidationState.Showing ?: return

    val setBlur = LocalBlurState.current
    DisposableEffect(Unit) {
        setBlur(BlurIntensity.Strong)
        onDispose { setBlur(BlurIntensity.None) }
    }

    if (showing is ManualImageValidationState.Accepted) {
        LaunchedEffect(showing) {
            delay(SUCCESS_HOLD_MS)
            service.acknowledgeValidation()
        }
    }

    Dialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        // The saga's genre drives the glow; the dialog opens over whatever theme is current.
        SagAITheme(genre = showing.genre) {
            ScanContent(state = showing, onOk = service::acknowledgeValidation)
        }
    }
}

@Composable
private fun ScanContent(
    state: ManualImageValidationState.Showing,
    onOk: () -> Unit,
) {
    val accepted = state is ManualImageValidationState.Accepted
    val scanning = state is ManualImageValidationState.Scanning
    val glowColor = MaterialTheme.colorScheme.primary

    val saturation by animateFloatAsState(
        targetValue = if (accepted) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "scanSaturation",
    )
    val glow by animateFloatAsState(
        targetValue = if (accepted) 1f else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "scanGlow",
    )
    val sweep by rememberInfiniteTransition(label = "scanSweep").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse),
        label = "scanSweepY",
    )
    val colorFilter =
        remember(saturation) { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) }) }
    val imageShape = MaterialTheme.shapes.large

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 320.dp)
                        .fillMaxWidth()
                        .drawBehind {
                            if (glow > 0f) {
                                drawCircle(
                                    brush =
                                        Brush.radialGradient(
                                            colors = listOf(glowColor.copy(alpha = 0.75f * glow), Color.Transparent),
                                            center = center,
                                            radius = size.maxDimension * 0.85f,
                                        ),
                                    radius = size.maxDimension * 0.85f,
                                )
                            }
                        },
            ) {
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillWidth,
                    colorFilter = colorFilter,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(imageShape)
                            .drawWithContent {
                                drawContent()
                                if (scanning) {
                                    val y = size.height * sweep
                                    val band = size.height * 0.18f
                                    drawRect(
                                        brush =
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, glowColor.copy(alpha = 0.35f)),
                                                startY = y - band,
                                                endY = y,
                                            ),
                                        topLeft = Offset(0f, y - band),
                                        size = androidx.compose.ui.geometry.Size(size.width, band),
                                    )
                                    drawLine(
                                        color = Color.White,
                                        start = Offset(0f, y),
                                        end = Offset(size.width, y),
                                        strokeWidth = 3.dp.toPx(),
                                    )
                                }
                            },
                )
            }

            when (state) {
                is ManualImageValidationState.Scanning -> {
                    Text(
                        text = stringResource(R.string.manual_image_validating),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                }

                is ManualImageValidationState.Rejected -> {
                    ErrorMessage(
                        message = state.reason.ifBlank { stringResource(R.string.manual_image_rejected_default) },
                        onOk = onOk,
                    )
                }

                is ManualImageValidationState.Unavailable -> {
                    ErrorMessage(
                        message = stringResource(R.string.manual_image_validation_unavailable),
                        onOk = onOk,
                    )
                }

                is ManualImageValidationState.Accepted -> {
                    Unit
                }
            }
        }
    }
}

@Composable
private fun ErrorMessage(
    message: String,
    onOk: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onOk) {
            Text(stringResource(R.string.manual_image_dialog_ok))
        }
    }
}
