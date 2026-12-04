package com.bih.app.data.ghost

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

// Ghost Mode layer 2 — THE MIDDLEMAN.
// Sends the SCRUBBED query to a privacy search provider (DuckDuckGo's
// Instant Answer API: no account, no tracking, no ads profile) and brings
// back a short answer.
//
// Privacy rules (hard requirements, not guidelines):
// - https only (the app's network security config blocks cleartext beyond
//   this device anyway — risk S2).
// - No cookies: OkHttp's default CookieJar stores nothing, and we never
//   add one. No session IDs; every query is a fresh, unlinked request.
// - NO query log: the query text is never written to disk or analytics.
//   It exists only in memory for the duration of the request.
// - The query given to us must already be scrubbed by GhostQuery and
//   confirmed by the user — this object never sees raw chat text.
object GhostSearch {

    data class Result(val text: String, val sourceUrl: String?)

    private const val ENDPOINT = "https://api.duckduckgo.com/"
    private const val MAX_ANSWER_CHARS = 600

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Blocking — always call from an IO dispatcher. Returns null when the
     *  provider has no instant answer or is unreachable; the caller then
     *  gives an honest message (never an error dump). */
    fun search(scrubbedQuery: String): Result? {
        return runCatching {
            val url = ENDPOINT + "?q=" +
                URLEncoder.encode(scrubbedQuery, "UTF-8") +
                "&format=json&no_html=1&no_redirect=1&skip_disambig=1"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "BIH-Android (personal assistant)")
                .build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                parse(body)
            }
        }.getOrNull()
    }

    /** DuckDuckGo instant answers: prefer the abstract, then the direct
     *  answer, then the first related topic. Kept short and calm — our
     *  users asked for low cognitive load. */
    private fun parse(body: String): Result? {
        val json = JSONObject(body)
        val abstract = json.optString("AbstractText").trim()
        if (abstract.isNotEmpty()) {
            return Result(
                abstract.take(MAX_ANSWER_CHARS),
                json.optString("AbstractURL").trim().ifEmpty { null },
            )
        }
        val answer = json.optString("Answer").trim()
        if (answer.isNotEmpty()) return Result(answer.take(MAX_ANSWER_CHARS), null)
        val topics = json.optJSONArray("RelatedTopics")
        if (topics != null) {
            for (i in 0 until topics.length()) {
                val text = topics.optJSONObject(i)?.optString("Text")?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val url = topics.optJSONObject(i)?.optString("FirstURL")
                        ?.trim()?.ifEmpty { null }
                    return Result(text.take(MAX_ANSWER_CHARS), url)
                }
            }
        }
        return null
    }
}
