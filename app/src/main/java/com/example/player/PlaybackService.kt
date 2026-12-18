package com.example.player

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.data.local.SettingsDataStore
import com.example.data.youtube.InnerTubeClient
import com.example.data.youtube.YouTubeStreamCache
import com.example.data.youtube.YouTubeStreamPrewarmer
import com.example.model.EqSettings
import com.example.model.NetworkTransportType
import com.example.model.YouTubeAudioQuality
import com.example.util.NetworkTransportMonitor
import com.example.voice.ArtCVoiceCoordinator
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private var exoPlayer: ExoPlayer? = null
  private val audioEnhancer = AudioEnhancerManager()
  private val stereoBalanceProcessor = StereoBalanceAudioProcessor()
  private var networkMonitor: NetworkTransportMonitor? = null
  @Volatile private var stopMusicOnCloseFromRecents: Boolean = true
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  private val audioManager by lazy {
    getSystemService(Context.AUDIO_SERVICE) as AudioManager
  }
  private val mainHandler = Handler(Looper.getMainLooper())
  private var audioFocusRequest: AudioFocusRequest? = null
  private var hasAudioFocus: Boolean = false
  private var resumeOnFocusGain: Boolean = false
  private var externalDuckApplied: Boolean = false
  private var preExternalDuckVolume: Float = 1.0f

  private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
    if (Looper.myLooper() == Looper.getMainLooper()) {
      handleAudioFocusChange(focusChange)
    } else {
      mainHandler.post { handleAudioFocusChange(focusChange) }
    }
  }

  override fun onCreate() {
    super.onCreate()
    InnerTubeClient.init(this)
    YouTubeStreamPrewarmer.init(this)

    val bitPerfectCoordinator = BitPerfectAudioCoordinator.getInstance(this).apply {
      initialize()
    }

    val renderersFactory = object : DefaultRenderersFactory(this) {
      override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
      ): AudioSink {
        val defaultSink = DefaultAudioSink.Builder(context)
          .setAudioProcessors(
            arrayOf(
              stereoBalanceProcessor,
              TeeAudioProcessor(SpectrumAudioSink),
              BitPerfectPcmPadProcessor(bitPerfectCoordinator)
            )
          )
          .setEnableFloatOutput(enableFloatOutput)
          .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
          .build()
        return BitPerfectAwareAudioSink(defaultSink, bitPerfectCoordinator)
      }
    }

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

    val settingsStore = SettingsDataStore(this)
    val monitor = NetworkTransportMonitor(this).also { networkMonitor = it }
    var latestYtQuality = YouTubeAudioQuality.AUTO_BEST

    val httpDataSourceFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(5_000)
      .setReadTimeoutMs(7_500)

    val upstreamFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
    val resolvingFactory = DataSource.Factory {
      val delegate = upstreamFactory.createDataSource()
      object : DataSource {
        override fun addTransferListener(transferListener: TransferListener) {
          delegate.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
          val uri = dataSpec.uri
          if (uri.scheme != "yt") {
            return delegate.open(dataSpec)
          }
          val videoId = YouTubeStreamCache.extractVideoIdFromYtUri(uri.toString())
            .ifBlank { uri.host.orEmpty().trim() }
          if (videoId.isBlank()) {
            throw IOException("Invalid YouTube track identifier")
          }

          YouTubeStreamPrewarmer.cancelPrebufferForActivePlay(videoId)
          val hint = YouTubeStreamCache.getTrackHint(videoId)

          val failedUrls = HashSet<String>()
          var lastError: Throwable? = null
          var failedMidStreamSignature: String? = null
          for (attempt in 0 until 4) {
            val activeQuality = latestYtQuality
            val resolved = InnerTubeClient.resolveAudioStreamBlocking(
              videoId = videoId,
              quality = activeQuality,
              excludedUrls = failedUrls,
              verifyPlayback = true,
              fallbackTitle = hint?.title.orEmpty(),
              fallbackArtist = hint?.artist.orEmpty()
            ) ?: break

            val resolvedSig = "${resolved.codecLabel}|${resolved.fileExtension}|${resolved.contentLength}"
            val compatibleWithHead = YouTubeStreamCache.ensureCacheStreamCompatibility(
              context = this@PlaybackService,
              videoId = videoId,
              quality = activeQuality,
              stream = resolved
            )
            val compatibleWithFailedSpan = failedMidStreamSignature == null || failedMidStreamSignature == resolvedSig
            if (dataSpec.position > 0L && (!compatibleWithHead || !compatibleWithFailedSpan)) {
              YouTubeStreamCache.evict(this@PlaybackService, videoId)
              InnerTubeClient.confirmWorkingStream(videoId, activeQuality, resolved)
              throw IOException("Stream format changed mid-stream; recovering")
            }

            val headers = HashMap<String, String>(resolved.headers)
            headers["User-Agent"] = resolved.userAgent
            val resolvedSpec = dataSpec.buildUpon()
              .setUri(Uri.parse(resolved.url))
              .setHttpRequestHeaders(headers)
              .build()
            try {
              val len = delegate.open(resolvedSpec)
              InnerTubeClient.confirmWorkingStream(videoId, activeQuality, resolved)
              YouTubeStreamPrewarmer.clearFailedPrefetch(videoId)
              YouTubeStreamCache.recordSessionHeadCodec(videoId, activeQuality, resolved)
              return len
            } catch (e: HttpDataSource.HttpDataSourceException) {
              runCatching { delegate.close() }
              lastError = e
              val retryableCode = (e as? HttpDataSource.InvalidResponseCodeException)?.responseCode
              val shouldRetry = retryableCode == null || retryableCode in setOf(401, 403, 404, 410, 416, 429)
              InnerTubeClient.reportStreamFailure(videoId, resolved, retryableCode)
              if (shouldRetry && attempt < 3) {
                failedUrls.add(resolved.url)
                if (dataSpec.position > 0L) {
                  if (failedMidStreamSignature == null) {
                    failedMidStreamSignature = resolvedSig
                  }
                  YouTubeStreamCache.evict(this@PlaybackService, videoId)
                }
                continue
              }
              throw e
            }
          }

          val fallbackMsg = InnerTubeClient.getLastFailureReason(videoId)
          if (lastError != null && fallbackMsg == null) {
            throw lastError
          }
          throw IOException(fallbackMsg ?: "Unable to load YouTube stream for $videoId", lastError)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
          delegate.read(buffer, offset, length)

        override fun getUri(): Uri? = delegate.uri

        override fun getResponseHeaders(): Map<String, List<String>> = delegate.responseHeaders

        override fun close() = delegate.close()
      }
    }

    val ytCacheFactory = YouTubeStreamCache.buildCacheDataSourceFactory(this, resolvingFactory)
    val routingFactory = DataSource.Factory {
      val cachedYt = ytCacheFactory.createDataSource()
      val directLocal = upstreamFactory.createDataSource()
      object : DataSource {
        private var activeSource: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
          cachedYt.addTransferListener(transferListener)
          directLocal.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
          val chosen = if (dataSpec.uri.scheme == "yt") cachedYt else directLocal
          activeSource = chosen
          return chosen.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
          activeSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

        override fun getUri(): Uri? = activeSource?.uri

        override fun getResponseHeaders(): Map<String, List<String>> =
          activeSource?.responseHeaders ?: emptyMap()

        override fun close() {
          activeSource?.close()
          activeSource = null
        }
      }
    }

    val fastStartLoadControl = DefaultLoadControl.Builder()
      .setBufferDurationsMs(
        /* minBufferMs = */ 10_000,
        /* maxBufferMs = */ 45_000,
        /* bufferForPlaybackMs = */ 100,
        /* bufferForPlaybackAfterRebufferMs = */ 500
      )
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()

    val player = ExoPlayer.Builder(this, renderersFactory)
      .setMediaSourceFactory(DefaultMediaSourceFactory(routingFactory))
      .setLoadControl(fastStartLoadControl)
      .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false)
      .setHandleAudioBecomingNoisy(true)
      .setWakeMode(C.WAKE_MODE_LOCAL)
      .build()

    var latestEqSettings = EqSettings()
    var hasAttachedEnhancer = false

    serviceScope.launch {
      combine(
        settingsStore.appSettingsFlow
          .map { it.ytWifiAudioQuality to it.ytMobileAudioQuality }
          .distinctUntilChanged(),
        monitor.transportType
      ) { (wifiQuality, mobileQuality), transport ->
        when (transport) {
          NetworkTransportType.WIFI_UNMETERED -> wifiQuality
          NetworkTransportType.MOBILE_METERED -> mobileQuality
          NetworkTransportType.OFFLINE -> wifiQuality
        }
      }
        .distinctUntilChanged()
        .collect { quality ->
          latestYtQuality = quality
          YouTubeStreamPrewarmer.setQuality(quality)
          YouTubeStreamCache.setActiveQuality(quality)
        }
    }

    serviceScope.launch {
      settingsStore.appSettingsFlow
        .map { it.songCacheLimitMb }
        .distinctUntilChanged()
        .collect { limitMb ->
          YouTubeStreamCache.setCacheLimitMb(limitMb)
        }
    }

    serviceScope.launch {
      settingsStore.appSettingsFlow
        .map { it.stopMusicOnCloseFromRecents }
        .distinctUntilChanged()
        .collect { stopOnRemove ->
          stopMusicOnCloseFromRecents = stopOnRemove
        }
    }

    fun attachEnhancerIfNeeded(sessionId: Int = player.audioSessionId) {
      if (sessionId == 0) return
      hasAttachedEnhancer = true
      audioEnhancer.attachToAudioSession(sessionId, latestEqSettings)
    }

    serviceScope.launch {
      settingsStore.appSettingsFlow
        .map { it.bitPerfectUsbEnabled }
        .distinctUntilChanged()
        .collect { enabled ->
          bitPerfectCoordinator.setPreferenceEnabled(enabled)
        }
    }

    serviceScope.launch {
      combine(
        settingsStore.appSettingsFlow.map { it.skipSilenceEnabled }.distinctUntilChanged(),
        bitPerfectCoordinator.status.map { it.isBitPerfectActive }.distinctUntilChanged()
      ) { skipSilence, bitPerfectActive ->
        skipSilence && !bitPerfectActive
      }
        .distinctUntilChanged()
        .collect { effectiveSkipSilence ->
          player.skipSilenceEnabled = effectiveSkipSilence
        }
    }

    serviceScope.launch {
      bitPerfectCoordinator.status
        .map { it.isBitPerfectActive }
        .distinctUntilChanged()
        .collect { active ->
          audioEnhancer.setBitPerfectBypass(active)
          stereoBalanceProcessor.setBypass(active)
        }
    }

    bitPerfectCoordinator.setOnRebindRequiredListener {
      mainHandler.post {
        val activePlayer = exoPlayer ?: return@post
        if (activePlayer.mediaItemCount > 0 && activePlayer.playbackState != Player.STATE_IDLE) {
          val wasPlaying = activePlayer.playWhenReady
          val currentIdx = activePlayer.currentMediaItemIndex
          val currentPos = activePlayer.currentPosition.coerceAtLeast(0L)
          activePlayer.stop()
          if (currentIdx != C.INDEX_UNSET) {
            activePlayer.seekTo(currentIdx, currentPos)
          } else {
            activePlayer.seekTo(currentPos)
          }
          activePlayer.prepare()
          if (wasPlaying) {
            activePlayer.play()
          }
        }
      }
    }

    serviceScope.launch {
      settingsStore.appSettingsFlow
        .map { it.eq }
        .distinctUntilChanged()
        .collect { eq ->
          latestEqSettings = eq
          stereoBalanceProcessor.setBalance(eq.stereoBalance)
          if (hasAttachedEnhancer || player.playWhenReady || player.isPlaying) {
            attachEnhancerIfNeeded()
          }
        }
    }

    player.addListener(object : Player.Listener {
      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (hasAttachedEnhancer || player.playWhenReady || player.isPlaying) {
          attachEnhancerIfNeeded(audioSessionId)
        }
      }

      override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        if (playWhenReady) {
          attachEnhancerIfNeeded()
          if (!hasAudioFocus && !requestAudioFocus()) {
            player.pause()
          }
        } else if (!resumeOnFocusGain) {
          abandonAudioFocus()
        }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) {
          SpectrumAudioSink.reset()
        } else {
          attachEnhancerIfNeeded()
          if (!hasAudioFocus) {
            requestAudioFocus()
          }
        }
      }
    })

    exoPlayer = player

    val openAppIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    val sessionActivityPendingIntent = PendingIntent.getActivity(
      this,
      0,
      openAppIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    mediaSession = MediaSession.Builder(this, player)
      .setSessionActivity(sessionActivityPendingIntent)
      .build()

    setMediaNotificationProvider(
      DefaultMediaNotificationProvider.Builder(this).build()
    )
  }

  private fun requestAudioFocus(): Boolean {
    if (hasAudioFocus) return true
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val platformAttrs = android.media.AudioAttributes.Builder()
        .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
      val request = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(platformAttrs)
        .setAcceptsDelayedFocusGain(true)
        .setWillPauseWhenDucked(false)
        .setOnAudioFocusChangeListener(focusChangeListener, mainHandler)
        .build()
        .also { audioFocusRequest = it }
      audioManager.requestAudioFocus(request)
    } else {
      @Suppress("DEPRECATION")
      audioManager.requestAudioFocus(
        focusChangeListener,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN
      )
    }

    return when (result) {
      AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
        hasAudioFocus = true
        resumeOnFocusGain = false
        true
      }
      AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
        hasAudioFocus = false
        resumeOnFocusGain = true
        false
      }
      else -> {
        hasAudioFocus = false
        resumeOnFocusGain = false
        false
      }
    }
  }

  private fun abandonAudioFocus() {
    hasAudioFocus = false
    resumeOnFocusGain = false
    if (externalDuckApplied) {
      externalDuckApplied = false
      exoPlayer?.volume = preExternalDuckVolume
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
    } else {
      @Suppress("DEPRECATION")
      audioManager.abandonAudioFocus(focusChangeListener)
    }
  }

  private fun handleAudioFocusChange(focusChange: Int) {
    val player = exoPlayer ?: return
    when (focusChange) {
      AudioManager.AUDIOFOCUS_GAIN -> {
        hasAudioFocus = true
        if (externalDuckApplied) {
          externalDuckApplied = false
          player.volume = preExternalDuckVolume
        }
        if (resumeOnFocusGain) {
          resumeOnFocusGain = false
          player.play()
        }
      }
      AudioManager.AUDIOFOCUS_LOSS -> {
        hasAudioFocus = false
        resumeOnFocusGain = false
        if (externalDuckApplied) {
          externalDuckApplied = false
          player.volume = preExternalDuckVolume
        }
        player.pause()
        abandonAudioFocus()
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
        if (ArtCVoiceCoordinator.isInternalRecognitionActive()) {
          return
        }
        hasAudioFocus = false
        resumeOnFocusGain = player.playWhenReady
        player.pause()
      }
      AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
        if (ArtCVoiceCoordinator.isInternalRecognitionActive()) {
          return
        }
        if (!externalDuckApplied) {
          preExternalDuckVolume = player.volume
          externalDuckApplied = true
          player.volume = (preExternalDuckVolume * 0.25f).coerceAtLeast(0.05f)
        }
      }
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (stopMusicOnCloseFromRecents) {
      runCatching {
        player?.pause()
        player?.stop()
      }
      abandonAudioFocus()
      stopSelf()
      return
    }
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    BitPerfectAudioCoordinator.getInstance(this).setOnRebindRequiredListener(null)
    networkMonitor?.unregister()
    networkMonitor = null
    abandonAudioFocus()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    exoPlayer = null
    audioEnhancer.release()
    SpectrumAudioSink.reset()
    serviceScope.cancel()
    super.onDestroy()
  }
}
