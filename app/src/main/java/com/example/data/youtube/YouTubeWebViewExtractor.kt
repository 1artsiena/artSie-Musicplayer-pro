package com.example.data.youtube

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.YouTubeAudioQuality
import com.example.model.YouTubeResolvedAudioStream
import org.json.JSONObject
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

internal object YouTubeWebViewExtractor {

  private const val EXTRACT_TIMEOUT_MS = 9_000L

  @SuppressLint("SetJavaScriptEnabled")
  fun extractStreamBlocking(
    context: Context,
    videoId: String,
    quality: YouTubeAudioQuality
  ): Pair<YouTubeResolvedAudioStream?, Boolean> {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      return null to false
    }

    val latch = CountDownLatch(1)
    val finished = AtomicBoolean(false)
    val triedEmbedFallback = AtomicBoolean(false)
    val resolvedStream = AtomicReference<YouTubeResolvedAudioStream?>(null)
    val botCheckDetected = AtomicBoolean(false)
    val webViewHolder = AtomicReference<WebView?>(null)
    val mainHandler = Handler(Looper.getMainLooper())

    fun complete() {
      if (finished.compareAndSet(false, true)) {
        latch.countDown()
      }
    }

    mainHandler.post {
      try {
        val wv = WebView(context.applicationContext)
        webViewHolder.set(wv)
        val settings = wv.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.loadsImagesAutomatically = false
        settings.blockNetworkImage = true
        val ua = settings.userAgentString.orEmpty()
          .replace("; wv)", ")")
          .replace("; wv;", ";")
          .ifBlank {
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.6943.137 Mobile Safari/537.36"
          }
        settings.userAgentString = ua

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(wv, true)
        val existingCookies = cm.getCookie("https://m.youtube.com").orEmpty()
        if (!existingCookies.contains("SOCS=")) {
          cm.setCookie("https://m.youtube.com", "SOCS=CAI; Domain=.youtube.com; Path=/")
          cm.setCookie("https://www.youtube.com", "SOCS=CAI; Domain=.youtube.com; Path=/")
        }

        wv.webViewClient = object : WebViewClient() {
          override fun shouldInterceptRequest(
            view: WebView?,
            request: WebResourceRequest?
          ): WebResourceResponse? {
            val reqUrl = request?.url?.toString().orEmpty()
            if (reqUrl.contains("googlevideo.com/videoplayback")) {
              val parsed = parseAudioPlaybackUrl(reqUrl, videoId, ua, quality)
              if (parsed != null && resolvedStream.compareAndSet(null, parsed)) {
                complete()
              }
            }
            return super.shouldInterceptRequest(view, request)
          }

          override fun onPageFinished(view: WebView?, url: String?) {
            if (finished.get()) return
            view?.evaluateJavascript(
              """
              (function() {
                try {
                  var pr = window.ytInitialPlayerResponse ||
                    (window.ytplayer && window.ytplayer.config && window.ytplayer.config.args && window.ytplayer.config.args.raw_player_response) ||
                    null;
                  var st = pr && pr.playabilityStatus ? (pr.playabilityStatus.status || '') : '';
                  var reason = pr && pr.playabilityStatus ? (pr.playabilityStatus.reason || '') : '';
                  var streams = null;
                  if (pr && pr.streamingData) {
                    streams = JSON.stringify({
                      adaptiveFormats: pr.streamingData.adaptiveFormats || [],
                      formats: pr.streamingData.formats || [],
                      dur: pr.videoDetails && pr.videoDetails.lengthSeconds ? pr.videoDetails.lengthSeconds : '0'
                    });
                  }
                  var v = document.querySelector('video');
                  if (v) {
                    v.muted = true;
                    v.volume = 0;
                    var p = v.play();
                    if (p && p.catch) p.catch(function(){});
                  }
                  var playBtn = document.querySelector('button.ytp-large-play-button, button.ytp-play-button, .player-control-play-pause-icon');
                  if (playBtn) playBtn.click();
                  return JSON.stringify({ status: st, reason: reason, streams: streams });
                } catch (e) {
                  return JSON.stringify({ status: '', reason: '', streams: null });
                }
              })();
              """.trimIndent()
            ) { rawResult ->
              if (finished.get() || rawResult.isNullOrBlank() || rawResult == "null") return@evaluateJavascript
              runCatching {
                val decoded = JSONObject("{\"v\":$rawResult}").optString("v")
                val obj = JSONObject(decoded)
                val status = obj.optString("status")
                val reason = obj.optString("reason")
                val streamsRaw = obj.optString("streams")
                if (streamsRaw.isNotBlank() && streamsRaw != "null") {
                  val sObj = JSONObject(streamsRaw)
                  val durMs = (sObj.optString("dur").toLongOrNull() ?: 0L) * 1000L
                  val picked = InnerTubeParsers.selectBestAudioFormat(
                    formatsArray = sObj.optJSONArray("adaptiveFormats"),
                    videoId = videoId,
                    userAgent = ua,
                    quality = quality,
                    approxDurationMs = durMs,
                    allowMuxedFallback = false
                  ) ?: InnerTubeParsers.selectBestAudioFormat(
                    formatsArray = sObj.optJSONArray("formats"),
                    videoId = videoId,
                    userAgent = ua,
                    quality = quality,
                    approxDurationMs = durMs,
                    allowMuxedFallback = true
                  )
                  if (picked != null && resolvedStream.compareAndSet(null, picked)) {
                    complete()
                    return@evaluateJavascript
                  }
                }
                if (status == "LOGIN_REQUIRED" || reason.contains("not a bot", ignoreCase = true)) {
                  if (triedEmbedFallback.compareAndSet(false, true)) {
                    view.loadUrl("https://www.youtube.com/embed/$videoId?autoplay=1&mute=1")
                  } else {
                    botCheckDetected.set(true)
                    complete()
                  }
                }
              }
            }
          }
        }

        wv.loadUrl("https://m.youtube.com/watch?v=$videoId")
      } catch (_: Throwable) {
        complete()
      }
    }

    try {
      latch.await(EXTRACT_TIMEOUT_MS, TimeUnit.MILLISECONDS)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    }

    mainHandler.post {
      webViewHolder.getAndSet(null)?.let { wv ->
        runCatching {
          wv.stopLoading()
          wv.destroy()
        }
      }
    }

    return resolvedStream.get() to botCheckDetected.get()
  }

  private fun parseAudioPlaybackUrl(
    rawUrl: String,
    videoId: String,
    userAgent: String,
    @Suppress("UNUSED_PARAMETER") quality: YouTubeAudioQuality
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

    val builder = uri.buildUpon().clearQuery()
    for (name in uri.queryParameterNames) {
      if (name == "range" || name == "rn" || name == "rbuf") continue
      for (value in uri.getQueryParameters(name)) {
        builder.appendQueryParameter(name, value)
      }
    }
    val cleanUrl = builder.build().toString()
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
      expiresAtMs = expiresAtMs
    )
  }
}
