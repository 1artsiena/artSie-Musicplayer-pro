package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.data.local.ReplayStatsSnapshot
import com.example.model.AppSettings
import com.example.model.BitPerfectStatus
import com.example.model.ClassicLineEffect
import com.example.model.CoverAnimStyle
import com.example.model.DEFAULT_TALKBACK_VOICE_LABEL
import com.example.model.DEFAULT_TALKBACK_VOICE_NAME
import com.example.model.LinkedFolder
import com.example.model.LyricsAnimStyle
import com.example.model.LyricsFontOption
import com.example.model.NetworkTransportType
import com.example.model.NowPlayingLayout
import com.example.model.PolicyDocument
import com.example.model.ReplayGainMode
import com.example.model.ThemeConfig
import com.example.model.ThemePreset
import com.example.model.VinylAppearance
import com.example.model.VoiceDuckingBehavior
import com.example.model.VoiceTalkBackPreset
import com.example.ui.icons.AppIcons
import com.example.ui.components.BlurredDropdownMenu
import com.example.ui.components.BlurredMenuDivider
import com.example.ui.components.ColorSwatchButton
import com.example.ui.components.CompactPillTextField
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSlider
import com.example.ui.components.StyledSwitch
import com.example.ui.components.blurredMenuItemColors
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.activeLyricsFontLabel
import com.example.ui.theme.resolveLyricsFontFamily
import com.example.viewmodel.StorageStatsUiState
import com.example.voice.TtsVoiceOption
import java.util.Locale
import kotlin.math.roundToInt

private const val KEY_HEADER_SYNC = "section_header_sync"
private const val KEY_HEADER_THEME = "section_header_theme"
private const val KEY_HEADER_MOTION = "section_header_motion"
private const val KEY_HEADER_AUDIO = "section_header_audio"
private const val KEY_HEADER_LYRICS = "section_header_lyrics"
private const val KEY_HEADER_VOICE = "section_header_voice"

@Composable
fun SettingsDialog(
  settings: AppSettings,
  themeConfig: ThemeConfig,
  bitPerfectStatus: BitPerfectStatus = BitPerfectStatus(),
  selectedCategory: Int? = null,
  sleepTimerRemainingSec: Long?,
  sleepTimerEndOfTrack: Boolean,
  availableTtsVoices: List<TtsVoiceOption> = emptyList(),
  trackCount: Int = 0,
  mediaStoreTrackCount: Int = 0,
  hasAudioPermission: Boolean = false,
  linkedFolders: List<LinkedFolder> = emptyList(),
  networkTransport: NetworkTransportType = NetworkTransportType.OFFLINE,
  storageStats: StorageStatsUiState = StorageStatsUiState(),
  replayStats: ReplayStatsSnapshot = ReplayStatsSnapshot(),
  downloadsFolderLabel: String = "Music/artSie/music",
  onTestTalkBackVoice: () -> Unit = {},
  onImportSoundFont: () -> Unit = {},
  onResetSoundFont: () -> Unit = {},
  onImportLyricsFont: () -> Unit = {},
  onRemoveLyricsFont: (String) -> Unit = {},
  onOpenSleepTimer: () -> Unit,
  onDismiss: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onSelectPreset: (ThemePreset) -> Unit = {},
  onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit = {},
  onPickWallpaperImage: () -> Unit = {},
  onPickFallbackCoverImage: () -> Unit = {},
  onPickBgVideo: () -> Unit = {},
  onRemoveBgVideo: () -> Unit = {},
  onSyncNow: () -> Unit = {},
  onToggleMediaStoreScan: (Boolean) -> Unit = {},
  onRequestAudioPermission: () -> Unit = {},
  onLinkFolder: () -> Unit = {},
  onUnlinkFolder: (String) -> Unit = {},
  onReauthorizeFolder: () -> Unit = {},
  onPickAudioFiles: () -> Unit = {},
  onClearLibrary: () -> Unit = {},
  onOpenEqStudio: () -> Unit = {},
  onOpenQualityPicker: (String) -> Unit = {},
  onDownloadLikedSongs: () -> Unit = {},
  onClearSongCache: () -> Unit = {},
  onClearImageCache: () -> Unit = {},
  onOpenCachedSongs: () -> Unit = {},
  onOpenReplayStats: () -> Unit = {},
  onExportBackup: () -> Unit = {},
  onImportBackup: () -> Unit = {},
  onResetListeningStats: () -> Unit = {},
  onOpenDiagnostics: () -> Unit = {},
  onOpenLanguagePicker: () -> Unit = {},
  onOpenQuickTutorial: () -> Unit = {},
  onOpenPolicy: (PolicyDocument) -> Unit = {},
  onOpenSupport: () -> Unit = {}
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val strings = LocalAppStrings.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 14.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(600.dp))
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(strings.settingsTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = palette.text)
            Text(
              text = "Mode, Quality, Audio DSP, Sync, Lyrics & Voice",
              fontSize = 11.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .testTag("settings_modal_close_button")
          ) {
            Box(
              modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(palette.bg)
                .border(1.dp, palette.border, CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Rounded.Close, contentDescription = strings.closeLabel, tint = palette.text, modifier = Modifier.size(16.dp))
            }
          }
        }

        UnifiedSettingsContent(
          settings = settings,
          themeConfig = themeConfig,
          bitPerfectStatus = bitPerfectStatus,
          initialCategoryHint = selectedCategory,
          sleepTimerRemainingSec = sleepTimerRemainingSec,
          sleepTimerEndOfTrack = sleepTimerEndOfTrack,
          availableTtsVoices = availableTtsVoices,
          trackCount = trackCount,
          mediaStoreTrackCount = mediaStoreTrackCount,
          hasAudioPermission = hasAudioPermission,
          linkedFolders = linkedFolders,
          networkTransport = networkTransport,
          storageStats = storageStats,
          replayStats = replayStats,
          downloadsFolderLabel = downloadsFolderLabel,
          onTestTalkBackVoice = onTestTalkBackVoice,
          onImportSoundFont = onImportSoundFont,
          onResetSoundFont = onResetSoundFont,
          onImportLyricsFont = onImportLyricsFont,
          onRemoveLyricsFont = onRemoveLyricsFont,
          onOpenSleepTimer = onOpenSleepTimer,
          onUpdateSettings = onUpdateSettings,
          onSelectPreset = onSelectPreset,
          onUpdateTheme = onUpdateTheme,
          onPickWallpaperImage = onPickWallpaperImage,
          onPickFallbackCoverImage = onPickFallbackCoverImage,
          onPickBgVideo = onPickBgVideo,
          onRemoveBgVideo = onRemoveBgVideo,
          onSyncNow = onSyncNow,
          onToggleMediaStoreScan = onToggleMediaStoreScan,
          onRequestAudioPermission = onRequestAudioPermission,
          onLinkFolder = onLinkFolder,
          onUnlinkFolder = onUnlinkFolder,
          onReauthorizeFolder = onReauthorizeFolder,
          onPickAudioFiles = onPickAudioFiles,
          onClearLibrary = onClearLibrary,
          onOpenEqStudio = onOpenEqStudio,
          onOpenQualityPicker = onOpenQualityPicker,
          onDownloadLikedSongs = onDownloadLikedSongs,
          onClearSongCache = onClearSongCache,
          onClearImageCache = onClearImageCache,
          onOpenCachedSongs = onOpenCachedSongs,
          onOpenReplayStats = onOpenReplayStats,
          onExportBackup = onExportBackup,
          onImportBackup = onImportBackup,
          onResetListeningStats = onResetListeningStats,
          onOpenDiagnostics = onOpenDiagnostics,
          onOpenLanguagePicker = onOpenLanguagePicker,
          onOpenQuickTutorial = onOpenQuickTutorial,
          onOpenPolicy = onOpenPolicy,
          onOpenSupport = onOpenSupport,
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
        )
      }
    }
  }
}

