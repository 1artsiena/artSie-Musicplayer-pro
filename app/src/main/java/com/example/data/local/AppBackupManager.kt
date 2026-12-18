package com.example.data.local

import com.example.model.AppSettings
import com.example.model.ClassicLineEffect
import com.example.model.CoverAnimStyle
import com.example.model.EqSettings
import com.example.model.FastScrollMode
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsFontOption
import com.example.model.LyricsSettings
import com.example.model.NowPlayingLayout
import com.example.model.Playlist
import com.example.model.ReplayGainMode
import com.example.model.ThemeConfig
import com.example.model.VinylAppearance
import com.example.model.VoiceDuckingBehavior
import com.example.model.VoiceTalkBackPreset
import com.example.model.YouTubeAudioQuality
import org.json.JSONArray
import org.json.JSONObject

data class AppBackupBundle(
  val version: Int = CURRENT_VERSION,
  val exportedAtMs: Long = System.currentTimeMillis(),
  val settings: AppSettings,
  val themeConfig: ThemeConfig,
  val playlists: List<Playlist>,
  val favorites: Set<String>,
  val lyricsOffsetsMs: Map<String, Long>,
  val replayStats: ReplayStatsSnapshot
) {
  companion object {
    const val CURRENT_VERSION = 1
  }
}

object AppBackupManager {

  fun encodeBackupJson(bundle: AppBackupBundle): String {
    val root = JSONObject()
    root.put("app", "artSie Music pro")
    root.put("version", bundle.version)
    root.put("exportedAtMs", bundle.exportedAtMs)
    root.put("settings", encodeSettings(bundle.settings))
    root.put("theme", encodeTheme(bundle.themeConfig))
    root.put("favorites", JSONArray().apply {
      bundle.favorites.forEach { put(it) }
    })
    root.put("playlists", JSONArray().apply {
      bundle.playlists.forEach { pl ->
        put(
          JSONObject().apply {
            put("id", pl.id)
            put("name", pl.name)
            put("createdAt", pl.createdAt)
            put("trackSignatures", JSONArray().apply {
              pl.trackSignatures.forEach { put(it) }
            })
          }
        )
      }
    })
    root.put("lyricsOffsets", JSONObject().apply {
      bundle.lyricsOffsetsMs.forEach { (sig, offset) -> put(sig, offset) }
    })
    root.put("replayStats", ReplayStatsStore.encodeSnapshotToJson(bundle.replayStats))
    return root.toString(2)
  }

