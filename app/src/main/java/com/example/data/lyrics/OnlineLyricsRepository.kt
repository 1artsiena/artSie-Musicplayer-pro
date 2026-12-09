package com.example.data.lyrics

import android.content.Context
import com.example.data.youtube.InnerTubeClient
import com.example.model.Track
import com.example.model.youTubeVideoId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class OnlineLyricsRepository private constructor(context: Context) {

  private val cacheDir = File(context.applicationContext.filesDir, "online_lyrics").apply { mkdirs() }
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val inFlightTrackJobs = ConcurrentHashMap<String, Job>()
  private val diskLock = Any()
  private var prefetchJob: Job? = null

  private val _states = MutableStateFlow<Map<String, TrackOnlineLyricsState>>(emptyMap())
  val states: StateFlow<Map<String, TrackOnlineLyricsState>> = _states.asStateFlow()

  companion object {
    @Volatile private var instance: OnlineLyricsRepository? = null

    private val YOULY_PLUS_HOSTS = listOf(
      "https://lyricsplus.prjktla.my.id",
      "https://lyricsplus.prjktla.workers.dev",
      "https://lyricsplus.binimum.org",
      "https://lyricsplus-seven.vercel.app"
    )
    private const val BETTER_LYRICS_ENDPOINT = "https://lyrics-api.boidu.dev/getLyrics"
    private const val LRCLIB_BASE = "https://lrclib.net/api"
    private const val SIMPMUSIC_BASE = "https://api-lyrics.simpmusic.org/v1"
    private const val NETEASE_SEARCH_URL = "https://music.163.com/api/search/get/web"
    private const val NETEASE_LYRIC_URL = "https://music.163.com/api/song/lyric"
    private const val APP_USER_AGENT = "MusicPlayerPro/1.0 (https://github.com/example/musicplayerpro)"
    private const val BROWSER_USER_AGENT =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/133.0.0.0 Safari/537.36"

    fun getInstance(context: Context): OnlineLyricsRepository {
      return instance ?: synchronized(this) {
        instance ?: OnlineLyricsRepository(context.applicationContext).also { instance = it }
      }
    }
  }

  fun getStateSnapshot(trackSignature: String): TrackOnlineLyricsState? = _states.value[trackSignature]

  fun ensureAutoLyrics(track: Track, forceRefresh: Boolean = false) {
    val sig = track.signature
    if (sig.isBlank()) return
    if (!forceRefresh) {
      val mem = _states.value[sig]
      if (mem != null && (mem.activeLyrics != null || (!mem.isAutoSearching && mem.entries.isNotEmpty()))) {
        return
      }
      val disk = readFromDiskCache(sig)
      if (disk != null) {
        updateTrackState(sig) { disk }
        if (disk.activeLyrics != null) return
      }
      if (inFlightTrackJobs[sig]?.isActive == true) return
    } else {
      inFlightTrackJobs.remove(sig)?.cancel()
    }

    val job = scope.launch {
      try {
        runAutoRace(track, forceRefresh)
      } finally {
        inFlightTrackJobs.remove(sig)
      }
    }
    inFlightTrackJobs[sig] = job
  }

  fun prefetchForQueue(
    currentTrack: Track?,
    upNextTracks: List<Track>,
    hasLocalLyricsFor: (Track) -> Boolean
  ) {
    if (currentTrack != null && !hasLocalLyricsFor(currentTrack)) {
      ensureAutoLyrics(currentTrack)
    }
    val nextTargets = upNextTracks
      .asSequence()
      .filter { !hasLocalLyricsFor(it) }
      .take(2)
      .toList()
    prefetchJob?.cancel()
    if (nextTargets.isEmpty()) return

    prefetchJob = scope.launch {
      for (nextTrack in nextTargets) {
        val sig = nextTrack.signature
        val mem = _states.value[sig]
        if (mem?.activeLyrics != null) continue
        val disk = readFromDiskCache(sig)
        if (disk != null) {
          updateTrackState(sig) { disk }
          if (disk.activeLyrics != null) continue
        }
        runAutoRace(nextTrack, forceRefresh = false)
      }
    }
  }

  fun selectOrFetchProvider(track: Track, provider: LyricsProvider) {
    val sig = track.signature
    if (sig.isBlank()) return
    val current = _states.value[sig] ?: readFromDiskCache(sig) ?: TrackOnlineLyricsState(trackSignature = sig)
    val existing = current.entries[provider]
    if (existing?.state == ProviderFetchState.FOUND && existing.lyrics != null) {
      val updated = current.copy(activeProvider = provider, manualOverride = true)
      updateTrackState(sig) { updated }
      writeToDiskCache(updated)
      return
    }
    if (existing?.state == ProviderFetchState.FETCHING) return

    updateTrackState(sig) { prev ->
      val base = prev ?: current
      val nextEntries = base.entries.toMutableMap()
      nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FETCHING, null)
      base.copy(entries = nextEntries)
    }

    scope.launch {
      val parsed = withTimeoutOrNull(8_000L) { fetchFromProvider(track, provider) }
      updateTrackState(sig) { prev ->
        val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
        val nextEntries = base.entries.toMutableMap()
        if (parsed != null && parsed.rawLrc.isNotBlank()) {
          nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FOUND, parsed)
          base.copy(
            activeProvider = provider,
            manualOverride = true,
            entries = nextEntries
          )
        } else {
          nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.NOT_FOUND, null)
          base.copy(entries = nextEntries)
        }
      }
      _states.value[sig]?.let(::writeToDiskCache)
    }
  }

  private suspend fun runAutoRace(track: Track, forceRefresh: Boolean) {
    val sig = track.signature
    val initialEntries = if (forceRefresh) {
      emptyMap()
    } else {
      (_states.value[sig]?.entries ?: emptyMap())
    }
    val fastProviders = buildList {
      add(LyricsProvider.YOULY_PLUS)
      add(LyricsProvider.BETTER_LYRICS)
      add(LyricsProvider.SIMP_MUSIC)
      add(LyricsProvider.LRCLIB)
      if (!track.youTubeVideoId.isNullOrBlank()) {
        add(LyricsProvider.YOUTUBE_MUSIC)
      }
    }

    updateTrackState(sig) { prev ->
      val base = if (forceRefresh) TrackOnlineLyricsState(trackSignature = sig) else (prev ?: TrackOnlineLyricsState(sig))
      val nextEntries = initialEntries.toMutableMap()
      for (p in fastProviders) {
        val old = nextEntries[p]
        if (old == null || old.state == ProviderFetchState.NOT_FETCHED || forceRefresh) {
          nextEntries[p] = ProviderLyricsEntry(p, ProviderFetchState.FETCHING, null)
        }
      }
      base.copy(isAutoSearching = true, entries = nextEntries)
    }

    coroutineScope {
      fastProviders.map { provider ->
        async {
          val fetched = withTimeoutOrNull(5_000L) { fetchFromProvider(track, provider) }
          applyProviderResult(sig, provider, fetched)
        }
      }.awaitAll()
    }

    val afterFast = _states.value[sig]
    val hasSyncedYet = afterFast?.activeLyrics?.isSynced == true
    val hasWordSyncedYet = afterFast?.activeLyrics?.isWordSynced == true

    // If no word-synced yet OR nothing synced at all, try secondary synced providers (NetEase + YT Captions/Music)
    if (!hasSyncedYet || (!hasWordSyncedYet && afterFast?.manualOverride != true)) {
      val secondary = buildList {
        if (!hasWordSyncedYet) add(LyricsProvider.NETEASE)
        if (!hasSyncedYet && !track.youTubeVideoId.isNullOrBlank()) {
          add(LyricsProvider.YOUTUBE_SUBTITLES)
          add(LyricsProvider.YOUTUBE_AUTO_CAPTIONS)
        } else if (!hasSyncedYet) {
          add(LyricsProvider.YOUTUBE_MUSIC)
        }
      }
      if (secondary.isNotEmpty()) {
        updateTrackState(sig) { prev ->
          val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
          val nextEntries = base.entries.toMutableMap()
          for (p in secondary) {
            if (nextEntries[p]?.state != ProviderFetchState.FOUND) {
              nextEntries[p] = ProviderLyricsEntry(p, ProviderFetchState.FETCHING, null)
            }
          }
          base.copy(isAutoSearching = true, entries = nextEntries)
        }
        coroutineScope {
          secondary.map { provider ->
            async {
              val fetched = withTimeoutOrNull(5_500L) { fetchFromProvider(track, provider) }
              applyProviderResult(sig, provider, fetched)
            }
          }.awaitAll()
        }
      }
    }

    updateTrackState(sig) { prev ->
      (prev ?: TrackOnlineLyricsState(trackSignature = sig)).copy(isAutoSearching = false)
    }
    _states.value[sig]?.let(::writeToDiskCache)
  }

  private fun applyProviderResult(
    trackSignature: String,
    provider: LyricsProvider,
    parsed: ParsedOnlineLyrics?
  ) {
    updateTrackState(trackSignature) { prev ->
      val base = prev ?: TrackOnlineLyricsState(trackSignature = trackSignature)
      val nextEntries = base.entries.toMutableMap()
      val valid = parsed?.takeIf { it.rawLrc.isNotBlank() }
      if (valid == null) {
        nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.NOT_FOUND, null)
        return@updateTrackState base.copy(entries = nextEntries)
      }

      nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FOUND, valid)
      val curActive = base.activeProvider?.let { nextEntries[it]?.lyrics }
      val shouldSwitchActive = when {
        base.manualOverride && curActive != null -> false
        curActive == null -> true
        valid.isWordSynced && !curActive.isWordSynced -> true
        valid.isSynced && !curActive.isSynced -> true
        else -> false
      }
      base.copy(
        activeProvider = if (shouldSwitchActive) provider else base.activeProvider,
        entries = nextEntries
      )
    }
  }

  private suspend fun fetchFromProvider(
    track: Track,
    provider: LyricsProvider
  ): ParsedOnlineLyrics? {
    val query = OnlineLyricsParsers.cleanTrackQuery(
      rawTitle = track.title,
      rawArtist = track.artist,
      rawAlbum = track.album,
      durationMs = track.durationMs
    )
    return when (provider) {
      LyricsProvider.YOULY_PLUS -> fetchYouLyPlus(query)
      LyricsProvider.BETTER_LYRICS -> fetchBetterLyrics(query)
      LyricsProvider.SIMP_MUSIC -> fetchSimpMusic(query, track.youTubeVideoId)
      LyricsProvider.LRCLIB -> fetchLrclib(query)
      LyricsProvider.YOUTUBE_MUSIC -> {
        val vid = resolveVideoId(track, query) ?: return null
        InnerTubeClient.fetchYouTubeMusicLyrics(vid)
      }
      LyricsProvider.NETEASE -> fetchNetEase(query, track.durationMs)
      LyricsProvider.YOUTUBE_SUBTITLES -> {
        val vid = resolveVideoId(track, query) ?: return null
        InnerTubeClient.fetchYouTubeCaptionsLyrics(vid, autoGenerated = false)
      }
      LyricsProvider.YOUTUBE_AUTO_CAPTIONS -> {
        val vid = resolveVideoId(track, query) ?: return null
        InnerTubeClient.fetchYouTubeCaptionsLyrics(vid, autoGenerated = true)
      }
    }
  }

  private suspend fun resolveVideoId(track: Track, query: CleanTrackQuery): String? {
    track.youTubeVideoId?.takeIf { it.isNotBlank() }?.let { return it }
    val searchTerm = listOf(query.artist, query.title).filter { it.isNotBlank() }.joinToString(" ")
    if (searchTerm.isBlank()) return null
    return InnerTubeClient.searchFirstVideoId(searchTerm)
  }

  private fun fetchYouLyPlus(q: CleanTrackQuery): ParsedOnlineLyrics? {
    val params = buildString {
      append("?title=").append(urlEncode(q.title))
      if (q.artist.isNotBlank()) append("&artist=").append(urlEncode(q.artist))
      if (q.album.isNotBlank()) append("&album=").append(urlEncode(q.album))
      if (q.durationSec > 0) append("&duration=").append(q.durationSec)
    }
    for (host in YOULY_PLUS_HOSTS) {
      val body = httpGet("$host/v2/lyrics/get$params", timeoutMs = 3_500) ?: continue
      val parsed = OnlineLyricsJsonParsers.parseYouLyPlusPayload(body)
      if (parsed != null) return parsed
    }
    return null
  }

  private fun fetchBetterLyrics(q: CleanTrackQuery): ParsedOnlineLyrics? {
    val params = buildString {
      append("?s=").append(urlEncode(q.title))
      if (q.artist.isNotBlank()) append("&a=").append(urlEncode(q.artist))
      if (q.album.isNotBlank()) append("&al=").append(urlEncode(q.album))
      if (q.durationSec > 0) append("&d=").append(q.durationSec)
    }
    val body = httpGet("$BETTER_LYRICS_ENDPOINT$params", timeoutMs = 4_000) ?: return null
    return OnlineLyricsJsonParsers.parseBetterLyricsPayload(body)
  }

  private fun fetchLrclib(q: CleanTrackQuery): ParsedOnlineLyrics? {
    if (q.artist.isNotBlank()) {
      val exactUrl = buildString {
        append("$LRCLIB_BASE/get?track_name=").append(urlEncode(q.title))
        append("&artist_name=").append(urlEncode(q.artist))
        if (q.album.isNotBlank()) append("&album_name=").append(urlEncode(q.album))
        if (q.durationSec > 0) append("&duration=").append(q.durationSec)
      }
      val exactBody = httpGet(exactUrl, userAgent = APP_USER_AGENT, timeoutMs = 3_800)
      if (exactBody != null) {
        val parsed = OnlineLyricsJsonParsers.parseLrclibPayload(exactBody, q.durationSec)
        if (parsed != null && parsed.isSynced) return parsed
      }
    }
    val searchUrl = buildString {
      append("$LRCLIB_BASE/search?track_name=").append(urlEncode(q.title))
      if (q.artist.isNotBlank()) append("&artist_name=").append(urlEncode(q.artist))
    }
    val searchBody = httpGet(searchUrl, userAgent = APP_USER_AGENT, timeoutMs = 3_800) ?: return null
    return OnlineLyricsJsonParsers.parseLrclibPayload(searchBody, q.durationSec)
  }

  private fun fetchSimpMusic(q: CleanTrackQuery, videoId: String?): ParsedOnlineLyrics? {
    if (!videoId.isNullOrBlank()) {
      val direct = httpGet("$SIMPMUSIC_BASE/${urlEncode(videoId)}", timeoutMs = 3_500)
      if (direct != null) {
        val parsed = OnlineLyricsJsonParsers.parseSimpMusicPayload(direct, q.durationSec)
        if (parsed != null) return parsed
      }
    }
    val searchTerm = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
    if (searchTerm.isBlank()) return null
    val searchBody = httpGet("$SIMPMUSIC_BASE/search?q=${urlEncode(searchTerm)}", timeoutMs = 3_800) ?: return null
    return OnlineLyricsJsonParsers.parseSimpMusicPayload(searchBody, q.durationSec)
  }

  private fun fetchNetEase(q: CleanTrackQuery, durationMs: Long): ParsedOnlineLyrics? {
    val searchTerm = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
    if (searchTerm.isBlank()) return null
    val searchBody = httpGet(
      url = "$NETEASE_SEARCH_URL?s=${urlEncode(searchTerm)}&type=1&limit=4",
      userAgent = BROWSER_USER_AGENT,
      extraHeaders = mapOf("Referer" to "https://music.163.com/"),
      timeoutMs = 3_800
    ) ?: return null
    val songId = OnlineLyricsJsonParsers.parseNetEaseSearchBestSongId(searchBody, durationMs) ?: return null
    val lyricBody = httpGet(
      url = "$NETEASE_LYRIC_URL?id=$songId&lv=1&kv=1&tv=-1&yv=1",
      userAgent = BROWSER_USER_AGENT,
      extraHeaders = mapOf("Referer" to "https://music.163.com/"),
      timeoutMs = 3_800
    ) ?: return null
    return OnlineLyricsJsonParsers.parseNetEaseLyricPayload(lyricBody)
  }

  private fun httpGet(
    url: String,
    userAgent: String = BROWSER_USER_AGENT,
    extraHeaders: Map<String, String> = emptyMap(),
    timeoutMs: Int = 3_800
  ): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = timeoutMs
        readTimeout = timeoutMs + 500
        instanceFollowRedirects = true
        setRequestProperty("Accept", "application/json, text/plain, */*")
        setRequestProperty("User-Agent", userAgent)
        for ((k, v) in extraHeaders) {
          setRequestProperty(k, v)
        }
      }
      if (conn.responseCode !in 200..299) return null
      BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { it.readText() }
        .takeIf { it.isNotBlank() }
    } catch (_: Throwable) {
      null
    } finally {
      conn?.disconnect()
    }
  }

  private fun urlEncode(raw: String): String = URLEncoder.encode(raw, "UTF-8")

  private fun updateTrackState(
    sig: String,
    transform: (TrackOnlineLyricsState?) -> TrackOnlineLyricsState
  ) {
    _states.update { current ->
      val next = current.toMutableMap()
      next[sig] = transform(current[sig])
      next
    }
  }

  private fun diskCacheFile(trackSignature: String): File {
    val bytes = MessageDigest.getInstance("SHA-1").digest(trackSignature.toByteArray(Charsets.UTF_8))
    val hex = bytes.joinToString("") { "%02x".format(it) }
    return File(cacheDir, "$hex.json")
  }

  private fun readFromDiskCache(trackSignature: String): TrackOnlineLyricsState? {
    val file = diskCacheFile(trackSignature)
    if (!file.exists()) return null
    return synchronized(diskLock) {
      runCatching {
        val obj = JSONObject(file.readText(Charsets.UTF_8))
        val activeName = obj.optString("activeProvider").takeIf { it.isNotBlank() }
        val activeProvider = activeName?.let { name -> LyricsProvider.entries.find { it.name == name } }
        val manualOverride = obj.optBoolean("manualOverride", false)
        val entriesObj = obj.optJSONObject("entries") ?: JSONObject()
        val entries = LinkedHashMap<LyricsProvider, ProviderLyricsEntry>()
        for (p in LyricsProvider.entries) {
          val e = entriesObj.optJSONObject(p.name) ?: continue
          val stateName = e.optString("state")
          val state = ProviderFetchState.entries.find { it.name == stateName } ?: continue
          if (state == ProviderFetchState.FETCHING) continue
          val rawLrc = e.optString("rawLrc")
          val parsed = if (state == ProviderFetchState.FOUND && rawLrc.isNotBlank()) {
            ParsedOnlineLyrics(
              rawLrc = rawLrc,
              isSynced = e.optBoolean("isSynced", false),
              isWordSynced = e.optBoolean("isWordSynced", false)
            )
          } else null
          entries[p] = ProviderLyricsEntry(p, state, parsed)
        }
        TrackOnlineLyricsState(
          trackSignature = trackSignature,
          activeProvider = activeProvider,
          manualOverride = manualOverride,
          isAutoSearching = false,
          entries = entries
        )
      }.getOrNull()
    }
  }

  private fun writeToDiskCache(state: TrackOnlineLyricsState) {
    if (state.entries.isEmpty()) return
    val file = diskCacheFile(state.trackSignature)
    synchronized(diskLock) {
      runCatching {
        val entriesObj = JSONObject()
        for ((p, entry) in state.entries) {
          if (entry.state == ProviderFetchState.FETCHING || entry.state == ProviderFetchState.NOT_FETCHED) continue
          entriesObj.put(
            p.name,
            JSONObject().apply {
              put("state", entry.state.name)
              entry.lyrics?.let { l ->
                put("rawLrc", l.rawLrc)
                put("isSynced", l.isSynced)
                put("isWordSynced", l.isWordSynced)
              }
            }
          )
        }
        val root = JSONObject().apply {
          state.activeProvider?.let { put("activeProvider", it.name) }
          put("manualOverride", state.manualOverride)
          put("entries", entriesObj)
        }
        file.writeText(root.toString(), Charsets.UTF_8)
      }
    }
  }
}
