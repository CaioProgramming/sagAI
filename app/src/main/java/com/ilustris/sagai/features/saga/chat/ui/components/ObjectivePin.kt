package com.ilustris.sagai.features.saga.chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ilustris.sagai.R
import com.ilustris.sagai.features.newsaga.data.model.Genre
import com.ilustris.sagai.features.saga.chat.data.model.EmotionalTone
import com.ilustris.sagai.ui.theme.cornerSize
import com.ilustris.sagai.ui.theme.components.mascot.BotMascot
import com.ilustris.sagai.ui.theme.components.mascot.rememberMascotExpression

/**
 * A small pin from the bot: the story's current objective, with the mascot's face beside it
 * wearing the [tone] of the last message. This is the only place the mascot lives in the chat.
 *
 * Draws nothing when there is no [objective]. The face is skipped, not faked, while Remote Config
 * has no expression for [tone].
 */
@Composable
fun ObjectivePin(
    objective: String?,
    tone: EmotionalTone,
    genre: Genre,
    modifier: Modifier = Modifier,
) {
    if (objective.isNullOrBlank()) return
    val label = stringResource(R.string.current_objective)
    val shape = RoundedCornerShape(genre.cornerSize())
    val expression = rememberMascotExpression(tone)

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(genre.color.copy(alpha = .12f))
                .border(1.dp, genre.color.copy(alpha = .35f), shape)
                .semantics(mergeDescendants = true) { contentDescription = "$label: $objective" }
                .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotMascot(
            expression = expression,
            color = genre.color,
            eyeColor = genre.iconColor,
            modifier = Modifier.size(40.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = .6f),
            )
            Text(
                objective,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}