@Composable
fun UnifiedSettingsContent(
  settings: AppSettings,
  themeConfig: ThemeConfig,
  bitPerfectStatus: BitPerfectStatus = BitPerfectStatus(),
  initialCategoryHint: Int? = null,
  listState: LazyListState = rememberLazyListState(),
  contentPadding: PaddingValues = PaddingValues(bottom = 12.dp),
  sleepTimerRemainingSec: Long?,
  sleepTimerEndOfTrack: Boolean,
  availableTtsVoices: List<TtsVoiceOption> = emptyList(),
  trackCount: Int,
  mediaStoreTrackCount: Int,
  hasAudioPermission: Boolean,
  linkedFolders: List<LinkedFolder>,
  networkTransport: NetworkTransportType = NetworkTransportType.OFFLINE,
  storageStats: StorageStatsUiState = StorageStatsUiState(),
  replayStats: ReplayStatsSnapshot = ReplayStatsSnapshot(),
  downloadsFolderLabel: String = "Music/artSie/music",
  onTestTalkBackVoice: () -> Unit,
  onImportSoundFont: () -> Unit,
  onResetSoundFont: () -> Unit,
  onImportLyricsFont: () -> Unit,
  onRemoveLyricsFont: (String) -> Unit,
  onOpenSleepTimer: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
  onSelectPreset: (ThemePreset) -> Unit,
  onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit,
  onPickWallpaperImage: () -> Unit,
  onPickFallbackCoverImage: () -> Unit,
  onPickBgVideo: () -> Unit,
  onRemoveBgVideo: () -> Unit,
  onSyncNow: () -> Unit,
  onToggleMediaStoreScan: (Boolean) -> Unit,
  onRequestAudioPermission: () -> Unit,
  onLinkFolder: () -> Unit,
  onUnlinkFolder: (String) -> Unit,
  onReauthorizeFolder: () -> Unit,
  onPickAudioFiles: () -> Unit,
  onClearLibrary: () -> Unit,
  onOpenEqStudio: () -> Unit = {},
  onOpenQualityPicker: (String) -> Unit = {},
  onDownloadLikedSongs: () -> Unit = {},
  onClearSongCache: () -> Unit = {},
  onClearImageCache: () -> Unit = {},
  onOpenCachedSongs: () -> Unit = {},
  onOpenReplayStats: () -> Unit = {},
  onExportBackup: () -> Unit = {},
  onImportBackup: () -> Unit = {},
  onResetListeningStats: () -> Unit = {},
  onOpenDiagnostics: () -> Unit = {},
  onOpenLanguagePicker: () -> Unit = {},
  onOpenQuickTutorial: () -> Unit = {},
  onOpenPolicy: (PolicyDocument) -> Unit = {},
  onOpenSupport: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  val strings = LocalAppStrings.current
  var searchQuery by remember { mutableStateOf("") }

  LaunchedEffect(initialCategoryHint) {
    val targetIdx = when (initialCategoryHint) {
      0 -> 13 // Audio & EQ
      1 -> 21 // Voice
      2 -> 19 // Lyrics
      3 -> 9  // Motion & UI
      else -> null
    }
    if (targetIdx != null) {
      listState.scrollToItem(targetIdx.coerceAtMost((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)))
    }
  }

  Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    CompactPillTextField(
      value = searchQuery,
      onValueChange = { searchQuery = it },
      placeholder = strings.searchSettingsPlaceholder,
      leadingIcon = {
        Icon(
          Icons.Rounded.Search,
          contentDescription = strings.searchSettingsPlaceholder,
          tint = palette.muted,
          modifier = Modifier.size(16.dp)
        )
      },
      trailingIcon = if (searchQuery.isNotEmpty()) {
        {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(28.dp)
              .clip(CircleShape)
              .clickable { searchQuery = "" },
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Rounded.Close,
              contentDescription = "Clear search",
              tint = palette.muted,
              modifier = Modifier.size(15.dp)
            )
          }
        }
      } else null,
      modifier = Modifier
        .fillMaxWidth()
        .testTag("settings_search_input")
    )

    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f, fill = false)
        .fillMaxWidth()
        .testTag("unified_settings_list"),
      contentPadding = contentPadding,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      appModeCardItem(
        searchQuery = searchQuery,
        settings = settings,
        onUpdateSettings = onUpdateSettings
      )

      audioQualityAndDownloadsItems(
        searchQuery = searchQuery,
        settings = settings,
        networkTransport = networkTransport,
        downloadsFolderLabel = downloadsFolderLabel,
        onOpenQualityPicker = onOpenQualityPicker,
        onDownloadLikedSongs = onDownloadLikedSongs,
        onUpdateSettings = onUpdateSettings
      )

      if (settingsMatches(searchQuery, "sync", "local files", "folder", "import", "mediastore", "scan", "library")) {
        item(key = KEY_HEADER_SYNC, contentType = "section_header") {
          UnifiedSectionHeader(title = "Local Files Sync", subtitle = "Auto-scan, folders & import")
        }
        localSyncSettingsItems(
          trackCount = trackCount,
          mediaStoreTrackCount = mediaStoreTrackCount,
          hasAudioPermission = hasAudioPermission,
          linkedFolders = linkedFolders,
          settings = settings,
          onSyncNow = onSyncNow,
          onToggleMediaStoreScan = onToggleMediaStoreScan,
          onRequestAudioPermission = onRequestAudioPermission,
          onLinkFolder = onLinkFolder,
          onUnlinkFolder = onUnlinkFolder,
          onReauthorizeFolder = onReauthorizeFolder,
          onPickAudioFiles = onPickAudioFiles,
          onClearLibrary = onClearLibrary,
          onUpdateSettings = onUpdateSettings
        )
      }

      localFiltersAndStorageItems(
        searchQuery = searchQuery,
        settings = settings,
        storageStats = storageStats,
        onClearSongCache = onClearSongCache,
        onClearImageCache = onClearImageCache,
        onOpenCachedSongs = onOpenCachedSongs,
        onUpdateSettings = onUpdateSettings
      )

      if (settingsMatches(searchQuery, "theme", "appearance", "visuals", "wallpaper", "video", "glass", "color", "preset", "blur")) {
        item(key = KEY_HEADER_THEME, contentType = "section_header") {
          UnifiedSectionHeader(title = strings.catAppearance, subtitle = "Colors, wallpapers, video & glass")
        }
        themeVisualsSettingsItems(
          themeConfig = themeConfig,
          onSelectPreset = onSelectPreset,
          onUpdateTheme = onUpdateTheme,
          onPickWallpaperImage = onPickWallpaperImage,
          onPickFallbackCoverImage = onPickFallbackCoverImage,
          onPickBgVideo = onPickBgVideo,
          onRemoveBgVideo = onRemoveBgVideo
        )
      }

      if (settingsMatches(searchQuery, "now playing", "motion", "layout", "vinyl", "poster", "disc", "spin", "bounce", "corners")) {
        item(key = KEY_HEADER_MOTION, contentType = "section_header") {
          UnifiedSectionHeader(title = "Now Playing & Motion", subtitle = "Stage layout, disc spin & corners")
        }
        motionAndUiSettingsItems(settings = settings, onUpdateSettings = onUpdateSettings)
      }

      contentPrefsAndPerformanceItems(
        searchQuery = searchQuery,
        settings = settings,
        onUpdateSettings = onUpdateSettings
      )

      if (settingsMatches(
          searchQuery,
          "audio", "eq", "equalizer", "spatial", "replaygain", "loudness", "crossfade",
          "fade", "silence", "usb", "dac", "bit-perfect", "soundfont", "sf2", "midi",
          "sleep timer", "speed", "shuffle", "album", "balance", "bass"
        )
      ) {
        item(key = KEY_HEADER_AUDIO, contentType = "section_header") {
          UnifiedSectionHeader(title = "Audio & ${strings.catPlayback}", subtitle = "USB DAC, EQ Studio, ReplayGain & DSP")
        }
        audioAndEqSettingsItems(
          settings = settings,
          bitPerfectStatus = bitPerfectStatus,
          sleepTimerRemainingSec = sleepTimerRemainingSec,
          sleepTimerEndOfTrack = sleepTimerEndOfTrack,
          onOpenSleepTimer = onOpenSleepTimer,
          onOpenEqStudio = onOpenEqStudio,
          onImportSoundFont = onImportSoundFont,
          onResetSoundFont = onResetSoundFont,
          onUpdateSettings = onUpdateSettings
        )
      }

      if (settingsMatches(searchQuery, "lyrics", "font", "typography", "karaoke", "kinetic", "stroke", "shadow", "color")) {
        item(key = KEY_HEADER_LYRICS, contentType = "section_header") {
          UnifiedSectionHeader(title = strings.catLyrics, subtitle = "Animation, fonts, colors & stroke")
        }
        lyricsSettingsItems(
          settings = settings,
          onImportLyricsFont = onImportLyricsFont,
          onRemoveLyricsFont = onRemoveLyricsFont,
          onUpdateSettings = onUpdateSettings
        )
      }

      if (settingsMatches(searchQuery, "voice", "talkback", "artc", "tts", "pitch", "ducking")) {
        item(key = KEY_HEADER_VOICE, contentType = "section_header") {
          UnifiedSectionHeader(title = strings.catVoice, subtitle = "TalkBack replies, pitch & ducking")
        }
        voiceControlSettingsItems(
          settings = settings,
          availableTtsVoices = availableTtsVoices,
          onTestTalkBackVoice = onTestTalkBackVoice,
          onUpdateSettings = onUpdateSettings
        )
      }

      backupReplayMiscAndSupportItems(
        searchQuery = searchQuery,
        settings = settings,
        replayStats = replayStats,
        onOpenReplayStats = onOpenReplayStats,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onResetListeningStats = onResetListeningStats,
        onOpenDiagnostics = onOpenDiagnostics,
        onOpenLanguagePicker = onOpenLanguagePicker,
        onOpenQuickTutorial = onOpenQuickTutorial,
        onOpenPolicy = onOpenPolicy,
        onOpenSupport = onOpenSupport,
        onUpdateSettings = onUpdateSettings
      )
    }
  }
}

