package com.ilustris.sagai.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ilustris.sagai.R
import com.ilustris.sagai.core.ai.debug.DebugImageFallbackService
import com.ilustris.sagai.core.ai.model.ManualImageValidationState
import com.ilustris.sagai.features.newsaga.data.model.Genre
import com.ilustris.sagai.features.newsaga.data.model.colorPalette
import com.ilustris.sagai.ui.theme.SagAITheme
import com.ilustris.sagai.ui.theme.morphingGradient
import kotlinx.coroutines.delay
import timber.log.Timber
import kotlin.math.min
import kotlin.math.sqrt

/** How long the success state holds before the dialog hands over to the reveal (a tap skips it). */
private const val SUCCESS_HOLD_MS = 2000L
private const val LEAVE_MS = 320

// Defaults = the prototype's "lava lamp <-> ocean" style slider at 0.30 (LAVA + (OCEAN - LAVA) * 0.3).
private const val FIELD_SPEED = 0.715f
private const val FIELD_FREQ = 2.75f
private const val FIELD_WAVES = 3f
private const val FIELD_DIR_MIX = 0.44f
private const val FIELD_WARP = 1.15f
private const val FIELD_BANDS = 1.62f
private const val FIELD_SOFT = 0.696f
private const val FIELD_DARK = 0.745f
private const val FIELD_FRINGE = 0.41f
private const val FIELD_GRAIN = 0.365f
private const val IMAGE_OPACITY = 0.45f

/** Prototype's card was 0.68 field units tall; the shader works in units, this converts. */
private const val CARD_UNITS = 0.68f
private const val CORNER_UNITS = 0.055f

/**
 * Full-screen feedback for the check on an image brought back from the Gemini app. Lives in the
 * global host, not the island panel, so collapsing the island never tears it down. Must sit inside
 * [BlurProvider]: it blurs the content behind through [LocalBlurState] while it is open.
 *
 * [onScanStarted] lets the host collapse the island while the check runs; [onRetry] runs when the
 * player acknowledges a rejection, so the host can bring the manual panel back.
 */
@Composable
fun ManualImageScanDialog(
    service: DebugImageFallbackService,
    onScanStarted: () -> Unit,
    onRetry: () -> Unit,
) {
    val state by service.validation.collectAsState()
    val showing = state as? ManualImageValidationState.Showing ?: return
    ScanDialog(
        state = showing,
        onScanStarted = onScanStarted,
        onAcknowledge = { retry ->
            if (retry) onRetry()
            service.acknowledgeValidation()
        },
    )
}

@Composable
private fun ScanDialog(
    state: ManualImageValidationState.Showing,
    onScanStarted: () -> Unit,
    onAcknowledge: (retry: Boolean) -> Unit,
) {
    val scanning = state is ManualImageValidationState.Scanning
    val accepted = state is ManualImageValidationState.Accepted
    var leaving by remember { mutableStateOf(false) }
    // A new check can start while the last one is still fading out.
    LaunchedEffect(scanning) { if (scanning) leaving = false }
    LaunchedEffect(scanning) { if (scanning) onScanStarted() }

    val setBlur = LocalBlurState.current
    DisposableEffect(leaving) {
        setBlur(if (leaving) BlurIntensity.None else BlurIntensity.Strong)
        onDispose { setBlur(BlurIntensity.None) }
    }

    val view = LocalView.current
    if (accepted) {
        LaunchedEffect(Unit) {
            delay(CHECK_DELAY_MS)
            view.performHapticFeedback(
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY,
            )
        }
        LaunchedEffect(Unit) {
            delay(SUCCESS_HOLD_MS)
            leaving = true
        }
    }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val alpha by animateFloatAsState(
        targetValue = if (entered && !leaving) 1f else 0f,
        animationSpec = tween(if (leaving) LEAVE_MS else 250),
        label = "scanDialogAlpha",
        finishedListener = { if (leaving) onAcknowledge(false) },
    )

    Dialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        // The saga's genre drives the colors; the dialog opens over whatever theme is current.
        SagAITheme(genre = state.genre) {
            ScanContent(
                state = state,
                leaving = leaving,
                onTapDismiss = { if (accepted) leaving = true },
                onOk = { onAcknowledge(true) },
                modifier = Modifier.alpha(alpha),
            )
        }
    }
}

private const val CHECK_DELAY_MS = 450L

