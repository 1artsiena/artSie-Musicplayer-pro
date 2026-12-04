package com.example.voice

import com.example.model.Playlist
import com.example.model.RepeatMode
import com.example.model.Track
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

sealed interface WakeExtraction {
  data object WakeOnly : WakeExtraction
  data class WakeWithCommand(val commandText: String) : WakeExtraction
  data class NoWake(val rawText: String) : WakeExtraction
}

sealed interface VoiceCommand {
  data object ShuffleAll : VoiceCommand
  data object PlayRandom : VoiceCommand
  data object ShuffleFavorites : VoiceCommand
  data class ShuffleQuery(val query: String) : VoiceCommand

  data class PlayTrack(val query: String) : VoiceCommand
  data class PlayArtist(val query: String) : VoiceCommand
  data class PlayAlbum(val query: String) : VoiceCommand
  data class PlayPlaylist(val query: String) : VoiceCommand
  data object PlayFavorites : VoiceCommand
  data class PlayAny(val query: String) : VoiceCommand

  data object Pause : VoiceCommand
  data object Resume : VoiceCommand
  data object Next : VoiceCommand
  data object Previous : VoiceCommand
  data class SetShuffle(val enabled: Boolean) : VoiceCommand
  data class SetRepeat(val mode: RepeatMode) : VoiceCommand
  data object FavoriteCurrent : VoiceCommand
  data class AdjustVolume(val delta: Float) : VoiceCommand
  data class SetVolume(val level: Float) : VoiceCommand
  data object Mute : VoiceCommand
  data object Unmute : VoiceCommand
  data object AnnounceVolume : VoiceCommand
  data class Unknown(val raw: String) : VoiceCommand
}

sealed interface VoiceLibraryMatch {
  val score: Float

  data class TrackMatch(
    val track: Track,
    val queue: List<Track>,
    override val score: Float
  ) : VoiceLibraryMatch

  data class ArtistMatch(
    val artistName: String,
    val tracks: List<Track>,
    override val score: Float
  ) : VoiceLibraryMatch

  data class AlbumMatch(
    val albumName: String,
    val tracks: List<Track>,
    override val score: Float
  ) : VoiceLibraryMatch

  data class PlaylistMatch(
    val playlist: Playlist,
    val tracks: List<Track>,
    override val score: Float
  ) : VoiceLibraryMatch
}

object VoiceCommandParser {

  private val GREETING_PREFIXES = setOf("hey", "hi", "hello", "ok", "okay", "yo")
  private val WAKE_SINGLE_TOKENS = setOf(
    "artsie", "artsy", "artcie", "artsee", "artc", "artse",
    "artsey", "artsi", "arcy", "artzy", "artzi", "arts", "artie"
  )
  private val WAKE_TWO_TOKENS = setOf(
    "art sie", "art see", "art c", "art sea", "art sy", "art z", "art she", "art say", "rt c"
  )
  private val TRAILING_WAKE_ONLY_FILLERS = setOf("please", "thanks", "thank you", "music", "player")

