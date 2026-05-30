package com.example.data.api

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

// Models representing JSON formats
data class SubtitleItem(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class ColorGradingConfig(
    val redMultiplier: Float = 1.0f,
    val greenMultiplier: Float = 1.0f,
    val blueMultiplier: Float = 1.0f,
    val saturation: Float = 1.0f,
    val contrast: Float = 1.0f,
    val brightness: Float = 0f,
    val vignetteIntensity: Float = 0f,
    val description: String = ""
)

object GeminiApi {
    private const val TAG = "GeminiApi"
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Checks if the Gemini API key is configured with a valid value
     */
    fun isKeyConfigured(): Boolean {
        val key = BuildConfig.GEMINI_API_KEY
        return !key.isNullOrEmpty() && key != "MY_GEMINI_API_KEY" && !key.contains("PLACEHOLDER")
    }

    /**
     * Calls Gemini-3.5-flash to generate timestamped subtitles based on video prompt
     */
    suspend fun generateSubtitles(videoContext: String, durationMs: Long): List<SubtitleItem> = withContext(Dispatchers.IO) {
        if (!isKeyConfigured()) {
            Log.w(TAG, "Gemini API key is not configured. Falling back to simulated subtitles.")
            return@withContext getSimulatedSubtitles(videoContext, durationMs)
        }

        val systemPrompt = """
            You are an expert AI video captioner. Generate timestamped subtitles for a video described as: "$videoContext".
            The total video duration is $durationMs milliseconds.
            Respond ONLY with a valid JSON array of objects. Do not describe your work. No markdown formatting.
            Each object MUST have:
            - "text": (String, the subtitle sentence spoken)
            - "startMs": (Long, starting timestamp in milliseconds, must be less than previous endMs)
            - "endMs": (Long, ending timestamp, must be greater than startMs and less than $durationMs)
            
            Ensure subtitles are spaced chronologically throughout the entire $durationMs ms, covering different segments naturally.
            Example JSON:
            [
              {"text": "Hey everyone, welcome back!", "startMs": 500, "endMs": 2500},
              {"text": "Today we are detailing this cyberpunk synthwave scene.", "startMs": 3000, "endMs": 6500}
            ]
        """.trimIndent()

        try {
            val responseString = callGeminiRaw(systemPrompt) ?: return@withContext getSimulatedSubtitles(videoContext, durationMs)
            val parsedSubtitles = mutableListOf<SubtitleItem>()
            
            // Extract JSON codeblocks if model returned markdown
            val cleanedResponse = extractJson(responseString)
            val jsonArray = JSONArray(cleanedResponse)
            
            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)
                val text = item.getString("text")
                val startMs = item.getLong("startMs")
                val endMs = item.getLong("endMs")
                parsedSubtitles.add(SubtitleItem(text, startMs, endMs))
            }
            parsedSubtitles.sortedBy { it.startMs }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to call or parse Gemini Subtitles, fallback used.", e)
            getSimulatedSubtitles(videoContext, durationMs)
        }
    }

    /**
     * Calls Gemini-3.5-flash to design custom real-time LUT color grading based on described mood
     */
    suspend fun designColorGrading(moodDescription: String): ColorGradingConfig = withContext(Dispatchers.IO) {
        if (!isKeyConfigured()) {
            return@withContext getSimulatedColorGrading(moodDescription)
        }

        val systemPrompt = """
            You are a cinematic colorist. Create RGB multiplier adjustments, saturation, contrast, brightness, and vignette adjustments to match the mood: "$moodDescription".
            Respond ONLY with a valid JSON object. Do not describe your work. No markdown formatting.
            
            Expected ranges:
            - "redMultiplier": (Float, default 1.0. Warmth/tint, typical range 0.5 to 1.8)
            - "greenMultiplier": (Float, default 1.0, typical range 0.5 to 1.8)
            - "blueMultiplier": (Float, default 1.0. Coolness, typical range 0.5 to 1.8)
            - "saturation": (Float, default 1.0, range 0.0 to 2.0. Boost color)
            - "contrast": (Float, default 1.0, range 0.7 to 1.6)
            - "brightness": (Float, default 0.0, range -0.3 to 0.4 where 0.0 is unchanged)
            - "vignetteIntensity": (Float, default 0.0, range 0.0 to 1.0 where 0.0 is none)
            - "description": (String, a brief 5-7 word summary of the look created)
            
            Example JSON result:
            {
              "redMultiplier": 1.4,
              "greenMultiplier": 0.8,
              "blueMultiplier": 0.7,
              "saturation": 1.3,
              "contrast": 1.15,
              "brightness": 0.05,
              "vignetteIntensity": 0.4,
              "description": "Warm retro golden-hour cinema look"
            }
        """.trimIndent()

        try {
            val responseString = callGeminiRaw(systemPrompt) ?: return@withContext getSimulatedColorGrading(moodDescription)
            val cleanedResponse = extractJson(responseString)
            val jsonObject = JSONObject(cleanedResponse)
            
            ColorGradingConfig(
                redMultiplier = jsonObject.optDouble("redMultiplier", 1.0).toFloat(),
                greenMultiplier = jsonObject.optDouble("greenMultiplier", 1.0).toFloat(),
                blueMultiplier = jsonObject.optDouble("blueMultiplier", 1.0).toFloat(),
                saturation = jsonObject.optDouble("saturation", 1.0).toFloat(),
                contrast = jsonObject.optDouble("contrast", 1.0).toFloat(),
                brightness = jsonObject.optDouble("brightness", 0.0).toFloat(),
                vignetteIntensity = jsonObject.optDouble("vignetteIntensity", 0.0).toFloat(),
                description = jsonObject.optString("description", "AI Styled Movie Look")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed designColorGrading, fallback used.", e)
            getSimulatedColorGrading(moodDescription)
        }
    }

    private fun callGeminiRaw(prompt: String): String? {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"

        val requestJson = JSONObject()
        val contentsArray = JSONArray()
        val contentObj = JSONObject()
        val partsArray = JSONArray()
        val partObj = JSONObject()
        
        partObj.put("text", prompt)
        partsArray.put(partObj)
        contentObj.put("parts", partsArray)
        contentsArray.put(contentObj)
        
        requestJson.put("contents", contentsArray)

        // Request JSON output from Gemini configuration
        val generationConfig = JSONObject()
        generationConfig.put("responseMimeType", "application/json")
        requestJson.put("generationConfig", generationConfig)

        val requestBody = requestJson.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.e(TAG, "Gemini call failing: HTTP ${response.code} / ${response.message}")
                    return null
                }
                val bodyText = response.body?.string() ?: return null
                val rootJson = JSONObject(bodyText)
                val candidates = rootJson.getJSONArray("candidates")
                val candidate = candidates.getJSONObject(0)
                val content = candidate.getJSONObject("content")
                val parts = content.getJSONArray("parts")
                parts.getJSONObject(0).getString("text")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Raw network exception calling Gemini API", e)
            null
        }
    }

    private fun extractJson(text: String): String {
        var cleaned = text.trim()
        if (cleaned.startsWith("```json")) {
            cleaned = cleaned.substringAfter("```json")
        } else if (cleaned.startsWith("```")) {
            cleaned = cleaned.substringAfter("```")
        }
        if (cleaned.endsWith("```")) {
            cleaned = cleaned.substringBeforeLast("```")
        }
        return cleaned.trim()
    }

    // --- High-Fidelity Simulator Fallback Methods ---
    private fun getSimulatedSubtitles(videoContext: String, durationMs: Long): List<SubtitleItem> {
        val segment = durationMs / 4
        return listOf(
            SubtitleItem("Welcome to $videoContext!", 200, segment),
            SubtitleItem("This scene is rendered on our offline-friendly graphic engine.", segment + 500, segment * 2),
            SubtitleItem("Auto generated subtitles using on-device simulation triggers.", (segment * 2) + 500, segment * 3),
            SubtitleItem("PocketCut AI makes high-performance editing extremely light!", (segment * 3) + 500, durationMs - 500)
        )
    }

    private fun getSimulatedColorGrading(moodDescription: String): ColorGradingConfig {
        val lower = moodDescription.lowercase()
        return when {
            lower.contains("cyber") || lower.contains("neon") || lower.contains("synth") -> {
                ColorGradingConfig(1.3f, 0.7f, 1.5f, 1.4f, 1.25f, 0.05f, 0.35f, "Cyber Neon Glow (Offline Sim)")
            }
            lower.contains("vintage") || lower.contains("retro") || lower.contains("old") -> {
                ColorGradingConfig(1.3f, 1.1f, 0.7f, 0.8f, 0.9f, 0.02f, 0.4f, "Vintage Golden Nostalgia (Offline Sim)")
            }
            lower.contains("cold") || lower.contains("nordic") || lower.contains("winter") || lower.contains("noir") -> {
                ColorGradingConfig(0.7f, 1.0f, 1.4f, 0.65f, 1.3f, -0.05f, 0.5f, "Nordic Frost Cinematic (Offline Sim)")
            }
            lower.contains("mono") || lower.contains("black") || lower.contains("dark") -> {
                ColorGradingConfig(1.0f, 1.0f, 1.0f, 0.0f, 1.4f, -0.02f, 0.45f, "Classic Noir Monochrome (Offline Sim)")
            }
            else -> {
                ColorGradingConfig(1.2f, 0.95f, 0.85f, 1.15f, 1.1f, 0.02f, 0.25f, "Warm Cinematic Grade (Offline Sim)")
            }
        }
    }
}