@Composable
private fun ScanContent(
    state: ManualImageValidationState.Showing,
    leaving: Boolean,
    onTapDismiss: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accepted = state is ManualImageValidationState.Accepted
    val scanning = state is ManualImageValidationState.Scanning
    val failed = !accepted && !scanning
    val colors = waveFieldColors(state.genre)
    val ease = tween<Float>(900, easing = FastOutSlowInEasing)

    val saturation = animateFloatAsState(if (accepted) 1f else 0f, ease, label = "scanSat")
    val fieldAmount =
        animateFloatAsState(
            targetValue = if (accepted) 0f else if (failed) 0.55f else 1f,
            animationSpec = tween(if (accepted) 1100 else 600, easing = FastOutSlowInEasing),
            label = "scanField",
        )
    val cool = animateFloatAsState(if (failed) 1f else 0f, ease, label = "scanCool")
    val glow = animateFloatAsState(if (accepted) 1f else 0f, ease, label = "scanGlow")
    val checkProgress = remember { Animatable(0f) }
    LaunchedEffect(accepted) {
        if (accepted) {
            delay(CHECK_DELAY_MS)
            checkProgress.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        } else {
            checkProgress.snapTo(0f)
        }
    }

    // Time only advances while the check is alive; the error state freezes it.
    val time = remember { mutableFloatStateOf(0f) }
    val frozen by rememberUpdatedState(failed)
    LaunchedEffect(Unit) {
        var last = androidx.compose.runtime.withFrameNanos { it }
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            if (!frozen) time.floatValue += (now - last) / 1_000_000_000f * FIELD_SPEED
            last = now
        }
    }

    val fieldPainter = rememberFieldPainter(colors, failed)

    val image = remember(state.bitmap) { state.bitmap.asImageBitmap() }
    val aspect = state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1)

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    onTapDismiss()
                },
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            val cardW = min(min(maxWidth.value, 320f), maxHeight.value * 0.58f * aspect).dp
            val cardH = (cardW.value / aspect).dp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(cardW, cardH)
                            .drawBehind {
                                drawScanCard(
                                    image = image,
                                    colors = colors,
                                    saturation = saturation,
                                    imageOpacity = IMAGE_OPACITY,
                                    glow = glow,
                                    fieldAmount = fieldAmount,
                                    cool = cool,
                                    time = time,
                                    check = checkProgress.value,
                                    painter = fieldPainter,
                                )
                            },
                )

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

// ── Colors ───────────────────────────────────────────────────────────────

private class FieldColors(
    val a: Color,
    val b: Color,
    val c: Color,
)

private fun distance(
    x: Color,
    y: Color,
): Float {
    val dr = x.red - y.red
    val dg = x.green - y.green
    val db = x.blue - y.blue
    return sqrt(dr * dr + dg * dg + db * db)
}

/** Primary from the theme, then the palette's brightest as contrast and the most different as secondary. */
@Composable
private fun waveFieldColors(genre: Genre?): FieldColors {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val palette = genre?.colorPalette().orEmpty().filter { it.luminance() > 0.12f }
    val c = palette.maxByOrNull { it.luminance() } ?: tertiary
    val b =
        palette
            .filter { it != c }
            .maxByOrNull { distance(it, primary) + distance(it, c) } ?: secondary
    return remember(primary, b, c) { FieldColors(primary, b, c) }
}

// ── Field painting ───────────────────────────────────────────────────────

/** Draws the field over the card: AGSL on 33+, a themed morphing gradient below. */
private abstract class FieldPainter {
    abstract fun DrawScope.drawField(
        topLeft: Offset,
        size: Size,
        corner: Float,
        time: Float,
        field: Float,
        cool: Float,
    )
}

@Composable
private fun rememberFieldPainter(
    colors: FieldColors,
    frozen: Boolean,
): FieldPainter {
    val context = LocalContext.current
    return if (Build.VERSION.SDK_INT >= 33) {
        remember(colors) { createShaderPainter(context, colors) } ?: gradientPainter(colors, frozen)
    } else {
        gradientPainter(colors, frozen)
    }
}

@RequiresApi(33)
private fun createShaderPainter(
    context: android.content.Context,
    colors: FieldColors,
): FieldPainter? =
    runCatching {
        val source = context.assets.open("wave_field.agsl").bufferedReader().use { it.readText() }
        val shader = RuntimeShader(source)
        // Every uniform is set here, once: a name the shader lost throws now and sends us to the
        // gradient fallback instead of failing silently frame after frame.
        shader.setFloatUniform("uColA", colors.a.red, colors.a.green, colors.a.blue)
        shader.setFloatUniform("uColB", colors.b.red, colors.b.green, colors.b.blue)
        shader.setFloatUniform("uColC", colors.c.red, colors.c.green, colors.c.blue)
        shader.setFloatUniform("uFreq", FIELD_FREQ)
        shader.setFloatUniform("uWaves", FIELD_WAVES)
        shader.setFloatUniform("uDirMix", FIELD_DIR_MIX)
        shader.setFloatUniform("uWarp", FIELD_WARP)
        shader.setFloatUniform("uSoft", FIELD_SOFT)
        shader.setFloatUniform("uBands", FIELD_BANDS)
        shader.setFloatUniform("uDark", FIELD_DARK)
        shader.setFloatUniform("uFringe", FIELD_FRINGE)
        shader.setFloatUniform("uGrain", FIELD_GRAIN)
        shader.setFloatUniform("uRadius", CORNER_UNITS)
        for (name in listOf("uTime", "uField", "uCool", "uScale")) shader.setFloatUniform(name, 0f)
        shader.setFloatUniform("uCenter", 0f, 0f)
        shader.setFloatUniform("uHalf", 0f, 0f)
        val brush = ShaderBrush(shader)
        object : FieldPainter() {
            override fun DrawScope.drawField(
                topLeft: Offset,
                size: Size,
                corner: Float,
                time: Float,
                field: Float,
                cool: Float,
            ) {
                val scale = size.height.coerceAtLeast(size.width) / CARD_UNITS
                shader.setFloatUniform("uCenter", topLeft.x + size.width / 2f, topLeft.y + size.height / 2f)
                shader.setFloatUniform("uHalf", size.width / 2f / scale, size.height / 2f / scale)
                shader.setFloatUniform("uScale", scale)
                shader.setFloatUniform("uRadius", corner / scale)
                shader.setFloatUniform("uTime", time)
                shader.setFloatUniform("uField", field)
                shader.setFloatUniform("uCool", cool)
                val margin = 40.dp.toPx()
                drawRect(
                    brush = brush,
                    topLeft = Offset(topLeft.x - margin, topLeft.y - margin),
                    size = Size(size.width + margin * 2, size.height + margin * 2),
                    blendMode = BlendMode.Screen,
                )
            }
        }
    }.onFailure { Timber.e(it, "Wave field shader failed, using the gradient fallback") }
        .getOrNull()

