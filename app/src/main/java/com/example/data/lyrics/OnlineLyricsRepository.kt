package com.example.data.lyrics

import android.content.Context
import com.example.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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

    private const val LRCLIB_GET_ENDPOINT = "https://lrclib.net/api/get"
    internal const val APP_USER_AGENT = "artSie Music pro/1.0 (https://github.com/artsie/artsie-music-pro)"

    fun getInstance(context: Context): OnlineLyricsRepository {
      return instance ?: synchronized(this) {
        instance ?: OnlineLyricsRepository(context.applicationContext).also { instance = it }
      }
    }

    internal fun buildLrclibGetUrl(
      title: String,
      artist: String,
      album: String,
      durationSec: Int
    ): String {
      val params = ArrayList<String>(4)
      params.add("track_name=${urlEncode(title)}")
      params.add("artist_name=${urlEncode(artist)}")
      if (album.isNotBlank()) {
        params.add("album_name=${urlEncode(album)}")
      }
      if (durationSec > 0) {
        params.add("duration=$durationSec")
      }
      return "$LRCLIB_GET_ENDPOINT?${params.joinToString("&")}"
    }

    private fun urlEncode(raw: String): String = URLEncoder.encode(raw, "UTF-8")
  }

  fun getStateSnapshot(trackSignature: String): TrackOnlineLyricsState? = _states.value[trackSignature]

  fun ensureAutoLyrics(track: Track, forceRefresh: Boolean = false) {
    val sig = track.signature
    if (sig.isBlank()) return
    if (!forceRefresh) {
      val mem = _states.value[sig]
      if (mem != null) {
        val lrclibEntry = mem.entries[LyricsProvider.LRCLIB]
        if (mem.isAutoSearching || lrclibEntry?.state == ProviderFetchState.FOUND || lrclibEntry?.state == ProviderFetchState.NOT_FOUND) {
          return
        }
      }
      val disk = readFromDiskCache(sig)
      if (disk != null) {
        updateTrackState(sig) { disk }
        val diskLrc = disk.entries[LyricsProvider.LRCLIB]
        if (diskLrc?.state == ProviderFetchState.FOUND || diskLrc?.state == ProviderFetchState.NOT_FOUND) {
          return
        }
      }
      if (inFlightTrackJobs[sig]?.isActive == true) return
    } else {
      inFlightTrackJobs.remove(sig)?.cancel()
    }

    val job = scope.launch {
      try {
        queryLrclibOnly(track, forceRefresh)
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
        val memLrc = mem?.entries?.get(LyricsProvider.LRCLIB)
        if (memLrc?.state == ProviderFetchState.FOUND || memLrc?.state == ProviderFetchState.NOT_FOUND) continue
        val disk = readFromDiskCache(sig)
        if (disk != null) {
          updateTrackState(sig) { disk }
          val diskLrc = disk.entries[LyricsProvider.LRCLIB]
          if (diskLrc?.state == ProviderFetchState.FOUND || diskLrc?.state == ProviderFetchState.NOT_FOUND) continue
        }
        queryLrclibOnly(nextTrack, forceRefresh = false)
      }
    }
  }

  fun selectOrFetchProvider(track: Track, provider: LyricsProvider) {
    val sig = track.signature
    if (sig.isBlank()) return
    val current = _states.value[sig] ?: readFromDiskCache(sig) ?: TrackOnlineLyricsState(trackSignature = sig)

    // Non-LRCLIB providers never perform network requests; tapping marks "Lyrics not found • Tap to retry".
    if (provider != LyricsProvider.LRCLIB) {
      updateTrackState(sig) { prev ->
        val base = prev ?: current
        val nextEntries = base.entries.toMutableMap()
        nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.NOT_FOUND, null)
        base.copy(entries = nextEntries)
      }
      _states.value[sig]?.let(::writeToDiskCache)
      return
    }

    val existing = current.entries[LyricsProvider.LRCLIB]
    if (existing?.state == ProviderFetchState.FOUND && existing.lyrics != null) {
      val updated = current.copy(activeProvider = LyricsProvider.LRCLIB, manualOverride = true)
      updateTrackState(sig) { updated }
      writeToDiskCache(updated)
      return
    }
    if (existing?.state == ProviderFetchState.FETCHING) return

    inFlightTrackJobs.remove(sig)?.cancel()
    val job = scope.launch {
      try {
        queryLrclibOnly(track, forceRefresh = true, manualSelect = true)
      } finally {
        inFlightTrackJobs.remove(sig)
      }
    }
    inFlightTrackJobs[sig] = job
  }

  private suspend fun queryLrclibOnly(
    track: Track,
    forceRefresh: Boolean,
    manualSelect: Boolean = false
  ) {
    val sig = track.signature
    updateTrackState(sig) { prev ->
      val base = prev ?: readFromDiskCache(sig) ?: TrackOnlineLyricsState(trackSignature = sig)
      val nextEntries = if (forceRefresh) {
        base.entries.toMutableMap()
      } else {
        base.entries.toMutableMap()
      }
      nextEntries[LyricsProvider.LRCLIB] = ProviderLyricsEntry(
        provider = LyricsProvider.LRCLIB,
        state = ProviderFetchState.FETCHING,
        lyrics = null
      )
      base.copy(
        isAutoSearching = true,
        activeProvider = if (forceRefresh && base.activeProvider == LyricsProvider.LRCLIB) null else base.activeProvider,
        entries = nextEntries
      )
    }

    val fetched = withTimeoutOrNull(7_000L) { fetchLrclib(track) }
    val valid = fetched?.takeIf { it.rawLrc.isNotBlank() }

    updateTrackState(sig) { prev ->
      val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
      val nextEntries = base.entries.toMutableMap()
      if (valid != null) {
        nextEntries[LyricsProvider.LRCLIB] = ProviderLyricsEntry(
          provider = LyricsProvider.LRCLIB,
          state = ProviderFetchState.FOUND,
          lyrics = valid
        )
        base.copy(
          activeProvider = LyricsProvider.LRCLIB,
          manualOverride = manualSelect || base.manualOverride,
          isAutoSearching = false,
          entries = nextEntries
        )
      } else {
        nextEntries[LyricsProvider.LRCLIB] = ProviderLyricsEntry(
          provider = LyricsProvider.LRCLIB,
          state = ProviderFetchState.NOT_FOUND,
          lyrics = null
        )
        base.copy(
          activeProvider = if (base.activeProvider == LyricsProvider.LRCLIB) null else base.activeProvider,
          isAutoSearching = false,
          entries = nextEntries
        )
      }
    }
    _states.value[sig]?.let(::writeToDiskCache)
  }

  private fun fetchLrclib(track: Track): ParsedOnlineLyrics? {
    val cleaned = OnlineLyricsParsers.cleanTrackQuery(
      rawTitle = track.title,
      rawArtist = track.artist,
      rawAlbum = track.album,
      durationMs = track.durationMs
    )
    val title = cleaned.title.ifBlank { track.title.trim() }
    if (title.isBlank()) return null
    val artist = cleaned.artist.ifBlank { track.artist.trim() }
    val album = cleaned.album.ifBlank { track.album.trim() }
    val durationSec = cleaned.durationSec.takeIf { it > 0 } ?: (track.durationMs / 1000L).toInt().coerceAtLeast(0)

    val url = buildLrclibGetUrl(
      title = title,
      artist = artist,
      album = album,
      durationSec = durationSec
    )
    val body = httpGet(url = url, userAgent = APP_USER_AGENT, timeoutMs = 4_500) ?: return null
    return OnlineLyricsJsonParsers.parseLrclibPayload(body, durationSec)
  }

  private fun httpGet(
    url: String,
    userAgent: String,
    timeoutMs: Int = 4_500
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
        val schemaVersion = obj.optInt("schemaVersion", 1)
        val entriesObj = obj.optJSONObject("entries") ?: JSONObject()
        val entries = LinkedHashMap<LyricsProvider, ProviderLyricsEntry>()
        for (p in LyricsProvider.entries) {
          if (schemaVersion < 2 && p != LyricsProvider.LRCLIB) continue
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
        val effectiveActive = activeProvider?.takeIf { p ->
          p == LyricsProvider.LRCLIB && entries[p]?.state == ProviderFetchState.FOUND && entries[p]?.lyrics != null
        }
        TrackOnlineLyricsState(
          trackSignature = trackSignature,
          activeProvider = effectiveActive,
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
          put("schemaVersion", 2)
          state.activeProvider?.let { put("activeProvider", it.name) }
          put("manualOverride", state.manualOverride)
          put("entries", entriesObj)
        }
        file.writeText(root.toString(), Charsets.UTF_8)
      }
    }
  }
}