@Composable
internal fun UnifiedSectionHeader(
  title: String,
  subtitle: String
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 6.dp, bottom = 1.dp, start = 2.dp, end = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.Bottom
  ) {
    Text(
      text = title,
      fontFamily = PlusJakartaFontFamily,
      fontSize = 14.sp,
      fontWeight = FontWeight.ExtraBold,
      color = palette.accent
    )
    Text(
      text = subtitle,
      fontSize = 10.5.sp,
      fontWeight = FontWeight.Medium,
      color = palette.muted,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

private fun LazyListScope.audioAndEqSettingsItems(
  settings: AppSettings,
  bitPerfectStatus: BitPerfectStatus,
  sleepTimerRemainingSec: Long?,
  sleepTimerEndOfTrack: Boolean,
  onOpenSleepTimer: () -> Unit,
  onOpenEqStudio: () -> Unit,
  onImportSoundFont: () -> Unit,
  onResetSoundFont: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val speedChoices = listOf(0.75f, 1.0f, 1.25f, 1.5f)
  val bitPerfectActive = bitPerfectStatus.isBitPerfectActive

  item(key = "audio_bit_perfect", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(
    title = "Bit-Perfect USB Audio",
    trailing = {
      val (pillText, pillColor) = when {
        bitPerfectActive -> "Active" to palette.teal
        bitPerfectStatus.preferenceEnabled && !bitPerfectStatus.isOsSupported -> "Android 14+" to palette.muted
        bitPerfectStatus.preferenceEnabled && bitPerfectStatus.usbDeviceConnected -> "Fallback" to palette.accent
        bitPerfectStatus.preferenceEnabled -> "Waiting" to palette.accent
        bitPerfectStatus.usbDeviceConnected -> "DAC Ready" to palette.teal
        else -> "Off" to palette.muted
      }
      Surface(
        shape = CircleShape,
        color = pillColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f)),
        modifier = Modifier.testTag("settings_bit_perfect_status_pill")
      ) {
        Text(
          text = pillText,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          color = pillColor,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
      }
    }
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Row(
        modifier = Modifier.weight(1f).padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Icon(
          imageVector = AppIcons.Usb,
          contentDescription = null,
          tint = if (bitPerfectActive) palette.teal else palette.text,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = "Bit-Perfect USB Mode",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
      }
      StyledSwitch(
        checked = settings.bitPerfectUsbEnabled && bitPerfectStatus.isOsSupported,
        enabled = bitPerfectStatus.isOsSupported,
        onCheckedChange = { checked ->
          onUpdateSettings { it.copy(bitPerfectUsbEnabled = checked) }
        },
        modifier = Modifier.testTag("settings_bit_perfect_switch")
      )
    }

    if (bitPerfectStatus.usbDeviceConnected && bitPerfectStatus.usbDeviceName.isNotBlank()) {
      Text(
        text = "USB Device: ${bitPerfectStatus.usbDeviceName}",
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (bitPerfectActive) palette.teal else palette.text,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    Text(
      text = bitPerfectStatus.statusDetail,
      fontSize = 10.5.sp,
      color = if (bitPerfectActive) palette.teal else palette.muted,
      lineHeight = 14.sp,
      modifier = Modifier.testTag("settings_bit_perfect_detail")
    )

    if (bitPerfectActive) {
      Text(
        text = "App volume is locked at 100% (use DAC/device volume). EQ, Clarity, Crossfade, Speed (1.0x) & Voice Ducking are auto-bypassed and restore automatically afterward.",
        fontSize = 10.sp,
        color = palette.muted,
        lineHeight = 13.5.sp
      )
    }
    }
  }

  item(key = "audio_playback_behavior", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    val strings = LocalAppStrings.current
    SettingsGroupCard(
      title = strings.catPlayback,
      trailing = if (bitPerfectActive) {
        {
          BitPerfectBypassTag(color = palette.teal)
        }
      } else null
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "${strings.crossfadeLabel}: ${if (settings.crossfade && settings.crossfadeDurationSec > 0.05f) "${settings.crossfadeDurationSec.roundToInt()}s" else "Off"}",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
        StyledSlider(
          value = if (settings.crossfade) settings.crossfadeDurationSec else 0f,
          onValueChange = { v ->
            val sec = v.coerceIn(0f, 12f)
            onUpdateSettings { it.copy(crossfadeDurationSec = sec, crossfade = sec > 0.05f) }
          },
          valueRange = 0f..12f,
          modifier = Modifier.fillMaxWidth().testTag("settings_crossfade_slider")
        )
      }

      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "${strings.fadePlayPauseLabel}: ${settings.playPauseFadeMs} ms",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
        StyledSlider(
          value = settings.playPauseFadeMs.toFloat(),
          onValueChange = { v ->
            onUpdateSettings { it.copy(playPauseFadeMs = v.roundToInt().coerceIn(0, 1500)) }
          },
          valueRange = 0f..1500f,
          modifier = Modifier.fillMaxWidth()
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(strings.skipSilenceLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.skipSilenceEnabled,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(skipSilenceEnabled = checked) } },
          modifier = Modifier.testTag("settings_skip_silence_switch")
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(strings.loudnessNorm, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.loudnessNormalizationEnabled,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(loudnessNormalizationEnabled = checked) } },
          modifier = Modifier.testTag("settings_loudness_norm_switch")
        )
      }

      Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(strings.replayGain, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          ReplayGainMode.entries.forEach { mode ->
            val selected = settings.replayGainMode == mode
            PillButton(
              onClick = { onUpdateSettings { it.copy(replayGainMode = mode) } },
              primary = selected,
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("replay_gain_${mode.name.lowercase()}")
            ) {
              Text(mode.label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(strings.playResetsShuffle, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.playResetsShuffle,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(playResetsShuffle = checked) } }
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(strings.continueToNextAlbum, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.continueToNextAlbum,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(continueToNextAlbum = checked) } }
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("Speed", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
          speedChoices.forEach { spd ->
            val selected = settings.playbackSpeed == spd
            PillButton(
              onClick = { onUpdateSettings { it.copy(playbackSpeed = spd) } },
              primary = selected,
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.testTag("speed_chip_${spd}x")
            ) {
              Text("${spd}x", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(strings.sleepTimerLabel, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        val timerActive = sleepTimerRemainingSec != null || sleepTimerEndOfTrack
        PillButton(
          onClick = onOpenSleepTimer,
          primary = timerActive,
          contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
          modifier = Modifier.testTag("settings_sleep_timer_button")
        ) {
          val label = when {
            sleepTimerEndOfTrack -> "End of Song"
            sleepTimerRemainingSec != null -> formatCountdown(sleepTimerRemainingSec)
            else -> "Off / Set"
          }
          Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(strings.fadeOutBeforePausing, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
          Text("Gradually lowers volume over the last 30s of Sleep Timer", fontSize = 10.sp, color = palette.muted)
        }
        StyledSwitch(
          checked = settings.sleepTimerFadeOut,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(sleepTimerFadeOut = checked) } }
        )
      }
    }
  }

  item(key = "audio_eq", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    val strings = LocalAppStrings.current
    SettingsGroupCard(
      title = "${strings.equalizerLabel} & Spatial Audio",
      trailing = {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (bitPerfectActive) {
            BitPerfectBypassTag(color = palette.teal)
          }
          PillButton(
            onClick = onOpenEqStudio,
            primary = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("open_eq_studio_button")
          ) {
            Text("EQ Studio", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    ) {
      ClickableSettingRow(
        icon = AppIcons.GraphicEq,
        title = "Multi-Band EQ, Presets & L/R Balance",
        valueText = settings.eq.eqPresetName,
        onClick = onOpenEqStudio,
        testTag = "settings_open_eq_studio_row"
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(strings.spatialAudio, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
          Text("Widens stereo tracks for a more immersive feel", fontSize = 10.sp, color = palette.muted)
        }
        StyledSwitch(
          checked = settings.eq.spatialAudioEnabled,
          onCheckedChange = { checked ->
            onUpdateSettings { it.copy(eq = it.eq.copy(spatialAudioEnabled = checked)) }
          },
          modifier = Modifier.testTag("settings_spatial_audio_switch")
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        EqBandSlider("Bass", settings.eq.bassDb, { v -> onUpdateSettings { it.copy(eq = it.eq.copy(bassDb = v)) } }, Modifier.weight(1f))
        EqBandSlider("Mid", settings.eq.midDb, { v -> onUpdateSettings { it.copy(eq = it.eq.copy(midDb = v)) } }, Modifier.weight(1f))
        EqBandSlider("Treble", settings.eq.trebleDb, { v -> onUpdateSettings { it.copy(eq = it.eq.copy(trebleDb = v)) } }, Modifier.weight(1f))
      }
    }
  }

  item(key = "audio_studio_clarity", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(
    title = "Studio Audio Clarity",
    trailing = if (bitPerfectActive) {
      {
        BitPerfectBypassTag(color = palette.teal)
      }
    } else null
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text("BassBoost & Loudness Enhancer", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      StyledSwitch(
        checked = settings.eq.studioClarityEnabled,
        onCheckedChange = { checked ->
          onUpdateSettings { it.copy(eq = it.eq.copy(studioClarityEnabled = checked)) }
        }
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Bass Boost (${(settings.eq.bassBoostStrength / 10f).roundToInt()}%)", fontSize = 11.sp, color = palette.muted)
        StyledSlider(
          value = settings.eq.bassBoostStrength.toFloat(),
          onValueChange = { v ->
            onUpdateSettings { it.copy(eq = it.eq.copy(bassBoostStrength = v.roundToInt())) }
          },
          valueRange = 0f..1000f
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("Loudness (+${"%.1f".format(settings.eq.loudnessGainMb / 100f)} dB)", fontSize = 11.sp, color = palette.muted)
        StyledSlider(
          value = settings.eq.loudnessGainMb.toFloat(),
          onValueChange = { v ->
            onUpdateSettings { it.copy(eq = it.eq.copy(loudnessGainMb = v.roundToInt())) }
          },
          valueRange = 0f..1000f
        )
      }
    }
    }
  }

  item(key = "audio_midi_soundfont", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(title = "MIDI Synth & SoundFont (.SF2)") {
    val hasCustomSf2 = settings.customSoundFontPath.isNotBlank()
    val bankLabel = settings.customSoundFontName.ifBlank { "Built-in GM Synth" }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(
          text = "Active Sound Bank",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
        Text(
          text = bankLabel,
          fontSize = 11.sp,
          color = if (hasCustomSf2) palette.teal else palette.muted,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.testTag("settings_active_soundfont_label")
        )
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (hasCustomSf2) {
          PillButton(
            onClick = onResetSoundFont,
            danger = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("settings_reset_sf2_button")
          ) {
            Text("Reset", fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
        PillButton(
          onClick = onImportSoundFont,
          primary = !hasCustomSf2,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          modifier = Modifier.testTag("settings_import_sf2_button")
        ) {
          Text(
            if (hasCustomSf2) "Replace .SF2" else "Import .SF2",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }
    Text(
      text = "Optional .sf2 SoundFont (up to 128 MB) overrides the built-in General MIDI synth for attached .MID playback.",
      fontSize = 10.5.sp,
      lineHeight = 14.sp,
      color = palette.muted
    )
    }
  }
}

private fun LazyListScope.voiceControlSettingsItems(
  settings: AppSettings,
  availableTtsVoices: List<TtsVoiceOption>,
  onTestTalkBackVoice: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  item(key = "voice_talkback_ducking", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(title = "Voice TalkBack & Ducking") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text("Voice TalkBack Replies", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Text(
          text = "Speak voice command confirmations aloud.",
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = palette.muted
        )
      }
      StyledSwitch(
        checked = settings.talkBackEnabled,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(talkBackEnabled = checked) } },
        modifier = Modifier.testTag("settings_talkback_enabled_switch")
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text("Announce Song Changes", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Text(
          text = "Speak the song title & artist when playback changes tracks.",
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          color = palette.muted
        )
      }
      StyledSwitch(
        checked = settings.talkBackAnnounceTracks,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(talkBackAnnounceTracks = checked) } },
        modifier = Modifier.testTag("settings_talkback_announce_tracks_switch")
      )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
      Text(
        text = "Voice TB Volume (${(settings.talkBackVolume * 100f).roundToInt()}%)",
        fontSize = 11.5.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.text
      )
      StyledSlider(
        value = settings.talkBackVolume,
        onValueChange = { v -> onUpdateSettings { it.copy(talkBackVolume = v.coerceIn(0f, 1f)) } },
        valueRange = 0f..1f,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("settings_talkback_volume_slider")
      )
    }

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text("Music Ducking on TalkBack", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
      EnumDropdownSelector(
        selectedLabel = settings.talkBackDuckingBehavior.label,
        options = VoiceDuckingBehavior.entries.map { it to it.label },
        onSelect = { behavior ->
          onUpdateSettings { it.copy(talkBackDuckingBehavior = behavior) }
        },
        testTag = "settings_talkback_ducking_dropdown",
        modifier = Modifier.fillMaxWidth()
      )
      Text(
        text = when (settings.talkBackDuckingBehavior) {
          VoiceDuckingBehavior.LOWER_VOLUME -> "Smoothly lowers music volume while TalkBack speaks and restores afterward."
          VoiceDuckingBehavior.PAUSE_AND_RESUME -> "Pauses music while TalkBack speaks and automatically resumes when finished."
          VoiceDuckingBehavior.OFF -> "Keeps music playback unchanged during TalkBack speech."
        },
        fontSize = 10.sp,
        lineHeight = 13.sp,
        color = palette.muted
      )
    }

    if (settings.talkBackDuckingBehavior == VoiceDuckingBehavior.LOWER_VOLUME) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Ducked Music Volume (${(settings.talkBackDuckLevel * 100f).roundToInt()}%)",
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.muted
        )
        StyledSlider(
          value = settings.talkBackDuckLevel,
          onValueChange = { v -> onUpdateSettings { it.copy(talkBackDuckLevel = v.coerceIn(0.05f, 0.70f)) } },
          valueRange = 0.05f..0.70f,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_talkback_duck_level_slider")
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.Bottom
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Tone Preset", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
        EnumDropdownSelector(
          selectedLabel = settings.talkBackPreset.label,
          options = VoiceTalkBackPreset.entries.map { it to it.label },
          onSelect = { preset ->
            onUpdateSettings {
              if (preset == VoiceTalkBackPreset.CUSTOM) {
                it.copy(talkBackPreset = preset)
              } else {
                it.copy(
                  talkBackPreset = preset,
                  talkBackPitch = preset.pitch,
                  talkBackSpeed = preset.speed
                )
              }
            }
          },
          testTag = "settings_talkback_preset_dropdown",
          modifier = Modifier.fillMaxWidth()
        )
      }
      PillButton(
        onClick = onTestTalkBackVoice,
        primary = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("settings_test_talkback_button")
      ) {
        Text("Test Voice", fontSize = 11.sp, fontWeight = FontWeight.Bold)
      }
    }

    val voiceOptions = remember(availableTtsVoices) {
      availableTtsVoices.ifEmpty {
        listOf(TtsVoiceOption("", "System Default (Auto)", false))
      }
    }
    val selectedVoiceLabel = remember(voiceOptions, settings.talkBackVoiceName) {
      voiceOptions.find { it.voiceName == settings.talkBackVoiceName }?.label
        ?: voiceOptions.find { it.voiceName.equals(settings.talkBackVoiceName, ignoreCase = true) }?.label
        ?: if (settings.talkBackVoiceName == DEFAULT_TALKBACK_VOICE_NAME) {
          voiceOptions.find { it.label == DEFAULT_TALKBACK_VOICE_LABEL }?.label
            ?: voiceOptions.find { it.label.startsWith("fil-PH", ignoreCase = true) && !it.isNetworkRequired }?.label
            ?: if (voiceOptions.size <= 1) DEFAULT_TALKBACK_VOICE_LABEL else voiceOptions.first().label
        } else {
          voiceOptions.first().label
        }
    }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text("Device TTS Voice", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
      EnumDropdownSelector(
        selectedLabel = selectedVoiceLabel,
        options = voiceOptions.map { it.voiceName to it.label },
        onSelect = { voiceName ->
          onUpdateSettings { it.copy(talkBackVoiceName = voiceName) }
        },
        testTag = "settings_talkback_voice_dropdown",
        modifier = Modifier.fillMaxWidth()
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Pitch (${"%.2f".format(settings.talkBackPitch)}x)", fontSize = 11.sp, color = palette.muted)
        StyledSlider(
          value = settings.talkBackPitch,
          onValueChange = { v ->
            onUpdateSettings {
              it.copy(
                talkBackPreset = VoiceTalkBackPreset.CUSTOM,
                talkBackPitch = v.coerceIn(0.6f, 1.6f)
              )
            }
          },
          valueRange = 0.6f..1.6f,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_talkback_pitch_slider")
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("Speed (${"%.2f".format(settings.talkBackSpeed)}x)", fontSize = 11.sp, color = palette.muted)
        StyledSlider(
          value = settings.talkBackSpeed,
          onValueChange = { v ->
            onUpdateSettings {
              it.copy(
                talkBackPreset = VoiceTalkBackPreset.CUSTOM,
                talkBackSpeed = v.coerceIn(0.7f, 1.6f)
              )
            }
          },
          valueRange = 0.7f..1.6f,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_talkback_speed_slider")
        )
      }
    }
    }
  }
}

@Composable
private fun EqBandSlider(
  label: String,
  valueDb: Float,
  onValueChange: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.text)
    StyledSlider(
      value = valueDb,
      onValueChange = onValueChange,
      valueRange = -12f..12f,
      modifier = Modifier.fillMaxWidth()
    )
    Text(
      text = "${"%.1f".format(valueDb)} dB",
      fontSize = 10.5.sp,
      fontWeight = FontWeight.Bold,
      color = palette.accent
    )
  }
}

private sealed interface LyricsFontDropdownChoice {
  data class BuiltIn(val option: LyricsFontOption) : LyricsFontDropdownChoice
  data class Custom(val fontId: String) : LyricsFontDropdownChoice
}

@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.lyricsSettingsItems(
  settings: AppSettings,
  onImportLyricsFont: () -> Unit,
  onRemoveLyricsFont: (String) -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  item(key = "lyrics_settings_card", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    val ls = settings.lyrics
    val previewFontFamily = remember(ls.font, ls.activeCustomFontId, ls.customFonts) {
      resolveLyricsFontFamily(ls)
    }
    val activeFontName = remember(ls.font, ls.activeCustomFontId, ls.customFonts) {
      activeLyricsFontLabel(ls)
    }

    val lyricsCardTitle = when (ls.style) {
      LyricsAnimStyle.CLASSIC -> "Classic Line Highlight"
      LyricsAnimStyle.KINETIC_SPOTLIGHT -> "Kinetic Word Spotlight"
      else -> "Karaoke & Duet Lyrics"
    }

    SettingsGroupCard(title = lyricsCardTitle) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Animation", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
        EnumDropdownSelector(
          selectedLabel = ls.style.label,
          options = LyricsAnimStyle.entries.map { it to it.label },
          onSelect = { chosen -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(style = chosen)) } },
          testTag = "lyrics_style_dropdown",
          modifier = Modifier.fillMaxWidth()
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text("Font", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
        val fontChoices = remember(ls.customFonts) {
          buildList<Pair<LyricsFontDropdownChoice, String>> {
            LyricsFontOption.entries.forEach { add(LyricsFontDropdownChoice.BuiltIn(it) to it.label) }
            ls.customFonts.forEach { cf ->
              add(LyricsFontDropdownChoice.Custom(cf.id) to "Custom • ${cf.name}")
            }
          }
        }
        EnumDropdownSelector(
          selectedLabel = activeFontName,
          options = fontChoices,
          onSelect = { chosen ->
            when (chosen) {
              is LyricsFontDropdownChoice.BuiltIn -> onUpdateSettings {
                it.copy(lyrics = it.lyrics.copy(font = chosen.option, activeCustomFontId = ""))
              }
              is LyricsFontDropdownChoice.Custom -> onUpdateSettings {
                it.copy(lyrics = it.lyrics.copy(activeCustomFontId = chosen.fontId))
              }
            }
          },
          testTag = "lyrics_font_dropdown",
          modifier = Modifier.fillMaxWidth()
        )
      }
    }

    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      PillButton(
        onClick = onImportLyricsFont,
        primary = ls.customFonts.isEmpty(),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        modifier = Modifier.testTag("lyrics_import_font_button")
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text("Import Font (.TTF/.OTF)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
      }

      ls.customFonts.forEach { customFont ->
        val isActive = ls.activeCustomFontId == customFont.id
        Surface(
          shape = CircleShape,
          color = if (isActive) palette.accent.copy(alpha = 0.16f) else palette.card,
          border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) palette.accent else palette.border
          ),
          modifier = Modifier
            .clip(CircleShape)
            .clickable {
              onUpdateSettings {
                it.copy(lyrics = it.lyrics.copy(activeCustomFontId = customFont.id))
              }
            }
            .testTag("custom_lyrics_font_chip_${customFont.id}")
        ) {
          Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Text(
              text = customFont.name,
              fontSize = 10.5.sp,
              fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
              color = if (isActive) palette.accent else palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .clickable { onRemoveLyricsFont(customFont.id) }
                .testTag("remove_lyrics_font_${customFont.id}"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove ${customFont.name} font",
                tint = palette.muted,
                modifier = Modifier.size(13.dp)
              )
            }
          }
        }
      }
    }

    if (ls.style != LyricsAnimStyle.KINETIC_SPOTLIGHT) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text("Size (${ls.textSizeSp.roundToInt()}px)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSlider(
          value = ls.textSizeSp,
          onValueChange = { v -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(textSizeSp = v)) } },
          valueRange = 14f..60f,
          modifier = Modifier.weight(1f)
        )
      }
    }

    val previewShadow = if (ls.shadowEnabled) {
      Shadow(
        color = Color(ls.shadowColorHex).copy(alpha = ls.shadowOpacity.coerceIn(0f, 1f)),
        offset = Offset(0f, ls.shadowOffsetYDp),
        blurRadius = ls.shadowBlurDp
      )
    } else null
    val previewStrokeWidth = if (ls.strokeEnabled) {
      with(LocalDensity.current) { (ls.strokeWidthPx * 0.45f).coerceAtLeast(0.75f).dp.toPx() }
    } else 0f

    if (ls.style.usesKaraokeDuetStyle) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f)
        ) {
          ColorSwatchButton("Vocal 1", ls.v1ColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(v1ColorHex = hex)) }
          }
          ColorSwatchButton("Vocal 2", ls.v2ColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(v2ColorHex = hex)) }
          }
          ColorSwatchButton("Duet", ls.duetColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(duetColorHex = hex)) }
          }
          ColorSwatchButton("Base", ls.baseColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(baseColorHex = hex)) }
          }
        }
        PillButton(
          onClick = {
            onUpdateSettings {
              it.copy(
                lyrics = it.lyrics.copy(
                  v1ColorHex = it.lyrics.v2ColorHex,
                  v2ColorHex = it.lyrics.v1ColorHex
                )
              )
            }
          },
          contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
          modifier = Modifier
            .padding(start = 6.dp)
            .testTag("lyrics_swap_duet_colors_button")
        ) {
          Text("Swap V1 / V2", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF111827))
          .border(1.dp, palette.border, RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 7.dp)
          .testTag("duet_color_preview_box")
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          PreviewStrokedText(
            text = "P1 / Vocal 1 line",
            fillColor = Color(ls.v1ColorHex),
            strokeColor = Color(ls.highlightStrokeColorHex),
            strokeWidthPx = previewStrokeWidth,
            fontFamily = previewFontFamily,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start,
            shadow = previewShadow,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth()
          )
          PreviewStrokedText(
            text = "P2 / Vocal 2 line",
            fillColor = Color(ls.v2ColorHex),
            strokeColor = Color(ls.highlightStrokeColorHex),
            strokeWidthPx = previewStrokeWidth,
            fontFamily = previewFontFamily,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            shadow = previewShadow,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth()
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
          ) {
            PreviewStrokedText(
              text = "Duet / P3 ",
              fillColor = Color(ls.duetColorHex),
              strokeColor = Color(ls.highlightStrokeColorHex),
              strokeWidthPx = previewStrokeWidth,
              fontFamily = previewFontFamily,
              fontWeight = FontWeight.ExtraBold,
              textAlign = TextAlign.Center,
              shadow = previewShadow,
              fillWidth = false
            )
            PreviewStrokedText(
              text = "• Unsung",
              fillColor = Color(ls.baseColorHex),
              strokeColor = Color(ls.baseStrokeColorHex),
              strokeWidthPx = previewStrokeWidth,
              fontFamily = previewFontFamily,
              fontWeight = FontWeight.Medium,
              textAlign = TextAlign.Center,
              shadow = previewShadow,
              fillWidth = false
            )
          }
        }
      }
    } else if (ls.style == LyricsAnimStyle.CLASSIC) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("classic_mode_notice_banner")
      ) {
        Text(
          text = "Classic Line Highlight applies Vocal 1, Vocal 2 & Duet colors to duet-tagged lines, and Active/Inactive colors to solo lines:",
          fontSize = 10.5.sp,
          color = palette.muted,
          lineHeight = 14.sp,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text("Line Highlight Effect", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.muted)
          EnumDropdownSelector(
            selectedLabel = ls.classicEffect.label,
            options = ClassicLineEffect.entries.map { it to it.label },
            onSelect = { chosen ->
              onUpdateSettings { it.copy(lyrics = it.lyrics.copy(classicEffect = chosen)) }
            },
            testTag = "classic_effect_dropdown",
            modifier = Modifier.fillMaxWidth()
          )
        }
        PillButton(
          onClick = {
            onUpdateSettings {
              it.copy(lyrics = it.lyrics.copy(classicCenterAlign = !it.lyrics.classicCenterAlign))
            }
          },
          primary = ls.classicCenterAlign,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
          modifier = Modifier.testTag("classic_align_toggle_button")
        ) {
          Text(
            text = if (ls.classicCenterAlign) "Centered" else "Left Align",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        ColorSwatchButton("Active", ls.classicHighlightColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(classicHighlightColorHex = hex)) }
        }
        ColorSwatchButton("Inactive", ls.classicInactiveColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(classicInactiveColorHex = hex)) }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Inactive Dim (${(ls.classicInactiveOpacity * 100).roundToInt()}%)",
            fontSize = 10.5.sp,
            color = palette.muted
          )
          StyledSlider(
            value = ls.classicInactiveOpacity,
            onValueChange = { v ->
              onUpdateSettings { it.copy(lyrics = it.lyrics.copy(classicInactiveOpacity = v.coerceIn(0.15f, 0.80f))) }
            },
            valueRange = 0.15f..0.80f,
            modifier = Modifier.testTag("classic_inactive_opacity_slider")
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.weight(1f)
        ) {
          ColorSwatchButton("Vocal 1", ls.v1ColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(v1ColorHex = hex)) }
          }
          ColorSwatchButton("Vocal 2", ls.v2ColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(v2ColorHex = hex)) }
          }
          ColorSwatchButton("Duet", ls.duetColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(duetColorHex = hex)) }
          }
        }
        PillButton(
          onClick = {
            onUpdateSettings {
              it.copy(
                lyrics = it.lyrics.copy(
                  v1ColorHex = it.lyrics.v2ColorHex,
                  v2ColorHex = it.lyrics.v1ColorHex
                )
              )
            }
          },
          contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
          modifier = Modifier
            .padding(start = 6.dp)
            .testTag("lyrics_swap_duet_colors_button")
        ) {
          Text("Swap V1 / V2", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
      }

      val classicAlign = if (ls.classicCenterAlign) TextAlign.Center else TextAlign.Start
      val classicInactiveColor = Color(ls.classicInactiveColorHex).copy(alpha = ls.classicInactiveOpacity.coerceIn(0.15f, 0.80f))
      val classicActiveColor = Color(ls.classicHighlightColorHex)
      val classicActiveShadow = if (ls.classicEffect == ClassicLineEffect.SPOTLIGHT_SCALE) {
        Shadow(color = classicActiveColor.copy(alpha = 0.72f), offset = Offset.Zero, blurRadius = 18f)
      } else previewShadow
      val classicBlurModifier = if (ls.classicEffect == ClassicLineEffect.DEPTH_BLUR) {
        Modifier.blur(1.4.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
      } else Modifier

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF111827))
          .border(1.dp, palette.border, RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 8.dp)
          .testTag("classic_effect_preview_box")
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(3.dp),
          horizontalAlignment = if (ls.classicCenterAlign) Alignment.CenterHorizontally else Alignment.Start
        ) {
          PreviewStrokedText(
            text = "Vocal 1 line fades in duet tint",
            fillColor = Color(ls.v1ColorHex).copy(alpha = (ls.classicInactiveOpacity + 0.12f).coerceIn(0.25f, 0.90f)),
            strokeColor = Color(ls.baseStrokeColorHex),
            strokeWidthPx = previewStrokeWidth * 0.75f,
            fontFamily = previewFontFamily,
            fontWeight = FontWeight.Medium,
            textAlign = classicAlign,
            shadow = previewShadow,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth().then(classicBlurModifier)
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (ls.classicEffect == ClassicLineEffect.PILL_BAR) {
              classicActiveColor.copy(alpha = 0.16f)
            } else Color.Transparent,
            border = if (ls.classicEffect == ClassicLineEffect.PILL_BAR) {
              BorderStroke(1.dp, classicActiveColor.copy(alpha = 0.32f))
            } else null,
            modifier = Modifier.fillMaxWidth()
          ) {
            PreviewStrokedText(
              text = "Active classic highlight line",
              fillColor = classicActiveColor,
              strokeColor = Color(ls.highlightStrokeColorHex),
              strokeWidthPx = previewStrokeWidth,
              fontFamily = previewFontFamily,
              fontWeight = FontWeight.ExtraBold,
              textAlign = classicAlign,
              shadow = classicActiveShadow,
              fillWidth = true,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = if (ls.classicEffect == ClassicLineEffect.PILL_BAR) 3.dp else 1.dp)
            )
          }
          PreviewStrokedText(
            text = "Upcoming V2 / Duet line waits below",
            fillColor = Color(ls.duetColorHex).copy(alpha = (ls.classicInactiveOpacity + 0.12f).coerceIn(0.25f, 0.90f)),
            strokeColor = Color(ls.baseStrokeColorHex),
            strokeWidthPx = previewStrokeWidth * 0.75f,
            fontFamily = previewFontFamily,
            fontWeight = FontWeight.Medium,
            textAlign = classicAlign,
            shadow = previewShadow,
            fillWidth = true,
            modifier = Modifier.fillMaxWidth().then(classicBlurModifier)
          )
        }
      }
    } else {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("kinetic_mode_notice_banner")
      ) {
        Text(
          text = "Karaoke duet layout is disabled in Kinetic Word Spotlight. Words pop in 3-word spotlight beats that spawn across the screen.",
          fontSize = 10.5.sp,
          color = palette.muted,
          lineHeight = 14.sp,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text("All-Caps Editorial Text", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = ls.kineticAllCaps,
          onCheckedChange = { checked ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticAllCaps = checked)) }
          },
          modifier = Modifier.testTag("kinetic_all_caps_switch")
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        ColorSwatchButton("Text", ls.kineticTextColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticTextColorHex = hex)) }
        }
        ColorSwatchButton("Halo", ls.kineticGlowColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticGlowColorHex = hex)) }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Halo Glow (${(ls.kineticGlowIntensity * 100).roundToInt()}%)",
            fontSize = 10.5.sp,
            color = palette.muted
          )
          StyledSlider(
            value = ls.kineticGlowIntensity,
            onValueChange = { v ->
              onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticGlowIntensity = v.coerceIn(0f, 1f))) }
            },
            valueRange = 0f..1f,
            modifier = Modifier.testTag("kinetic_glow_intensity_slider")
          )
        }
      }

      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "Spotlight Clear Area (${(ls.kineticSpotlightClearScale * 100).roundToInt()}%)",
          fontSize = 10.5.sp,
          color = palette.muted
        )
        StyledSlider(
          value = ls.kineticSpotlightClearScale,
          onValueChange = { v ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticSpotlightClearScale = v.coerceIn(0.35f, 1.85f))) }
          },
          valueRange = 0.35f..1.85f,
          modifier = Modifier.testTag("kinetic_clear_area_slider")
        )
      }

      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Random Word Size Tiers",
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text
          )
          Surface(
            shape = CircleShape,
            color = palette.accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)),
            modifier = Modifier
              .clip(CircleShape)
              .clickable {
                onUpdateSettings {
                  it.copy(
                    lyrics = it.lyrics.copy(
                      kineticSmallSizeSp = 16f,
                      kineticMediumScale = 2.0f,
                      kineticLargeScale = 3.0f
                    )
                  )
                }
              }
              .testTag("kinetic_reset_sizes_button")
          ) {
            Text(
              text = "Reset 1x/2x/3x",
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = palette.accent,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
          val smallSp = ls.kineticSmallSizeSp.coerceIn(12f, 26f)
          Text(
            text = "Small Word (${smallSp.roundToInt()}sp • 1.0x)",
            fontSize = 10.5.sp,
            color = palette.muted
          )
          StyledSlider(
            value = smallSp,
            onValueChange = { v ->
              onUpdateSettings { it.copy(lyrics = it.lyrics.copy(kineticSmallSizeSp = v.coerceIn(12f, 26f))) }
            },
            valueRange = 12f..26f,
            modifier = Modifier.testTag("kinetic_small_size_slider")
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val smallSp = ls.kineticSmallSizeSp.coerceIn(12f, 26f)
          val medScale = ls.kineticMediumScale.coerceIn(1.3f, 2.8f)
          val largeScale = ls.kineticLargeScale.coerceIn(2.0f, 4.2f)
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Medium (${String.format(Locale.US, "%.1f", medScale)}x • ${(smallSp * medScale).roundToInt()}sp)",
              fontSize = 10.sp,
              color = palette.muted
            )
            StyledSlider(
              value = medScale,
              onValueChange = { v ->
                val clampedMed = v.coerceIn(1.3f, 2.8f)
                onUpdateSettings {
                  val curLarge = it.lyrics.kineticLargeScale.coerceAtLeast((clampedMed + 0.3f).coerceAtMost(4.2f))
                  it.copy(lyrics = it.lyrics.copy(kineticMediumScale = clampedMed, kineticLargeScale = curLarge))
                }
              },
              valueRange = 1.3f..2.8f,
              modifier = Modifier.testTag("kinetic_medium_scale_slider")
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Large (${String.format(Locale.US, "%.1f", largeScale)}x • ${(smallSp * largeScale).roundToInt()}sp)",
              fontSize = 10.sp,
              color = palette.muted
            )
            StyledSlider(
              value = largeScale,
              onValueChange = { v ->
                val clampedLarge = v.coerceIn(2.0f, 4.2f)
                onUpdateSettings {
                  val curMed = it.lyrics.kineticMediumScale.coerceAtMost((clampedLarge - 0.3f).coerceAtLeast(1.3f))
                  it.copy(lyrics = it.lyrics.copy(kineticLargeScale = clampedLarge, kineticMediumScale = curMed))
                }
              },
              valueRange = 2.0f..4.2f,
              modifier = Modifier.testTag("kinetic_large_scale_slider")
            )
          }
        }
      }

      val kText = Color(ls.kineticTextColorHex)
      val kGlow = Color(ls.kineticGlowColorHex)
      val kGlowInt = ls.kineticGlowIntensity.coerceIn(0f, 1f)
      val kClearScale = ls.kineticSpotlightClearScale.coerceIn(0.35f, 1.85f)
      val pSmallSp = (ls.kineticSmallSizeSp.coerceIn(12f, 26f) * 0.56f).coerceIn(7.5f, 13f)
      val pMedSp = (pSmallSp * ls.kineticMediumScale.coerceIn(1.3f, 2.8f) * 0.85f).coerceIn(11f, 22f)
      val pLargeSp = (pSmallSp * ls.kineticLargeScale.coerceIn(2.0f, 4.2f) * 0.80f).coerceIn(16f, 30f)
      val kWord1 = if (ls.kineticAllCaps) "IN THE" else "In the"
      val kWord2 = if (ls.kineticAllCaps) "NIGHT" else "Night"
      val kWord3 = if (ls.kineticAllCaps) "GLOW" else "Glow"
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFF0A0E17))
          .drawBehind {
            val clearRadius = (size.minDimension * 0.65f * kClearScale).coerceAtLeast(24f)
            drawRect(
              brush = Brush.radialGradient(
                colorStops = arrayOf(
                  0.0f to kGlow.copy(alpha = 0.24f * kGlowInt + 0.10f),
                  0.55f to Color(0xFF1E293B).copy(alpha = 0.45f),
                  1.0f to Color.Black.copy(alpha = 0.92f)
                ),
                center = center,
                radius = clearRadius
              )
            )
          }
          .border(1.dp, palette.border, RoundedCornerShape(10.dp))
          .padding(horizontal = 10.dp, vertical = 10.dp)
          .testTag("kinetic_preview_box"),
        contentAlignment = Alignment.Center
      ) {
        val previewStrokePx = if (ls.kineticStrokeEnabled && ls.strokeWidthPx > 0f) {
          with(LocalDensity.current) { (ls.strokeWidthPx * 0.45f).coerceAtLeast(0.8f).dp.toPx() }
        } else 0f
        val previewStrokeColor = Color(ls.highlightStrokeColorHex).copy(alpha = 0.72f)
        val previewGapDp = (pSmallSp * 0.10f).coerceIn(1f, 2f).dp
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(previewGapDp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            if (previewStrokePx > 0f) {
              Text(
                text = kWord1,
                maxLines = 1,
                style = TextStyle(
                  fontFamily = previewFontFamily,
                  fontSize = pSmallSp.sp,
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 1.2.sp,
                  lineHeight = (pSmallSp * 0.86f).sp,
                  color = previewStrokeColor,
                  drawStyle = Stroke(width = previewStrokePx * 0.65f, join = StrokeJoin.Round),
                  platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
              )
            }
            Text(
              text = kWord1,
              maxLines = 1,
              style = TextStyle(
                fontFamily = previewFontFamily,
                fontSize = pSmallSp.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                lineHeight = (pSmallSp * 0.86f).sp,
                color = kText.copy(alpha = 0.88f),
                platformStyle = PlatformTextStyle(includeFontPadding = false)
              )
            )
          }
          Box(
            modifier = Modifier
              .padding(vertical = (pLargeSp * 0.03f).dp)
              .graphicsLayer {
                scaleX = 0.90f
                scaleY = 1.32f
              },
            contentAlignment = Alignment.Center
          ) {
            if (previewStrokePx > 0f) {
              Text(
                text = kWord2,
                maxLines = 1,
                style = TextStyle(
                  fontFamily = previewFontFamily,
                  fontSize = pLargeSp.sp,
                  fontWeight = FontWeight.Black,
                  letterSpacing = (-0.5).sp,
                  lineHeight = (pLargeSp * 0.86f).sp,
                  color = previewStrokeColor,
                  drawStyle = Stroke(width = previewStrokePx, join = StrokeJoin.Round),
                  platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
              )
            }
            Text(
              text = kWord2,
              maxLines = 1,
              style = TextStyle(
                fontFamily = previewFontFamily,
                fontSize = pLargeSp.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
                lineHeight = (pLargeSp * 0.86f).sp,
                color = kText,
                shadow = if (kGlowInt > 0.04f) {
                  Shadow(color = kGlow.copy(alpha = 0.95f * kGlowInt), offset = Offset.Zero, blurRadius = 24f * kGlowInt)
                } else null,
                platformStyle = PlatformTextStyle(includeFontPadding = false)
              )
            )
          }
          Box(
            modifier = Modifier
              .padding(vertical = (pMedSp * 0.02f).dp)
              .graphicsLayer {
                scaleX = 0.94f
                scaleY = 1.18f
              },
            contentAlignment = Alignment.Center
          ) {
            if (previewStrokePx > 0f) {
              Text(
                text = kWord3,
                maxLines = 1,
                style = TextStyle(
                  fontFamily = previewFontFamily,
                  fontSize = pMedSp.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.5.sp,
                  lineHeight = (pMedSp * 0.86f).sp,
                  color = previewStrokeColor,
                  drawStyle = Stroke(width = previewStrokePx * 0.8f, join = StrokeJoin.Round),
                  platformStyle = PlatformTextStyle(includeFontPadding = false)
                )
              )
            }
            Text(
              text = kWord3,
              maxLines = 1,
              style = TextStyle(
                fontFamily = previewFontFamily,
                fontSize = pMedSp.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                lineHeight = (pMedSp * 0.86f).sp,
                color = kText.copy(alpha = 0.94f),
                platformStyle = PlatformTextStyle(includeFontPadding = false)
              )
            )
          }
        }
      }
    }

    HorizontalDivider(color = palette.border)

    val isKineticStyle = ls.style == LyricsAnimStyle.KINETIC_SPOTLIGHT
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.weight(1f)
      ) {
        Text(
          "Text Stroke",
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text,
          modifier = Modifier.align(Alignment.CenterVertically)
        )
        if (!isKineticStyle) {
          ColorSwatchButton("Base", ls.baseStrokeColorHex) { hex ->
            onUpdateSettings { it.copy(lyrics = it.lyrics.copy(baseStrokeColorHex = hex)) }
          }
        }
        ColorSwatchButton(if (isKineticStyle) "Stroke" else "Highlight", ls.highlightStrokeColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(highlightStrokeColorHex = hex)) }
        }
      }
      StyledSwitch(
        checked = if (isKineticStyle) ls.kineticStrokeEnabled else ls.strokeEnabled,
        onCheckedChange = { checked ->
          onUpdateSettings {
            if (isKineticStyle) {
              it.copy(lyrics = it.lyrics.copy(kineticStrokeEnabled = checked))
            } else {
              it.copy(lyrics = it.lyrics.copy(strokeEnabled = checked))
            }
          }
        },
        modifier = Modifier.testTag("lyrics_stroke_switch")
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text("Width (${ls.strokeWidthPx.roundToInt()}px)", fontSize = 10.5.sp, color = palette.muted)
      StyledSlider(
        value = ls.strokeWidthPx,
        onValueChange = { v -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(strokeWidthPx = v)) } },
        valueRange = 1f..12f,
        modifier = Modifier
          .weight(1f)
          .testTag("lyrics_stroke_width_slider")
      )
    }

    HorizontalDivider(color = palette.border)

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Drop Shadow", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        ColorSwatchButton("Color", ls.shadowColorHex) { hex ->
          onUpdateSettings { it.copy(lyrics = it.lyrics.copy(shadowColorHex = hex)) }
        }
      }
      StyledSwitch(
        checked = ls.shadowEnabled,
        onCheckedChange = { checked -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(shadowEnabled = checked)) } }
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text("Blur ${ls.shadowBlurDp.roundToInt()}px", fontSize = 10.5.sp, color = palette.muted)
        StyledSlider(
          value = ls.shadowBlurDp,
          onValueChange = { v -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(shadowBlurDp = v)) } },
          valueRange = 0f..16f
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("Opacity ${(ls.shadowOpacity * 100).roundToInt()}%", fontSize = 10.5.sp, color = palette.muted)
        StyledSlider(
          value = ls.shadowOpacity,
          onValueChange = { v -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(shadowOpacity = v)) } },
          valueRange = 0f..1f
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text("Offset ${ls.shadowOffsetYDp.roundToInt()}px", fontSize = 10.5.sp, color = palette.muted)
        StyledSlider(
          value = ls.shadowOffsetYDp,
          onValueChange = { v -> onUpdateSettings { it.copy(lyrics = it.lyrics.copy(shadowOffsetYDp = v)) } },
          valueRange = 0f..10f
        )
      }
    }
    }
  }
}

