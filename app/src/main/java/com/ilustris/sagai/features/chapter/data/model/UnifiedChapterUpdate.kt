package com.ilustris.sagai.features.chapter.data.model

import com.google.gson.annotations.SerializedName
import com.ilustris.sagai.core.ai.model.GeneratedChapter
import com.ilustris.sagai.features.narrative.data.model.ContinuitySummary
import com.ilustris.sagai.features.narrative.data.model.GeneratedLocationCheckpoint
import com.ilustris.sagai.features.saga.chat.data.model.EmotionalTone
import com.ilustris.sagai.features.timeline.data.model.GeneratedWikiUpdate

data class UnifiedChapterUpdate(
    val chapter: GeneratedChapter,
    val characterArcs: List<GeneratedCharacterArc> = emptyList(),
    val landmarkWikis: List<GeneratedWikiUpdate> = emptyList(),
    val worldStateUpdate: String? = null,
    val continuitySummary: ContinuitySummary? = null,
    /** Where/when this chapter ends — becomes the next chapter's opening checkpoint. */
    val closingCheckpoint: GeneratedLocationCheckpoint? = null,
    /**
     * The player's read after this chapter closes: the previous read, reassessed against the events'
     * emotional review and where the story is heading.
     */
    val playerSpectrum: String? = null,
)

/**
 * One forced-choice dilemma: a short question and the options the player turns over. Options are
 * a list so a card can grow past two without a new schema; today every card is dealt exactly two
 * (see PLAYER_CHOICE_OPTION_COUNT).
 */
data class GeneratedChoiceCard(
    /** A short, direct question — not a rambling dilemma sentence. */
    val choiceTitle: String = "",
    val options: List<ChoiceOption> = emptyList(),
)

data class ChoiceOption(
    /** What the player reads on the card face. */
    val text: String = "",
    /**
     * A psychological read of what taking this option shows about the player — the motive and what
     * it protects them from. Never shown; it feeds [Chapter.playerSpectrum]. Hands stored before
     * this was a sentence called it `tag`, hence the alternate name.
     */
    @SerializedName(value = "insight", alternate = ["tag"])
    val insight: String = "",
    /** The emotional weight of taking this option, on the same scale the story's events use. */
    val emotionalTone: EmotionalTone? = null,
    /**
     * Title of the chapter event whose stakes this option carries. Picking it tells the synthesis
     * which events the player leaned into. Blank when the option isn't about one event, or when the
     * model's title didn't match a real one.
     */
    val eventTitle: String = "",
)

data class GeneratedCharacterArc(
    val characterName: String,
    val arcTitle: String,
    val arcContent: String,
)
