package com.example.jarvis.web

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSearchHit(
    val title: String,
    val snippet: String,
    val url: String,
    val source: String,
)

sealed interface WebSearchOutcome {
    data class Results(val query: String, val hits: List<WebSearchHit>) : WebSearchOutcome
    data class Empty(val query: String, val message: String) : WebSearchOutcome
    data class Error(val message: String) : WebSearchOutcome
}

/**
 * Performs real HTTP web searches via DuckDuckGo Instant Answer and Wikipedia REST API,
 * plus safe HTML-to-text fetching for user-requested URL summarization.
 * Never fabricates live search results.
 */
class WebResearchEngine {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun search(query: String): WebSearchOutcome = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            return@withContext WebSearchOutcome.Error("Search query is empty.")
        }
        val hits = mutableListOf<WebSearchHit>()
        var lastError: String? = null

        // 1. DuckDuckGo Instant Answer API
        try {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val ddgUrl = "https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1"
            val req = Request.Builder()
                .url(ddgUrl)
                .header("User-Agent", "JarvisX-Android/1.0")
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    if (body.isNotBlank()) {
                        val json = JSONObject(body)
                        val abstractText = json.optString("AbstractText")
                        val abstractUrl = json.optString("AbstractURL")
                        val heading = json.optString("Heading", trimmed)
                        if (abstractText.isNotBlank()) {
                            hits.add(
                                WebSearchHit(
                                    title = heading.ifBlank { trimmed },
                                    snippet = abstractText,
                                    url = abstractUrl.ifBlank { "https://duckduckgo.com/?q=$encoded" },
                                    source = json.optString("AbstractSource", "DuckDuckGo"),
                                )
                            )
                        }
                        val related = json.optJSONArray("RelatedTopics")
                        if (related != null) {
                            for (i in 0 until minOf(related.length(), 4)) {
                                val item = related.optJSONObject(i) ?: continue
                                val text = item.optString("Text")
                                val firstUrl = item.optString("FirstURL")
                                if (text.isNotBlank() && firstUrl.isNotBlank()) {
                                    hits.add(
                                        WebSearchHit(
                                            title = text.substringBefore(" - ").take(64),
                                            snippet = text,
                                            url = firstUrl,
                                            source = "DuckDuckGo",
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            lastError = e.localizedMessage ?: "Network error"
        }

        // 2. Wikipedia Summary REST API fallback / enrichment
        if (hits.size < 2) {
            try {
                val slug = URLEncoder.encode(trimmed.replace(" ", "_"), "UTF-8")
                val wikiUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/$slug"
                val req = Request.Builder()
                    .url(wikiUrl)
                    .header("User-Agent", "JarvisX-Android/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val json = JSONObject(resp.body?.string().orEmpty())
                        val extract = json.optString("extract")
                        val title = json.optString("title", trimmed)
                        val pageUrl = json.optJSONObject("content_urls")
                            ?.optJSONObject("desktop")
                            ?.optString("page")
                            .orEmpty()
                        if (extract.isNotBlank()) {
                            hits.add(
                                WebSearchHit(
                                    title = title,
                                    snippet = extract,
                                    url = pageUrl.ifBlank { "https://en.wikipedia.org/wiki/$slug" },
                                    source = "Wikipedia",
                                )
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                if (lastError == null) lastError = e.localizedMessage ?: "Network error"
            }
        }

        when {
            hits.isNotEmpty() -> WebSearchOutcome.Results(trimmed, hits.distinctBy { it.url })
            lastError != null -> WebSearchOutcome.Error("Live web lookup failed: $lastError")
            else -> WebSearchOutcome.Empty(
                trimmed,
                "No direct instant answer returned for \"$trimmed\". You can open the full web search in your browser."
            )
        }
    }

    suspend fun fetchPageText(rawUrl: String, maxChars: Int = 5000): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val normalized = if (rawUrl.startsWith("http://") || rawUrl.startsWith("https://")) {
                    rawUrl.trim()
                } else {
                    "https://${rawUrl.trim()}"
                }
                val req = Request.Builder()
                    .url(normalized)
                    .header("User-Agent", "JarvisX-Android/1.0")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("HTTP ${resp.code} while fetching webpage")
                    }
                    val html = resp.body?.string().orEmpty()
                    val clean = html
                        .replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
                        .replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
                        .replace(Regex("(?s)<[^>]+>"), " ")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (clean.isBlank()) {
                        throw IllegalStateException("Webpage returned no readable text.")
                    }
                    clean.take(maxChars)
                }
            }
        }
}