private fun LazyListScope.motionAndUiSettingsItems(
  settings: AppSettings,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  item(key = "motion_now_playing_layout", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(title = "Now Playing Layout") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      NowPlayingLayout.entries.forEach { layoutOption ->
        val selected = settings.nowPlayingLayout == layoutOption
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (selected) palette.accentSoft else palette.card,
          border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accent else palette.border
          ),
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onUpdateSettings { it.copy(nowPlayingLayout = layoutOption) } }
            .testTag("layout_option_${layoutOption.name.lowercase()}")
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = layoutOption.label,
              fontSize = 11.5.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
              color = if (selected) palette.accent else palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = when (layoutOption) {
                NowPlayingLayout.DEFAULT -> "Full cover & controls"
                NowPlayingLayout.VINYL_TURNTABLE -> "Vinyl & tonearm"
                NowPlayingLayout.CURVED_COVER -> "Curved art & headline"
              },
              fontSize = 10.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
    }
  }

  item(key = "motion_cover_disc", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(title = "Cover Disc Motion") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      EnumDropdownSelector(
        selectedLabel = settings.coverAnim.label,
        options = CoverAnimStyle.entries.map { it to it.label },
        onSelect = { chosen -> onUpdateSettings { it.copy(coverAnim = chosen) } },
        testTag = "cover_anim_dropdown",
        modifier = Modifier.weight(1f)
      )
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Bounce", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.coverBeatBounce,
          onCheckedChange = { checked ->
            onUpdateSettings {
              it.copy(
                coverBeatBounce = checked,
                coverBounceIntensity = if (checked && it.coverBounceIntensity <= 0.01f) 1.0f else it.coverBounceIntensity
              )
            }
          },
          modifier = Modifier.testTag("cover_bounce_switch")
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text("Speed (${"%.1f".format(settings.coverAnimSpeed)}x)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      StyledSlider(
        value = settings.coverAnimSpeed,
        onValueChange = { v -> onUpdateSettings { it.copy(coverAnimSpeed = v) } },
        valueRange = 0.4f..2.2f,
        modifier = Modifier
          .weight(1f)
          .testTag("cover_speed_slider")
      )
    }

    val effectiveBouncePct = if (settings.coverBeatBounce) (settings.coverBounceIntensity * 100f).roundToInt() else 0
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text("Bounce ($effectiveBouncePct%)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      StyledSlider(
        value = if (settings.coverBeatBounce) settings.coverBounceIntensity else 0f,
        onValueChange = { v ->
          onUpdateSettings {
            it.copy(
              coverBounceIntensity = v,
              coverBeatBounce = v > 0.01f
            )
          }
        },
        valueRange = 0f..2.0f,
        modifier = Modifier
          .weight(1f)
          .testTag("cover_bounce_slider")
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text("Size (${settings.coverDiscSizePercent.roundToInt()}%)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      StyledSlider(
        value = settings.coverDiscSizePercent,
        onValueChange = { v -> onUpdateSettings { it.copy(coverDiscSizePercent = v) } },
        valueRange = 60f..130f,
        modifier = Modifier
          .weight(1f)
          .testTag("cover_size_slider")
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      EnumDropdownSelector(
        selectedLabel = "Vinyl: ${settings.vinylAppearance.label}",
        options = VinylAppearance.entries.map { it to it.label },
        onSelect = { chosen -> onUpdateSettings { it.copy(vinylAppearance = chosen) } },
        testTag = "vinyl_appearance_dropdown",
        modifier = Modifier.weight(1f)
      )
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Spin Art", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        StyledSwitch(
          checked = settings.spinCoverArt,
          onCheckedChange = { checked -> onUpdateSettings { it.copy(spinCoverArt = checked) } },
          modifier = Modifier.testTag("settings_spin_cover_art_switch")
        )
      }
    }
    }
  }

  item(key = "motion_card_corners", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    SettingsGroupCard(title = "Card Corners") {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text("Corners (${settings.cornerRadiusDp.roundToInt()}px)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      StyledSlider(
        value = settings.cornerRadiusDp,
        onValueChange = { v -> onUpdateSettings { it.copy(cornerRadiusDp = v) } },
        valueRange = 4f..28f,
        modifier = Modifier.weight(1f)
      )
    }
    }
  }
}

