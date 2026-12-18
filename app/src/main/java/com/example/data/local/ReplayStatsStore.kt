package com.example.data.local

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.replayStatsDataStore by preferencesDataStore(name = "replay_stats_prefs")

@Immutable
data class ReplaySongStat(
  val signature: String,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val artworkPath: String? = null,
  val playCount: Int = 0,
  val totalMs: Long = 0L,
  val lastPlayedAt: Long = 0L
)

@Immutable
data class ReplayGroupStat(
  val name: String,
  val playCount: Int = 0,
  val totalMs: Long = 0L
)

@Immutable
data class ReplayStatsSnapshot(
  val totalPlays: Long = 0L,
  val totalListenMs: Long = 0L,
  val songStats: Map<String, ReplaySongStat> = emptyMap()
) {
  val topSongs: List<ReplaySongStat>
    get() = songStats.values
      .sortedWith(compareByDescending<ReplaySongStat> { it.playCount }.thenByDescending { it.totalMs })
      .take(15)

  val topArtists: List<ReplayGroupStat>
    get() = aggregateBy {
      it.artist.takeIf { a -> a.isNotBlank() && !a.equals("Unknown Artist", true) }
    }

  val topAlbums: List<ReplayGroupStat>
    get() = aggregateBy {
      it.album.takeIf { a -> a.isNotBlank() && !a.equals("Single / Unknown Album", true) }
    }

  val topGenres: List<ReplayGroupStat>
    get() = aggregateBy {
      it.genre.takeIf { g -> g.isNotBlank() && !g.equals("Unclassified", true) }
    }

  private fun aggregateBy(selector: (ReplaySongStat) -> String?): List<ReplayGroupStat> {
    if (songStats.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, ReplayGroupStat>()
    for (song in songStats.values) {
      val key = selector(song)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
      val existing = grouped[key]
      grouped[key] = if (existing == null) {
        ReplayGroupStat(name = key, playCount = song.playCount, totalMs = song.totalMs)
      } else {
        existing.copy(
          playCount = existing.playCount + song.playCount,
          totalMs = existing.totalMs + song.totalMs
        )
      }
    }
    return grouped.values
      .sortedWith(compareByDescending<ReplayGroupStat> { it.playCount }.thenByDescending { it.totalMs })
      .take(10)
  }
}

class ReplayStatsStore(private val context: Context) {

  private object Keys {
    val TOTAL_PLAYS = longPreferencesKey("replay_total_plays")
    val TOTAL_LISTEN_MS = longPreferencesKey("replay_total_listen_ms")
    val SONG_STATS_JSON = stringPreferencesKey("replay_song_stats_json")
  }

  val statsFlow: Flow<ReplayStatsSnapshot> = context.replayStatsDataStore.data.map { p ->
    ReplayStatsSnapshot(
      totalPlays = (p[Keys.TOTAL_PLAYS] ?: 0L).coerceAtLeast(0L),
      totalListenMs = (p[Keys.TOTAL_LISTEN_MS] ?: 0L).coerceAtLeast(0L),
      songStats = decodeSongStats(p[Keys.SONG_STATS_JSON])
    )
  }.distinctUntilChanged().flowOn(Dispatchers.Default)

  suspend fun recordTrackListen(track: Track, listenDeltaMs: Long, countAsNewPlay: Boolean) {
    val cleanDelta = listenDeltaMs.coerceIn(0L, 120_000L)
    if (cleanDelta <= 0L && !countAsNewPlay) return
    val sig = track.signature.ifBlank { "${track.title}|${track.artist}|${track.id}" }
    val now = System.currentTimeMillis()
    context.replayStatsDataStore.edit { p ->
      val currentPlays = (p[Keys.TOTAL_PLAYS] ?: 0L).coerceAtLeast(0L)
      val currentListenMs = (p[Keys.TOTAL_LISTEN_MS] ?: 0L).coerceAtLeast(0L)
      val existingMap = decodeSongStats(p[Keys.SONG_STATS_JSON]).toMutableMap()
      val prev = existingMap[sig]
      val updated = if (prev == null) {
        ReplaySongStat(
          signature = sig,
          title = track.title.ifBlank { track.fileName },
          artist = track.artist.ifBlank { "Unknown Artist" },
          album = track.album.ifBlank { "Single / Unknown Album" },
          genre = track.genre.ifBlank { "Unclassified" },
          artworkPath = track.artworkPath,
          playCount = if (countAsNewPlay) 1 else 0,
          totalMs = cleanDelta,
          lastPlayedAt = now
        )
      } else {
        prev.copy(
          title = track.title.ifBlank { prev.title },
          artist = track.artist.ifBlank { prev.artist },
          album = track.album.ifBlank { prev.album },
          genre = track.genre.ifBlank { prev.genre },
          artworkPath = track.artworkPath?.takeIf { it.isNotBlank() } ?: prev.artworkPath,
          playCount = prev.playCount + if (countAsNewPlay) 1 else 0,
          totalMs = prev.totalMs + cleanDelta,
          lastPlayedAt = now
        )
      }
      existingMap[sig] = updated
      val trimmed = trimStatsMap(existingMap, maxEntries = 250)
      p[Keys.TOTAL_PLAYS] = currentPlays + if (countAsNewPlay) 1L else 0L
      p[Keys.TOTAL_LISTEN_MS] = currentListenMs + cleanDelta
      p[Keys.SONG_STATS_JSON] = encodeSongStats(trimmed)
    }
  }

  suspend fun exportSnapshot(): ReplayStatsSnapshot = statsFlow.first()

  suspend fun replaceAll(snapshot: ReplayStatsSnapshot) {
    context.replayStatsDataStore.edit { p ->
      p[Keys.TOTAL_PLAYS] = snapshot.totalPlays.coerceAtLeast(0L)
      p[Keys.TOTAL_LISTEN_MS] = snapshot.totalListenMs.coerceAtLeast(0L)
      p[Keys.SONG_STATS_JSON] = encodeSongStats(trimStatsMap(snapshot.songStats, maxEntries = 250))
    }
  }

  suspend fun reset() {
    context.replayStatsDataStore.edit { p ->
      p.clear()
    }
  }

  companion object {
    internal fun trimStatsMap(
      map: Map<String, ReplaySongStat>,
      maxEntries: Int = 250
    ): Map<String, ReplaySongStat> {
      if (map.size <= maxEntries) return map
      return map.values
        .sortedWith(compareByDescending<ReplaySongStat> { it.playCount }.thenByDescending { it.lastPlayedAt })
        .take(maxEntries)
        .associateBy { it.signature }
    }

    fun encodeSnapshotToJson(snapshot: ReplayStatsSnapshot): JSONObject {
      val root = JSONObject()
      root.put("totalPlays", snapshot.totalPlays)
      root.put("totalListenMs", snapshot.totalListenMs)
      root.put("songs", JSONArray().apply {
        snapshot.songStats.values.forEach { stat ->
          put(
            JSONObject().apply {
              put("signature", stat.signature)
              put("title", stat.title)
              put("artist", stat.artist)
              put("album", stat.album)
              put("genre", stat.genre)
              if (!stat.artworkPath.isNullOrBlank()) {
                put("artworkPath", stat.artworkPath)
              }
              put("playCount", stat.playCount)
              put("totalMs", stat.totalMs)
              put("lastPlayedAt", stat.lastPlayedAt)
            }
          )
        }
      })
      return root
    }

    fun decodeSnapshotFromJson(obj: JSONObject?): ReplayStatsSnapshot {
      if (obj == null) return ReplayStatsSnapshot()
      val totalPlays = obj.optLong("totalPlays", 0L).coerceAtLeast(0L)
      val totalListenMs = obj.optLong("totalListenMs", 0L).coerceAtLeast(0L)
      val arr = obj.optJSONArray("songs") ?: JSONArray()
      val map = LinkedHashMap<String, ReplaySongStat>(arr.length())
      for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val sig = item.optString("signature", "").trim()
        if (sig.isEmpty()) continue
        map[sig] = ReplaySongStat(
          signature = sig,
          title = item.optString("title", "Unknown Track"),
          artist = item.optString("artist", "Unknown Artist"),
          album = item.optString("album", "Single / Unknown Album"),
          genre = item.optString("genre", "Unclassified"),
          artworkPath = item.optString("artworkPath", "").takeIf { it.isNotBlank() },
          playCount = item.optInt("playCount", 0).coerceAtLeast(0),
          totalMs = item.optLong("totalMs", 0L).coerceAtLeast(0L),
          lastPlayedAt = item.optLong("lastPlayedAt", 0L).coerceAtLeast(0L)
        )
      }
      return ReplayStatsSnapshot(
        totalPlays = totalPlays,
        totalListenMs = totalListenMs,
        songStats = map
      )
    }

    internal fun encodeSongStats(map: Map<String, ReplaySongStat>): String {
      return encodeSnapshotToJson(ReplayStatsSnapshot(songStats = map))
        .optJSONArray("songs")
        ?.toString()
        ?: "[]"
    }

    internal fun decodeSongStats(raw: String?): Map<String, ReplaySongStat> {
      if (raw.isNullOrBlank()) return emptyMap()
      return runCatching {
        val arr = JSONArray(raw)
        val out = LinkedHashMap<String, ReplaySongStat>(arr.length())
        for (i in 0 until arr.length()) {
          val item = arr.optJSONObject(i) ?: continue
          val sig = item.optString("signature", "").trim()
          if (sig.isEmpty()) continue
          out[sig] = ReplaySongStat(
            signature = sig,
            title = item.optString("title", "Unknown Track"),
            artist = item.optString("artist", "Unknown Artist"),
            album = item.optString("album", "Single / Unknown Album"),
            genre = item.optString("genre", "Unclassified"),
            artworkPath = item.optString("artworkPath", "").takeIf { it.isNotBlank() },
            playCount = item.optInt("playCount", 0).coerceAtLeast(0),
            totalMs = item.optLong("totalMs", 0L).coerceAtLeast(0L),
            lastPlayedAt = item.optLong("lastPlayedAt", 0L).coerceAtLeast(0L)
          )
        }
        out
      }.getOrDefault(emptyMap())
    }
  }
}