@Composable
private fun gradientPainter(
    colors: FieldColors,
    frozen: Boolean,
): FieldPainter {
    val gradient = morphingGradient(colors = listOf(colors.a, colors.b, colors.c, colors.a), isAnimating = !frozen)
    return object : FieldPainter() {
        override fun DrawScope.drawField(
            topLeft: Offset,
            size: Size,
            corner: Float,
            time: Float,
            field: Float,
            cool: Float,
        ) {
            val grey = Color(0xFF8A9AAA)
            val tinted = gradient.map { lerp(it, grey, cool) }
            val shape = CornerRadius(corner)
            drawRoundRect(
                brush = Brush.linearGradient(tinted, start = topLeft, end = Offset(topLeft.x + size.width, topLeft.y + size.height)),
                topLeft = topLeft,
                size = size,
                cornerRadius = shape,
                alpha = 0.55f * field,
                blendMode = BlendMode.Screen,
            )
            drawRoundRect(
                color = lerp(colors.c, Color.White, 0.5f).copy(alpha = field),
                topLeft = topLeft,
                size = size,
                cornerRadius = shape,
                style = Stroke(width = 2.dp.toPx()),
                blendMode = BlendMode.Screen,
            )
        }
    }
}

// ── Card drawing ─────────────────────────────────────────────────────────

private fun DrawScope.drawScanCard(
    image: androidx.compose.ui.graphics.ImageBitmap,
    colors: FieldColors,
    saturation: State<Float>,
    imageOpacity: Float,
    glow: State<Float>,
    fieldAmount: State<Float>,
    cool: State<Float>,
    time: State<Float>,
    check: Float,
    painter: FieldPainter,
) {
    val corner = size.height.coerceAtLeast(size.width) / CARD_UNITS * CORNER_UNITS
    val cornerRadius = CornerRadius(corner)

    // Genre glow behind the card: stacked, widening rounded rects stand in for a blur.
    val glowAmount = glow.value
    if (glowAmount > 0.01f) {
        val glowColor = lerp(colors.a, colors.c, 0.25f)
        for (i in 10 downTo 1) {
            val grow = i * 7.dp.toPx()
            drawRoundRect(
                color = glowColor.copy(alpha = glowAmount * 0.10f * (1f - i / 11f)),
                topLeft = Offset(-grow, -grow),
                size = Size(size.width + grow * 2, size.height + grow * 2),
                cornerRadius = CornerRadius(corner + grow),
            )
        }
    }

    val path = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, cornerRadius)) }
    clipPath(path) {
        drawRect(Color(0xFF080808))
        drawImage(
            image = image,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
            dstOffset = IntOffset.Zero,
            alpha = imageOpacity + (1f - imageOpacity) * saturation.value,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation.value) }),
        )
    }

    if (fieldAmount.value > 0.005f) {
        with(painter) {
            drawField(Offset.Zero, size, corner, time.value, fieldAmount.value, cool.value)
        }
    }

    if (check > 0f) drawCheck(colors.a, check)
}

private fun DrawScope.drawCheck(
    color: Color,
    progress: Float,
) {
    val r = min(size.width, size.height) * 0.13f
    val c = center
    drawCircle(color = Color.Black.copy(alpha = 0.35f * progress), radius = r * 1.7f * progress, center = c)
    drawCircle(color = color.copy(alpha = 0.9f), radius = r * 1.45f * progress, center = c)
    val check =
        Path().apply {
            moveTo(c.x - r * 0.7f, c.y + r * 0.05f)
            lineTo(c.x - r * 0.2f, c.y + r * 0.55f)
            lineTo(c.x + r * 0.75f, c.y - r * 0.5f)
        }
    val measure = PathMeasure().apply { setPath(check, false) }
    val partial = Path()
    measure.getSegment(0f, measure.length * progress, partial, true)
    drawPath(partial, Color.White, style = Stroke(width = r * 0.34f, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
}