@Composable
private fun <T> EnumDropdownSelector(
  selectedLabel: String,
  options: List<Pair<T, String>>,
  onSelect: (T) -> Unit,
  testTag: String,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  var expanded by remember { mutableStateOf(false) }

  Box(modifier = modifier) {
    Surface(
      shape = CircleShape,
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 44.dp)
        .clip(CircleShape)
        .clickable { expanded = true }
        .testTag(testTag)
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = selectedLabel,
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, tint = palette.text, modifier = Modifier.size(18.dp))
      }
    }

    BlurredDropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false }
    ) {
      options.forEachIndexed { idx, (value, label) ->
        if (idx > 0) {
          BlurredMenuDivider()
        }
        val isSelected = label == selectedLabel
        DropdownMenuItem(
          text = {
            Text(
              text = label,
              fontSize = 12.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
              color = if (isSelected) palette.accent else palette.text
            )
          },
          colors = blurredMenuItemColors(highlighted = isSelected),
          onClick = {
            onSelect(value)
            expanded = false
          }
        )
      }
    }
  }
}

@Composable
private fun PreviewStrokedText(
  text: String,
  fillColor: Color,
  strokeColor: Color,
  strokeWidthPx: Float,
  fontFamily: FontFamily,
  fontWeight: FontWeight,
  textAlign: TextAlign,
  shadow: Shadow?,
  fillWidth: Boolean = false,
  modifier: Modifier = Modifier
) {
  val textModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier
  Box(modifier = modifier) {
    if (strokeWidthPx > 0f) {
      Text(
        text = text,
        style = TextStyle(
          fontFamily = fontFamily,
          fontSize = 12.sp,
          fontWeight = fontWeight,
          color = strokeColor,
          textAlign = textAlign,
          drawStyle = Stroke(width = strokeWidthPx, join = StrokeJoin.Round)
        ),
        modifier = textModifier
      )
    }
    Text(
      text = text,
      style = TextStyle(
        fontFamily = fontFamily,
        fontSize = 12.sp,
        fontWeight = fontWeight,
        color = fillColor,
        shadow = shadow,
        textAlign = textAlign
      ),
      modifier = textModifier
    )
  }
}

@Composable
private fun BitPerfectBypassTag(color: Color) {
  Surface(
    shape = CircleShape,
    color = color.copy(alpha = 0.14f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
  ) {
    Text(
      text = "Bypassed",
      fontSize = 9.5.sp,
      fontWeight = FontWeight.Bold,
      color = color,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
    )
  }
}

