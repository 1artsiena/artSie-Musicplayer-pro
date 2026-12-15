package com.example.data.lyrics

import android.content.Context
import com.example.data.youtube.InnerTubeClient
import com.example.model.Track
import com.example.model.youTubeVideoId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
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
  private val manualProviderJobs = ConcurrentHashMap<String, Job>()
  private val diskLock = Any()
  private var prefetchJob: Job? = null

  private val _states = MutableStateFlow<Map<String, TrackOnlineLyricsState>>(emptyMap())
  val states: StateFlow<Map<String, TrackOnlineLyricsState>> = _states.asStateFlow()

  companion object {
    @Volatile private var instance: OnlineLyricsRepository? = null

    private const val CACHE_SCHEMA_VERSION = 4
    private const val LRCLIB_GET_ENDPOINT = "https://lrclib.net/api/get"
    private const val LRCLIB_SEARCH_ENDPOINT = "https://lrclib.net/api/search"
    internal const val APP_USER_AGENT = "artSie Music pro/1.0 (https://github.com/artsie/artsie-music-pro)"
    private const val BROWSER_USER_AGENT =
      "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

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

    internal fun buildLrclibSearchUrl(
      title: String,
      artist: String,
      q: String? = null
    ): String {
      return if (!q.isNullOrBlank()) {
        "$LRCLIB_SEARCH_ENDPOINT?q=${urlEncode(q)}"
      } else {
        "$LRCLIB_SEARCH_ENDPOINT?track_name=${urlEncode(title)}&artist_name=${urlEncode(artist)}"
      }
    }

    private fun urlEncode(raw: String): String = URLEncoder.encode(raw, "UTF-8")
  }

  fun getStateSnapshot(trackSignature: String): TrackOnlineLyricsState? = _states.value[trackSignature]

  fun ensureAutoLyrics(track: Track, forceRefresh: Boolean = false) {
    val sig = track.signature
    if (sig.isBlank()) return

    val autoProviders = LyricsProvider.entries.filter { it.autoRaceDefault }
    if (!forceRefresh) {
      val existingState = _states.value[sig] ?: readFromDiskCache(sig)?.also { disk ->
        updateTrackState(sig) { prev -> prev ?: disk }
      }
      if (existingState != null) {
        val pendingCount = autoProviders.count { p ->
          val st = existingState.entries[p]?.state
          st == null || st == ProviderFetchState.NOT_FETCHED
        }
        if (existingState.isAutoSearching || pendingCount == 0) return
      }
      if (inFlightTrackJobs[sig]?.isActive == true) return
    } else {
      inFlightTrackJobs.remove(sig)?.cancel()
    }

    val job = scope.launch {
      try {
        raceProviders(track, autoProviders, forceRefresh = forceRefresh)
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
      .take(3)
      .toList()
    prefetchJob?.cancel()
    if (nextTargets.isEmpty()) return

    prefetchJob = scope.launch {
      supervisorScope {
        nextTargets.map { nextTrack ->
          async {
            val sig = nextTrack.signature
            val mem = _states.value[sig] ?: readFromDiskCache(sig)?.also { disk ->
              updateTrackState(sig) { prev -> prev ?: disk }
            }
            val alreadyLoaded = mem != null && (mem.activeLyrics != null || LyricsProvider.entries.all { p ->
              val st = mem.entries[p]?.state
              st == ProviderFetchState.FOUND || st == ProviderFetchState.NOT_FOUND
            })
            if (!alreadyLoaded) {
              raceProviders(
                track = nextTrack,
                providers = LyricsProvider.entries.filter { it.autoRaceDefault },
                forceRefresh = false
              )
            }
          }
        }.awaitAll()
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

    val manualKey = "${sig}::${provider.name}"
    manualProviderJobs.remove(manualKey)?.cancel()
    val job = scope.launch {
      try {
        updateTrackState(sig) { prev ->
          val base = prev ?: current
          val nextEntries = base.entries.toMutableMap()
          nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FETCHING, null)
          base.copy(entries = nextEntries)
        }
        val cleaned = cleanTrackMeta(track)
        val fetched = withTimeoutOrNull(7_000L) {
          val vidAsync = async(start = CoroutineStart.LAZY) { resolveVideoId(track, cleaned) }
          fetchFromProvider(provider, track, cleaned, vidAsync)?.takeIf { it.rawLrc.isNotBlank() }
        }
        updateTrackState(sig) { prev ->
          val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
          val nextEntries = base.entries.toMutableMap()
          if (fetched != null) {
            nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FOUND, fetched)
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
      } finally {
        manualProviderJobs.remove(manualKey)
      }
    }
    manualProviderJobs[manualKey] = job
  }

  private suspend fun raceProviders(
    track: Track,
    providers: List<LyricsProvider>,
    forceRefresh: Boolean
  ) {
    val sig = track.signature
    val seed = _states.value[sig] ?: readFromDiskCache(sig) ?: TrackOnlineLyricsState(trackSignature = sig)
    val toFetch = if (forceRefresh) {
      providers
    } else {
      providers.filter { p ->
        val st = seed.entries[p]?.state
        st == null || st == ProviderFetchState.NOT_FETCHED
      }
    }
    if (toFetch.isEmpty()) {
      updateTrackState(sig) { prev ->
        val base = prev ?: seed
        val best = base.activeProvider ?: LyricsQualityRanker.pickBestProvider(base.entries)
        base.copy(activeProvider = best, isAutoSearching = false)
      }
      return
    }

    updateTrackState(sig) { prev ->
      val base = prev ?: seed
      val nextEntries = base.entries.toMutableMap()
      for (p in toFetch) {
        nextEntries[p] = ProviderLyricsEntry(
          provider = p,
          state = ProviderFetchState.FETCHING,
          lyrics = if (forceRefresh) null else base.entries[p]?.lyrics
        )
      }
      base.copy(
        isAutoSearching = true,
        activeProvider = if (forceRefresh) null else base.activeProvider,
        manualOverride = if (forceRefresh) false else base.manualOverride,
        entries = nextEntries
      )
    }

    val cleaned = cleanTrackMeta(track)
    try {
      withTimeoutOrNull(4_500L) {
        supervisorScope {
          val sharedVideoIdAsync = async(start = CoroutineStart.LAZY) {
            resolveVideoId(track, cleaned)
          }
          toFetch.map { provider ->
            async {
              val timeoutMs = when (provider) {
                LyricsProvider.YOUTUBE_SUBTITLES,
                LyricsProvider.YOUTUBE_MUSIC,
                LyricsProvider.YOUTUBE_AUTO_CAPTIONS,
                LyricsProvider.KUGOU,
                LyricsProvider.NETEASE,
                LyricsProvider.QQ_MUSIC,
                LyricsProvider.GENIUS -> 4_200L
                else -> 3_800L
              }
              val parsed = try {
                withTimeoutOrNull(timeoutMs) {
                  fetchFromProvider(provider, track, cleaned, sharedVideoIdAsync)
                    ?.takeIf { it.rawLrc.isNotBlank() }
                }
              } catch (ce: CancellationException) {
                throw ce
              } catch (_: Throwable) {
                null
              }

              updateTrackState(sig) { prev ->
                val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
                val nextEntries = base.entries.toMutableMap()
                if (parsed != null) {
                  nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.FOUND, parsed)
                  val nextActive = chooseActiveProvider(
                    base = base,
                    candidate = provider,
                    candidateLyrics = parsed,
                    entries = nextEntries
                  )
                  base.copy(activeProvider = nextActive, entries = nextEntries)
                } else {
                  nextEntries[provider] = ProviderLyricsEntry(provider, ProviderFetchState.NOT_FOUND, null)
                  base.copy(entries = nextEntries)
                }
              }
              if (parsed != null) {
                _states.value[sig]?.let(::writeToDiskCache)
              }
            }
          }.awaitAll()
        }
      }
    } finally {
      updateTrackState(sig) { prev ->
        val base = prev ?: TrackOnlineLyricsState(trackSignature = sig)
        val cleanedEntries = base.entries.mapValues { (p, entry) ->
          if (entry.state == ProviderFetchState.FETCHING) {
            ProviderLyricsEntry(p, ProviderFetchState.NOT_FOUND, entry.lyrics)
          } else entry
        }
        val active = base.activeProvider?.takeIf { cleanedEntries[it]?.lyrics != null }
          ?: LyricsQualityRanker.pickBestProvider(cleanedEntries)
        base.copy(
          activeProvider = active,
          isAutoSearching = false,
          entries = cleanedEntries
        )
      }
      _states.value[sig]?.let(::writeToDiskCache)
    }
  }

  private fun chooseActiveProvider(
    base: TrackOnlineLyricsState,
    candidate: LyricsProvider,
    candidateLyrics: ParsedOnlineLyrics,
    entries: Map<LyricsProvider, ProviderLyricsEntry>
  ): LyricsProvider {
    if (base.manualOverride && base.activeProvider != null && entries[base.activeProvider]?.lyrics != null) {
      return base.activeProvider
    }
    val curProvider = base.activeProvider ?: return candidate
    val curLyrics = entries[curProvider]?.lyrics ?: return candidate
    val newScore = LyricsQualityRanker.score(candidateLyrics, candidate)
    val oldScore = LyricsQualityRanker.score(curLyrics, curProvider)
    return if (newScore > oldScore) candidate else curProvider
  }

  private fun cleanTrackMeta(track: Track): CleanTrackQuery {
    val cleaned = OnlineLyricsParsers.cleanTrackQuery(
      rawTitle = track.title,
      rawArtist = track.artist,
      rawAlbum = track.album,
      durationMs = track.durationMs
    )
    val title = cleaned.title.ifBlank { track.title.trim() }
    val rawArtistTrimmed = track.artist.trim()
    val artist = cleaned.artist.ifBlank {
      if (OnlineLyricsParsers.isUnknownArtistPlaceholder(rawArtistTrimmed)) "" else rawArtistTrimmed
    }
    val album = cleaned.album.ifBlank { track.album.trim() }
    val durationSec = cleaned.durationSec.takeIf { it > 0 } ?: (track.durationMs / 1000L).toInt().coerceAtLeast(0)
    return CleanTrackQuery(
      title = title,
      artist = artist,
      album = album,
      durationSec = durationSec,
      artistInferredFromTitle = cleaned.artistInferredFromTitle
    )
  }

  private fun queryVariants(cleaned: CleanTrackQuery): List<CleanTrackQuery> {
    val swapped = OnlineLyricsParsers.buildSwappedQueryIfInferred(cleaned)
    return if (swapped != null) listOf(cleaned, swapped) else listOf(cleaned)
  }

  private inline fun firstVariantMatch(
    cleaned: CleanTrackQuery,
    block: (CleanTrackQuery) -> ParsedOnlineLyrics?
  ): ParsedOnlineLyrics? {
    for (variant in queryVariants(cleaned)) {
      if (variant.title.isBlank()) continue
      val result = block(variant)
      if (result != null && result.rawLrc.isNotBlank()) return result
    }
    return null
  }

  private suspend fun resolveVideoId(track: Track, cleaned: CleanTrackQuery): String? {
    track.youTubeVideoId?.let { return it }
    val variants = queryVariants(cleaned)
    return withTimeoutOrNull(4_000L) {
      for (variant in variants) {
        if (variant.title.isBlank()) continue
        val match = InnerTubeClient.searchBestVideoId(
          title = variant.title,
          artist = variant.artist,
          durationMs = track.durationMs
        )
        if (!match.isNullOrBlank()) return@withTimeoutOrNull match
      }
      null
    }
  }

  private suspend fun fetchFromProvider(
    provider: LyricsProvider,
    track: Track,
    cleaned: CleanTrackQuery,
    sharedVideoIdAsync: Deferred<String?>
  ): ParsedOnlineLyrics? {
    if (cleaned.title.isBlank()) return null
    return when (provider) {
      LyricsProvider.YOULY_PLUS -> fetchLyricsPlus(cleaned, sources = null)
      LyricsProvider.BETTER_LYRICS -> fetchBetterLyrics(cleaned)
      LyricsProvider.LRC_RED -> fetchLrcRed(cleaned)
      LyricsProvider.SIMP_MUSIC -> fetchSimpMusic(cleaned, sharedVideoIdAsync)
      LyricsProvider.LRCLIB -> fetchLrclib(cleaned)
      LyricsProvider.DEEZER -> fetchDeezerBacked(cleaned)
      LyricsProvider.YOUTUBE_SUBTITLES -> {
        val vid = sharedVideoIdAsync.await() ?: return null
        InnerTubeClient.fetchYouTubeCaptionsLyrics(vid, autoGenerated = false)
      }
      LyricsProvider.YOUTUBE_MUSIC -> {
        val vid = sharedVideoIdAsync.await() ?: return null
        InnerTubeClient.fetchYouTubeMusicLyrics(vid)
      }
      LyricsProvider.NETEASE -> fetchNetEase(cleaned, track.durationMs)
      LyricsProvider.QQ_MUSIC -> fetchQqMusic(cleaned)
      LyricsProvider.KUGOU -> fetchKuGou(cleaned, track.durationMs)
      LyricsProvider.YOUTUBE_AUTO_CAPTIONS -> {
        val vid = sharedVideoIdAsync.await() ?: return null
        InnerTubeClient.fetchYouTubeCaptionsLyrics(vid, autoGenerated = true)
      }
      LyricsProvider.BINI_LYRICS -> fetchLyricsPlus(cleaned, sources = "musixmatch,spotify,netease")
        ?: fetchLyricsOvh(cleaned)
      LyricsProvider.BETTER_LYRICS_PORTATO -> fetchLyricsPlus(cleaned, sources = "apple,lyricsplus")
        ?: fetchBetterLyrics(cleaned)
      LyricsProvider.UNISON -> fetchUnison(cleaned)
      LyricsProvider.GENIUS -> fetchGenius(cleaned)
    }
  }

  private fun fetchLyricsPlus(cleaned: CleanTrackQuery, sources: String?): ParsedOnlineLyrics? {
    val hosts = listOf(
      "https://lyricsplus.binimum.org/v2/lyrics/get",
      "https://lyricsplus-seven.vercel.app/v2/lyrics/get"
    )
    return firstVariantMatch(cleaned) { q ->
      for (host in hosts) {
        val params = ArrayList<String>(5)
        params.add("title=${urlEncode(q.title)}")
        if (q.artist.isNotBlank()) params.add("artist=${urlEncode(q.artist)}")
        if (q.album.isNotBlank()) params.add("album=${urlEncode(q.album)}")
        if (q.durationSec > 0) params.add("duration=${q.durationSec}")
        if (!sources.isNullOrBlank()) params.add("source=${urlEncode(sources)}")
        val body = httpGet("$host?${params.joinToString("&")}", APP_USER_AGENT, timeoutMs = 3_500) ?: continue
        OnlineLyricsJsonParsers.parseYouLyPlusPayload(body, targetTitle = q.title, targetArtist = q.artist)
          ?.let { return@firstVariantMatch it }
      }
      null
    }
  }

  private fun fetchBetterLyrics(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      val params = ArrayList<String>(4)
      params.add("s=${urlEncode(q.title)}")
      if (q.artist.isNotBlank()) params.add("a=${urlEncode(q.artist)}")
      if (q.album.isNotBlank()) params.add("al=${urlEncode(q.album)}")
      if (q.durationSec > 0) params.add("d=${q.durationSec}")
      val url = "https://lyrics-api.boidu.dev/getLyrics?${params.joinToString("&")}"
      val body = httpGet(url, APP_USER_AGENT, timeoutMs = 3_500) ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseBetterLyricsPayload(body, targetTitle = q.title, targetArtist = q.artist)
    }
  }

  private fun fetchLrcRed(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      val params = ArrayList<String>(3)
      params.add("title=${urlEncode(q.title)}")
      if (q.artist.isNotBlank()) params.add("artist=${urlEncode(q.artist)}")
      if (q.album.isNotBlank()) params.add("album=${urlEncode(q.album)}")
      val qs = params.joinToString("&")
      val urls = listOf(
        "https://api.lrc.cx/lyrics?$qs",
        "https://lrc.red/api/lyrics?$qs"
      )
      for (u in urls) {
        val body = httpGet(u, APP_USER_AGENT, timeoutMs = 3_200) ?: continue
        OnlineLyricsJsonParsers.parseLrcRedPayload(body, targetTitle = q.title, targetArtist = q.artist)
          ?.let { return@firstVariantMatch it }
      }
      null
    }
  }

  private suspend fun fetchSimpMusic(
    cleaned: CleanTrackQuery,
    sharedVideoIdAsync: Deferred<String?>
  ): ParsedOnlineLyrics? {
    val vid = trackVideoIdQuickOrShared(sharedVideoIdAsync)
    if (!vid.isNullOrBlank()) {
      val byIdUrl = "https://api-lyrics.simpmusic.org/v1/${urlEncode(vid)}"
      val byIdBody = httpGet(byIdUrl, APP_USER_AGENT, timeoutMs = 3_200)
      if (byIdBody != null) {
        OnlineLyricsJsonParsers.parseSimpMusicPayload(
          rawResponse = byIdBody,
          targetDurationSec = cleaned.durationSec
        )?.let { return it }
      }
    }
    return firstVariantMatch(cleaned) { q ->
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val searchUrl = "https://api-lyrics.simpmusic.org/v1/search?q=${urlEncode(query)}"
      val searchBody = httpGet(searchUrl, APP_USER_AGENT, timeoutMs = 3_400) ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseSimpMusicPayload(
        rawResponse = searchBody,
        targetDurationSec = q.durationSec,
        targetTitle = q.title,
        targetArtist = q.artist
      )
    }
  }

  private suspend fun trackVideoIdQuickOrShared(sharedVideoIdAsync: Deferred<String?>): String? {
    return withTimeoutOrNull(2_000L) { sharedVideoIdAsync.await() }
  }

  private fun fetchLrclib(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      if (q.artist.isNotBlank()) {
        val exactUrl = buildLrclibGetUrl(
          title = q.title,
          artist = q.artist,
          album = q.album,
          durationSec = q.durationSec
        )
        val exactBody = httpGet(exactUrl, APP_USER_AGENT, timeoutMs = 3_400)
        if (exactBody != null) {
          OnlineLyricsJsonParsers.parseLrclibPayload(
            rawResponse = exactBody,
            targetDurationSec = q.durationSec,
            targetTitle = q.title,
            targetArtist = q.artist
          )?.let { return@firstVariantMatch it }
        }
        val searchUrl = buildLrclibSearchUrl(q.title, q.artist)
        val searchBody = httpGet(searchUrl, APP_USER_AGENT, timeoutMs = 3_400)
        if (searchBody != null) {
          OnlineLyricsJsonParsers.parseLrclibPayload(
            rawResponse = searchBody,
            targetDurationSec = q.durationSec,
            targetTitle = q.title,
            targetArtist = q.artist
          )?.let { return@firstVariantMatch it }
        }
      }
      val fuzzyQ = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val fuzzyUrl = buildLrclibSearchUrl(q.title, q.artist, q = fuzzyQ)
      val fuzzyBody = httpGet(fuzzyUrl, APP_USER_AGENT, timeoutMs = 3_200) ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseLrclibPayload(
        rawResponse = fuzzyBody,
        targetDurationSec = q.durationSec,
        targetTitle = q.title,
        targetArtist = q.artist
      )
    }
  }

  private fun fetchDeezerBacked(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val dzUrl = "https://api.deezer.com/search?q=${urlEncode(query)}&limit=5"
      val dzBody = httpGet(dzUrl, APP_USER_AGENT, timeoutMs = 3_000) ?: return@firstVariantMatch null
      val canonical = OnlineLyricsJsonParsers.parseDeezerSearchBestMeta(
        jsonText = dzBody,
        targetTitle = q.title,
        targetArtist = q.artist,
        targetDurationSec = q.durationSec
      ) ?: return@firstVariantMatch null
      val canonicalQuery = listOf(canonical.title, canonical.artist).filter { it.isNotBlank() }.joinToString(" ")
      val textylUrl = "https://api.textyl.co/api/lyrics?q=${urlEncode(canonicalQuery)}"
      httpGet(textylUrl, APP_USER_AGENT, timeoutMs = 3_200)?.let { body ->
        OnlineLyricsJsonParsers.parseTextylLyricsPayload(body)?.let { return@firstVariantMatch it }
      }
      val searchUrl = buildLrclibSearchUrl(canonical.title, canonical.artist)
      httpGet(searchUrl, APP_USER_AGENT, timeoutMs = 3_000)?.let { body ->
        OnlineLyricsJsonParsers.parseLrclibPayload(
          rawResponse = body,
          targetDurationSec = canonical.durationSec,
          targetTitle = canonical.title,
          targetArtist = canonical.artist
        )?.let { return@firstVariantMatch it }
      }
      null
    }
  }

  private fun fetchNetEase(cleaned: CleanTrackQuery, durationMs: Long): ParsedOnlineLyrics? {
    val headers = mapOf("Referer" to "https://music.163.com/")
    return firstVariantMatch(cleaned) { q ->
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val searchUrl = "https://music.163.com/api/search/get?s=${urlEncode(query)}&type=1&limit=8"
      val searchBody = httpGet(searchUrl, BROWSER_USER_AGENT, timeoutMs = 3_400, headers = headers)
        ?: return@firstVariantMatch null
      val songId = OnlineLyricsJsonParsers.parseNetEaseSearchBestSongId(
        jsonText = searchBody,
        targetDurationMs = durationMs,
        targetTitle = q.title,
        targetArtist = q.artist
      ) ?: return@firstVariantMatch null
      val lyricUrl = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1&yv=1"
      val lyricBody = httpGet(lyricUrl, BROWSER_USER_AGENT, timeoutMs = 3_400, headers = headers)
        ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseNetEaseLyricPayload(lyricBody)
    }
  }

  private fun fetchQqMusic(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    val headers = mapOf("Referer" to "https://y.qq.com/")
    return firstVariantMatch(cleaned) { q ->
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val searchUrl = "https://c.y.qq.com/soso/fcgi-bin/client_search_cp?w=${urlEncode(query)}&format=json&n=8"
      val searchBody = httpGet(searchUrl, BROWSER_USER_AGENT, timeoutMs = 3_400, headers = headers)
        ?: return@firstVariantMatch null
      val mid = OnlineLyricsJsonParsers.parseQqMusicSearchBestSongMid(
        jsonText = searchBody,
        targetTitle = q.title,
        targetArtist = q.artist
      ) ?: return@firstVariantMatch null
      val lyricUrl =
        "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg?songmid=${urlEncode(mid)}&format=json&nobase64=1"
      val lyricBody = httpGet(lyricUrl, BROWSER_USER_AGENT, timeoutMs = 3_400, headers = headers)
        ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseQqMusicLyricPayload(lyricBody)
    }
  }

  private fun fetchKuGou(cleaned: CleanTrackQuery, durationMs: Long): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      val keyword = listOf(q.artist, q.title).filter { it.isNotBlank() }.joinToString(" - ")
      val durParam = if (durationMs > 0L) "&duration=$durationMs" else ""
      val searchUrl = "https://lyrics.kugou.com/search?ver=1&man=yes&client=pc&keyword=${urlEncode(keyword)}$durParam"
      val searchBody = httpGet(searchUrl, BROWSER_USER_AGENT, timeoutMs = 3_400)
        ?: return@firstVariantMatch null
      val (id, accessKey) = OnlineLyricsJsonParsers.parseKuGouSearchCandidate(
        jsonText = searchBody,
        targetDurationMs = durationMs,
        targetTitle = q.title,
        targetArtist = q.artist
      ) ?: return@firstVariantMatch null
      val dlUrl =
        "https://lyrics.kugou.com/download?ver=1&client=pc&id=${urlEncode(id)}&accesskey=${urlEncode(accessKey)}&fmt=lrc&charset=utf8"
      val dlBody = httpGet(dlUrl, BROWSER_USER_AGENT, timeoutMs = 3_400) ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.parseKuGouDownloadPayload(dlBody)
    }
  }

  private fun fetchUnison(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      if (q.artist.isNotBlank()) {
        fetchLyricsOvhSingle(q)?.let { return@firstVariantMatch it }
      }
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val textylUrl = "https://api.textyl.co/api/lyrics?q=${urlEncode(query)}"
      httpGet(textylUrl, APP_USER_AGENT, timeoutMs = 3_200)?.let { body ->
        OnlineLyricsJsonParsers.parseTextylLyricsPayload(body)?.let { return@firstVariantMatch it }
      }
      null
    }
  }

  private fun fetchLyricsOvh(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      fetchLyricsOvhSingle(q)
    }
  }

  private fun fetchLyricsOvhSingle(q: CleanTrackQuery): ParsedOnlineLyrics? {
    if (q.artist.isBlank() || q.title.isBlank()) return null
    val artistEnc = urlEncode(q.artist).replace("+", "%20")
    val titleEnc = urlEncode(q.title).replace("+", "%20")
    val url = "https://api.lyrics.ovh/v1/$artistEnc/$titleEnc"
    val body = httpGet(url, APP_USER_AGENT, timeoutMs = 3_200) ?: return null
    return OnlineLyricsJsonParsers.parseLyricsOvhPayload(body)
  }

  private fun fetchGenius(cleaned: CleanTrackQuery): ParsedOnlineLyrics? {
    return firstVariantMatch(cleaned) { q ->
      val query = listOf(q.title, q.artist).filter { it.isNotBlank() }.joinToString(" ")
      val searchUrl = "https://genius.com/api/search/song?per_page=8&q=${urlEncode(query)}"
      val searchBody = httpGet(searchUrl, BROWSER_USER_AGENT, timeoutMs = 3_500)
        ?: return@firstVariantMatch null
      val songUrl = OnlineLyricsJsonParsers.parseGeniusSearchUrl(searchBody, q.title, q.artist)
        ?: return@firstVariantMatch null
      val html = httpGet(songUrl, BROWSER_USER_AGENT, timeoutMs = 2_600, accept = "text/html,application/xhtml+xml")
        ?: return@firstVariantMatch null
      OnlineLyricsJsonParsers.extractGeniusLyricsFromHtml(html)
    }
  }

  private fun httpGet(
    url: String,
    userAgent: String,
    timeoutMs: Int = 2_400,
    accept: String = "application/json, text/plain, */*",
    headers: Map<String, String> = emptyMap()
  ): String? {
    var conn: HttpURLConnection? = null
    return try {
      conn = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = timeoutMs
        readTimeout = timeoutMs + 600
        instanceFollowRedirects = true
        setRequestProperty("Accept", accept)
        setRequestProperty("User-Agent", userAgent)
        for ((k, v) in headers) {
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
        val schemaVersion = obj.optInt("schemaVersion", 1)
        if (schemaVersion < CACHE_SCHEMA_VERSION) return@runCatching null
        val activeName = obj.optString("activeProvider").takeIf { it.isNotBlank() }
        val activeProvider = activeName?.let { name -> LyricsProvider.entries.find { it.name == name } }
        val manualOverride = obj.optBoolean("manualOverride", false)
        val entriesObj = obj.optJSONObject("entries") ?: JSONObject()
        val entries = LinkedHashMap<LyricsProvider, ProviderLyricsEntry>()
        for (p in LyricsProvider.entries) {
          if (schemaVersion < 2 && p != LyricsProvider.LRCLIB) continue
          val e = entriesObj.optJSONObject(p.name) ?: continue
          val stateName = e.optString("state")
          val state = ProviderFetchState.entries.find { it.name == stateName } ?: continue
          if (state == ProviderFetchState.FETCHING) continue
          if (schemaVersion < CACHE_SCHEMA_VERSION && p != LyricsProvider.LRCLIB && state == ProviderFetchState.NOT_FOUND) {
            continue
          }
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
          entries[p]?.state == ProviderFetchState.FOUND && entries[p]?.lyrics != null
        } ?: LyricsQualityRanker.pickBestProvider(entries)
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
          put("schemaVersion", CACHE_SCHEMA_VERSION)
          state.activeProvider?.let { put("activeProvider", it.name) }
          put("manualOverride", state.manualOverride)
          put("entries", entriesObj)
        }
        file.writeText(root.toString(), Charsets.UTF_8)
      }
    }
  }
}
