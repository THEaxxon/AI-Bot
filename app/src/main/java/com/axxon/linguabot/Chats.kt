package com.axxon.linguabot

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** How many past talks are kept. When a new one starts, the oldest beyond this is deleted. */
const val MAX_RECENT = 3

/** One saved talk with the robot. */
data class Chat(
    val id: String,
    val pairId: String,
    val title: String,
    val updated: Long,
    val turns: List<Turn>,
    val lesson: Lesson?,
    val heard: String,
)

fun newChatId(): String = UUID.randomUUID().toString()

/** Saves the recent talks on the phone. */
class ChatStore(context: Context) {
    private val sp = context.getSharedPreferences("linguabot_chats", Context.MODE_PRIVATE)

    fun load(): List<Chat> = try {
        val arr = JSONArray(sp.getString("chats", "[]"))
        (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            .sortedByDescending { it.updated }
            .take(MAX_RECENT)
    } catch (e: Exception) {
        emptyList()
    }

    fun save(chats: List<Chat>) {
        val arr = JSONArray()
        chats.forEach { arr.put(toJson(it)) }
        sp.edit().putString("chats", arr.toString()).apply()
    }

    private fun toJson(c: Chat): JSONObject {
        val turns = JSONArray()
        c.turns.forEach { turns.put(JSONObject().put("role", it.role).put("text", it.text)) }
        val o = JSONObject()
            .put("id", c.id).put("pair", c.pairId).put("title", c.title)
            .put("updated", c.updated).put("heard", c.heard).put("turns", turns)
        c.lesson?.let {
            o.put(
                "lesson",
                JSONObject().put("target", it.target).put("romanized", it.romanized)
                    .put("meaning", it.meaning).put("say", it.say).put("raw", it.raw)
            )
        }
        return o
    }

    private fun fromJson(o: JSONObject): Chat {
        val arr = o.optJSONArray("turns") ?: JSONArray()
        val turns = (0 until arr.length()).map {
            val t = arr.getJSONObject(it)
            Turn(t.getString("role"), t.getString("text"))
        }
        val lesson = o.optJSONObject("lesson")?.let {
            Lesson(
                it.optString("target"), it.optString("romanized"), it.optString("meaning"),
                it.optString("say"), it.optString("raw"),
            )
        }
        return Chat(
            id = o.getString("id"),
            pairId = o.optString("pair"),
            title = o.optString("title"),
            updated = o.optLong("updated"),
            turns = turns,
            lesson = lesson,
            heard = o.optString("heard"),
        )
    }
}
