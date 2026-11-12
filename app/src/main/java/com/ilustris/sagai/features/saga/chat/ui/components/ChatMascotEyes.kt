package com.ilustris.sagai.features.saga.chat.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ilustris.sagai.R
import com.ilustris.sagai.features.newsaga.data.model.Genre
import com.ilustris.sagai.features.saga.chat.data.model.EmotionalTone
import com.ilustris.sagai.ui.components.IosStyleMenu
import com.ilustris.sagai.ui.theme.components.mascot.BlobMascot
import com.ilustris.sagai.ui.theme.components.mascot.rememberMascotExpression
import kotlinx.coroutines.delay

private const val OBJECTIVE_OPEN_DELAY_MS = 5_000L
private const val OBJECTIVE_VISIBLE_MS = 15_000L

/**
 * The mascot's eyes above the saga title: they wear the [tone] of the last message and nothing
 * else (solid neutral ink, no frame, no hint they can be tapped). They also stand in for the old
 * objective island: tapping them opens the [objective] card, and so does a new objective on its
 * own, 5 s after it appears and for 15 s, unless the player is typing.
 *
 * Draws nothing while Remote Config has no expression for [tone] (same contract as every mascot),
 * and nothing at all when there is no [objective] to show.
 */
@Composable
fun ChatMascotEyes(
    tone: EmotionalTone,
    objective: String?,
    genre: Genre,
    isTyping: Boolean,
    modifier: Modifier = Modifier,
) {
    if (objective.isNullOrBlank()) return
    var cardOpen by remember { mutableStateOf(false) }
    val typing by rememberUpdatedState(isTyping)

    // Keyed by the objective so a change restarts the timer; typing is read at open time, so
    // someone mid-sentence is never interrupted, and the card still closes by itself.
    LaunchedEffect(objective) {
        delay(OBJECTIVE_OPEN_DELAY_MS)
        if (typing) return@LaunchedEffect
        cardOpen = true
        delay(OBJECTIVE_VISIBLE_MS)
        cardOpen = false
    }
    // Starting to type takes the card away.
    LaunchedEffect(isTyping) { if (isTyping) cardOpen = false }

    Box(modifier, contentAlignment = Alignment.Center) {
        BlobMascot(
            expression = rememberMascotExpression(tone),
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = .8f),
            eyesOnly = true,
            modifier =
                Modifier
                    .width(EYES_WIDTH)
                    .height(EYES_HEIGHT)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { cardOpen = !cardOpen },
        )
        IosStyleMenu(
            expanded = cardOpen,
            onDismissRequest = { cardOpen = false },
            anchor = Alignment.TopCenter,
            width = 280.dp,
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlobMascot(
                    expression = rememberMascotExpression(tone),
                    color = genre.color,
                    modifier = Modifier.size(64.dp),
                )
                Column {
                    Text(
                        stringResource(R.string.current_objective),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .6f),
                    )
                    Text(objective, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private val EYES_WIDTH = 44.dp
private val EYES_HEIGHT = 28.dp
