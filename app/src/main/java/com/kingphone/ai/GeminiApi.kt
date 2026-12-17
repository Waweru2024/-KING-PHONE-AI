package com.kingphone.ai

import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

object GeminiApi {

    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/interactions"

    private const val MODEL = "gemini-3.5-flash-lite"

    fun ask(apiKey: String, prompt: String): String {
        val connection =
            URL(ENDPOINT).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )
            connection.setRequestProperty(
                "x-goog-api-key",
                apiKey
            )

            val inputStep = JSONObject().apply {
                put("type", "user_input")
                put("content", prompt)
            }

            val body = JSONObject().apply {
                put("model", MODEL)
                put("store", false)
                put("input", JSONArray().put(inputStep))
            }.toString()

            connection.outputStream.use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode

            val responseText = if (status in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "No error details received."
            }

            if (status !in 200..299) {
                val message = try {
                    JSONObject(responseText)
                        .getJSONObject("error")
                        .optString("message", "Request rejected")
                } catch (_: Exception) {
                    "Request rejected"
                }

                throw Exception("Gemini HTTP $status: $message")
            }

            val steps = JSONObject(responseText)
                .optJSONArray("steps")
                ?: throw Exception("Gemini returned no response steps.")

            val answer = StringBuilder()

            for (i in 0 until steps.length()) {
                val step = steps.getJSONObject(i)

                if (step.optString("type") != "model_output") {
                    continue
                }

                val content = step.optJSONArray("content") ?: continue

                for (j in 0 until content.length()) {
                    val item = content.getJSONObject(j)

                    if (item.optString("type") == "text") {
                        answer.append(item.optString("text"))
                    }
                }
            }

            return answer.toString().trim().ifEmpty {
                "Gemini returned an empty response."
            }

        } finally {
            connection.disconnect()
        }
    }

    fun test(apiKey: String): String {
        return ask(
            apiKey,
            "Reply with exactly these words: KING PHONE AI connected."
        )
    }
}
