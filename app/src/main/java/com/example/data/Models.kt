package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class TextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val x: Float = 0.5f, // Normalized 0f - 1f
    val y: Float = 0.4f, // Normalized 0f - 1f
    val colorHex: String = "#FFFFFF",
    val fontSize: Int = 24,
    val startTime: Long = 0L,
    val endTime: Long = 10000L,
    val animationStyle: String = "none" // "none", "slide", "fade", "bounce"
) {
    fun toJsonObject(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("text", text)
        json.put("x", x.toDouble())
        json.put("y", y.toDouble())
        json.put("colorHex", colorHex)
        json.put("fontSize", fontSize)
        json.put("startTime", startTime)
        json.put("endTime", endTime)
        json.put("animationStyle", animationStyle)
        return json
    }

    companion object {
        fun fromJsonObject(json: JSONObject): TextOverlay {
            return TextOverlay(
                id = json.optString("id", UUID.randomUUID().toString()),
                text = json.getString("text"),
                x = json.optDouble("x", 0.5).toFloat(),
                y = json.optDouble("y", 0.4).toFloat(),
                colorHex = json.optString("colorHex", "#FFFFFF"),
                fontSize = json.optInt("fontSize", 24),
                startTime = json.optLong("startTime", 0L),
                endTime = json.optLong("endTime", 10000L),
                animationStyle = json.optString("animationStyle", "none")
            )
        }
    }
}

data class StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val stickerType: String, // Emojis like "🔥", "😂", "💖", "⚡" or asset name
    val x: Float = 0.5f, // Normalized 0f - 1f
    val y: Float = 0.6f, // Normalized 0f - 1f
    val scale: Float = 1.0f,
    val startTime: Long = 0L,
    val endTime: Long = 10000L
) {
    fun toJsonObject(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("stickerType", stickerType)
        json.put("x", x.toDouble())
        json.put("y", y.toDouble())
        json.put("scale", scale.toDouble())
        json.put("startTime", startTime)
        json.put("endTime", endTime)
        return json
    }

    companion object {
        fun fromJsonObject(json: JSONObject): StickerOverlay {
            return StickerOverlay(
                id = json.optString("id", UUID.randomUUID().toString()),
                stickerType = json.getString("stickerType"),
                x = json.optDouble("x", 0.5).toFloat(),
                y = json.optDouble("y", 0.6).toFloat(),
                scale = json.optDouble("scale", 1.0).toFloat(),
                startTime = json.optLong("startTime", 0L),
                endTime = json.optLong("endTime", 10000L)
            )
        }
    }
}

data class SubtitleOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startTime: Long,
    val endTime: Long
) {
    fun toJsonObject(): JSONObject {
        val json = JSONObject()
        json.put("id", id)
        json.put("text", text)
        json.put("startTime", startTime)
        json.put("endTime", endTime)
        return json
    }

    companion object {
        fun fromJsonObject(json: JSONObject): SubtitleOverlay {
            return SubtitleOverlay(
                id = json.optString("id", UUID.randomUUID().toString()),
                text = json.getString("text"),
                startTime = json.getLong("startTime"),
                endTime = json.getLong("endTime")
            )
        }
    }
}

// Serialization Helpers
object ModelSerializer {
    fun serializeTexts(list: List<TextOverlay>): String {
        val array = JSONArray()
        list.forEach { array.put(it.toJsonObject()) }
        return array.toString()
    }

    fun deserializeTexts(jsonStr: String?): List<TextOverlay> {
        if (jsonStr.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<TextOverlay>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                list.add(TextOverlay.fromJsonObject(array.getJSONObject(i)))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun serializeStickers(list: List<StickerOverlay>): String {
        val array = JSONArray()
        list.forEach { array.put(it.toJsonObject()) }
        return array.toString()
    }

    fun deserializeStickers(jsonStr: String?): List<StickerOverlay> {
        if (jsonStr.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<StickerOverlay>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                list.add(StickerOverlay.fromJsonObject(array.getJSONObject(i)))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }

    fun serializeSubtitles(list: List<SubtitleOverlay>): String {
        val array = JSONArray()
        list.forEach { array.put(it.toJsonObject()) }
        return array.toString()
    }

    fun deserializeSubtitles(jsonStr: String?): List<SubtitleOverlay> {
        if (jsonStr.isNullOrEmpty()) return emptyList()
        val list = mutableListOf<SubtitleOverlay>()
        try {
            val array = JSONArray(jsonStr)
            for (i in 0 until array.length()) {
                list.add(SubtitleOverlay.fromJsonObject(array.getJSONObject(i)))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }
}
