package com.axxon.linguabot

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

enum class Mode { Idle, Listening, Thinking, Speaking }

/** The robot's brain: listen → ask the AI → show + speak → listen again, until you tap to stop. */
class Bot(context: Context, private val scope: CoroutineScope) {
    private val prefs = Prefs(context)
    private val store = ChatStore(context)
    private val main = Handler(Looper.getMainLooper())

    var mode by mutableStateOf(Mode.Idle); private set
    var active by mutableStateOf(false); private set
    var level by mutableFloatStateOf(0f); private set
    var lesson by mutableStateOf<Lesson?>(null); private set
    var heard by mutableStateOf(""); private set
    var error by mutableStateOf<String?>(null)
    /** How long the last answer took, in seconds (shown small on screen). */
    var lastSeconds by mutableStateOf<Float?>(null); private set

    var pair by mutableStateOf(pairById(prefs.pairId)); private set
    var micTarget by mutableStateOf(prefs.micTarget); private set
    var apiKey by mutableStateOf(prefs.apiKey); private set
    var model by mutableStateOf(prefs.model); private set
    var theme by mutableStateOf(prefs.theme); private set

    /** The last talks, newest first (the current one included once it has an answer). */
    var recent by mutableStateOf<List<Chat>>(emptyList()); private set
    var currentId by mutableStateOf(newChatId()); private set
    private var currentTitle = ""

    private val history = mutableListOf<Turn>()
    private var job: Job? = null

    private val ears = Ears(
        context,
        textCallback = { onHeard(it) },
        errorCallback = { onEarsError(it) },
        levelCallback = { level = it },
    )
    private val mouth = Mouth(context)

    init {
        // Continue where you left off.
        recent = store.load()
        recent.firstOrNull()?.let { load(it) }
    }

    // ---- settings ----
    fun choosePair(p: LangPair) {
        if (p.id == pair.id) return
        newLesson()
        pair = p
        prefs.pairId = p.id
    }
    fun chooseMicTarget(target: Boolean) { micTarget = target; prefs.micTarget = target }
    fun saveKey(k: String) { prefs.apiKey = k; apiKey = prefs.apiKey }
    fun chooseModel(m: String) { prefs.model = m; model = m }
    fun chooseTheme(t: String) { prefs.theme = t; theme = t }

    // ---- recent talks ----
    /** Starts an empty talk. The previous one stays in "Recent". */
    fun newLesson() {
        stop()
        currentId = newChatId()
        currentTitle = ""
        history.clear()
        lesson = null
        heard = ""
        error = null
        lastSeconds = null
    }

    fun openChat(id: String) {
        if (id == currentId) return
        val chat = recent.firstOrNull { it.id == id } ?: return
        stop()
        load(chat)
    }

    private fun load(c: Chat) {
        pair = pairById(c.pairId)
        prefs.pairId = pair.id
        history.clear()
        history.addAll(c.turns)
        lesson = c.lesson
        heard = c.heard
        currentId = c.id
        currentTitle = c.title
        error = null
        lastSeconds = null
    }

    private fun saveCurrent() {
        if (history.none { it.role == "model" }) return
        if (currentTitle.isBlank()) {
            currentTitle = history.firstOrNull { it.role == "user" }?.text?.take(48) ?: "Lesson"
        }
        val chat = Chat(currentId, pair.id, currentTitle, System.currentTimeMillis(), history.toList(), lesson, heard)
        recent = (listOf(chat) + recent.filter { it.id != currentId }).take(MAX_RECENT)
        store.save(recent)
    }

    /** Warning text if the phone is missing something the robot needs. */
    fun missingVoiceWarning(): String? = when {
        !ears.available -> "This phone has no speech recognition. Install or enable the \"Google\" app."
        !mouth.canSpeak(pair.targetLocale) ->
            "No ${pair.targetName} voice found. Android Settings → Text-to-speech → install ${pair.targetName} voice data."
        else -> null
    }

    // ---- main loop ----
    fun toggle() = if (active) stop() else startTalking()

    private fun startTalking() {
        error = null
        active = true
        listen()
    }

    fun stop() {
        active = false
        main.removeCallbacksAndMessages(null)
        ears.stop()
        mouth.stop()
        job?.cancel()
        mode = Mode.Idle
        level = 0f
    }

    private fun listen() {
        if (!active) return
        mode = Mode.Listening
        ears.start(if (micTarget) pair.targetTag else pair.nativeTag)
    }

    private fun onEarsError(code: Int) {
        if (!active || mode != Mode.Listening) return
        when (code) {
            // Heard nothing / didn't understand: just keep listening.
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> main.postDelayed({ listen() }, 250)
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> { ears.stop(); main.postDelayed({ listen() }, 600) }
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                error = "Microphone permission is missing."; stop()
            }
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                error = "No internet for speech recognition."; stop()
            }
            else -> { error = "Couldn't use the microphone (code $code). Tap to try again."; stop() }
        }
    }

    private fun onHeard(text: String) {
        if (!active) return
        heard = text
        mode = Mode.Thinking
        level = 0f
        history.add(Turn("user", text))
        while (history.size > 30) history.removeAt(0)
        while (history.isNotEmpty() && history.first().role != "user") history.removeAt(0)

        val started = SystemClock.elapsedRealtime()
        job = scope.launch {
            var ok = false
            try {
                val l = Gemini.ask(apiKey, model, pair, history.toList())
                lastSeconds = (SystemClock.elapsedRealtime() - started) / 1000f
                history.add(Turn("model", l.raw))
                ok = true
                lesson = l
                saveCurrent()
                if (active) speak(l)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong."
                stop()
            } finally {
                // Forget the question if no answer came back, so the memory stays tidy.
                if (!ok && history.lastOrNull()?.role == "user") history.removeAt(history.lastIndex)
            }
        }
    }

    private fun speak(l: Lesson) {
        mode = Mode.Speaking
        mouth.speak(
            listOf(
                Mouth.Line(l.say, pair.nativeLocale),
                Mouth.Line(l.target, pair.targetLocale, rate = 0.8f),
            )
        ) {
            if (active) listen() else mode = Mode.Idle
        }
    }

    /** Tap the phrase box to hear the phrase again, slowly. */
    fun replayTarget() {
        val l = lesson ?: return
        if (l.target.isBlank() || mode == Mode.Thinking) return
        val wasActive = active
        ears.stop()
        mode = Mode.Speaking
        mouth.speak(listOf(Mouth.Line(l.target, pair.targetLocale, rate = 0.7f))) {
            if (wasActive && active) listen() else mode = Mode.Idle
        }
    }

    fun destroy() {
        stop()
        ears.destroy()
        mouth.destroy()
    }
}
