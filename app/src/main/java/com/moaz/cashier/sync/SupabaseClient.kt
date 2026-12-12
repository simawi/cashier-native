package com.moaz.cashier.sync

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Minimal Supabase REST (PostgREST) client — a stub ready for real use.
 *
 * Configured by the manager in Settings with the project URL
 * (https://<project-ref>.supabase.co) and the project's anon key.
 * With empty config the SyncEngine never constructs a request, so the app
 * stays fully offline.
 *
 * Standard Supabase REST pattern only:
 *  - Push (upsert): POST {url}/rest/v1/{table}
 *      headers: apikey, Authorization: Bearer <anon key>,
 *               Content-Type: application/json,
 *               Prefer: resolution=merge-duplicates,return=minimal
 *  - Delete:        DELETE {url}/rest/v1/{table}?id=eq.{id}
 *  - Pull:          GET {url}/rest/v1/{table}?select=*
 *
 * Every call returns a [Result] and never throws, so sync failures can
 * never crash the app or block a sale. Timeouts are short (10s).
 */
class SupabaseClient(
    private val projectUrl: String,
    private val anonKey: String
) {
    val isConfigured: Boolean
        get() = projectUrl.isNotBlank() && anonKey.isNotBlank()

    private val baseUrl: String get() = projectUrl.trimEnd('/')

    /** Upserts one JSON row into [table]. */
    fun upsert(table: String, jsonPayload: String): Result<Unit> =
        request(
            method = "POST",
            path = "/rest/v1/$table",
            body = jsonPayload,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal")
        ).map { }

    /** Deletes the row with [id] from [table]. */
    fun delete(table: String, id: Long): Result<Unit> =
        request(
            method = "DELETE",
            path = "/rest/v1/$table?id=eq.$id",
            body = null,
            extraHeaders = mapOf("Prefer" to "return=minimal")
        ).map { }

    /** Fetches all rows of [table] as raw JSON text. */
    fun fetchAll(table: String): Result<String> =
        request(
            method = "GET",
            path = "/rest/v1/$table?select=*",
            body = null,
            extraHeaders = emptyMap()
        )

    private fun request(
        method: String,
        path: String,
        body: String?,
        extraHeaders: Map<String, String>
    ): Result<String> {
        if (!isConfigured) {
            return Result.failure(IllegalStateException("Supabase is not configured"))
        }
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("apikey", anonKey)
                setRequestProperty("Authorization", "Bearer $anonKey")
                setRequestProperty("Content-Type", "application/json")
                extraHeaders.forEach { (key, value) -> setRequestProperty(key, value) }
                if (body != null) {
                    doOutput = true
                    outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val text = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader ->
                    reader.readText()
                }
            } ?: ""
            if (code in 200..299) {
                Result.success(text)
            } else {
                Result.failure(
                    IllegalStateException("Supabase HTTP $code: ${text.take(200)}")
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }
}
