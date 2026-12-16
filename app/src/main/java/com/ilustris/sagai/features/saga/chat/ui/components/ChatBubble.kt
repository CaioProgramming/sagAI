package com.ilustris.sagai.features.saga.chat.ui.components
import MessageStatus
import ai.atick.material.MaterialColor
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipScope
import androidx.compose.material3.TooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstrainedLayoutReference
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.constraintlayout.compose.ConstraintLayoutScope
import androidx.constraintlayout.compose.Dimension
import com.ilustris.sagai.BuildConfig
import com.ilustris.sagai.R
import com.ilustris.sagai.core.utils.formatHours
import com.ilustris.sagai.features.characters.data.model.Character
import com.ilustris.sagai.features.characters.data.model.CharacterContent
import com.ilustris.sagai.features.characters.ui.CharacterAvatar
import com.ilustris.sagai.features.newsaga.data.model.Genre
import com.ilustris.sagai.features.newsaga.data.model.colorPalette
import com.ilustris.sagai.features.saga.chat.data.model.Message
import com.ilustris.sagai.features.saga.chat.data.model.MessageContent
import com.ilustris.sagai.features.saga.chat.data.model.SenderType
import com.ilustris.sagai.features.saga.chat.domain.model.isUser
import com.ilustris.sagai.features.saga.chat.presentation.MessageAction
import com.ilustris.sagai.features.saga.chat.ui.animations.emotionalEntrance
import com.ilustris.sagai.features.saga.chat.ui.components.audio.AudioMessagePlayer
import com.ilustris.sagai.features.saga.chat.ui.components.audio.AudioPlaybackState
import com.ilustris.sagai.features.saga.chat.ui.components.decoration.chatBubbleBackgroundDecoration
import com.ilustris.sagai.features.saga.chat.ui.components.decoration.chatBubbleConstraintBackgroundDecoration
import com.ilustris.sagai.features.saga.chat.ui.components.decoration.chatBubbleConstraintDecorationOverlay
import com.ilustris.sagai.features.saga.chat.ui.components.decoration.chatBubbleDecorationOverlay
import com.ilustris.sagai.features.saga.chat.ui.components.decoration.chatBubbleNameTag
import com.ilustris.sagai.features.timeline.data.model.Timeline
import com.ilustris.sagai.features.wiki.data.model.Wiki
import com.ilustris.sagai.ui.animations.rememberLifecycleAnimationsActive
import com.ilustris.sagai.ui.theme.TypewriterText
import com.ilustris.sagai.ui.theme.components.chat.BubbleTailAlignment
import com.ilustris.sagai.ui.theme.cornerSize
import com.ilustris.sagai.ui.theme.darker
import com.ilustris.sagai.ui.theme.gradient
import com.ilustris.sagai.ui.theme.gradientFill
import com.ilustris.sagai.ui.theme.hexToColor
import com.ilustris.sagai.ui.theme.rememberRotatingBorderAngle
import com.ilustris.sagai.ui.theme.rotatingGradientBorder
import com.ilustris.sagai.ui.theme.sagaShape
import com.ilustris.sagai.ui.theme.toEasing
import kotlinx.coroutines.delay
import java.io.File

/** Inner padding around a bubble's text — also what the block splitter measures against. */
private val BUBBLE_TEXT_PADDING = 16.dp

/** Reading beat before the next block of a message slides in, scaled by the block just shown. */
private const val REVEAL_MS_PER_CHAR = 15L
private const val MIN_REVEAL_PAUSE_MS = 500L
private const val MAX_REVEAL_PAUSE_MS = 1500L

/**
 * Shared spec for every `animateContentSize()` around a message bubble (the message row, the
 * blocks column, and each block's own shape/size). Previously these used the zero-arg default
 * (an implicit `spring()`), which snapped rather than eased — this is the same tuned duration/
 * easing [com.ilustris.sagai.ui.genre.crime.CrimeBubbleFrame]
 * uses so a bubble's size keeps pace with its typewriter text instead of jumping ahead of it.
 */
private val BUBBLE_RESIZE_SPEC: FiniteAnimationSpec<IntSize> =
    tween(durationMillis = 350, easing = FastOutSlowInEasing)

/** One visual bubble of a message that got broken into several. */
@Immutable
private data class BubbleBlock(
    val text: String,
    val isAnimated: Boolean,
    /** True for the final block of the message — carries the bits that show up only once. */
    val isLast: Boolean,
)

/**
 * Wraps one bubble block in its genre decorations. Extracted so the multi-block loop doesn't have
 * to repeat the ConstraintLayout/Box branching inline.
 */

