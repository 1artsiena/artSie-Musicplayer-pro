package com.example

import com.example.model.Playlist
import com.example.model.RepeatMode
import com.example.model.Track
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceLibraryMatch
import com.example.voice.VoiceLibraryMatcher
import com.example.voice.WakeExtraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandParserTest {

  private val sampleTracks = listOf(
    Track(
      id = "1",
      signature = "sig1",
      uriString = "content://1",
      fileName = "midnight_city.mp3",
      title = "Midnight City",
      artist = "M83",
      album = "Hurry Up, We're Dreaming",
      genre = "Electronic",
      durationMs = 243000L,
      addedAt = 100L
    ),
    Track(
      id = "2",
      signature = "sig2",
      uriString = "content://2",
      fileName = "cruel_summer.mp3",
      title = "Cruel Summer",
      artist = "Taylor Swift",
      album = "Lover",
      genre = "Pop",
      durationMs = 178000L,
      addedAt = 200L
    ),
    Track(
      id = "3",
      signature = "sig3",
      uriString = "content://3",
      fileName = "blinding_lights.mp3",
      title = "Blinding Lights",
      artist = "The Weeknd",
      album = "After Hours",
      genre = "Synthwave",
      durationMs = 200000L,
      addedAt = 300L
    )
  )

  private val samplePlaylists = listOf(
    Playlist(
      id = "pl1",
      name = "Night Drive",
      trackSignatures = listOf("sig1", "sig3")
    )
  )

  @Test
  fun extractWakeWord_recognizesArtCAndPhoneticVariants() {
    assertEquals(WakeExtraction.WakeOnly, VoiceCommandParser.extractWakeWord("art C"))
    assertEquals(WakeExtraction.WakeOnly, VoiceCommandParser.extractWakeWord("Art see"))
    assertEquals(WakeExtraction.WakeOnly, VoiceCommandParser.extractWakeWord("Hey artsie"))

    assertEquals(
      WakeExtraction.WakeWithCommand("shuffle all"),
      VoiceCommandParser.extractWakeWord("art C shuffle all")
    )
    assertEquals(
      WakeExtraction.WakeWithCommand("play midnight city"),
      VoiceCommandParser.extractWakeWord("Hey art see, play Midnight City")
    )
    assertEquals(
      WakeExtraction.WakeWithCommand("pause"),
      VoiceCommandParser.extractWakeWord("artsy pause")
    )
    assertEquals(
      WakeExtraction.NoWake("play midnight city"),
      VoiceCommandParser.extractWakeWord("play Midnight City")
    )
  }

  @Test
  fun parseCommand_handlesPlayShuffleAndPlaybackControls() {
    assertEquals(VoiceCommand.ShuffleAll, VoiceCommandParser.parseCommand("shuffle all"))
    assertEquals(VoiceCommand.ShuffleFavorites, VoiceCommandParser.parseCommand("shuffle my favorites"))
    assertEquals(VoiceCommand.ShuffleQuery("taylor swift"), VoiceCommandParser.parseCommand("shuffle songs by Taylor Swift"))
    assertEquals(VoiceCommand.PlayTrack("midnight city"), VoiceCommandParser.parseCommand("play song Midnight City"))
    assertEquals(VoiceCommand.PlayArtist("m83"), VoiceCommandParser.parseCommand("play artist M83"))
    assertEquals(VoiceCommand.PlayAlbum("after hours"), VoiceCommandParser.parseCommand("play album After Hours"))
    assertEquals(VoiceCommand.PlayPlaylist("night drive"), VoiceCommandParser.parseCommand("play playlist Night Drive"))
    assertEquals(VoiceCommand.PlayAny("blinding lights"), VoiceCommandParser.parseCommand("play Blinding Lights"))

    assertEquals(VoiceCommand.Pause, VoiceCommandParser.parseCommand("pause music"))
    assertEquals(VoiceCommand.Resume, VoiceCommandParser.parseCommand("resume"))
    assertEquals(VoiceCommand.Next, VoiceCommandParser.parseCommand("next song"))
    assertEquals(VoiceCommand.Previous, VoiceCommandParser.parseCommand("previous track"))
    assertEquals(VoiceCommand.SetShuffle(true), VoiceCommandParser.parseCommand("turn shuffle on"))
    assertEquals(VoiceCommand.SetRepeat(RepeatMode.ONE), VoiceCommandParser.parseCommand("repeat one"))
    assertEquals(VoiceCommand.FavoriteCurrent, VoiceCommandParser.parseCommand("favorite this song"))
    assertEquals(VoiceCommand.Mute, VoiceCommandParser.parseCommand("mute"))
    assertEquals(VoiceCommand.Unmute, VoiceCommandParser.parseCommand("unmute"))
    assertEquals(VoiceCommand.AnnounceVolume, VoiceCommandParser.parseCommand("volume"))
    assertEquals(VoiceCommand.SetVolume(0.50f), VoiceCommandParser.parseCommand("volume 50%"))
    assertEquals(VoiceCommand.SetVolume(0.75f), VoiceCommandParser.parseCommand("set volume to 75 percent"))
    assertEquals(VoiceCommand.SetVolume(0.60f), VoiceCommandParser.parseCommand("volume sixty"))
    assertEquals(VoiceCommand.SetVolume(1.0f), VoiceCommandParser.parseCommand("volume max"))
    assertEquals(VoiceCommand.PlayRandom, VoiceCommandParser.parseCommand("music"))
    assertEquals(VoiceCommand.PlayRandom, VoiceCommandParser.parseCommand("play music"))
    assertEquals(VoiceCommand.PlayArtist("taylor swift"), VoiceCommandParser.parseCommand("play music by Taylor Swift"))
    assertTrue(VoiceCommandParser.parseCommand("volume up") is VoiceCommand.AdjustVolume)
  }

  @Test
  fun parseDirectMusicCommand_triggersPlayRandomOnlyForMusic() {
    assertEquals(VoiceCommand.PlayRandom, VoiceCommandParser.parseDirectMusicCommand("music"))
    assertEquals(VoiceCommand.PlayRandom, VoiceCommandParser.parseDirectMusicCommand("Music please"))
    assertNull(VoiceCommandParser.parseDirectMusicCommand("play midnight city"))
    assertNull(VoiceCommandParser.parseDirectMusicCommand("music theory"))
  }

  @Test
  fun parseMediaSearchIntent_routesAssistantExtrasCleanly() {
    assertEquals(
      VoiceCommand.PlayArtist("Taylor Swift"),
      VoiceCommandParser.parseMediaSearchIntent(
        mediaFocus = "vnd.android.cursor.item/artist",
        query = "Taylor Swift",
        title = null,
        artist = "Taylor Swift",
        album = null,
        playlist = null
      )
    )
    assertEquals(
      VoiceCommand.ShuffleAll,
      VoiceCommandParser.parseMediaSearchIntent(null, "", null, null, null, null)
    )
  }

  @Test
  fun fuzzyLibraryMatcher_matchesTitleArtistAlbumPlaylistAndRejectsNoise() {
    val trackMatch = VoiceLibraryMatcher.findBestTrack("midnite city", sampleTracks)
    assertEquals("1", trackMatch?.track?.id)

    val artistMatch = VoiceLibraryMatcher.findBestArtist("taylor swift", sampleTracks)
    assertEquals("Taylor Swift", artistMatch?.artistName)

    val albumMatch = VoiceLibraryMatcher.findBestAlbum("after hours", sampleTracks)
    assertEquals("After Hours", albumMatch?.albumName)

    val playlistMatch = VoiceLibraryMatcher.findBestPlaylist("night drive", samplePlaylists, sampleTracks)
    assertEquals("pl1", playlistMatch?.playlist?.id)

    val anyMatch = VoiceLibraryMatcher.findBestAny("weeknd", sampleTracks, samplePlaylists)
    assertTrue(anyMatch is VoiceLibraryMatch.ArtistMatch)

    assertNull(VoiceLibraryMatcher.findBestAny("zzzz qqqq xxxxx", sampleTracks, samplePlaylists))
  }
}
