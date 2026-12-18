package com.kingphone.ai

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class WebSearchResult(
    val title: String,
    val url: String,
    val text: String
)

object LangSearchApi {
    private const val ENDPOINT =
        "https://api.langsearch.com/v1/web-search"

    fun search(apiKey: String, query: String): List<WebSearchResult> {
        require(apiKey.isNotBlank()) { "LangSearch API key is missing." }
        require(query.isNotBlank()) { "Search query is empty." }

        val connection =
            URL(ENDPOINT).openConnection() as HttpURLConnection

        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 45000
            connection.doOutput = true

            connection.setRequestProperty(
                "Authorization",
                "Bearer $apiKey"
            )
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val body = JSONObject().apply {
                put("query", query)
                put("count", 5)
                put(
                    "contents",
                    JSONObject().put(
                        "text",
                        JSONObject().put("max_characters", 1500)
                    )
                )
            }.toString()

            connection.outputStream.use {
                it.write(body.toByteArray(Charsets.UTF_8))
            }

            val status = connection.responseCode
            val responseText = if (status in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "No error details received."
            }

            if (status !in 200..299) {
                val message = try {
                    JSONObject(responseText)
                        .optString("message", "Search request rejected")
                } catch (_: Exception) {
                    "Search request rejected"
                }
                throw Exception("LangSearch HTTP $status: $message")
            }

            val payload = JSONObject(responseText)

            if (payload.optString("code") != "200") {
                throw Exception(
                    "LangSearch error: " +
                        payload.optString("message", "Unknown API error")
                )
            }

            val pages = payload
                .optJSONObject("data")
                ?.optJSONObject("webPages")
                ?.optJSONArray("value")
                ?: return emptyList()

            val results = mutableListOf<WebSearchResult>()

            for (i in 0 until pages.length()) {
                val page = pages.optJSONObject(i) ?: continue
                val link = page.optString("url").trim()

                if (!link.startsWith("https://") &&
                    !link.startsWith("http://")) continue

                results.add(
                    WebSearchResult(
                        title = page.optString("name", "Untitled result"),
                        url = link,
                        text = page.optString(
                            "text",
                            page.optString("snippet", "")
                        )
                    )
                )
            }

            return results
        } finally {
            connection.disconnect()
        }
    }
}