  fun decodeBackupJson(rawJson: String): Result<AppBackupBundle> = runCatching {
    val root = JSONObject(rawJson)
    val version = root.optInt("version", 0)
    require(version in 1..AppBackupBundle.CURRENT_VERSION) {
      "Unsupported backup format version"
    }
    val settings = decodeSettings(root.optJSONObject("settings"))
    val theme = decodeTheme(root.optJSONObject("theme"))

    val favArr = root.optJSONArray("favorites") ?: JSONArray()
    val favorites = LinkedHashSet<String>(favArr.length())
    for (i in 0 until favArr.length()) {
      val sig = favArr.optString(i, "").trim()
      if (sig.isNotEmpty()) favorites.add(sig)
    }

    val plArr = root.optJSONArray("playlists") ?: JSONArray()
    val playlists = ArrayList<Playlist>(plArr.length())
    for (i in 0 until plArr.length()) {
      val obj = plArr.optJSONObject(i) ?: continue
      val id = obj.optString("id", "").trim().ifBlank { "pl_${System.currentTimeMillis()}_$i" }
      val name = obj.optString("name", "").trim()
      if (name.isEmpty()) continue
      val sigArr = obj.optJSONArray("trackSignatures") ?: JSONArray()
      val sigs = ArrayList<String>(sigArr.length())
      for (j in 0 until sigArr.length()) {
        val s = sigArr.optString(j, "").trim()
        if (s.isNotEmpty()) sigs.add(s)
      }
      playlists.add(
        Playlist(
          id = id,
          name = name,
          trackSignatures = sigs,
          createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
      )
    }

    val offsetsObj = root.optJSONObject("lyricsOffsets") ?: JSONObject()
    val offsets = LinkedHashMap<String, Long>(offsetsObj.length())
    val keys = offsetsObj.keys()
    while (keys.hasNext()) {
      val key = keys.next()
      if (key.isNotBlank()) {
        offsets[key] = offsetsObj.optLong(key, 0L)
      }
    }

    val replayStats = ReplayStatsStore.decodeSnapshotFromJson(root.optJSONObject("replayStats"))

    AppBackupBundle(
      version = version,
      exportedAtMs = root.optLong("exportedAtMs", System.currentTimeMillis()),
      settings = settings,
      themeConfig = theme,
      playlists = playlists,
      favorites = favorites,
      lyricsOffsetsMs = offsets,
      replayStats = replayStats
    )
  }

  private fun encodeTheme(t: ThemeConfig): JSONObject = JSONObject().apply {
    put("name", t.name)
    put("bgHex", t.bgHex)
    put("cardHex", t.cardHex)
    put("textHex", t.textHex)
    put("accentHex", t.accentHex)
    put("tealHex", t.tealHex)
    put("useCoverBg", t.useCoverBg)
    put("showBgInLandscape", t.showBgInLandscape)
    put("bgBlurDp", t.bgBlurDp.toDouble())
    put("bgDimAlpha", t.bgDimAlpha.toDouble())
  }

  private fun decodeTheme(obj: JSONObject?): ThemeConfig {
    val d = ThemeConfig()
    if (obj == null) return d
    return d.copy(
      name = obj.optString("name", d.name),
      bgHex = obj.optLong("bgHex", d.bgHex),
      cardHex = obj.optLong("cardHex", d.cardHex),
      textHex = obj.optLong("textHex", d.textHex),
      accentHex = obj.optLong("accentHex", d.accentHex),
      tealHex = obj.optLong("tealHex", d.tealHex),
      useCoverBg = obj.optBoolean("useCoverBg", d.useCoverBg),
      showBgInLandscape = obj.optBoolean("showBgInLandscape", d.showBgInLandscape),
      bgBlurDp = obj.optDouble("bgBlurDp", d.bgBlurDp.toDouble()).toFloat(),
      bgDimAlpha = obj.optDouble("bgDimAlpha", d.bgDimAlpha.toDouble()).toFloat()
    )
  }

  private fun encodeSettings(s: AppSettings): JSONObject = JSONObject().apply {
    put("appModeOnlineEnabled", s.appModeOnlineEnabled)
    put("crossfade", s.crossfade)
    put("crossfadeDurationSec", s.crossfadeDurationSec.toDouble())
    put("playPauseFadeMs", s.playPauseFadeMs)
    put("skipSilenceEnabled", s.skipSilenceEnabled)
    put("sleepTimerFadeOut", s.sleepTimerFadeOut)
    put("loudnessNormalizationEnabled", s.loudnessNormalizationEnabled)
    put("replayGainMode", s.replayGainMode.name)
    put("playResetsShuffle", s.playResetsShuffle)
    put("continueToNextAlbum", s.continueToNextAlbum)
    put("dontRepeatInSession", s.dontRepeatInSession)
    put("playbackSpeed", s.playbackSpeed.toDouble())
    put("bitPerfectUsbEnabled", s.bitPerfectUsbEnabled)

    put("eq", JSONObject().apply {
      put("bassDb", s.eq.bassDb.toDouble())
      put("midDb", s.eq.midDb.toDouble())
      put("trebleDb", s.eq.trebleDb.toDouble())
      put("bandLevelsMb", JSONArray().apply { s.eq.bandLevelsMb.forEach { put(it) } })
      put("eqPresetName", s.eq.eqPresetName)
      put("studioClarityEnabled", s.eq.studioClarityEnabled)
      put("bassBoostStrength", s.eq.bassBoostStrength)
      put("loudnessGainMb", s.eq.loudnessGainMb)
      put("stereoBalance", s.eq.stereoBalance.toDouble())
      put("spatialAudioEnabled", s.eq.spatialAudioEnabled)
      put("spatialAudioStrength", s.eq.spatialAudioStrength)
    })

    put("lyrics", JSONObject().apply {
      put("style", s.lyrics.style.name)
      put("font", s.lyrics.font.name)
      put("textSizeSp", s.lyrics.textSizeSp.toDouble())
      put("v1ColorHex", s.lyrics.v1ColorHex)
      put("v2ColorHex", s.lyrics.v2ColorHex)
      put("duetColorHex", s.lyrics.duetColorHex)
      put("baseColorHex", s.lyrics.baseColorHex)
      put("strokeEnabled", s.lyrics.strokeEnabled)
      put("strokeWidthPx", s.lyrics.strokeWidthPx.toDouble())
      put("baseStrokeColorHex", s.lyrics.baseStrokeColorHex)
      put("highlightStrokeColorHex", s.lyrics.highlightStrokeColorHex)
      put("shadowEnabled", s.lyrics.shadowEnabled)
      put("shadowColorHex", s.lyrics.shadowColorHex)
      put("shadowBlurDp", s.lyrics.shadowBlurDp.toDouble())
      put("shadowOpacity", s.lyrics.shadowOpacity.toDouble())
      put("shadowOffsetYDp", s.lyrics.shadowOffsetYDp.toDouble())
      put("classicEffect", s.lyrics.classicEffect.name)
      put("classicHighlightColorHex", s.lyrics.classicHighlightColorHex)
      put("classicInactiveColorHex", s.lyrics.classicInactiveColorHex)
      put("classicInactiveOpacity", s.lyrics.classicInactiveOpacity.toDouble())
      put("classicCenterAlign", s.lyrics.classicCenterAlign)
      put("kineticAllCaps", s.lyrics.kineticAllCaps)
      put("kineticTextColorHex", s.lyrics.kineticTextColorHex)
      put("kineticGlowColorHex", s.lyrics.kineticGlowColorHex)
      put("kineticGlowIntensity", s.lyrics.kineticGlowIntensity.toDouble())
      put("kineticSpotlightClearScale", s.lyrics.kineticSpotlightClearScale.toDouble())
      put("kineticSmallSizeSp", s.lyrics.kineticSmallSizeSp.toDouble())
      put("kineticMediumScale", s.lyrics.kineticMediumScale.toDouble())
      put("kineticLargeScale", s.lyrics.kineticLargeScale.toDouble())
      put("kineticStrokeEnabled", s.lyrics.kineticStrokeEnabled)
    })

    put("coverAnim", s.coverAnim.name)
    put("coverAnimSpeed", s.coverAnimSpeed.toDouble())
    put("coverBeatBounce", s.coverBeatBounce)
    put("coverBounceIntensity", s.coverBounceIntensity.toDouble())
    put("coverDiscSizePercent", s.coverDiscSizePercent.toDouble())
    put("nowPlayingLayout", s.nowPlayingLayout.name)
    put("vinylAppearance", s.vinylAppearance.name)
    put("spinCoverArt", s.spinCoverArt)
    put("cornerRadiusDp", s.cornerRadiusDp.toDouble())
    put("autoSyncOnStart", s.autoSyncOnStart)
    put("pruneDeletedOnSync", s.pruneDeletedOnSync)
    put("mediaStoreAutoScanEnabled", s.mediaStoreAutoScanEnabled)
    put("ignoreShortAudioSec", s.ignoreShortAudioSec)
    put("filterNonMusicAudio", s.filterNonMusicAudio)
    put("skipNomediaFolders", s.skipNomediaFolders)
    put("libraryFastScrollMode", s.libraryFastScrollMode.name)
    put("talkBackEnabled", s.talkBackEnabled)
    put("talkBackAnnounceTracks", s.talkBackAnnounceTracks)
    put("talkBackVolume", s.talkBackVolume.toDouble())
    put("talkBackPreset", s.talkBackPreset.name)
    put("talkBackVoiceName", s.talkBackVoiceName)
    put("talkBackPitch", s.talkBackPitch.toDouble())
    put("talkBackSpeed", s.talkBackSpeed.toDouble())
    put("talkBackDuckingBehavior", s.talkBackDuckingBehavior.name)
    put("talkBackDuckLevel", s.talkBackDuckLevel.toDouble())
    put("ytAudioQuality", s.ytAudioQuality.name)
    put("ytWifiAudioQuality", s.ytWifiAudioQuality.name)
    put("ytMobileAudioQuality", s.ytMobileAudioQuality.name)
    put("downloadQuality", s.downloadQuality.name)
    put("downloadOverWifiOnly", s.downloadOverWifiOnly)
    put("ytRadioAutoQueue", s.ytRadioAutoQueue)
    put("hideVideosFromHome", s.hideVideosFromHome)
    put("squareVideoThumbnails", s.squareVideoThumbnails)
    put("highPerformanceMode", s.highPerformanceMode)
    put("songCacheLimitMb", s.songCacheLimitMb)
    put("showCachedSongsFolder", s.showCachedSongsFolder)
    put("stopMusicOnCloseFromRecents", s.stopMusicOnCloseFromRecents)
    put("hideStatusBarInPlayer", s.hideStatusBarInPlayer)
    put("showQueueHistory", s.showQueueHistory)
    put("hideSongStatus", s.hideSongStatus)
    put("showStatsForNerds", s.showStatsForNerds)
    put("appLanguageCode", s.appLanguageCode)
  }

  private fun decodeSettings(obj: JSONObject?): AppSettings {
    val d = AppSettings()
    if (obj == null) return d
    val eqObj = obj.optJSONObject("eq")
    val eq = if (eqObj == null) {
      d.eq
    } else {
      val bandArr = eqObj.optJSONArray("bandLevelsMb") ?: JSONArray()
      val bands = List(bandArr.length()) { idx -> bandArr.optInt(idx, 0) }
      EqSettings(
        bassDb = eqObj.optDouble("bassDb", d.eq.bassDb.toDouble()).toFloat(),
        midDb = eqObj.optDouble("midDb", d.eq.midDb.toDouble()).toFloat(),
        trebleDb = eqObj.optDouble("trebleDb", d.eq.trebleDb.toDouble()).toFloat(),
        bandLevelsMb = bands,
        eqPresetName = eqObj.optString("eqPresetName", d.eq.eqPresetName),
        studioClarityEnabled = eqObj.optBoolean("studioClarityEnabled", d.eq.studioClarityEnabled),
        bassBoostStrength = eqObj.optInt("bassBoostStrength", d.eq.bassBoostStrength).coerceIn(0, 1000),
        loudnessGainMb = eqObj.optInt("loudnessGainMb", d.eq.loudnessGainMb).coerceIn(0, 1200),
        stereoBalance = eqObj.optDouble("stereoBalance", d.eq.stereoBalance.toDouble()).toFloat().coerceIn(-1f, 1f),
        spatialAudioEnabled = eqObj.optBoolean("spatialAudioEnabled", d.eq.spatialAudioEnabled),
        spatialAudioStrength = eqObj.optInt("spatialAudioStrength", d.eq.spatialAudioStrength).coerceIn(0, 1000)
      )
    }

    val lyrObj = obj.optJSONObject("lyrics")
    val lyrics = if (lyrObj == null) {
      d.lyrics
    } else {
      LyricsSettings(
        style = safeEnum(lyrObj.optString("style"), d.lyrics.style),
        font = safeEnum(lyrObj.optString("font"), d.lyrics.font),
        textSizeSp = lyrObj.optDouble("textSizeSp", d.lyrics.textSizeSp.toDouble()).toFloat().coerceIn(14f, 60f),
        v1ColorHex = lyrObj.optLong("v1ColorHex", d.lyrics.v1ColorHex),
        v2ColorHex = lyrObj.optLong("v2ColorHex", d.lyrics.v2ColorHex),
        duetColorHex = lyrObj.optLong("duetColorHex", d.lyrics.duetColorHex),
        baseColorHex = lyrObj.optLong("baseColorHex", d.lyrics.baseColorHex),
        strokeEnabled = lyrObj.optBoolean("strokeEnabled", d.lyrics.strokeEnabled),
        strokeWidthPx = lyrObj.optDouble("strokeWidthPx", d.lyrics.strokeWidthPx.toDouble()).toFloat().coerceIn(1f, 12f),
        baseStrokeColorHex = lyrObj.optLong("baseStrokeColorHex", d.lyrics.baseStrokeColorHex),
        highlightStrokeColorHex = lyrObj.optLong("highlightStrokeColorHex", d.lyrics.highlightStrokeColorHex),
        shadowEnabled = lyrObj.optBoolean("shadowEnabled", d.lyrics.shadowEnabled),
        shadowColorHex = lyrObj.optLong("shadowColorHex", d.lyrics.shadowColorHex),
        shadowBlurDp = lyrObj.optDouble("shadowBlurDp", d.lyrics.shadowBlurDp.toDouble()).toFloat(),
        shadowOpacity = lyrObj.optDouble("shadowOpacity", d.lyrics.shadowOpacity.toDouble()).toFloat(),
        shadowOffsetYDp = lyrObj.optDouble("shadowOffsetYDp", d.lyrics.shadowOffsetYDp.toDouble()).toFloat(),
        classicEffect = safeEnum(lyrObj.optString("classicEffect"), d.lyrics.classicEffect),
        classicHighlightColorHex = lyrObj.optLong("classicHighlightColorHex", d.lyrics.classicHighlightColorHex),
        classicInactiveColorHex = lyrObj.optLong("classicInactiveColorHex", d.lyrics.classicInactiveColorHex),
        classicInactiveOpacity = lyrObj.optDouble("classicInactiveOpacity", d.lyrics.classicInactiveOpacity.toDouble()).toFloat().coerceIn(0.15f, 0.80f),
        classicCenterAlign = lyrObj.optBoolean("classicCenterAlign", d.lyrics.classicCenterAlign),
        kineticAllCaps = lyrObj.optBoolean("kineticAllCaps", d.lyrics.kineticAllCaps),
        kineticTextColorHex = lyrObj.optLong("kineticTextColorHex", d.lyrics.kineticTextColorHex),
        kineticGlowColorHex = lyrObj.optLong("kineticGlowColorHex", d.lyrics.kineticGlowColorHex),
        kineticGlowIntensity = lyrObj.optDouble("kineticGlowIntensity", d.lyrics.kineticGlowIntensity.toDouble()).toFloat().coerceIn(0f, 1f),
        kineticSpotlightClearScale = lyrObj.optDouble("kineticSpotlightClearScale", d.lyrics.kineticSpotlightClearScale.toDouble()).toFloat().coerceIn(0.35f, 1.85f),
        kineticSmallSizeSp = lyrObj.optDouble("kineticSmallSizeSp", d.lyrics.kineticSmallSizeSp.toDouble()).toFloat().coerceIn(12f, 26f),
        kineticMediumScale = lyrObj.optDouble("kineticMediumScale", d.lyrics.kineticMediumScale.toDouble()).toFloat().coerceIn(1.3f, 2.8f),
        kineticLargeScale = lyrObj.optDouble("kineticLargeScale", d.lyrics.kineticLargeScale.toDouble()).toFloat().coerceIn(2.0f, 4.2f),
        kineticStrokeEnabled = lyrObj.optBoolean("kineticStrokeEnabled", d.lyrics.kineticStrokeEnabled)
      )
    }

    val crossfadeSec = obj.optDouble("crossfadeDurationSec", d.crossfadeDurationSec.toDouble()).toFloat().coerceIn(0f, 12f)
    val shortSec = obj.optInt("ignoreShortAudioSec", d.ignoreShortAudioSec).coerceIn(0, 60)

    return d.copy(
      appModeOnlineEnabled = obj.optBoolean("appModeOnlineEnabled", d.appModeOnlineEnabled),
      crossfade = crossfadeSec > 0.05f,
      crossfadeDurationSec = crossfadeSec,
      playPauseFadeMs = obj.optInt("playPauseFadeMs", d.playPauseFadeMs).coerceIn(0, 1500),
      skipSilenceEnabled = obj.optBoolean("skipSilenceEnabled", d.skipSilenceEnabled),
      sleepTimerFadeOut = obj.optBoolean("sleepTimerFadeOut", d.sleepTimerFadeOut),
      loudnessNormalizationEnabled = obj.optBoolean("loudnessNormalizationEnabled", d.loudnessNormalizationEnabled),
      replayGainMode = safeEnum(obj.optString("replayGainMode"), d.replayGainMode),
      playResetsShuffle = obj.optBoolean("playResetsShuffle", d.playResetsShuffle),
      continueToNextAlbum = obj.optBoolean("continueToNextAlbum", d.continueToNextAlbum),
      dontRepeatInSession = obj.optBoolean("dontRepeatInSession", d.dontRepeatInSession),
      playbackSpeed = obj.optDouble("playbackSpeed", d.playbackSpeed.toDouble()).toFloat().coerceIn(0.5f, 2.0f),
      bitPerfectUsbEnabled = obj.optBoolean("bitPerfectUsbEnabled", d.bitPerfectUsbEnabled),
      eq = eq,
      lyrics = lyrics,
      coverAnim = safeEnum(obj.optString("coverAnim"), d.coverAnim),
      coverAnimSpeed = obj.optDouble("coverAnimSpeed", d.coverAnimSpeed.toDouble()).toFloat(),
      coverBeatBounce = obj.optBoolean("coverBeatBounce", d.coverBeatBounce),
      coverBounceIntensity = obj.optDouble("coverBounceIntensity", d.coverBounceIntensity.toDouble()).toFloat(),
      coverDiscSizePercent = obj.optDouble("coverDiscSizePercent", d.coverDiscSizePercent.toDouble()).toFloat(),
      nowPlayingLayout = safeEnum(obj.optString("nowPlayingLayout"), d.nowPlayingLayout),
      vinylAppearance = safeEnum(obj.optString("vinylAppearance"), d.vinylAppearance),
      spinCoverArt = obj.optBoolean("spinCoverArt", d.spinCoverArt),
      cornerRadiusDp = obj.optDouble("cornerRadiusDp", d.cornerRadiusDp.toDouble()).toFloat(),
      autoSyncOnStart = obj.optBoolean("autoSyncOnStart", d.autoSyncOnStart),
      pruneDeletedOnSync = obj.optBoolean("pruneDeletedOnSync", d.pruneDeletedOnSync),
      mediaStoreAutoScanEnabled = obj.optBoolean("mediaStoreAutoScanEnabled", d.mediaStoreAutoScanEnabled),
      skipShortClipsUnder15s = shortSec > 0,
      ignoreShortAudioSec = shortSec,
      filterNonMusicAudio = obj.optBoolean("filterNonMusicAudio", d.filterNonMusicAudio),
      skipNomediaFolders = obj.optBoolean("skipNomediaFolders", d.skipNomediaFolders),
      libraryFastScrollMode = safeEnum(obj.optString("libraryFastScrollMode"), d.libraryFastScrollMode),
      talkBackEnabled = obj.optBoolean("talkBackEnabled", d.talkBackEnabled),
      talkBackAnnounceTracks = obj.optBoolean("talkBackAnnounceTracks", d.talkBackAnnounceTracks),
      talkBackVolume = obj.optDouble("talkBackVolume", d.talkBackVolume.toDouble()).toFloat(),
      talkBackPreset = safeEnum(obj.optString("talkBackPreset"), d.talkBackPreset),
      talkBackVoiceName = obj.optString("talkBackVoiceName", d.talkBackVoiceName),
      talkBackPitch = obj.optDouble("talkBackPitch", d.talkBackPitch.toDouble()).toFloat(),
      talkBackSpeed = obj.optDouble("talkBackSpeed", d.talkBackSpeed.toDouble()).toFloat(),
      talkBackDuckingBehavior = safeEnum(obj.optString("talkBackDuckingBehavior"), d.talkBackDuckingBehavior),
      talkBackDuckLevel = obj.optDouble("talkBackDuckLevel", d.talkBackDuckLevel.toDouble()).toFloat(),
      ytAudioQuality = safeEnum(obj.optString("ytAudioQuality"), d.ytAudioQuality),
      ytWifiAudioQuality = safeEnum(obj.optString("ytWifiAudioQuality"), d.ytWifiAudioQuality),
      ytMobileAudioQuality = safeEnum(obj.optString("ytMobileAudioQuality"), d.ytMobileAudioQuality),
      downloadQuality = safeEnum(obj.optString("downloadQuality"), d.downloadQuality),
      downloadOverWifiOnly = obj.optBoolean("downloadOverWifiOnly", d.downloadOverWifiOnly),
      ytRadioAutoQueue = obj.optBoolean("ytRadioAutoQueue", d.ytRadioAutoQueue),
      hideVideosFromHome = obj.optBoolean("hideVideosFromHome", d.hideVideosFromHome),
      squareVideoThumbnails = obj.optBoolean("squareVideoThumbnails", d.squareVideoThumbnails),
      highPerformanceMode = obj.optBoolean("highPerformanceMode", d.highPerformanceMode),
      songCacheLimitMb = obj.optInt("songCacheLimitMb", d.songCacheLimitMb).coerceIn(128, 2048),
      showCachedSongsFolder = obj.optBoolean("showCachedSongsFolder", d.showCachedSongsFolder),
      stopMusicOnCloseFromRecents = obj.optBoolean("stopMusicOnCloseFromRecents", d.stopMusicOnCloseFromRecents),
      hideStatusBarInPlayer = obj.optBoolean("hideStatusBarInPlayer", d.hideStatusBarInPlayer),
      showQueueHistory = obj.optBoolean("showQueueHistory", d.showQueueHistory),
      hideSongStatus = obj.optBoolean("hideSongStatus", d.hideSongStatus),
      showStatsForNerds = obj.optBoolean("showStatsForNerds", d.showStatsForNerds),
      appLanguageCode = obj.optString("appLanguageCode", d.appLanguageCode)
    )
  }

  private inline fun <reified T : Enum<T>> safeEnum(name: String?, fallback: T): T {
    if (name.isNullOrBlank()) return fallback
    return runCatching { enumValueOf<T>(name) }.getOrDefault(fallback)
  }
}
