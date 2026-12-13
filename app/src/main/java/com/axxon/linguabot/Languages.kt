package com.axxon.linguabot

import java.util.Locale

/** Words shown on screen, in the learner's own language. */
data class UiText(
    val tapToTalk: String,
    val listening: String,
    val thinking: String,
    val speaking: String,
    val iSpeak: String,
    val you: String,
    val tapToHearAgain: String,
)

/**
 * One "from → to" course. To add a new course (for example German → Turkish),
 * add one more entry to [LANG_PAIRS] below.
 */
data class LangPair(
    val id: String,
    val label: String,
    val nativeName: String,   // the learner's language, written in English (for the AI)
    val nativeShort: String,  // short label on the mic switch
    val nativeTag: String,    // language tag for speech + voice
    val targetName: String,
    val targetShort: String,
    val targetTag: String,
    val romanize: Boolean,    // show a romanized line (e.g. romaji for Japanese)
    val romanizationName: String,
    val ui: UiText,
) {
    val nativeLocale: Locale get() = Locale.forLanguageTag(nativeTag)
    val targetLocale: Locale get() = Locale.forLanguageTag(targetTag)
}

private val ENGLISH_UI = UiText(
    tapToTalk = "Tap me to talk",
    listening = "Listening…",
    thinking = "Thinking…",
    speaking = "Speaking… (tap to stop)",
    iSpeak = "I speak:",
    you = "You",
    tapToHearAgain = "tap to hear again",
)

private val GERMAN_UI = UiText(
    tapToTalk = "Tipp mich an zum Reden",
    listening = "Ich höre zu…",
    thinking = "Ich denke nach…",
    speaking = "Ich spreche… (tippen zum Stoppen)",
    iSpeak = "Ich spreche:",
    you = "Du",
    tapToHearAgain = "tippen zum nochmal Hören",
)

val LANG_PAIRS = listOf(
    LangPair(
        id = "en-ja", label = "English → Japanese",
        nativeName = "English", nativeShort = "English", nativeTag = "en-US",
        targetName = "Japanese", targetShort = "日本語", targetTag = "ja-JP",
        romanize = true, romanizationName = "Hepburn romaji",
        ui = ENGLISH_UI,
    ),
    LangPair(
        id = "de-ja", label = "Deutsch → Japanisch",
        nativeName = "German", nativeShort = "Deutsch", nativeTag = "de-DE",
        targetName = "Japanese", targetShort = "日本語", targetTag = "ja-JP",
        romanize = true, romanizationName = "Hepburn romaji",
        ui = GERMAN_UI,
    ),
)

fun pairById(id: String?): LangPair = LANG_PAIRS.firstOrNull { it.id == id } ?: LANG_PAIRS.first()
