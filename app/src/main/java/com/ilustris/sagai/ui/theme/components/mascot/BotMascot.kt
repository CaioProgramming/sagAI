package com.ilustris.sagai.ui.theme.components.mascot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ilustris.sagai.features.saga.chat.data.model.MascotExpression

/**
 * The mascot as a bot: a plain circle in [color] with nothing on it but the eyes. All expression
 * comes from the eyes and their proportions ([MascotExpression]); the circle never changes shape.
 *
 * Draws nothing when [expression] is null: a tone that is not configured in Remote Config has no
 * mascot, by design.
 */
@Composable
fun BotMascot(
    expression: MascotExpression?,
    color: Color,
    eyeColor: Color,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
) {
    if (expression == null) return
    Box(modifier.clip(CircleShape).background(color)) {
        BlobMascot(
            expression = expression,
            color = eyeColor,
            eyesOnly = true,
            animate = animate,
            modifier = Modifier.fillMaxSize().padding(EYES_INSET),
        )
    }
}

private val EYES_INSET = 5.dp