  fun normalizeText(input: String): String {
    if (input.isBlank()) return ""
    val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
    val stripped = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    return stripped
      .lowercase()
      .replace(Regex("[^a-z0-9\\s]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  fun extractWakeWord(transcript: String): WakeExtraction {
    val normalized = normalizeText(transcript)
    if (normalized.isEmpty()) return WakeExtraction.NoWake("")

    val tokens = normalized.split(" ").toMutableList()
    if (tokens.isNotEmpty() && tokens.first() in GREETING_PREFIXES) {
      val withoutGreeting = tokens.drop(1)
      if (withoutGreeting.isNotEmpty()) {
        val greetingExtract = matchWakeAtStart(withoutGreeting)
        if (greetingExtract != null) return greetingExtract
      }
    }

    val directExtract = matchWakeAtStart(tokens)
    if (directExtract != null) return directExtract

    // Also allow wake word anywhere early in phrase (e.g. "um artsie play ...") or at the very end
    for (i in tokens.indices) {
      if (i <= 2) {
        if (tokens[i] in WAKE_SINGLE_TOKENS) {
          val rem = tokens.drop(i + 1).joinToString(" ").trim()
          return if (rem.isEmpty() || rem in TRAILING_WAKE_ONLY_FILLERS) {
            WakeExtraction.WakeOnly
          } else {
            WakeExtraction.WakeWithCommand(rem)
          }
        }
        if (i + 1 < tokens.size && "${tokens[i]} ${tokens[i + 1]}" in WAKE_TWO_TOKENS) {
          val rem = tokens.drop(i + 2).joinToString(" ").trim()
          return if (rem.isEmpty() || rem in TRAILING_WAKE_ONLY_FILLERS) {
            WakeExtraction.WakeOnly
          } else {
            WakeExtraction.WakeWithCommand(rem)
          }
        }
      }
    }

    if (tokens.size >= 2 && tokens.last() in WAKE_SINGLE_TOKENS) {
      val rem = tokens.dropLast(1).joinToString(" ").trim()
      if (rem.isNotEmpty()) return WakeExtraction.WakeWithCommand(rem)
    }
    if (tokens.size >= 3 && "${tokens[tokens.size - 2]} ${tokens.last()}" in WAKE_TWO_TOKENS) {
      val rem = tokens.dropLast(2).joinToString(" ").trim()
      if (rem.isNotEmpty()) return WakeExtraction.WakeWithCommand(rem)
    }

    return WakeExtraction.NoWake(normalized)
  }

  private fun matchWakeAtStart(tokens: List<String>): WakeExtraction? {
    if (tokens.isEmpty()) return null
    val twoWord = if (tokens.size >= 2) "${tokens[0]} ${tokens[1]}" else ""
    val consumedCount = when {
      twoWord in WAKE_TWO_TOKENS -> 2
      tokens[0] in WAKE_SINGLE_TOKENS -> 1
      isCloseToArtSie(tokens[0]) -> 1
      else -> 0
    }
    if (consumedCount == 0) return null
    val remaining = tokens.drop(consumedCount).joinToString(" ").trim()
    return if (remaining.isEmpty() || remaining in TRAILING_WAKE_ONLY_FILLERS) {
      WakeExtraction.WakeOnly
    } else {
      WakeExtraction.WakeWithCommand(remaining)
    }
  }

  private fun isCloseToArtSie(token: String): Boolean {
    if (token.length < 4 || token.length > 8) return false
    if (!token.startsWith("ar")) return false
    return levenshteinDistance(token, "artsie") <= 2 || levenshteinDistance(token, "artsy") <= 1
  }

  fun parseCommand(rawCommand: String): VoiceCommand {
    var cmd = normalizeText(rawCommand)
    if (cmd.isEmpty()) return VoiceCommand.Unknown("")

    cmd = cmd
      .removePrefix("please ")
      .removePrefix("can you ")
      .removePrefix("could you ")
      .removeSuffix(" please")
      .trim()

    if (cmd.isEmpty()) return VoiceCommand.Unknown("")

    // 1. Playback & Transport Controls
    when (cmd) {
      "pause", "pause music", "pause song", "pause track", "pause playback",
      "stop", "stop music", "stop playing", "stop playback" -> return VoiceCommand.Pause

      "play", "music", "play music", "random music",
      "play random", "play random track", "play random tracks",
      "play random song", "play random songs", "play a random song", "play a random track" ->
        return VoiceCommand.PlayRandom

      "resume", "resume music", "resume song", "resume playback",
      "continue", "continue playing", "unpause", "start music", "start playback" -> return VoiceCommand.Resume

      "next", "next song", "next track", "skip", "skip song", "skip track", "skip this" ->
        return VoiceCommand.Next

      "previous", "previous song", "previous track", "prev", "prev song",
      "back", "go back", "last song", "last track" -> return VoiceCommand.Previous

      "shuffle on", "turn on shuffle", "turn shuffle on", "enable shuffle" ->
        return VoiceCommand.SetShuffle(true)

      "shuffle off", "turn off shuffle", "turn shuffle off", "disable shuffle" ->
        return VoiceCommand.SetShuffle(false)

      "repeat one", "repeat this song", "repeat song", "loop one", "loop this", "loop song" ->
        return VoiceCommand.SetRepeat(RepeatMode.ONE)

      "repeat all", "repeat on", "turn on repeat", "turn repeat on", "enable repeat", "loop all", "loop on" ->
        return VoiceCommand.SetRepeat(RepeatMode.ALL)

      "repeat off", "turn off repeat", "turn repeat off", "disable repeat", "loop off", "no repeat" ->
        return VoiceCommand.SetRepeat(RepeatMode.OFF)

      "favorite", "favorite this", "favorite song", "favorite this song",
      "like", "like this", "like song", "like this song",
      "add to favorites", "add to favorite", "heart this" -> return VoiceCommand.FavoriteCurrent

      "volume up", "turn up", "turn volume up", "turn the volume up", "louder", "increase volume" ->
        return VoiceCommand.AdjustVolume(+0.18f)

      "volume down", "turn down", "turn volume down", "turn the volume down", "quieter", "softer", "decrease volume", "lower volume" ->
        return VoiceCommand.AdjustVolume(-0.18f)

      "mute", "mute volume", "mute audio", "silence" -> return VoiceCommand.Mute

      "unmute", "unmute volume", "unmute audio" -> return VoiceCommand.Unmute

      "volume", "current volume", "what is the volume", "whats the volume" -> return VoiceCommand.AnnounceVolume
    }

    parseVolumeCommand(cmd)?.let { return it }

    // 2. Shuffle commands
    if (cmd in setOf(
        "shuffle", "shuffle all", "shuffle everything", "shuffle music", "shuffle my music",
        "shuffle library", "shuffle my library", "shuffle all songs", "shuffle all music",
        "shuffle songs", "play shuffle", "play shuffled", "shuffle play"
      )
    ) {
      return VoiceCommand.ShuffleAll
    }
    if (cmd in setOf(
        "shuffle favorites", "shuffle favorite", "shuffle favorite songs",
        "shuffle my favorites", "shuffle liked", "shuffle liked songs"
      )
    ) {
      return VoiceCommand.ShuffleFavorites
    }
    if (cmd.startsWith("shuffle ")) {
      val query = stripCategoryNoise(cmd.removePrefix("shuffle ").trim())
      if (query.isNotEmpty()) return VoiceCommand.ShuffleQuery(query)
      return VoiceCommand.ShuffleAll
    }

    // 3. Play commands
    if (cmd in setOf("play favorites", "play my favorites", "play favorite songs", "play liked songs", "play liked")) {
      return VoiceCommand.PlayFavorites
    }

    val explicitTrackPrefixes = listOf("play song ", "play track ", "play title ", "play the song ", "play the track ")
    for (prefix in explicitTrackPrefixes) {
      if (cmd.startsWith(prefix)) {
        val q = cmd.removePrefix(prefix).trim()
        if (q.isNotEmpty()) return VoiceCommand.PlayTrack(q)
      }
    }

    val explicitArtistPrefixes = listOf("play artist ", "play songs by ", "play music by ", "play tracks by ", "play by ")
    for (prefix in explicitArtistPrefixes) {
      if (cmd.startsWith(prefix)) {
        val q = cmd.removePrefix(prefix).trim()
        if (q.isNotEmpty()) return VoiceCommand.PlayArtist(q)
      }
    }

    val explicitAlbumPrefixes = listOf("play album ", "play the album ", "play record ")
    for (prefix in explicitAlbumPrefixes) {
      if (cmd.startsWith(prefix)) {
        val q = cmd.removePrefix(prefix).trim()
        if (q.isNotEmpty()) return VoiceCommand.PlayAlbum(q)
      }
    }

    val explicitPlaylistPrefixes = listOf("play playlist ", "play the playlist ", "play my playlist ")
    for (prefix in explicitPlaylistPrefixes) {
      if (cmd.startsWith(prefix)) {
        val q = cmd.removePrefix(prefix).trim()
        if (q.isNotEmpty()) return VoiceCommand.PlayPlaylist(q)
      }
    }

    if (cmd.startsWith("play ")) {
      val q = cmd.removePrefix("play ").trim()
      if (q.isNotEmpty()) return VoiceCommand.PlayAny(q)
    }

    return VoiceCommand.Unknown(cmd)
  }

  /**
   * Direct standalone standby command to start random playback without requiring "art C".
   */
  fun parseDirectMusicCommand(transcript: String): VoiceCommand? {
    val cmd = normalizeText(transcript)
      .removePrefix("please ")
      .removeSuffix(" please")
      .trim()
    return if (cmd == "music") VoiceCommand.PlayRandom else null
  }

  private fun parseVolumeCommand(cmd: String): VoiceCommand? {
    val prefixes = listOf(
      "set the volume to ",
      "set volume to ",
      "set the volume ",
      "set volume ",
      "turn volume to ",
      "turn the volume to ",
      "volume level ",
      "volume at ",
      "volume to ",
      "volume "
    )
    val matchedPrefix = prefixes.firstOrNull { cmd.startsWith(it) } ?: return null
    var arg = cmd.removePrefix(matchedPrefix)
      .removeSuffix(" percent")
      .removeSuffix(" pct")
      .trim()

    if (arg.isEmpty()) return VoiceCommand.AnnounceVolume

    when (arg) {
      "up", "higher", "increase" -> return VoiceCommand.AdjustVolume(+0.18f)
      "down", "lower", "decrease" -> return VoiceCommand.AdjustVolume(-0.18f)
      "mute", "off", "zero" -> return VoiceCommand.Mute
      "max", "maximum", "full", "top" -> return VoiceCommand.SetVolume(1.0f)
      "half", "medium", "mid", "middle" -> return VoiceCommand.SetVolume(0.50f)
      "high", "loud" -> return VoiceCommand.SetVolume(0.80f)
      "low", "quiet", "soft" -> return VoiceCommand.SetVolume(0.20f)
      "min", "minimum" -> return VoiceCommand.SetVolume(0.05f)
    }

    arg = arg.removePrefix("to ").removePrefix("at ").trim()
    val numeric = arg.toIntOrNull() ?: parseSpokenPercentage(arg) ?: return null
    val clampedPct = numeric.coerceIn(0, 100)
    return VoiceCommand.SetVolume(clampedPct / 100f)
  }

  private fun parseSpokenPercentage(text: String): Int? {
    val clean = text.trim()
    if (clean == "one hundred" || clean == "a hundred" || clean == "hundred") return 100
    val tens = mapOf(
      "zero" to 0, "ten" to 10, "twenty" to 20, "thirty" to 30, "forty" to 40,
      "fifty" to 50, "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )
    val units = mapOf(
      "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
      "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9
    )
    val teens = mapOf(
      "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
      "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19
    )
    tens[clean]?.let { return it }
    units[clean]?.let { return it }
    teens[clean]?.let { return it }
    val parts = clean.split(" ")
    if (parts.size == 2) {
      val t = tens[parts[0]]
      val u = units[parts[1]]
      if (t != null && u != null && t >= 20) return t + u
    }
    return null
  }

  fun parseMediaSearchIntent(
    mediaFocus: String?,
    query: String?,
    title: String?,
    artist: String?,
    album: String?,
    playlist: String?
  ): VoiceCommand {
    val cleanQuery = query?.trim().orEmpty()
    val cleanTitle = title?.trim().orEmpty()
    val cleanArtist = artist?.trim().orEmpty()
    val cleanAlbum = album?.trim().orEmpty()
    val cleanPlaylist = playlist?.trim().orEmpty()

    when (mediaFocus) {
      "vnd.android.cursor.item/artist" ->
        if (cleanArtist.isNotEmpty()) return VoiceCommand.PlayArtist(cleanArtist)
      "vnd.android.cursor.item/album" ->
        if (cleanAlbum.isNotEmpty()) return VoiceCommand.PlayAlbum(cleanAlbum)
      "vnd.android.cursor.item/audio" ->
        if (cleanTitle.isNotEmpty()) return VoiceCommand.PlayTrack(cleanTitle)
      "vnd.android.cursor.item/playlist" -> {
        val pl = cleanPlaylist.ifEmpty { cleanQuery }
        if (pl.isNotEmpty()) return VoiceCommand.PlayPlaylist(pl)
      }
    }

    if (cleanQuery.isEmpty()) {
      return when {
        cleanTitle.isNotEmpty() -> VoiceCommand.PlayTrack(cleanTitle)
        cleanArtist.isNotEmpty() -> VoiceCommand.PlayArtist(cleanArtist)
        cleanAlbum.isNotEmpty() -> VoiceCommand.PlayAlbum(cleanAlbum)
        cleanPlaylist.isNotEmpty() -> VoiceCommand.PlayPlaylist(cleanPlaylist)
        else -> VoiceCommand.ShuffleAll
      }
    }

    val parsedDirect = parseCommand(cleanQuery)
    return if (parsedDirect is VoiceCommand.Unknown) {
      VoiceCommand.PlayAny(normalizeText(cleanQuery).ifEmpty { cleanQuery })
    } else {
      parsedDirect
    }
  }

  private fun stripCategoryNoise(query: String): String {
    return query
      .removePrefix("the ")
      .removePrefix("my ")
      .removePrefix("songs by ")
      .removePrefix("music by ")
      .removePrefix("tracks by ")
      .removePrefix("artist ")
      .removePrefix("album ")
      .removePrefix("playlist ")
      .trim()
  }

  internal fun levenshteinDistance(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length
    val prev = IntArray(b.length + 1) { it }
    val curr = IntArray(b.length + 1)
    for (i in 1..a.length) {
      curr[0] = i
      for (j in 1..b.length) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
      }
      System.arraycopy(curr, 0, prev, 0, prev.size)
    }
    return prev[b.length]
  }
}

object VoiceLibraryMatcher {

  private const val MIN_MATCH_SCORE = 0.54f

  fun findBestTrack(query: String, tracks: List<Track>): VoiceLibraryMatch.TrackMatch? {
    if (tracks.isEmpty()) return null
    val qNorm = VoiceCommandParser.normalizeText(query)
    if (qNorm.isEmpty()) return null

    val scored = tracks.map { track ->
      val titleScore = scoreText(qNorm, track.title)
      val combinedScore = scoreText(qNorm, "${track.title} ${track.artist}")
      val best = max(titleScore, combinedScore * 0.94f)
      track to best
    }.maxByOrNull { it.second } ?: return null

    if (scored.second < MIN_MATCH_SCORE) return null
    return VoiceLibraryMatch.TrackMatch(
      track = scored.first,
      queue = tracks,
      score = scored.second
    )
  }

  fun findBestArtist(query: String, tracks: List<Track>): VoiceLibraryMatch.ArtistMatch? {
    if (tracks.isEmpty()) return null
    val qNorm = VoiceCommandParser.normalizeText(query)
    if (qNorm.isEmpty()) return null

    val grouped = tracks.groupBy { it.artist.trim().ifBlank { "Unknown Artist" } }
    val best = grouped.entries.map { (artist, artistTracks) ->
      artist to (scoreText(qNorm, artist) to artistTracks)
    }.maxByOrNull { it.second.first } ?: return null

    val score = best.second.first
    if (score < MIN_MATCH_SCORE) return null
    return VoiceLibraryMatch.ArtistMatch(
      artistName = best.first,
      tracks = best.second.second,
      score = score
    )
  }

  fun findBestAlbum(query: String, tracks: List<Track>): VoiceLibraryMatch.AlbumMatch? {
    if (tracks.isEmpty()) return null
    val qNorm = VoiceCommandParser.normalizeText(query)
    if (qNorm.isEmpty()) return null

    val grouped = tracks.groupBy { it.album.trim().ifBlank { "Unknown Album" } }
    val best = grouped.entries.map { (album, albumTracks) ->
      album to (scoreText(qNorm, album) to albumTracks)
    }.maxByOrNull { it.second.first } ?: return null

    val score = best.second.first
    if (score < MIN_MATCH_SCORE) return null
    return VoiceLibraryMatch.AlbumMatch(
      albumName = best.first,
      tracks = best.second.second,
      score = score
    )
  }

  fun findBestPlaylist(
    query: String,
    playlists: List<Playlist>,
    tracks: List<Track>
  ): VoiceLibraryMatch.PlaylistMatch? {
    if (playlists.isEmpty() || tracks.isEmpty()) return null
    val qNorm = VoiceCommandParser.normalizeText(query)
    if (qNorm.isEmpty()) return null

    val bySig = tracks.associateBy { it.signature }
    val best = playlists.map { pl ->
      val plTracks = pl.trackSignatures.mapNotNull { bySig[it] }
      Triple(pl, plTracks, scoreText(qNorm, pl.name))
    }.filter { it.second.isNotEmpty() }
      .maxByOrNull { it.third } ?: return null

    if (best.third < MIN_MATCH_SCORE) return null
    return VoiceLibraryMatch.PlaylistMatch(
      playlist = best.first,
      tracks = best.second,
      score = best.third
    )
  }

  fun findBestAny(
    query: String,
    tracks: List<Track>,
    playlists: List<Playlist>
  ): VoiceLibraryMatch? {
    val trackMatch = findBestTrack(query, tracks)
    val artistMatch = findBestArtist(query, tracks)
    val albumMatch = findBestAlbum(query, tracks)
    val playlistMatch = findBestPlaylist(query, playlists, tracks)

    val candidates = listOfNotNull(trackMatch, artistMatch, albumMatch, playlistMatch)
    if (candidates.isEmpty()) return null

    // Tie-break slightly in favor of Track > Artist > Album > Playlist when scores are nearly identical
    return candidates.maxWithOrNull { a, b ->
      val diff = a.score - b.score
      when {
        diff > 0.03f -> 1
        diff < -0.03f -> -1
        else -> priorityOf(a).compareTo(priorityOf(b))
      }
    }
  }

  private fun priorityOf(match: VoiceLibraryMatch): Int = when (match) {
    is VoiceLibraryMatch.TrackMatch -> 4
    is VoiceLibraryMatch.ArtistMatch -> 3
    is VoiceLibraryMatch.AlbumMatch -> 2
    is VoiceLibraryMatch.PlaylistMatch -> 1
  }

  internal fun scoreText(queryNorm: String, candidateRaw: String): Float {
    val cNorm = VoiceCommandParser.normalizeText(candidateRaw)
    if (queryNorm.isEmpty() || cNorm.isEmpty()) return 0f
    if (queryNorm == cNorm) return 1.0f
    if (cNorm.startsWith(queryNorm)) {
      val lenRatio = queryNorm.length.toFloat() / cNorm.length.toFloat()
      return 0.88f + (0.09f * lenRatio)
    }
    if (cNorm.contains(" $queryNorm ") || cNorm.endsWith(" $queryNorm")) {
      return 0.85f
    }
    if (cNorm.contains(queryNorm) && queryNorm.length >= 3) {
      val lenRatio = queryNorm.length.toFloat() / cNorm.length.toFloat()
      return 0.78f + (0.10f * lenRatio)
    }

    val qTokens = queryNorm.split(" ").filter { it.isNotBlank() }
    val cTokens = cNorm.split(" ").filter { it.isNotBlank() }
    if (qTokens.isEmpty() || cTokens.isEmpty()) return 0f

    var matchedWeight = 0f
    for (qt in qTokens) {
      val bestTokenSim = cTokens.maxOf { ct ->
        when {
          qt == ct -> 1.0f
          ct.startsWith(qt) && qt.length >= 3 -> 0.85f
          else -> {
            val maxLen = max(qt.length, ct.length).coerceAtLeast(1)
            val dist = VoiceCommandParser.levenshteinDistance(qt, ct)
            (1f - dist.toFloat() / maxLen.toFloat()).coerceAtLeast(0f)
          }
        }
      }
      if (bestTokenSim >= 0.65f) {
        matchedWeight += bestTokenSim
      }
    }
    val tokenRecall = matchedWeight / qTokens.size.toFloat()
    val tokenPrecision = matchedWeight / max(qTokens.size, cTokens.size).toFloat()

    val maxFullLen = max(queryNorm.length, cNorm.length).coerceAtLeast(1)
    val fullEditSim = (1f - VoiceCommandParser.levenshteinDistance(queryNorm, cNorm).toFloat() / maxFullLen)
      .coerceIn(0f, 1f)

    val tokenComposite = tokenRecall * 0.72f + tokenPrecision * 0.28f
    return max(fullEditSim * 0.88f, tokenComposite * 0.84f)
  }
}
