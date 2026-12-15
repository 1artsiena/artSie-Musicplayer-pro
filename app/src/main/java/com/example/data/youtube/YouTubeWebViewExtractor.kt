package com.example.data.youtube

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.RequiresApi
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeResolvedAudioStream
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal object YouTubeWebViewExtractor {

  private const val EXTRACT_TIMEOUT_MS = 9_000L
  private const val YT_ORIGIN = "https://www.youtube.com"
  private const val MWEB_ORIGIN = "https://m.youtube.com"
  private const val FIRST_CRASH_COOLDOWN_MS = 180_000L
  private const val REPEATED_CRASH_COOLDOWN_MS = 15 * 60_000L
  private const val CRASH_WINDOW_MS = 15 * 60_000L

  private val extractionLock = Any()

  @Volatile private var lastRenderCrashAtMs = 0L
  @Volatile private var renderCrashStreak = 0
  @Volatile private var webViewCooldownUntilMs = 0L

  internal fun shouldSkipWebViewDueToRecentCrash(nowMs: Long = System.currentTimeMillis()): Boolean {
    return nowMs < webViewCooldownUntilMs
  }

  internal fun recordRenderProcessCrash(nowMs: Long = System.currentTimeMillis()) {
    val withinWindow = lastRenderCrashAtMs > 0L && (nowMs - lastRenderCrashAtMs) <= CRASH_WINDOW_MS
    val nextStreak = if (withinWindow) renderCrashStreak + 1 else 1
    renderCrashStreak = nextStreak
    lastRenderCrashAtMs = nowMs
    val cooldown = if (nextStreak >= 2) REPEATED_CRASH_COOLDOWN_MS else FIRST_CRASH_COOLDOWN_MS
    webViewCooldownUntilMs = nowMs + cooldown
  }

  internal fun resetRenderCrashCircuitBreaker() {
    lastRenderCrashAtMs = 0L
    renderCrashStreak = 0
    webViewCooldownUntilMs = 0L
  }

  private fun emptyInterceptResponse(): WebResourceResponse {
    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
  }

  private fun destroyWebViewSafely(wv: WebView?, rendererAlreadyGone: Boolean = false) {
    if (wv == null) return
    runCatching {
      if (!rendererAlreadyGone) {
        wv.stopLoading()
        wv.onPause()
      }
      (wv.parent as? ViewGroup)?.removeView(wv)
      wv.removeAllViews()
      wv.destroy()
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  fun extractStreamBlocking(
    context: Context,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String> = emptySet()
  ): Pair<YouTubeResolvedAudioStream?, Boolean> {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      return null to false
    }
    if (Thread.currentThread().isInterrupted || shouldSkipWebViewDueToRecentCrash()) {
      return null to false
    }

    return synchronized(extractionLock) {
      if (Thread.currentThread().isInterrupted || shouldSkipWebViewDueToRecentCrash()) {
        return@synchronized null to false
      }
      extractStreamBlockingSingleFlight(
        context = context,
        videoId = videoId,
        quality = quality,
        excludedUrls = excludedUrls
      )
    }
  }

  @SuppressLint("SetJavaScriptEnabled")
  private fun extractStreamBlockingSingleFlight(
    context: Context,
    videoId: String,
    quality: YouTubeAudioQuality,
    excludedUrls: Set<String>
  ): Pair<YouTubeResolvedAudioStream?, Boolean> {
    val latch = CountDownLatch(1)
    val finished = AtomicBoolean(false)
    val destroyed = AtomicBoolean(false)
    val triedMwebFallback = AtomicBoolean(excludedUrls.isNotEmpty())
    val resolvedStream = AtomicReference<YouTubeResolvedAudioStream?>(null)
    val fallbackCandidate = AtomicReference<YouTubeResolvedAudioStream?>(null)
    val capturedPoToken = AtomicReference<String?>(null)
    val botCheckDetected = AtomicBoolean(false)
    val webViewHolder = AtomicReference<WebView?>(null)
    val mainHandler = Handler(Looper.getMainLooper())
    val callbackToken = Any()

    fun complete() {
      if (finished.compareAndSet(false, true)) {
        mainHandler.removeCallbacksAndMessages(callbackToken)
        latch.countDown()
      }
    }

    fun teardownHeldWebView(rendererAlreadyGone: Boolean = false) {
      if (destroyed.compareAndSet(false, true)) {
        mainHandler.removeCallbacksAndMessages(callbackToken)
        val wv = webViewHolder.getAndSet(null)
        destroyWebViewSafely(wv, rendererAlreadyGone = rendererAlreadyGone)
      }
    }

    mainHandler.post {
      if (finished.get() || destroyed.get()) {
        complete()
        return@post
      }
      try {
        val wv = WebView(context.applicationContext)
        webViewHolder.set(wv)
        // Offscreen extractor WebView does not need GPU surface allocation
        wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        wv.setWillNotDraw(true)
        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.loadsImagesAutomatically = false
        settings.blockNetworkImage = true
        settings.cacheMode = WebSettings.LOAD_NO_CACHE
        val ua = settings.userAgentString.orEmpty()
          .replace("; wv)", ")")
          .replace("; wv;", ";")
          .ifBlank {
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36"
          }
        settings.userAgentString = ua

        runCatching {
          val cm = CookieManager.getInstance()
          cm.setAcceptCookie(true)
          cm.setAcceptThirdPartyCookies(wv, true)
          val existingCookies = cm.getCookie(MWEB_ORIGIN).orEmpty()
          if (!existingCookies.contains("SOCS=")) {
            cm.setCookie(MWEB_ORIGIN, "SOCS=CAI; Domain=.youtube.com; Path=/")
            cm.setCookie(YT_ORIGIN, "SOCS=CAI; Domain=.youtube.com; Path=/")
          }
        }

        wv.webViewClient = object : WebViewClient() {
          override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
            if (finished.get() || destroyed.get() || webViewHolder.get() !== view) return
            view?.evaluateJavascript(
              "try{window.MediaSource=undefined;window.ManagedMediaSource=undefined;}catch(e){}",
              null
            )
          }

          override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
          ): WebResourceResponse? {
            if (finished.get() || destroyed.get()) {
              return emptyInterceptResponse()
            }
            val reqUrl = request?.url?.toString().orEmpty()
            if (reqUrl.contains("googlevideo.com/videoplayback")) {
              val rawPot = extractRawQueryParam(reqUrl, "pot")?.takeIf { it.isNotBlank() }
              if (rawPot != null) {
                capturedPoToken.compareAndSet(null, rawPot)
              }
              val pageOrigin = if (triedMwebFallback.get()) MWEB_ORIGIN else YT_ORIGIN
              val parsed = parseAudioPlaybackUrl(reqUrl, videoId, ua, pageOrigin)
              if (parsed != null && parsed.url !in excludedUrls && resolvedStream.compareAndSet(null, parsed)) {
                complete()
                return emptyInterceptResponse()
              }
            }
            return super.shouldInterceptRequest(view, request)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            if (finished.get() || destroyed.get() || webViewHolder.get() !== view) return
            val pageOrigin = if (url?.contains("m.youtube.com") == true) MWEB_ORIGIN else YT_ORIGIN
            view?.evaluateJavascript(
              """
              (function() {
                try {
                  try {
                    window.MediaSource = undefined;
                    window.ManagedMediaSource = undefined;
                  } catch(e) {}
                  var pr = window.ytInitialPlayerResponse ||
                    (window.ytplayer && window.ytplayer.config && window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response) ||
                    null;
                  var st = pr && pr.playabilityStatus ? (pr.playabilityStatus.status || '') : '';
                  var reason = pr && pr.playabilityStatus ? (pr.playabilityStatus.reason || '') : '';
                  var streams = null;
                  var hasDirectUrl = false;
                  if (pr && pr.streamingData) {
                    var af = pr.streamingData.adaptiveFormats || [];
                    var fm = pr.streamingData.formats || [];
                    for (var i = 0; i < af.length; i++) { if (af[i] && af[i].url) { hasDirectUrl = true; break; } }
                    if (!hasDirectUrl) {
                      for (var j = 0; j < fm.length; j++) { if (fm[j] && fm[j].url) { hasDirectUrl = true; break; } }
                    }
                    if (hasDirectUrl) {
                      streams = JSON.stringify({
                        adaptiveFormats: af,
                        formats: fm,
                        dur: pr.videoDetails && pr.videoDetails.lengthSeconds ? pr.videoDetails.lengthSeconds : '0'
                      });
                    }
                  }
                  var v = document.querySelector('video');
                  var vSrc = v && v.currentSrc ? v.currentSrc : (v && v.src ? v.src : '');
                  if (!hasDirectUrl && v) {
                    v.muted = true;
                    v.volume = 0;
                    var p = v.play();
                    if (p && p.catch) p.catch(function(){});
                    var playBtn = document.querySelector('button.ytp-large-play-button, button.ytp-play-button, .player-control-play-pause-icon');
                    if (playBtn) playBtn.click();
                  }
                  return JSON.stringify({ status: st, reason: reason, streams: streams, videoSrc: vSrc });
                } catch (e) {
                  return JSON.stringify({ status: '', reason: '', streams: null, videoSrc: '' });
                }
              })();
              """.trimIndent()
            ) { rawResult ->
              if (finished.get() || destroyed.get() || webViewHolder.get() !== view || rawResult.isNullOrBlank() || rawResult == "null") {
                return@evaluateJavascript
              }
              runCatching {
                val decoded = JSONObject("{\"v\":$rawResult}").optString("v")
                val obj = JSONObject(decoded)
                val status = obj.optString("status")
                val reason = obj.optString("reason")
                val videoSrc = obj.optString("videoSrc")
                val headers = mapOf("Origin" to pageOrigin, "Referer" to "$pageOrigin/")

                if (videoSrc.contains("googlevideo.com/videoplayback")) {
                  val parsed = parseAudioPlaybackUrl(videoSrc, videoId, ua, pageOrigin)
                    ?.let { attachPoTokenAndHeaders(it, capturedPoToken.get(), headers) }
                  if (parsed != null && parsed.url !in excludedUrls) {
                    if (extractRawQueryParam(parsed.url, "pot") != null) {
                      if (resolvedStream.compareAndSet(null, parsed)) {
                        complete()
                        return@evaluateJavascript
                      }
                    } else {
                      fallbackCandidate.compareAndSet(null, parsed)
                      mainHandler.postAtTime({
                        if (!finished.get() && !destroyed.get() && resolvedStream.get() == null) {
                          val base = fallbackCandidate.get()
                          if (base != null) {
                            val withPot = attachPoTokenAndHeaders(base, capturedPoToken.get(), headers)
                            if (withPot.url !in excludedUrls && resolvedStream.compareAndSet(null, withPot)) {
                              complete()
                            }
                          }
                        }
                      }, callbackToken, SystemClock.uptimeMillis() + 750L)
                    }
                  }
                }

                val streamsRaw = obj.optString("streams")
                if (streamsRaw.isNotBlank() && streamsRaw != "null") {
                  val sObj = JSONObject(streamsRaw)
                  val durMs = (sObj.optString("dur").toLongOrNull() ?: 0L) * 1000L
                  val adaptivePicked = InnerTubeParsers.selectBestAudioFormat(
                    formatsArray = sObj.optJSONArray("adaptiveFormats"),
                    videoId = videoId,
                    userAgent = ua,
                    quality = quality,
                    approxDurationMs = durMs,
                    allowMuxedFallback = false
                  )
                  val muxedPicked = InnerTubeParsers.selectBestAudioFormat(
                    formatsArray = sObj.optJSONArray("formats"),
                    videoId = videoId,
                    userAgent = ua,
                    quality = quality,
                    approxDurationMs = durMs,
                    allowMuxedFallback = true
                  )

                  val picked = listOfNotNull(muxedPicked, adaptivePicked)
                    .map { attachPoTokenAndHeaders(it, capturedPoToken.get(), headers) }
                    .firstOrNull { it.url !in excludedUrls }
                  if (picked != null) {
                    fallbackCandidate.compareAndSet(null, picked)
                    mainHandler.postAtTime({
                      if (!finished.get() && !destroyed.get() && resolvedStream.get() == null) {
                        val base = fallbackCandidate.get()
                        if (base != null) {
                          val finalStream = attachPoTokenAndHeaders(base, capturedPoToken.get(), headers)
                          if (finalStream.url !in excludedUrls && resolvedStream.compareAndSet(null, finalStream)) {
                            complete()
                          }
                        }
                      }
                    }, callbackToken, SystemClock.uptimeMillis() + 900L)
                  }
                }

                val isBotOrEmbedBlock = status == "LOGIN_REQUIRED" ||
                  status == "UNPLAYABLE" ||
                  status == "ERROR" ||
                  reason.contains("not a bot", ignoreCase = true)
                if (isBotOrEmbedBlock) {
                  if (triedMwebFallback.compareAndSet(false, true) && !finished.get() && !destroyed.get()) {
                    view.loadUrl("$MWEB_ORIGIN/watch?v=$videoId")
                  } else {
                    if (status == "LOGIN_REQUIRED" || reason.contains("not a bot", ignoreCase = true)) {
                      botCheckDetected.set(true)
                    }
                    complete()
                  }
                }
              }
            }
          }

          @RequiresApi(Build.VERSION_CODES.O)
          override fun onRenderProcessGone(
            view: WebView?,
            detail: RenderProcessGoneDetail?
          ): Boolean {
            recordRenderProcessCrash()
            webViewHolder.compareAndSet(view, null)
            destroyed.set(true)
            mainHandler.removeCallbacksAndMessages(callbackToken)
            destroyWebViewSafely(view, rendererAlreadyGone = true)
            complete()
            return true
          }
        }

        val initialUrl = if (triedMwebFallback.get()) {
          "$MWEB_ORIGIN/watch?v=$videoId"
        } else {
          "$YT_ORIGIN/embed/$videoId?autoplay=0&mute=1"
        }
        wv.loadUrl(initialUrl)
      } catch (_: Throwable) {
        teardownHeldWebView()
        complete()
      }
    }

    try {
      latch.await(EXTRACT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    } finally {
      complete()
      mainHandler.post { teardownHeldWebView() }
    }

    return resolvedStream.get() to botCheckDetected.get()
  }

  private fun attachPoTokenAndHeaders(
    stream: YouTubeResolvedAudioStream,
    rawPot: String?,
    headers: Map<String, String>
  ): YouTubeResolvedAudioStream {
    val updatedUrl = appendQueryParamRawIfMissing(stream.url, "pot", rawPot)
    return stream.copy(url = updatedUrl, headers = headers)
  }

  internal fun stripRangeQueryParamsPreserveEncoding(rawUrl: String): String {
    val hashIdx = rawUrl.indexOf('#')
    val withoutHash = if (hashIdx >= 0) rawUrl.substring(0, hashIdx) else rawUrl
    val fragment = if (hashIdx >= 0) rawUrl.substring(hashIdx) else ""
    val qIdx = withoutHash.indexOf('?')
    if (qIdx < 0) return rawUrl
    val base = withoutHash.substring(0, qIdx)
    val rawQuery = withoutHash.substring(qIdx + 1)
    if (rawQuery.isBlank()) return rawUrl
    val filtered = rawQuery.split('&').filter { pair ->
      if (pair.isEmpty()) return@filter false
      val name = pair.substringBefore('=')
      name != "range" && name != "rn" && name != "rbuf"
    }
    return if (filtered.isEmpty()) {
      "$base$fragment"
    } else {
      "$base?${filtered.joinToString("&")}$fragment"
    }
  }

  internal fun extractRawQueryParam(rawUrl: String, paramName: String): String? {
    val withoutHash = rawUrl.substringBefore('#')
    val qIdx = withoutHash.indexOf('?')
    if (qIdx < 0) return null
    val rawQuery = withoutHash.substring(qIdx + 1)
    for (pair in rawQuery.split('&')) {
      val eqIdx = pair.indexOf('=')
      if (eqIdx > 0 && pair.substring(0, eqIdx) == paramName) {
        return pair.substring(eqIdx + 1).takeIf { it.isNotBlank() }
      }
    }
    return null
  }

  internal fun appendQueryParamRawIfMissing(url: String, key: String, rawValue: String?): String {
    if (rawValue.isNullOrBlank()) return url
    if (extractRawQueryParam(url, key) != null) return url
    val hashIdx = url.indexOf('#')
    val base = if (hashIdx >= 0) url.substring(0, hashIdx) else url
    val fragment = if (hashIdx >= 0) url.substring(hashIdx) else ""
    val sep = if (base.contains('?')) "&" else "?"
    return "$base${sep}$key=$rawValue$fragment"
  }

  private fun parseAudioPlaybackUrl(
    rawUrl: String,
    videoId: String,
    userAgent: String,
    pageOrigin: String
  ): YouTubeResolvedAudioStream? {
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
    if (uri.getQueryParameter("ump") == "1" || uri.getQueryParameter("sabr") == "1") {
      return null
    }
    val mime = uri.getQueryParameter("mime")?.lowercase().orEmpty()
    val itag = uri.getQueryParameter("itag")?.toIntOrNull() ?: 0
    val isPureAudio = mime.startsWith("audio/") || itag in setOf(139, 140, 141, 249, 250, 251)
    val isMuxedFallback = itag in setOf(18, 22)
    if (!isPureAudio && !isMuxedFallback) return null

    val cleanUrl = stripRangeQueryParamsPreserveEncoding(rawUrl)
    val expireSec = uri.getQueryParameter("expire")?.toLongOrNull()
    val expiresAtMs = if (expireSec != null && expireSec > 1_000_000_000L) {
      expireSec * 1000L
    } else {
      System.currentTimeMillis() + 4L * 3600L * 1000L
    }

    val isMp4 = mime.contains("mp4") || itag in setOf(139, 140, 141, 18, 22)
    val (codecLabel, ext, resolvedMime) = when {
      isMuxedFallback -> Triple("MP4", "mp4", mime.ifBlank { "video/mp4" })
      isMp4 -> Triple("M4A", "m4a", mime.ifBlank { "audio/mp4" })
      else -> Triple("OPUS", "webm", mime.ifBlank { "audio/webm" })
    }

    return YouTubeResolvedAudioStream(
      videoId = videoId,
      url = cleanUrl,
      userAgent = userAgent,
      mimeType = resolvedMime,
      bitrateBps = if (itag == 251) 160_000 else 128_000,
      codecLabel = codecLabel,
      fileExtension = ext,
      contentLength = uri.getQueryParameter("clen")?.toLongOrNull() ?: -1L,
      approxDurationMs = 0L,
      expiresAtMs = expiresAtMs,
      headers = mapOf("Origin" to pageOrigin, "Referer" to "$pageOrigin/")
    )
  }
}
