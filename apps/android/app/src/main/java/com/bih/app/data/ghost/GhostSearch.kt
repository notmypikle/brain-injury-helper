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
    // User feedback 2026-12-04 ("is bih set up for short answers only?"):
    // search answers get more room — the short-sentences rule is for
    // B.I.H.'s OWN voice, not for the information it brings back.
    private const val MAX_ANSWER_CHARS = 1000

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Blocking — always call from an IO dispatcher. Returns null when no
     *  provider has an answer or both are unreachable; the caller then
     *  gives an honest message (never an error dump). */
    fun search(scrubbedQuery: String): Result? =
        duckDuckGo(scrubbedQuery) ?: wikipedia(scrubbedQuery)

    /** DuckDuckGo Instant Answers — good for definitions, poor coverage
     *  of everyday questions (user report 2026-12-04: "no quick answer"
     *  for everything). Kept as first source; Wikipedia backs it up. */
    private fun duckDuckGo(scrubbedQuery: String): Result? {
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

    /** Wikipedia (Wikimedia Foundation — nonprofit, no account, no
     *  tracking). Far broader coverage than instant answers: open search
     *  finds the right page, the REST summary gives the first sentences. */
    private fun wikipedia(scrubbedQuery: String): Result? {
        return runCatching {
            val searchUrl = "https://en.wikipedia.org/w/api.php?action=opensearch&limit=1" +
                "&format=json&search=" + URLEncoder.encode(scrubbedQuery, "UTF-8")
            val searchReq = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "BIH-Android (personal assistant)")
                .build()
            val title = client.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val arr = org.json.JSONArray(resp.body?.string() ?: return null)
                val titles = arr.optJSONArray(1)
                if (titles == null || titles.length() == 0) return null
                titles.getString(0)
            }
            val summaryUrl = "https://en.wikipedia.org/api/rest_v1/page/summary/" +
                URLEncoder.encode(title, "UTF-8").replace("+", "%20")
            val summaryReq = Request.Builder()
                .url(summaryUrl)
                .header("User-Agent", "BIH-Android (personal assistant)")
                .build()
            client.newCall(summaryReq).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val json = JSONObject(resp.body?.string() ?: return null)
                val extract = json.optString("extract").trim()
                if (extract.isEmpty()) return null
                Result(
                    extract.take(MAX_ANSWER_CHARS),
                    "https://en.wikipedia.org/wiki/" + title.replace(" ", "_"),
                )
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
