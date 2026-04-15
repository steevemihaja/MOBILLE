package com.deceptiondetector.network

import com.deceptiondetector.ml.DetectionResult
import com.deceptiondetector.ml.AnalysisMode
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class RemoteInferenceClient(private val baseUrl: String, private val apiKey: String? = null) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Sends transcript and optional audio features to remote inference service.
     * Expects JSON { score: float, label: "Vrai"|"Faux", subtitle: string, isLie: boolean }
     */
    fun infer(transcript: String, features: FloatArray?, threshold: Float): DetectionResult? {
        val payload = JSONObject().apply {
            put("transcript", transcript)
            put("threshold", threshold)
            if (features != null) {
                val arr = JSONArray()
                for (f in features) arr.put(f.toDouble())
                put("features", arr)
            }
        }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = payload.toString().toRequestBody(mediaType)

        val reqBuilder = Request.Builder()
            .url(baseUrl)
            .post(body)

        apiKey?.let { reqBuilder.addHeader("Authorization", "Bearer $it") }

        val request = reqBuilder.build()

        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val text = resp.body?.string().orEmpty()
            if (text.isBlank()) return null
            val json = JSONObject(text)
            val score = json.optDouble("score", Double.NaN).let { if (it.isNaN()) 0.0 else it }
            val label = json.optString("label", "")
            val subtitle = json.optString("subtitle", "")
            val isLie = json.optBoolean("isLie", label.equals("Faux", ignoreCase = true))

            return DetectionResult(
                score = score.toFloat().coerceIn(0f, 1f),
                label = if (label.isNotBlank()) label else if (isLie) "Faux" else "Vrai",
                subtitle = subtitle,
                isLie = isLie,
                mode = AnalysisMode.MODEL
            )
        }
    }
}
