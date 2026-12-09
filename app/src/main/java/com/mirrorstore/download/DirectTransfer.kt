package com.mirrorstore.download

import android.os.SystemClock
import android.webkit.CookieManager
import com.mirrorstore.installer.ApkProblem
import com.mirrorstore.installer.MAX_PAYLOAD
import com.mirrorstore.installer.copyApkBytes
import com.mirrorstore.installer.requireSpace
import com.mirrorstore.web.StoreLinks
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

internal class TransferProblem(val error: TransferError) : IOException(error.name)

/** Transfers only the file handed off by WebView's DownloadListener. No HTML is fetched for cataloging. */
@Singleton
class DirectTransfer @Inject constructor(private val client: OkHttpClient) {
    private val active = ConcurrentHashMap<String, Call>()
    fun cancel(id: String) { active[id]?.cancel() }

    internal suspend fun fetch(
        id: String, request: WebDownload, dest: File, progress: suspend (Long, Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        var url = request.url.toHttpUrlOrNull() ?: throw TransferProblem(TransferError.NETWORK)
        try {
            repeat(6) {
                currentCoroutineContext().ensureActive()
                if (!StoreLinks.isDownloadLink(url.toString())) throw TransferProblem(TransferError.NETWORK)
                val builder = Request.Builder().url(url).header("Accept-Encoding", "identity")
                request.userAgent?.takeIf(::validHeader)?.let { builder.header("User-Agent", it) }
                request.referrer?.takeIf { StoreLinks.isDownloadLink(it) && validHeader(it) }
                    ?.toHttpUrlOrNull()?.newBuilder()?.query(null)?.fragment(null)?.build()
                    ?.let { builder.header("Referer", it.toString()) }
                // Look up cookies for each allowed target; never reuse a raw Cookie header across redirects.
                runCatching { CookieManager.getInstance().getCookie(url.toString()) }.getOrNull()
                    ?.takeIf(::validHeader)?.let { builder.header("Cookie", it) }
                val call = client.newCall(builder.build())
                active[id] = call
                currentCoroutineContext().ensureActive()
                call.execute().use { response ->
                    if (response.code in setOf(301, 302, 303, 307, 308)) {
                        url = response.header("Location")?.let(url::resolve) ?: throw TransferProblem(TransferError.NETWORK)
                        return@repeat
                    }
                    if (response.code != 200) throw TransferProblem(TransferError.NETWORK)
                    val body = response.body ?: throw TransferProblem(TransferError.NOT_PACKAGE)
                    val total = body.contentLength()
                    if (total > MAX_PAYLOAD) throw TransferProblem(TransferError.LIMIT)
                    if (total >= 0) requireSpace(dest.parentFile ?: dest, total)
                    body.byteStream().buffered().use { stream ->
                        stream.mark(4)
                        val signature = List(4) { stream.read() }
                        stream.reset()
                        if (signature != listOf(80, 75, 3, 4)) throw TransferProblem(TransferError.NOT_PACKAGE)
                        var last = 0L
                        progress(0, total)
                        val bytes = copyApkBytes(stream, dest) { written ->
                            val now = SystemClock.elapsedRealtime()
                            if (now - last >= 350) { progress(written, total); last = now }
                        }
                        if (total >= 0 && bytes != total) throw TransferProblem(TransferError.NETWORK)
                        progress(bytes, total)
                    }
                    return@withContext
                }
            }
            throw TransferProblem(TransferError.NETWORK)
        } catch (e: ApkProblem) {
            throw TransferProblem(when (e.reason) {
                ApkProblem.Reason.STORAGE -> TransferError.STORAGE
                ApkProblem.Reason.LIMIT -> TransferError.LIMIT
                else -> TransferError.NOT_PACKAGE
            })
        } finally {
            active.remove(id)
        }
    }

    private fun validHeader(value: String) = value.length in 1..8192 && value.all { it in ' '..'~' }
}
