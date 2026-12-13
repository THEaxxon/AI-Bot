package com.axxon.linguabot

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/** One message in the conversation. role is "user" or "model". */
data class Turn(val role: String, val text: String)

/** What the robot shows and says after each thing you say. */
data class Lesson(
    val target: String,     // phrase in the language you learn, e.g. こんにちは
    val romanized: String,  // e.g. konnichiwa
    val meaning: String,    // translation in your own language
    val say: String,        // what the robot tells you, in your own language
    val raw: String,        // the AI's original answer (kept for the conversation memory)
)

object Gemini {

    private fun systemPrompt(p: LangPair): String = """
        You are "Robo", a cute, warm and patient robot tutor inside a phone app.
        You teach ${p.targetName} to a complete beginner whose native language is ${p.nativeName}.
        The learner talks to you by voice, in ${p.nativeName} or while trying to say ${p.targetName}.
        Everything you write is read aloud, so keep it short and natural. Never use markdown, emojis or lists.

        Teaching style:
        - Teach one small, useful phrase at a time (greetings, introducing yourself, numbers, food, travel...).
        - If the learner asks how to say something, teach exactly that.
        - If the learner attempts a ${p.targetName} phrase, tell them kindly whether it was right and correct it if needed.
          Speech recognition may garble their attempt, so be generous.
        - Encourage them, then invite them to repeat the phrase or offer the next small step.
        - If they just say hello or don't know what to do, greet them and start with a first easy phrase.

        Reply ONLY with one JSON object with exactly these keys:
        "target": the phrase in ${p.targetName}, written in its normal script (for Japanese: kana/kanji). Short.
        "romanized": ${if (p.romanize) "the same phrase in ${p.romanizationName}" else "an empty string"}.
        "meaning": the translation of "target" into ${p.nativeName}.
        "say": what you say to the learner in ${p.nativeName}, 1 to 3 short sentences.
    """.trimIndent()

    // Ways to tell the AI to think less, fastest first. Different Gemini versions accept
    // different settings; we try them in order and remember which one the model accepts.
    private fun thinkingConfig(choice: Int): JSONObject? = when (choice) {
        0 -> JSONObject().put("thinkingBudget", 0)
        1 -> JSONObject().put("thinkingLevel", "minimal")
        2 -> JSONObject().put("thinkingLevel", "low")
        else -> null
    }
    private const val LAST_CHOICE = 3
    private val acceptedChoice = ConcurrentHashMap<String, Int>()

    private fun buildBody(pair: LangPair, history: List<Turn>, thinking: JSONObject?): JSONObject {
        val contents = JSONArray()
        for (t in history) {
            contents.put(
                JSONObject()
                    .put("role", t.role)
                    .put("parts", JSONArray().put(JSONObject().put("text", t.text)))
            )
        }
        val config = JSONObject()
            .put("responseMimeType", "application/json")
            .put("temperature", 0.7)
        if (thinking != null) config.put("thinkingConfig", thinking)
        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt(pair))))
            )
            .put("contents", contents)
            .put("generationConfig", config)
    }

    private fun post(apiKey: String, model: String, body: JSONObject): Pair<Int, String> {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("x-goog-api-key", apiKey)
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            return code to text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun ask(apiKey: String, model: String, pair: LangPair, history: List<Turn>): Lesson =
        withContext(Dispatchers.IO) {
            var choice = acceptedChoice[model] ?: 0
            while (true) {
                val (code, text) = post(apiKey, model, buildBody(pair, history, thinkingConfig(choice)))
                if (code in 200..299) {
                    acceptedChoice[model] = choice
                    return@withContext parseResponse(text)
                }
                // A 400 that isn't about the key means this model doesn't accept that thinking
                // setting (Google often just says "invalid argument"): try the next one, and in
                // the end none at all.
                if (code == 400 && choice < LAST_CHOICE && !isKeyProblem(text)) {
                    choice++
                    continue
                }
                throw IOException(friendlyError(code, text))
            }
            throw IllegalStateException()
        }

    private fun parseResponse(text: String): Lesson {
        val parts = JSONObject(text)
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val answer = buildString {
            for (i in 0 until parts.length()) {
                val part = parts.getJSONObject(i)
                if (!part.optBoolean("thought", false)) append(part.optString("text"))
            }
        }
        return parseLesson(answer)
    }

    private fun parseLesson(answer: String): Lesson {
        val cleaned = answer.trim()
            .removePrefix("```json").removePrefix("```")
            .removeSuffix("```").trim()
        return try {
            val o = JSONObject(cleaned)
            Lesson(
                target = o.optString("target"),
                romanized = o.optString("romanized"),
                meaning = o.optString("meaning"),
                say = o.optString("say"),
                raw = cleaned,
            )
        } catch (e: Exception) {
            // The AI didn't answer in the expected format: just show and say what it wrote.
            Lesson("", "", "", cleaned, cleaned)
        }
    }

    private fun isKeyProblem(body: String): Boolean =
        body.contains("API_KEY", ignoreCase = true) || body.contains("API key", ignoreCase = true)

    private fun friendlyError(code: Int, body: String): String {
        val msg = try {
            JSONObject(body).getJSONObject("error").optString("message")
        } catch (e: Exception) {
            body.take(200)
        }
        return when (code) {
            401, 403 -> "The Gemini key doesn't work. Check it in the menu ☰. ($msg)"
            400 -> if (isKeyProblem(body)) "The Gemini key doesn't work. Check it in the menu ☰. ($msg)"
                   else "The AI didn't accept the request: $msg"
            404 -> "AI model not found. Check the model name in the menu ☰. ($msg)"
            429 -> "Free limit reached for now. Wait a minute and try again."
            else -> "AI error $code: $msg"
        }
    }
}
