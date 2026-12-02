# Sagas AI Prompt Blueprints

This document tracks all the AI prompt blueprints used in the Sagas application. Each blueprint is stored in Firebase Remote Config with a `_blueprint` suffix and follows a modular structure: **Role**, **System Directives** and **Rules**. The old **Template** section is deprecated.

## Design Principles
- **Agnostic Core:** Role, Directives, and Rules should be context-free.
- **Variables via args, no template:** All variable data (Saga context, history, character names) is passed as the args map/object to `buildSplitBlueprint`, which injects it as a `# TASK CONTEXT`. Don't write a `template` in new blueprints; the field is deprecated and only kept for blueprints already published with one.
- **Tag-Based Expression:** Use `<action>`, `<think>`, and `<narrator>` tags for richer character prose.
- **Consistent Nomenclature:** Firebase keys must end with `_blueprint`.

## Blueprint Registry

| Blueprint Key | Description | Category | Implemented? |
| :--- | :--- | :--- | :---: |
| `dynamic_saga_creation_blueprint` | Generates CTA cards to inspire new story creation. | Home | ✅ |
| `reply_generation_blueprint` | The "Storyteller"—main narrative generation engine. Also receives `maxMessageLimit` (from the `chat_input_limit` parameter) and must compose within that character ceiling instead of writing long and cutting. | Chat | ✅ |
| `epilogue_chat_intro_blueprint` | Epilogue chat (persisted per character)—the character opens the talk: a first meeting, or a reunion (`REUNION`) when `conversationHistory` + `timeSinceLastConversation` are present. Colored by `characterKnowledgeOfPlayer` (`WHAT_YOU_KNOW`, RC v1087). Never advances plot. | Chat | ✅ |
| `epilogue_chat_reply_blueprint` | Epilogue chat replies, never advancing plot; reads `characterKnowledgeOfPlayer` (`WHAT_YOU_KNOW`, RC v1087) so the character keeps knowing the player after old turns leave the prompt. | Chat | ✅ |
| `epilogue_knowledge_blueprint` | Rewrites (never appends) a character's `CharacterKnowledge` of the player — `impression`, `sharedMoments`, `openThreads` — from the previous knowledge + the turns since the last pass; runs every 10 turns and on leaving (≥4). Published as RC v1087 (2026-09-28). | Chat | ✅ |
| `chat_writing_pal_blueprint` | The "Ghostwriter"—checks messages for character style/typos. | Chat | ✅ |
| `chat_reaction_blueprint` | The "Emote"—quick NPC reactions (emojis and short thoughts). | Chat | ✅ |
| `scene_summarization_blueprint` | The "Analyst"—extracts factual states for continuity. | Chat | ✅ |
| ~~`chat_notification_blueprint`~~ | Deprecated—hook is now generated inline as `sceneSummary.notificationHook` by `reply_generation_blueprint`. | Chat | 🗑️ |
| `emotional_tone_extraction_blueprint` | Identifies dominant emotional tones in user messages. | Emotional | ✅ |
| `emotional_review_blueprint` | Generates clincial behavioral notes for analysis. | Emotional | ✅ |
| `emotional_conclusion_blueprint` | Generates an empathetic final reflection to the player. | Emotional | ✅ |
| `emotional_profile_blueprint` | Provides constructive, friendly feedback on playstyle. | Emotional | ✅ |
| `wiki_generation_blueprint` | Extracts and structures lore entries from story events. | Wiki | ✅ |
| `merge_wiki_blueprint` | Consolidates and merges redundant wiki entries. | Wiki | ✅ |
| `act_conclusion_blueprint` | Provides cinematic closure and insights for an Act. | Act | ✅ |
| `act_introduction_blueprint` | Sets the stage and objectives for a new Act. | Act | ✅ |
| `acts_overview_blueprint` | Summary of all completed acts for context. | Act | 📝 |
| `chapter_introduction_blueprint` | Brief hook to introduce a new chapter. | Chapter | ✅ |
| `chapter_generation_blueprint` | The "Cinematic Narrator"—full chapter prose generation. | Chapter | ✅ |
| `chapter_synthesis_blueprint` | Chapter-close synthesis (continuity, wikis, arcs). The chapter `content` is a chronological record of every event in order (no invented dialogue); each event in `eventsOfThisChapter` carries the real chat it came from (`messages`: speaker and text, whole, in order). Runs at chapter close with no player-facing cards. The call writes the player's next `playerSpectrum` from the events' emotional review and where the story is heading. RC rewritten and published 2026-11-30 (config_version 1.19.2): the `CHOICES_*` rules became `SPECTRUM_*` and read the events' emotional review. | Chapter | ✅ |
| `chapter_choice_cards_blueprint` | Removed from the app on 1.20.0 (no cards dealt, no answers). The RC template can drop it after the release. | Chapter | ⛔ |
| ~~`player_spectrum_rewrite_blueprint`~~ | Deprecated—the player's read is now written by `chapter_synthesis_blueprint`'s call (`playerSpectrum` field); the separate LOW call, and its 500-error failure mode, are gone. Safe to delete from Remote Config. | Chapter | 🗑️ |
| `lore_generation_blueprint` | The "Chronicler"—translates chat into permanent lore. | Lore | ✅ |
| `saga_creation_quiz_blueprint` | Removed from the app on 1.20.0 (no creation quiz). The RC template can drop it after the release. | Saga | ⛔ |
| `saga_end_credits_blueprint` | Synthesis of the entire saga's emotional and narrative arc. | Saga | ✅ |
| `manual_image_validation_blueprint` | The "Art Director" for hand-made images—one multimodal call checks an image the player brought back from the Gemini app against `imagePrompt`, `genre`, `genreAesthetic` and `imageType`: `matchesPrompt`/`matchesStyle` (`ok`/`partial`/`fail`), `explicitContent`, `reason`. Lenient; fail-closed in the app when the call cannot run. Draft in `docs/feature_planning/manual_image_validation`, not yet published. | Saga | 📝 |
| `icon_description_blueprint` | The "Art Director"—generates visual prompts for AI art. | Saga | ✅ |
| `review_generation_blueprint` | Aggregates metrics and feedback for a saga review. | Saga | ✅ |
| `story_briefing_blueprint` | The "Librarian"—summarizes the current state for the player. | Saga | ✅ |
| `saga_resume_blueprint` | Condensed summary for players returning to a saga. | Saga | ✅ |
| `initial_saga_kickoff_blueprint` | Generates the initial story hook when creating a saga. | Saga | ✅ |
| `conversational_character_reply_blueprint` | Handles chat during character discovery and creation. | Character | ✅ |
| `creation_intro_blueprint` | Introduces the multiverse during the new saga flow. | Character | ✅ |
| `character_adaptation_blueprint` | Adapts character drafts to fit different genres. | Character | 📝 |
| `character_generation_blueprint` | Orchestrates the creation of detailed character profiles. From 1.20.0 the context may carry `PlayerSpectrum` (the saga's latest `playerSpectrum`, omitted until a chapter writes one). The `PLAYER_SPECTRUM_*` directives and rules let it shape only temperament, what the character wants from the protagonist, where friction starts and how fast they open up; they are optional, the seed always wins, and they are ignored when the arg is absent (older app versions). `character_design_review_blueprint` does not receive the read and may still rewrite `personality`. The `PLAYER_SPECTRUM_*` entries are a draft, not yet published (based on config_version 1.19.4). | Character | ✅ |
| `character_lore_blueprint` | Extracts character-specific backstory from events. | Character | ✅ |
| `character_nickname_blueprint` | Suggests emergent nicknames based on NPC interaction. | Character | ✅ |
| `character_relation_blueprint` | Maps relationship shifts following significant events. | Character | ✅ |
| `character_resume_blueprint` | Generates a final report for a character's journey. | Character | ✅ |
| `knowledge_update_blueprint` | Updates what a character "knows" based on recent events. | Character | ✅ |
| `refine_character_draft_blueprint` | Polishes raw user input into a refined character draft. | Character | ✅ |
| `refine_saga_draft_blueprint` | Polishes raw user input into a refined saga draft. | Saga | ✅ |
| `creation_flow_assist_blueprint` | Multi-step assistance during saga creation. | Saga | ✅ |
| `saga_process_interlude_blueprint` | Flavor messages during AI generation states. | Saga | ✅ |
| `review_introduction_blueprint` | Polishes initial idea into a cinematic concept. | Review | ✅ |
| `review_playstyle_blueprint` | Analyzes and ribs the player about their habits. | Review | ✅ |
| `review_expressiveness_blueprint` | Reflects on the player's emotional signature. | Review | ✅ |
| `review_connections_blueprint` | Analyzes character bonds and favoritism. | Review | ✅ |
| `review_acts_insight_blueprint` | Reflects on the world's status and legacy. | Review | ✅ |
| `review_conclusion_blueprint` | Final nostalgic farewell in the review flow. | Review | ✅ |
| `saga_input_suggestions_blueprint` | Generates 3 creative action/dialogue choices for players. | Suggestion | ✅ |
| `milestone_congrats_blueprint` | Witty, sass-filled achievement reactions. | Milestone | ✅ |
| `loading_message_blueprint` | Ironic loading screen snippets by genre. | Milestone | ✅ |
| `new_character_milestone_blueprint`| Narrative reaction to a character joining the team. | Milestone | ✅ |
| `intro_milestone_blueprint` | Cinematic "Previously on" state synthesis. | Milestone | ✅ |
| `share_playstyle_blueprint` | Catchy slogans for sharing playstyle cards. | Share | ✅ |
| `share_emotional_blueprint` | A page the saga writes to the player (emotional card): title, text of at most 3 sentences, caption. | Share | ✅ |
| `share_history_blueprint` | Back cover of the saga card: teaser title, one-sentence logline, hook caption. | Share | ✅ |
| `share_relations_blueprint` | Taglines about relationship tension for sharing. | Share | ✅ |
| `share_character_blueprint` | Character card: epithet title, one-line tagline of at most 110 characters, hook caption. | Share | ✅ |
| `share_player_blueprint` | Player portrait card (player profile screen): archetype title, text of at most 3 sentences, caption. | Share | ✅ |
| `faq_ask_ai_blueprint` | The "Voice of Sagas" for technical and lore support. | FAQ | ✅ |
| `widget_lines_blueprint` | Quote and Hook lines of the generated home widgets, written in a character's voice. Role and directives only; the task context (profile, arcs, events, bonds, objective, count, limit) is built in code. Remote-only: a missing key fails the request. Published to hmg first. | Widget | ✅ |

**Legend:**
- ✅ : Fully refactored to use `PromptService` and Remote Config.
- 📝 : Refactor pending (currently hardcoded).
- 🗑️ : Deprecated—safe to remove the Remote Config parameter.

---
*Last updated: March 17, 2026*