/**
 * One block's decoration + shape wrapper. Deliberately has no [TooltipBox] of its own — an earlier
 * version put one per block, and since every block shared the same [TooltipState], tapping an
 * annotation in any block popped the tooltip open above *all* currently visible blocks at once.
 * The single tooltip anchor now lives once per message, around the whole [Column] of blocks in
 * [ChatBubble].
 */
@Composable
private fun BubbleBlockContainer(
    genre: Genre,
    decorationBackground: (@Composable BoxScope.() -> Unit)?,
    decorationOverlay: (@Composable BoxScope.() -> Unit)?,
    constraintDecorationBackground: (@Composable ConstraintLayoutScope.(ConstrainedLayoutReference) -> Unit)?,
    constraintDecorationOverlay: (@Composable ConstraintLayoutScope.(ConstrainedLayoutReference) -> Unit)?,
    contentModifier: Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            if (genre == Genre.HEROES) {
                Modifier.padding(
                    top = 4.dp,
                    bottom = 12.dp,
                    start = 4.dp,
                    end = 12.dp,
                )
            } else {
                Modifier
            },
    ) {
        if (constraintDecorationOverlay != null || constraintDecorationBackground != null) {
            // ConstraintLayout-backed decoration slot: unlike the plain Box below, this
            // actually expands to include a decoration that hangs past the bubble's
            // edge, instead of just drawing over/under whatever space was already there.
            ConstraintLayout {
                val contentRef = createRef()
                constraintDecorationBackground?.invoke(this, contentRef)
                Box(
                    modifier =
                        contentModifier.constrainAs(contentRef) {
                            top.linkTo(parent.top)
                            start.linkTo(parent.start)
                            end.linkTo(parent.end)
                            bottom.linkTo(parent.bottom)
                            width = Dimension.wrapContent
                            height = Dimension.wrapContent
                        },
                ) {
                    content()
                }
                constraintDecorationOverlay?.invoke(this, contentRef)
            }
        } else {
            Box {
                decorationBackground?.invoke(this)
                Box(contentModifier) { content() }
                decorationOverlay?.invoke(this)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    messageContent: MessageContent,
    mainCharacter: CharacterContent?,
    characters: List<Character>,
    wikis: List<Wiki>,
    genre: Genre,
    flatEvents: List<Timeline>,
    /** Current level by character id; the level shows once, right after the name. */
    levels: Map<Int, Int> = emptyMap(),
    canAnimate: Boolean = true,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
    audioPlaybackState: AudioPlaybackState? = null,
    onAction: (MessageAction) -> Unit = {},
    messageEffectsEnabled: Boolean = true,
    /** The message a search jump just landed on, outlined briefly so the reader can spot it. */
    isSearchHit: Boolean = false,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val message = messageContent.message
    val avatarCharacter =
        messageContent.character?.let { embedded ->
            characters.find { it.id == embedded.id } ?: embedded
        }
    val sender = message.senderType
    val resolvedColor =
        // Heroes previously read colorScheme.background here, which is pure black in dark mode —
        // darkened further for the character-bubble fill (BubbleStyle.characterBubble) that came
        // out black-on-black against the page. surfaceContainerHighest is a genre-independent
        // Material3 tonal surface that always renders as a visible mid-gray in dark mode.
        if (genre == Genre.HEROES) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.primary
    val resolvedIconColor =
        if (genre == Genre.HEROES) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
    val isUser = messageContent.isUser(mainCharacter?.data)
    genre.cornerSize()
    val isAnimated = canAnimate && messageEffectsEnabled
    val bubbleStyle =
        remember(isUser, genre, resolvedColor, resolvedIconColor) {
            if (isUser) {
                BubbleStyle.userBubble(genre, resolvedColor, resolvedIconColor)
            } else {
                BubbleStyle.characterBubble(
                    genre,
                    isAnimated,
                    resolvedColor.darker(.4f),
                    resolvedIconColor,
                )
            }
        }
    val bubbleShape = genre.bubble(bubbleStyle.tailAlignment)
    val avatarShape = genre.avatarShape()
    val decorationOverlay = genre.chatBubbleDecorationOverlay(bubbleShape, isUser)
    val decorationBackground = genre.chatBubbleBackgroundDecoration(bubbleShape, isUser)
    // Heroes' decoration is the comic-panel drop-shadow/ink outline — every panel in a page has
    // one, so a split message should carry it on every block. Other genres' decorations read as a
    // single accent for the whole message, so they stay tail-only to avoid visual noise.
    val decorateAllBlocks = genre == Genre.HEROES
    val characterColor = avatarCharacter?.hexColor?.hexToColor() ?: resolvedColor
    val levelSuffix = avatarCharacter?.id?.let { levels[it] }?.let { " · " + stringResource(R.string.progression_level_pill, it) }.orEmpty()
    val nameTagContent =
        avatarCharacter
            ?.name
            ?.takeIf { it.isNotBlank() && !isUser }
            ?.let { genre.chatBubbleNameTag(it + levelSuffix, characterColor, bubbleColor = bubbleStyle.backgroundColor) }
    val narratorShape =
        genre.bubble(
            BubbleTailAlignment.BottomRight,
            isNarrator = true,
        )
    var tooltipData by remember { mutableStateOf<Any?>(null) }

    val reactionToolTipState =
        androidx.compose.material3.rememberTooltipState(
            isPersistent = true,
        )
    val tooltipPositionProvider =
        androidx.compose.material3.TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above,
            spacingBetweenTooltipAndAnchor = 0.dp,
        )

    LaunchedEffect(tooltipData) {
        if (tooltipData != null) {
            reactionToolTipState.show()
        } else {
            reactionToolTipState.dismiss()
        }
    }

    val bumpScale = remember { Animatable(1f) }
    // Keyed on the id, not on messageContent: the UI mapper rebuilds the whole message list on
    // every emission, so any follow-up write (reaction saved, character link resolved, status
    // change) produced a structurally different MessageContent and restarted this bump — that
    // replay was the stutter.
    LaunchedEffect(message.id) {
        val easing = message.emotionalTone?.toEasing() ?: EaseIn
        bumpScale.animateTo(
            targetValue = 1.05f,
            animationSpec = tween(100, easing = easing),
        )
        bumpScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(100, easing = easing),
        )
    }

    val animationsActive = rememberLifecycleAnimationsActive()
    val rotationValue = rememberRotatingBorderAngle(isAnimating = animationsActive)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scaleAnimation by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "scaleAnimation",
    )

    val finalScale = scaleAnimation * bumpScale.value

    val borderColorAnimation by animateColorAsState(
        targetValue =
            when {
                // An outline rather than a tint on the row behind the bubble: the outline follows
                // the bubble's own shape, which a background band cannot.
                isSearchHit -> MaterialTheme.colorScheme.primary
                else -> Color.Transparent
            },
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "borderColorAnimation",
    )

    with(sharedTransitionScope) {
        when (sender) {
            SenderType.USER,
            SenderType.CHARACTER,
            SenderType.THOUGHT,
            SenderType.ACTION,
            -> {
                val layoutDirection = if (isUser) LayoutDirection.Rtl else LayoutDirection.Ltr
                val hasValidAudio =
                    remember(message.audioPath) {
                        message.audioPath?.let { path ->
                            File(path).exists()
                        } ?: false
                    }
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    Box(
                        modifier =
                            modifier
                                .fillMaxWidth()
                                .animateContentSize(BUBBLE_RESIZE_SPEC),
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .padding(8.dp)
                                    .fillMaxWidth()
                                    .animateContentSize(BUBBLE_RESIZE_SPEC),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            val avatarSize = if (avatarCharacter == null) 24.dp else 50.dp

                            Box(
                                Modifier
                                    .clip(avatarShape)
                                    .clickable {
                                        avatarCharacter?.let { character ->
                                            onAction(
                                                MessageAction.ClickCharacter(
                                                    characters.find { it.id == character.id }
                                                        ?: character,
                                                ),
                                            )
                                        }
                                    }.size(avatarSize),
                            ) {
                                avatarCharacter?.let { character ->
                                    CharacterAvatar(
                                        character,
                                        isLoading = isLoading,
                                        genre = genre,
                                        borderSize = 1.dp,
                                        innerPadding = 1.dp,
                                        shape = avatarShape,
                                        pixelation = 0f,
                                        grainRadius = 0f,
                                        modifier =
                                            Modifier
                                                .sharedElement(
                                                    rememberSharedContentState(key = "character_${character.id}_icon"),
                                                    animatedVisibilityScope,
                                                ).padding(8.dp)
                                                .fillMaxSize(),
                                    )

                                    val relationWithMainCharacter =
                                        mainCharacter
                                            ?.findRelationship(character.id)
                                            ?.sortedByEvents(flatEvents)
                                            ?.firstOrNull()

                                    if (isUser.not()) {
                                        relationWithMainCharacter?.let {
                                            Text(
                                                it.emoji,
                                                style =
                                                    MaterialTheme.typography.labelSmall.copy(
                                                        shadow =
                                                            Shadow(
                                                                color =
                                                                    character.hexColor.hexToColor()
                                                                        ?: resolvedColor,
                                                                offset = Offset(2f, 2f),
                                                                blurRadius = 0f,
                                                            ),
                                                    ),
                                                modifier =
                                                    Modifier
                                                        .animateContentSize()
                                                        .align(Alignment.BottomCenter)
                                                        .padding(2.dp),
                                            )
                                        }
                                    }
                                } ?: run {
                                    Image(
                                        painterResource(R.drawable.ic_spark),
                                        null,
                                        Modifier
                                            .clickable {
                                                onAction(
                                                    MessageAction.RequestNewCharacter(
                                                        message.speakerName ?: "",
                                                        message,
                                                    ),
                                                )
                                            }.size(24.dp)
                                            .gradientFill(genre.gradient()),
                                    )
                                }
                            }

                            Column(
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .padding(end = 50.dp),
                            ) {
                                val palette = genre.colorPalette()
                                // Parameterized by shape because a long message renders as several
                                // stacked bubbles and only the last one carries the tail — the
                                // clip/background/border have to follow whichever shape that block
                                // actually uses.
                                val rippleIndication = ripple()
                                val clickableModifier: (Shape) -> Modifier = { blockShape ->
                                    Modifier
                                        .clip(blockShape)
                                        .combinedClickable(
                                            interactionSource = interactionSource,
                                            indication = rippleIndication,
                                            onClick = {},
                                            onLongClick = {
                                                onAction(MessageAction.LongPress(message.id))
                                            },
                                        )
                                }
                                // Spoken bubbles (user and character) get the filled background and
                                // the emotional entrance; thoughts and actions stay unfilled unless
                                // the genre is Heroes, which paints every bubble.
                                val isSpokenBubble =
                                    sender == SenderType.USER || sender == SenderType.CHARACTER
                                val bubbleModifierFor: @Composable (Shape) -> Modifier = { blockShape ->
                                    when {
                                        message.status == MessageStatus.LOADING -> {
                                            Modifier
                                                .alpha(.7f)
                                                .wrapContentSize()
                                                .rotatingGradientBorder(
                                                    shape = blockShape,
                                                    colors = palette,
                                                    rotationDegrees = rotationValue,
                                                ).background(
                                                    MaterialTheme.colorScheme.surfaceContainer.copy(
                                                        alpha = .3f,
                                                    ),
                                                    blockShape,
                                                )
                                        }

                                        isSpokenBubble -> {
                                            clickableModifier(blockShape)
                                                .wrapContentSize()
                                                .background(bubbleStyle.backgroundColor, blockShape)
                                        }

                                        genre == Genre.HEROES -> {
                                            clickableModifier(blockShape)
                                                .wrapContentSize()
                                                .background(bubbleStyle.backgroundColor, blockShape)
                                        }

                                        else -> {
                                            clickableModifier(blockShape)
                                        }
                                    }
                                }

                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    AudioGenButton(
                                        message,
                                        genre,
                                        onAction,
                                        messageContent,
                                        hasValidAudio,
                                    )
                                }

                                if (nameTagContent != null) {
                                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                        nameTagContent()
                                    }
                                }

                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    // topPadding/bottomPadding default to the original single-bubble
                                    // spacing (4dp both sides). Grouped blocks pass tighter values so
                                    // consecutive blocks of the same message read as one utterance
                                    // instead of separate messages — the first/last block in the
                                    // group keeps the full 4dp on its outward-facing edge, since
                                    // that's the breathing room against the *next* message.
                                    val bubbleContentModifierFor: @Composable (
                                        shape: Shape,
                                        topPadding: Dp,
                                        bottomPadding: Dp,
                                    ) -> Modifier =
                                        { shape, topPadding, bottomPadding ->
                                            bubbleModifierFor(shape)
                                                .graphicsLayer {
                                                    scaleX = finalScale
                                                    scaleY = finalScale
                                                }.border(
                                                    2.dp,
                                                    borderColorAnimation,
                                                    shape,
                                                )
                                                .clip(shape)
                                                .padding(top = topPadding, bottom = bottomPadding)
                                                .animateContentSize(BUBBLE_RESIZE_SPEC)
                                        }
                                    val bubbleTooltipContent: @Composable TooltipScope.() -> Unit =
                                        {
                                            tooltipData?.let {
                                                AnnotationTooltip(
                                                    data = it,
                                                    genre = genre,
                                                    shape = narratorShape,
                                                )
                                            }
                                        }
                                    val bubbleTextContent: @Composable (BubbleBlock) -> Unit = { block ->
                                        Box {
                                            val textAlpha =
                                                if (sender == SenderType.THOUGHT) 0f else 1f
                                            val textColor =
                                                when {
                                                    sender == SenderType.ACTION -> MaterialColor.Amber400
                                                    sender == SenderType.THOUGHT -> MaterialTheme.colorScheme.onBackground
                                                    else -> bubbleStyle.textColor
                                                }
                                            val textAlign = TextAlign.Start
                                            val fontStyle =
                                                if (sender == SenderType.ACTION ||
                                                    sender == SenderType.THOUGHT
                                                ) {
                                                    FontStyle.Italic
                                                } else {
                                                    FontStyle.Normal
                                                }
                                            val text = block.text

                                            val hasExpressiveTags =
                                                remember(text) {
                                                    text.contains("<action>") ||
                                                        text.contains("<think>") ||
                                                        text.contains("<narrator>")
                                                }

                                            Column(
                                                Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                if (hasValidAudio) {
                                                    AudioMessagePlayer(
                                                        transcription = text,
                                                        audioPlaybackState = audioPlaybackState?.takeIf { it.messageId == message.id },
                                                        genre = genre,
                                                        contentColor = textColor,
                                                        onPlayPauseClick = {
                                                            onAction(
                                                                MessageAction.PlayAudio(
                                                                    messageContent,
                                                                ),
                                                            )
                                                        },
                                                    )
                                                } else if (hasExpressiveTags) {
                                                    ExpressiveText(
                                                        text = text,
                                                        genre = genre,
                                                        style =
                                                            MaterialTheme.typography.labelLarge.copy(
                                                                fontWeight = FontWeight.Normal,
                                                                color = textColor,
                                                            ),
                                                        modifier = Modifier.fillMaxWidth(),
                                                        mainCharacter = mainCharacter?.data,
                                                        characters = characters,
                                                        wiki = wikis,
                                                        shouldAnimate = block.isAnimated,
                                                        onAnnotationClick = { data ->
                                                            tooltipData = data
                                                        },
                                                    )
                                                } else {
                                                    TypewriterText(
                                                        text = text,
                                                        isAnimated = false,
                                                        genre = genre,
                                                        mainCharacter = mainCharacter?.data,
                                                        characters = characters,
                                                        wiki = wikis,
                                                        onAnnotationClick = { data ->
                                                            tooltipData = data
                                                        },
                                                        modifier =
                                                            Modifier
                                                                .alpha(textAlpha),
                                                        style =
                                                            MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = FontWeight.Normal,
                                                                fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                                                fontStyle = fontStyle,
                                                                color = textColor,
                                                                textAlign = textAlign,
                                                            ),
                                                    )
                                                }

                                                if (BuildConfig.DEBUG && block.isLast) {
                                                    ReasoningView(message.reasoning, genre)
                                                }
                                            }
                                        }
                                    }
                                    val bodyTextStyle =
                                        MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Normal,
                                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                        )
                                    val fullText =
                                        if (sender == SenderType.ACTION) "(${message.text})" else message.text

                                    BoxWithConstraints {
                                        val density = LocalDensity.current
                                        // The text sits inside 16dp of padding on both sides, so
                                        // that's the width the splitter has to measure against.
                                        val textWidthPx =
                                            with(density) {
                                                (this@BoxWithConstraints.maxWidth - BUBBLE_TEXT_PADDING * 2)
                                                    .roundToPx()
                                                    .coerceAtLeast(1)
                                            }
                                        val blocks =
                                            rememberMessageBlocks(
                                                text = fullText,
                                                style = bodyTextStyle,
                                                maxWidthPx = textWidthPx,
                                                // An audio message is one playback control — there
                                                // is nothing to break up.
                                                enabled = !hasValidAudio,
                                            )

                                        // Decided once per message: marking it viewed flips
                                        // canAnimate, which must not cut a reveal that is running.
                                        val revealsInSequence = remember(message.id) { isAnimated }
                                        var revealedCount by remember(message.id) { mutableIntStateOf(0) }
                                        val visibleBlocks =
                                            if (revealsInSequence) {
                                                revealedCount.coerceAtMost(blocks.size)
                                            } else {
                                                blocks.size
                                            }

                                        LaunchedEffect(message.id, blocks.size) {
                                            if (revealsInSequence) {
                                                while (revealedCount < blocks.size) {
                                                    if (revealedCount > 0) {
                                                        delay(
                                                            (blocks[revealedCount - 1].length * REVEAL_MS_PER_CHAR)
                                                                .coerceIn(MIN_REVEAL_PAUSE_MS, MAX_REVEAL_PAUSE_MS),
                                                        )
                                                    }
                                                    revealedCount++
                                                }
                                            }
                                            // canAnimate is "not viewed yet". Marked even with
                                            // effects off, or those messages would all animate at
                                            // once the day the reader turns effects back on.
                                            if (canAnimate) {
                                                onAction(MessageAction.MarkViewed(message.id))
                                            }
                                        }

                                        // One tooltip anchor for the whole message, not one per
                                        // block: every block used to get its own TooltipBox bound to
                                        // this same tooltipData/reactionToolTipState, so tapping an
                                        // annotation in one block popped the tooltip open above every
                                        // visible block of that message at once.
                                        TooltipBox(
                                            positionProvider = tooltipPositionProvider,
                                            state = reactionToolTipState,
                                            onDismissRequest = { tooltipData = null },
                                            tooltip = bubbleTooltipContent,
                                        ) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                horizontalAlignment =
                                                    if (isUser) Alignment.End else Alignment.Start,
                                            ) {
                                                blocks.take(visibleBlocks).forEachIndexed { index, blockText ->
                                                    key(index) {
                                                        // The tail always sits on the block that is
                                                        // currently last on screen, so the group
                                                        // never looks broken mid-reveal.
                                                        val isTailBlock = index == visibleBlocks - 1
                                                        val blockShape =
                                                            if (isTailBlock) {
                                                                bubbleShape
                                                            } else {
                                                                genre.bubble(
                                                                    bubbleStyle.tailAlignment,
                                                                    showTail = false,
                                                                )
                                                            }
                                                        val block =
                                                            BubbleBlock(
                                                                text = blockText,
                                                                isAnimated = isAnimated,
                                                                isLast = index == blocks.lastIndex,
                                                            )
                                                        // Genre decorations only dress the tail block
                                                        // by default; repeating them on every block in
                                                        // a group reads as noise and multiplies the
                                                        // draw cost — Heroes opts out via
                                                        // decorateAllBlocks since its comic-panel
                                                        // shadow/outline belongs to every panel, not
                                                        // just the last. Recomputed here against
                                                        // blockShape (not the outer bubbleShape,
                                                        // which always has the tail) so a non-tail
                                                        // block's outline/shadow traces its own
                                                        // flat-cornered outline instead of a tail
                                                        // that isn't actually drawn there.
                                                        val showBlockDecoration = isTailBlock || decorateAllBlocks
                                                        val blockDecorationBackground =
                                                            if (showBlockDecoration) {
                                                                genre.chatBubbleBackgroundDecoration(
                                                                    blockShape,
                                                                    isUser,
                                                                )
                                                            } else {
                                                                null
                                                            }
                                                        val blockDecorationOverlay =
                                                            if (showBlockDecoration) {
                                                                genre.chatBubbleDecorationOverlay(
                                                                    blockShape,
                                                                    isUser,
                                                                )
                                                            } else {
                                                                null
                                                            }
                                                        val blockConstraintDecorationBackground =
                                                            if (showBlockDecoration) {
                                                                genre.chatBubbleConstraintBackgroundDecoration(
                                                                    blockShape,
                                                                    isUser,
                                                                    bubbleStyle.backgroundColor,
                                                                )
                                                            } else {
                                                                null
                                                            }
                                                        val blockConstraintDecorationOverlay =
                                                            if (showBlockDecoration) {
                                                                genre.chatBubbleConstraintDecorationOverlay(
                                                                    blockShape,
                                                                    isUser,
                                                                    bubbleStyle.backgroundColor,
                                                                )
                                                            } else {
                                                                null
                                                            }
                                                        val entrance =
                                                            remember {
                                                                MutableTransitionState(!revealsInSequence)
                                                                    .apply { targetState = true }
                                                            }
                                                        AnimatedVisibility(
                                                            visibleState = entrance,
                                                            enter = slideInVertically { it / 2 } + fadeIn(),
                                                        ) {
                                                            BubbleBlockContainer(
                                                                genre = genre,
                                                                decorationBackground = blockDecorationBackground,
                                                                decorationOverlay = blockDecorationOverlay,
                                                                constraintDecorationBackground = blockConstraintDecorationBackground,
                                                                constraintDecorationOverlay = blockConstraintDecorationOverlay,
                                                                contentModifier =
                                                                    bubbleContentModifierFor(
                                                                        blockShape,
                                                                        if (index == 0) 4.dp else 6.dp,
                                                                        if (block.isLast) 4.dp else 6.dp,
                                                                    ),
                                                                content = { bubbleTextContent(block) },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    AnimatedContent(message.status) {
                                        if (it == MessageStatus.ERROR) {
                                            Button(
                                                onClick = {
                                                    onAction(
                                                        MessageAction.RetryMessage(
                                                            messageContent,
                                                        ),
                                                    )
                                                },
                                                colors =
                                                    ButtonDefaults.textButtonColors().copy(
                                                        contentColor = MaterialTheme.colorScheme.error,
                                                        containerColor = Color.Transparent,
                                                    ),
                                                modifier =
                                                    Modifier
                                                        .padding(horizontal = 16.dp)
                                                        .fillMaxWidth(),
                                            ) {
                                                Icon(
                                                    painterResource(R.drawable.ic_replay),
                                                    null,
                                                    Modifier.size(12.dp),
                                                )

                                                Text(
                                                    stringResource(R.string.try_again),
                                                    style =
                                                        MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                                            fontWeight = FontWeight.Normal,
                                                        ),
                                                    modifier = Modifier.padding(start = 4.dp),
                                                )
                                            }
                                        } else {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier =
                                                    Modifier
                                                        .padding(horizontal = 20.dp)
                                                        .offset(y = (-10).dp),
                                            ) {
                                                Text(
                                                    message.timestamp.formatHours(),
                                                    style =
                                                        MaterialTheme.typography.labelSmall.copy(
                                                            color = MaterialTheme.colorScheme.onBackground,
                                                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                                            fontWeight = FontWeight.Light,
                                                            textAlign = TextAlign.Start,
                                                        ),
                                                    modifier =
                                                        Modifier
                                                            .padding(horizontal = 4.dp)
                                                            .alpha(0.5f)
                                                            .weight(1f),
                                                )

                                                AnimatedVisibility(
                                                    visible = messageContent.reactions.isNotEmpty(),
                                                ) {
                                                    ReactionsView(
                                                        reactions = messageContent.reactions,
                                                        genre = genre,
                                                    ) {
                                                        onAction(
                                                            MessageAction.ClickReactions(
                                                                messageContent,
                                                            ),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                    }
                }
            }

            SenderType.NARRATOR -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val hasValidAudio =
                        remember(message.audioPath) {
                            message.audioPath?.let { path ->
                                File(path).exists()
                            } ?: false
                        }

                    AudioGenButton(message, genre, onAction, messageContent, hasValidAudio)

                    val narratorModifier =
                        modifier
                            .emotionalEntrance(
                                message.emotionalTone,
                                messageEffectsEnabled,
                            ).padding(16.dp)
                            .fillMaxWidth()

                    val narratorBubbleContent: @Composable () -> Unit = {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (hasValidAudio) {
                                // Show Audio Player
                                AudioMessagePlayer(
                                    transcription = message.text,
                                    audioPlaybackState = audioPlaybackState?.takeIf { it.messageId == message.id },
                                    genre = genre,
                                    contentColor = if (genre == Genre.HEROES) Color.Black else resolvedIconColor,
                                    onPlayPauseClick = {
                                        onAction(MessageAction.PlayAudio(messageContent))
                                    },
                                )
                            } else {
                                // Show Text
                                ExpressiveText(
                                    text = message.text,
                                    genre = genre,
                                    style =
                                        MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.Normal,
                                            fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                                            color = if (genre == Genre.HEROES) MaterialTheme.colorScheme.onSurface else resolvedIconColor,
                                        ),
                                    modifier =
                                        Modifier
                                            .padding(4.dp)
                                            .fillMaxWidth(),
                                    mainCharacter = mainCharacter?.data,
                                    characters = characters,
                                    wiki = wikis,
                                    shouldAnimate = canAnimate && messageEffectsEnabled,
                                    onAnnotationClick = { data ->
                                        tooltipData = data
                                    },
                                )
                            }
                        }
                    }

                    if (genre == Genre.HEROES) {
                        Box(narratorModifier) {
                            decorationBackground?.invoke(this)
                            Box(
                                Modifier
                                    .clip(bubbleShape)
                                    .background(
                                        MaterialTheme.colorScheme.surfaceContainerHighest,
                                        bubbleShape,
                                    ),
                            ) {
                                narratorBubbleContent()
                            }
                            decorationOverlay?.invoke(this)
                        }
                    } else {
                        Box(narratorModifier) {
                            narratorBubbleContent()
                        }
                    }

                    AnimatedVisibility(
                        message.status == MessageStatus.ERROR,
                        modifier =
                            Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        IconButton(
                            onClick = {
                                onAction(MessageAction.RetryMessage(messageContent))
                            },
                            modifier =
                                Modifier
                                    .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                                    .size(24.dp),
                            colors =
                                IconButtonDefaults
                                    .iconButtonColors()
                                    .copy(
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                        ) {
                            Icon(
                                painterResource(R.drawable.ic_replay),
                                contentDescription = stringResource(R.string.try_again),
                                modifier =
                                    Modifier
                                        .padding(4.dp)
                                        .fillMaxSize(),
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = messageContent.reactions.isNotEmpty(),
                        modifier =
                            Modifier.padding(vertical = 8.dp),
                    ) {
                        ReactionsView(
                            reactions = messageContent.reactions,
                            genre = genre,
                        ) {
                            onAction(MessageAction.ClickReactions(messageContent))
                        }
                    }

                    if (BuildConfig.DEBUG) {
                        ReasoningView(message.reasoning, genre)
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioGenButton(
    message: Message,
    genre: Genre,
    onAction: (MessageAction) -> Unit,
    messageContent: MessageContent,
    hasValidAudio: Boolean,
) {
    if (hasValidAudio.not() && message.audible) {
        Row(
            horizontalArrangement =
                Arrangement.spacedBy(
                    4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .alpha(.4f)
                    .clip(sagaShape())
                    .gradientFill(genre.gradient())
                    .clickable {
                        onAction(
                            MessageAction.RegenerateAudio(
                                messageContent,
                            ),
                        )
                    },
        ) {
            Image(
                painterResource(R.drawable.ic_mic),
                null,
                Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.secondary),
            )
            Text(
                text = stringResource(R.string.regenerate_audio),
                style =
                    MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.secondary,
                    ),
            )
        }
    }
}

@Composable
private fun ReasoningView(
    reasoning: String?,
    genre: Genre,
) {
    reasoning?.let {
        var isExpanded by remember { mutableStateOf(false) }
        Row(
            modifier =
                Modifier
                    .clickable { isExpanded = !isExpanded }
                    .animateContentSize(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_spark),
                contentDescription = stringResource(R.string.audit_logs_reasoning_cd),
                modifier =
                    Modifier
                        .size(12.dp)
                        .alpha(0.5f),
                tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
                if (isExpanded) it else stringResource(R.string.see_reasoning),
                style =
                    MaterialTheme.typography.labelSmall.copy(
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = .5f),
                        fontFamily = MaterialTheme.typography.bodyLarge.fontFamily,
                        fontWeight = FontWeight.Light,
                    ),
            )
        }
    }
}

@Immutable
data class BubbleStyle(
    val backgroundColor: Color,
    val textColor: Color,
    val tailAlignment: BubbleTailAlignment,
    val horizontalArrangement: Arrangement.Horizontal,
    val animationEnabled: Boolean,
) {
    companion object {
        /**
         * Space Opera used to force a translucent fill here so the (now-removed) `dropShadow`
         * glow behind the shape would show through it. That's gone now (2026-07-30) — the
         * "holographic" identity comes entirely from the two overlapping stars in
         * `SpaceOperaOverlay` instead, so the fill goes back to fully opaque like every other
         * genre.
         */
        private fun Genre.resolveFill(
            default: Color,
            isUser: Boolean,
        ): Color =
            when (this) {
                // Was alpha 0.75f — reducing opacity let the near-black page bleed through and
                // wash the fill out. darker() keeps it a fully opaque, solid comic-panel color,
                // just a shade dimmer than the user's own bubble.
                Genre.HEROES -> if (!isUser) default.darker(0.25f) else default

                else -> default
            }

        fun userBubble(
            genre: Genre,
            backgroundColor: Color,
            textColor: Color,
        ) = BubbleStyle(
            backgroundColor = genre.resolveFill(backgroundColor.darker(.15f), true),
            textColor = textColor,
            tailAlignment = BubbleTailAlignment.BottomRight,
            horizontalArrangement = Arrangement.End,
            false,
        )

        fun characterBubble(
            genre: Genre,
            canAnimate: Boolean,
            backgroundColor: Color,
            textColor: Color,
        ) = BubbleStyle(
            backgroundColor = genre.resolveFill(backgroundColor, false),
            textColor = textColor,
            tailAlignment = BubbleTailAlignment.BottomLeft,
            horizontalArrangement = Arrangement.Start,
            canAnimate,
        )
    }
}
