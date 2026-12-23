@file:Suppress("TooGenericExceptionCaught")

package com.code7.kidsstories.pack

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import okio.Buffer
import okio.Sink
import platform.Foundation.NSData
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLResponse
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSURLSessionDataDelegateProtocol
import platform.Foundation.NSURLSessionDataTask
import platform.Foundation.NSURLSessionResponseAllow
import platform.Foundation.NSURLSessionResponseCancel
import platform.Foundation.NSURLSessionResponseDisposition
import platform.Foundation.NSURLSessionTask
import platform.Foundation.setValue
import platform.darwin.NSObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * [PackTransport] on `NSURLSession`. An ephemeral session with no cookie storage and no cache; redirects are not
 * followed (the 3xx answer is handed back);
 * the headers added are [PLAIN_HEADERS] and `If-None-Match`. The 30 s timeout is the
 * "no data" interval; a separate 10 s connect timeout is not available here (UNVERIFIED on a device).
 */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class UrlSessionPackTransport(
    private val wifiOnly: () -> Boolean = { false },
) : PackTransport {
    override suspend fun get(
        url: String,
        ifNoneMatch: String?,
        openBody: (PackResponse) -> Sink?,
    ): PackResponse =
        suspendCancellableCoroutine { cont ->
            val config = NSURLSessionConfiguration.ephemeralSessionConfiguration()
            config.HTTPCookieStorage = null
            config.HTTPShouldSetCookies = false
            // Wi-Fi only (task 1961): no cellular and no expensive (personal hotspot) network. UNVERIFIED on a device.
            if (wifiOnly()) {
                config.allowsCellularAccess = false
                config.allowsExpensiveNetworkAccess = false
            }
            config.URLCache = null
            config.requestCachePolicy = NSURLRequestReloadIgnoringLocalCacheData
            config.timeoutIntervalForRequest = PackLimits.READ_TIMEOUT_MS / MS.toDouble()
            val target = NSURL.URLWithString(url)
            if (target == null) {
                cont.resumeWithException(PackDataException("bad url"))
                return@suspendCancellableCoroutine
            }
            val request = NSMutableURLRequest.requestWithURL(target)
            PLAIN_HEADERS.forEach { (name, value) -> request.setValue(value, forHTTPHeaderField = name) }
            if (ifNoneMatch != null) request.setValue(ifNoneMatch, forHTTPHeaderField = "If-None-Match")
            val delegate =
                Delegate(openBody) { result -> if (cont.isActive) result.fold(cont::resume, cont::resumeWithException) }
            val session = NSURLSession.sessionWithConfiguration(config, delegate, null)
            val task = session.dataTaskWithRequest(request)
            cont.invokeOnCancellation {
                task.cancel()
                session.invalidateAndCancel()
            }
            task.resume()
        }

    private class Delegate(
        private val openBody: (PackResponse) -> Sink?,
        private val finish: (Result<PackResponse>) -> Unit,
    ) : NSObject(),
        NSURLSessionDataDelegateProtocol {
        private var response: PackResponse? = null
        private var sink: Sink? = null
        private var failure: Throwable? = null
        private val chunk = Buffer()

        override fun URLSession(
            session: NSURLSession,
            task: NSURLSessionTask,
            willPerformHTTPRedirection: NSHTTPURLResponse,
            newRequest: NSURLRequest,
            completionHandler: (NSURLRequest?) -> Unit,
        ) {
            completionHandler(null) // do not follow: the 3xx answer is the result
        }

        override fun URLSession(
            session: NSURLSession,
            dataTask: NSURLSessionDataTask,
            didReceiveResponse: NSURLResponse,
            completionHandler: (NSURLSessionResponseDisposition) -> Unit,
        ) {
            val http = didReceiveResponse as? NSHTTPURLResponse
            if (http == null) {
                failure = PackNetworkException("not an HTTP response")
                completionHandler(NSURLSessionResponseCancel)
                return
            }
            val encoded = http.allHeaderFields["Content-Encoding"] != null
            val length = if (encoded) null else (http.allHeaderFields["Content-Length"] as? String)?.toLongOrNull()
            val r =
                PackResponse(
                    status = http.statusCode.toInt(),
                    location = http.allHeaderFields["Location"] as? String,
                    etag = http.allHeaderFields["Etag"] as? String ?: http.allHeaderFields["ETag"] as? String,
                    contentLength = length,
                )
            response = r
            try {
                sink = openBody(r)
            } catch (e: Throwable) {
                failure = e
            }
            completionHandler(
                if (sink != null &&
                    failure == null
                ) {
                    NSURLSessionResponseAllow
                } else {
                    NSURLSessionResponseCancel
                },
            )
        }

        override fun URLSession(
            session: NSURLSession,
            dataTask: NSURLSessionDataTask,
            didReceiveData: NSData,
        ) {
            val out = sink ?: return
            try {
                val bytes = ByteArray(didReceiveData.length.toInt())
                if (bytes.isNotEmpty()) {
                    bytes.usePinned {
                        platform.posix.memcpy(it.addressOf(0), didReceiveData.bytes, didReceiveData.length)
                    }
                }
                chunk.write(bytes)
                out.write(chunk, chunk.size)
            } catch (e: Throwable) {
                failure = e
                dataTask.cancel()
            }
        }

        override fun URLSession(
            session: NSURLSession,
            task: NSURLSessionTask,
            didCompleteWithError: platform.Foundation.NSError?,
        ) {
            session.finishTasksAndInvalidate()
            val r = response
            val f = failure
            when {
                f != null -> {
                    finish(Result.failure(f))
                }

                r != null && (didCompleteWithError == null || sink == null) -> {
                    try {
                        sink?.flush()
                        finish(Result.success(r))
                    } catch (e: Throwable) {
                        finish(Result.failure(e))
                    }
                }

                else -> {
                    finish(Result.failure(PackNetworkException("request failed")))
                }
            }
        }
    }

    private companion object {
        const val MS = 1000
    }
}
