package com.ilustris.sagai.features.debug.ui

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ilustris.sagai.R
import android.graphics.Bitmap
import com.ilustris.sagai.core.ai.debug.DebugImageFallbackService
import com.ilustris.sagai.core.ai.model.ManualImageResult
import kotlinx.coroutines.launch
import com.ilustris.sagai.core.file.readUriAsBitmap
import com.ilustris.sagai.ui.theme.fadeGradientBottom
import com.ilustris.sagai.ui.theme.gradientFill
import com.ilustris.sagai.ui.theme.holographicGradient
import com.ilustris.sagai.ui.theme.morphingGradient
import com.ilustris.sagai.ui.theme.sagaBrush

/** The image on the clipboard, or null when it holds text or nothing at all. */
private fun Context.readClipboardImage(): Bitmap? {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    val hasImage = (0 until clip.description.mimeTypeCount).any { clip.description.getMimeType(it).startsWith("image/") }
    if (!hasImage) return null
    val uri = clip.getItemAt(0).uri ?: return null
    return readUriAsBitmap(uri)
}

private fun openGeminiWeb(context: Context) {
    val intent =
        Intent(Intent.ACTION_MAIN).apply {
            setClassName(
                "com.google.android.apps.bard",
                "com.google.android.apps.bard.shellapp.BardEntryPointActivity",
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        Toast
            .makeText(
                context,
                R.string.debug_image_fallback_open_gemini_error,
                Toast.LENGTH_SHORT,
            ).show()
    }
}

@Composable
fun ManualImageFallbackContent(
    prompt: String,
    debugImageFallbackService: DebugImageFallbackService,
    onSubmitted: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    autoCopyPrompt: Boolean = true,
    scrollEnabled: Boolean = true,
    showHeader: Boolean = false,
    /** Leaner layout for the island's constrained expanded body: copy moves into the prompt
     * card's own header (as an icon) instead of a standalone button, and "Abrir Gemini" becomes
     * the sole full-width action in that row. */
    compact: Boolean = false,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val isValidating by debugImageFallbackService.isValidating.collectAsState()
    var rejection by remember { mutableStateOf<String?>(null) }

    // One road for every way an image arrives (picker, clipboard): it is checked, and only an
    // accepted one closes the panel. A rejected image stays here with its reason, so the player
    // can try another without the generation being lost.
    fun submitImage(bitmap: Bitmap?) {
        if (bitmap == null) {
            rejection = context.getString(R.string.debug_image_fallback_pick_error)
            return
        }
        rejection = null
        scope.launch {
            when (val result = debugImageFallbackService.submit(bitmap)) {
                ManualImageResult.Accepted -> {
                    onSubmitted()
                }

                is ManualImageResult.Rejected -> {
                    rejection =
                        result.reason.ifBlank {
                            context.getString(R.string.manual_image_rejected_default)
                        }
                }

                is ManualImageResult.Unavailable -> {
                    rejection = context.getString(R.string.manual_image_validation_unavailable)
                }

                null -> {
                    rejection = context.getString(R.string.manual_image_nothing_pending)
                }
            }
        }
    }

    val photoPickerLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            submitImage(context.readUriAsBitmap(uri))
        }

    fun copyPrompt() {
        clipboardManager.setText(AnnotatedString(prompt))
        Toast
            .makeText(context, R.string.debug_image_fallback_prompt_copied, Toast.LENGTH_SHORT)
            .show()
    }

    LaunchedEffect(prompt, autoCopyPrompt) {
        if (autoCopyPrompt) copyPrompt()
    }

    val scrollState = rememberScrollState()
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(
                    if (scrollEnabled) {
                        Modifier.verticalScroll(scrollState)
                    } else {
                        Modifier
                    },
                ).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (showHeader) {
            Text(
                text = stringResource(R.string.debug_image_fallback_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        }

        Text(
            text = stringResource(R.string.debug_image_fallback_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ExpandablePromptCard(
            prompt = prompt,
            onCopy = if (compact) ::copyPrompt else null,
        )

        val geminiBrush = sagaBrush()

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .dropShadow(MaterialTheme.shapes.medium) {
                        brush = geminiBrush
                        radius = 15f
                        spread = 1f
                    }.border(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = .1f), MaterialTheme.shapes.medium)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.background)
                    .background(fadeGradientBottom(MaterialTheme.colorScheme.primary))
                    .clickable {
                        openGeminiWeb(context)
                    }.padding(16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = stringResource(R.string.debug_image_fallback_open_gemini),
                maxLines = 1,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelLarge,
            )
        }

        if (isValidating) {
            Text(
                text = stringResource(R.string.manual_image_validating),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        rejection?.takeIf { !isValidating }?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        TextButton(
            onClick = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            enabled = !isValidating,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = stringResource(R.string.debug_image_fallback_pick_image),
                maxLines = 2,
            )
        }

        // User-initiated on purpose: reading the clipboard is only allowed in the foreground and
        // Android 12+ tells the user when an app does it, so it stays a tap, never an automatic read.
        TextButton(
            onClick = {
                val bitmap = context.readClipboardImage()
                if (bitmap == null) {
                    rejection = context.getString(R.string.manual_image_clipboard_empty)
                } else {
                    submitImage(bitmap)
                }
            },
            enabled = !isValidating,
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
        ) {
            Text(
                text = stringResource(R.string.manual_image_paste),
                maxLines = 2,
            )
        }

        TextButton(
            onClick = {
                debugImageFallbackService.cancel()
                onCancel()
            },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors =
                ButtonDefaults.textButtonColors().copy(
                    contentColor = MaterialTheme.colorScheme.onBackground.copy(alpha = .4f),
                ),
        ) {
            Text(
                text = stringResource(R.string.image_generation_fallback_cancel),
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun ExpandablePromptCard(
    prompt: String,
    modifier: Modifier = Modifier,
    /** When non-null, an icon button that copies the prompt sits in the header — the compact
     * island layout's stand-in for the full "Copiar prompt" button. */
    onCopy: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(16.dp)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f))
                .border(width = 1.dp, color = borderColor, shape = cardShape)
                .clickable { expanded = !expanded }
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.debug_image_fallback_prompt_card_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onBackground,
            )
            onCopy?.let { copy ->
                IconButton(
                    onClick = copy,
                    modifier = Modifier.size(28.dp).clip(CircleShape),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = stringResource(R.string.debug_image_fallback_copy_prompt),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
            val rotation by animateFloatAsState(
                targetValue = if (expanded) 90f else 0f,
                label = "promptCardChevron",
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                modifier =
                    Modifier
                        .padding(4.dp)
                        .rotate(rotation),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Text(
                text = prompt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .alpha(0.8f),
            )
        }
    }
}
