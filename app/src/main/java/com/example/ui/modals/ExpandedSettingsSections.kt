package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.ReplayStatsSnapshot
import com.example.model.AppLanguageOption
import com.example.model.AppSettings
import com.example.model.FastScrollMode
import com.example.model.NetworkTransportType
import com.example.model.PolicyDocument
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.components.StyledSlider
import com.example.ui.components.StyledSwitch
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalPlayerPalette
import com.example.viewmodel.StorageStatsUiState
import kotlin.math.roundToInt

internal fun settingsMatches(query: String, vararg terms: String): Boolean {
  val q = query.trim().lowercase()
  if (q.isEmpty()) return true
  return terms.any { it.lowercase().contains(q) }
}

internal fun LazyListScope.appModeCardItem(
  searchQuery: String,
  settings: AppSettings,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  if (!settingsMatches(searchQuery, "app mode", "online", "local only", "streaming", "offline")) return
  item(key = "settings_app_mode_card", contentType = "settings_card") {
    val palette = LocalPlayerPalette.current
    val strings = LocalAppStrings.current
    SettingsGroupCard(title = strings.appModeTitle) {
      Text(
        text = strings.appModeSubtitle,
        fontSize = 11.sp,
        color = palette.muted,
        lineHeight = 14.5.sp
      )
      Surface(
        shape = CircleShape,
        color = palette.bg.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.subtleBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          val online = settings.appModeOnlineEnabled
          AppModeSegment(
            label = strings.appModeOnlineLocal,
            selected = online,
            onClick = { onUpdateSettings { it.copy(appModeOnlineEnabled = true) } },
            modifier = Modifier.weight(1f).testTag("app_mode_online_button")
          )
          AppModeSegment(
            label = strings.appModeLocalOnly,
            selected = !online,
            onClick = { onUpdateSettings { it.copy(appModeOnlineEnabled = false) } },
            modifier = Modifier.weight(1f).testTag("app_mode_local_button")
          )
        }
      }
    }
  }
}

@Composable
private fun AppModeSegment(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val palette = LocalPlayerPalette.current
  Surface(
    shape = CircleShape,
    color = if (selected) palette.accent else palette.card.copy(alpha = 0f),
    modifier = modifier
      .defaultMinSize(minHeight = 40.dp)
      .clip(CircleShape)
      .clickable(onClick = onClick)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        fontSize = 11.5.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) palette.onAccent else palette.muted,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

internal fun LazyListScope.audioQualityAndDownloadsItems(
  searchQuery: String,
  settings: AppSettings,
  networkTransport: NetworkTransportType,
  downloadsFolderLabel: String,
  onOpenQualityPicker: (String) -> Unit,
  onDownloadLikedSongs: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val showQuality = settingsMatches(searchQuery, "audio quality", "wifi", "mobile data", "lossless", "bitrate")
  val showDownloads = settingsMatches(searchQuery, "downloads", "download quality", "wifi only", "liked songs", "storage folder")
  if (!showQuality && !showDownloads) return

  item(key = "section_header_quality_downloads", contentType = "section_header") {
    val strings = LocalAppStrings.current
    UnifiedSectionHeader(title = strings.catAudioQuality, subtitle = strings.catDownloads)
  }

  if (showQuality) {
    item(key = "card_audio_quality", contentType = "settings_card") {
      val palette = LocalPlayerPalette.current
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catAudioQuality) {
        ClickableSettingRow(
          icon = AppIcons.NotificationsNone,
          title = strings.onWifi,
          badgeText = if (networkTransport == NetworkTransportType.WIFI_UNMETERED) strings.inUseBadge else null,
          valueText = settings.ytWifiAudioQuality.shortLabel,
          onClick = { onOpenQualityPicker("wifi") },
          testTag = "settings_quality_wifi_row"
        )
        ClickableSettingRow(
          icon = AppIcons.Tune,
          title = strings.onMobileData,
          badgeText = if (networkTransport == NetworkTransportType.MOBILE_METERED) strings.inUseBadge else null,
          valueText = settings.ytMobileAudioQuality.shortLabel,
          onClick = { onOpenQualityPicker("mobile") },
          testTag = "settings_quality_mobile_row"
        )
      }
    }
  }

  if (showDownloads) {
    item(key = "card_downloads", contentType = "settings_card") {
      val palette = LocalPlayerPalette.current
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catDownloads) {
        ClickableSettingRow(
          icon = AppIcons.Download,
          title = strings.downloadQuality,
          valueText = settings.downloadQuality.shortLabel,
          onClick = { onOpenQualityPicker("download") },
          testTag = "settings_download_quality_row"
        )
        SwitchSettingRow(
          title = strings.downloadWifiOnly,
          subtitle = "Pause offline saves on metered cellular connections",
          checked = settings.downloadOverWifiOnly,
          onCheckedChange = { v -> onUpdateSettings { it.copy(downloadOverWifiOnly = v) } },
          testTag = "settings_download_wifi_only_switch"
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(strings.storageFolder, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
            Text(downloadsFolderLabel, fontSize = 10.5.sp, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          PillButton(
            onClick = onDownloadLikedSongs,
            primary = true,
            minHeight = 36.dp,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("settings_download_liked_button")
          ) {
            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(strings.downloadLikedSongs, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

internal fun LazyListScope.contentPrefsAndPerformanceItems(
  searchQuery: String,
  settings: AppSettings,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val showContent = settingsMatches(searchQuery, "content preferences", "hide videos", "square thumbnails", "radio auto-queue")
  val showPerf = settingsMatches(searchQuery, "performance", "high performance", "animations", "blur", "refresh rate")
  if (!showContent && !showPerf) return

  if (showContent) {
    item(key = "card_content_preferences", contentType = "settings_card") {
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catContentPrefs) {
        SwitchSettingRow(
          title = "Hide videos from Home",
          subtitle = "Hide video-heavy items on Home while keeping Search & Playlists intact",
          checked = settings.hideVideosFromHome,
          onCheckedChange = { v -> onUpdateSettings { it.copy(hideVideosFromHome = v) } },
          testTag = "settings_hide_videos_switch"
        )
        SwitchSettingRow(
          title = "Square video thumbnails",
          subtitle = "Crop online video artwork as 1:1 squares across the player",
          checked = settings.squareVideoThumbnails,
          onCheckedChange = { v -> onUpdateSettings { it.copy(squareVideoThumbnails = v) } },
          testTag = "settings_square_thumbs_switch"
        )
        SwitchSettingRow(
          title = "YouTube Radio Auto-Queue",
          subtitle = "Automatically queue related songs when finishing an online track",
          checked = settings.ytRadioAutoQueue,
          onCheckedChange = { v -> onUpdateSettings { it.copy(ytRadioAutoQueue = v) } },
          testTag = "settings_yt_radio_switch"
        )
      }
    }
  }

  if (showPerf) {
    item(key = "card_performance", contentType = "settings_card") {
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catPerformance) {
        SwitchSettingRow(
          title = strings.highPerformanceMode,
          subtitle = "Uses full animations and blur, and requests a higher display refresh rate",
          checked = settings.highPerformanceMode,
          onCheckedChange = { v -> onUpdateSettings { it.copy(highPerformanceMode = v) } },
          testTag = "settings_high_perf_switch"
        )
      }
    }
  }
}

internal fun LazyListScope.localFiltersAndStorageItems(
  searchQuery: String,
  settings: AppSettings,
  storageStats: StorageStatsUiState,
  onClearSongCache: () -> Unit,
  onClearImageCache: () -> Unit,
  onOpenCachedSongs: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val showLocalFilters = settingsMatches(searchQuery, "local music", "fast scroll", "alphabet", "filter non-music", "short audio", "nomedia")
  val showStorage = settingsMatches(searchQuery, "storage", "cache limit", "song cache", "image cache", "cached songs")
  if (!showLocalFilters && !showStorage) return

  if (showLocalFilters) {
    item(key = "card_local_filters", contentType = "settings_card") {
      val palette = LocalPlayerPalette.current
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catLocalMusic) {
        Text(strings.fastScrollMode, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          FastScrollMode.entries.forEach { mode ->
            val selected = settings.libraryFastScrollMode == mode
            PillButton(
              onClick = { onUpdateSettings { it.copy(libraryFastScrollMode = mode) } },
              primary = selected,
              minHeight = 36.dp,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("fast_scroll_${mode.name.lowercase()}")
            ) {
              Text(mode.label, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
        SwitchSettingRow(
          title = strings.filterNonMusicAudio,
          subtitle = "Skip call recordings, WhatsApp voice notes, ringtones & notifications",
          checked = settings.filterNonMusicAudio,
          onCheckedChange = { v -> onUpdateSettings { it.copy(filterNonMusicAudio = v) } },
          testTag = "settings_filter_non_music_switch"
        )
        SwitchSettingRow(
          title = strings.skipNomediaFolders,
          subtitle = "Exclude folders containing a .nomedia marker file",
          checked = settings.skipNomediaFolders,
          onCheckedChange = { v -> onUpdateSettings { it.copy(skipNomediaFolders = v) } },
          testTag = "settings_skip_nomedia_switch"
        )
        Text(
          text = "${strings.ignoreShortAudio}: ${settings.ignoreShortAudioSec}s",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
        StyledSlider(
          value = settings.ignoreShortAudioSec.toFloat(),
          onValueChange = { v ->
            val sec = v.roundToInt().coerceIn(0, 60)
            onUpdateSettings { it.copy(ignoreShortAudioSec = sec, skipShortClipsUnder15s = sec > 0) }
          },
          valueRange = 0f..60f,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }

  if (showStorage) {
    item(key = "card_storage_cache", contentType = "settings_card") {
      val palette = LocalPlayerPalette.current
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catStorage) {
        Text(
          text = "${strings.songCacheLimit}: ${settings.songCacheLimitMb} MB",
          fontSize = 11.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = palette.text
        )
        StyledSlider(
          value = settings.songCacheLimitMb.toFloat(),
          onValueChange = { v ->
            onUpdateSettings { it.copy(songCacheLimitMb = v.roundToInt().coerceIn(128, 2048)) }
          },
          valueRange = 128f..2048f,
          modifier = Modifier.fillMaxWidth()
        )
        SwitchSettingRow(
          title = strings.showCachedSongsFolder,
          subtitle = "Browse and remove individual cached online songs",
          checked = settings.showCachedSongsFolder,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showCachedSongsFolder = v) } }
        )
        if (settings.showCachedSongsFolder) {
          ClickableSettingRow(
            icon = AppIcons.Folder,
            title = "Cached songs (${storageStats.cachedSongs.size})",
            valueText = formatMb(storageStats.songCacheBytes),
            onClick = onOpenCachedSongs,
            testTag = "settings_inspect_cached_songs_row"
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = onClearSongCache,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("settings_clear_song_cache_button")
          ) {
            Text("${strings.clearSongCache} (${formatMb(storageStats.songCacheBytes)})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          PillButton(
            onClick = onClearImageCache,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("settings_clear_image_cache_button")
          ) {
            Text("${strings.clearImageCache} (${formatMb(storageStats.imageCacheBytes)})", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }
  }
}

internal fun LazyListScope.backupReplayMiscAndSupportItems(
  searchQuery: String,
  settings: AppSettings,
  replayStats: ReplayStatsSnapshot,
  onOpenReplayStats: () -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  onResetListeningStats: () -> Unit,
  onOpenDiagnostics: () -> Unit,
  onOpenLanguagePicker: () -> Unit,
  onOpenQuickTutorial: () -> Unit,
  onOpenPolicy: (PolicyDocument) -> Unit,
  onOpenSupport: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit
) {
  val showBackup = settingsMatches(searchQuery, "backup", "restore", "export", "import", "replay stats", "reset stats")
  val showMisc = settingsMatches(searchQuery, "miscellaneous", "repeat session", "close recents", "status bar", "queue history", "song status", "stats for nerds")
  val showDiagLang = settingsMatches(searchQuery, "diagnostics", "language", "tutorial", "privacy", "terms", "support", "credits")

  if (showBackup) {
    item(key = "card_backup_replay", contentType = "settings_card") {
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catBackupReplay) {
        ClickableSettingRow(
          icon = AppIcons.GraphicEq,
          title = strings.replayStatsTitle,
          valueText = "${replayStats.totalPlays} plays",
          onClick = onOpenReplayStats,
          testTag = "settings_replay_stats_row"
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = onExportBackup,
            primary = true,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("settings_export_backup_button")
          ) {
            Text(strings.exportBackup, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onImportBackup,
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .testTag("settings_import_backup_button")
          ) {
            Text(strings.importBackup, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
        PillButton(
          onClick = onResetListeningStats,
          danger = true,
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("settings_reset_stats_button")
        ) {
          Text(strings.resetStats, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  if (showMisc) {
    item(key = "card_misc_settings", contentType = "settings_card") {
      val strings = LocalAppStrings.current
      SettingsGroupCard(title = strings.catMisc) {
        SwitchSettingRow(
          title = strings.dontRepeatInSession,
          subtitle = "Skip songs already played in this listening session",
          checked = settings.dontRepeatInSession,
          onCheckedChange = { v -> onUpdateSettings { it.copy(dontRepeatInSession = v) } }
        )
        SwitchSettingRow(
          title = strings.stopOnCloseRecents,
          subtitle = "Stop media service immediately when swiped from Recents",
          checked = settings.stopMusicOnCloseFromRecents,
          onCheckedChange = { v -> onUpdateSettings { it.copy(stopMusicOnCloseFromRecents = v) } }
        )
        SwitchSettingRow(
          title = strings.hideStatusBarInPlayer,
          subtitle = "Immersive player view hides system status bar",
          checked = settings.hideStatusBarInPlayer,
          onCheckedChange = { v -> onUpdateSettings { it.copy(hideStatusBarInPlayer = v) } }
        )
        SwitchSettingRow(
          title = strings.showQueueHistory,
          subtitle = "Show previously played tracks above Up Next",
          checked = settings.showQueueHistory,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showQueueHistory = v) } }
        )
        SwitchSettingRow(
          title = strings.hideSongStatus,
          subtitle = "Hide 'Playing from ...' origin pill in Now Playing",
          checked = settings.hideSongStatus,
          onCheckedChange = { v -> onUpdateSettings { it.copy(hideSongStatus = v) } }
        )
        SwitchSettingRow(
          title = strings.showStatsForNerds,
          subtitle = "Show codec, sample rate, bitrate & channels in Now Playing",
          checked = settings.showStatsForNerds,
          onCheckedChange = { v -> onUpdateSettings { it.copy(showStatsForNerds = v) } }
        )
      }
    }
  }

  if (showDiagLang) {
    item(key = "card_diagnostics_language_support", contentType = "settings_card") {
      val strings = LocalAppStrings.current
      val langLabel = AppLanguageOption.fromCode(settings.appLanguageCode).nativeLabel
      SettingsGroupCard(title = strings.catDiagnosticsLang) {
        ClickableSettingRow(
          icon = AppIcons.InfoOutline,
          title = strings.diagnosticsTitle,
          valueText = "Logs & Copy",
          onClick = onOpenDiagnostics,
          testTag = "settings_diagnostics_row"
        )
        ClickableSettingRow(
          icon = AppIcons.Tune,
          title = strings.appLanguageTitle,
          valueText = langLabel,
          onClick = onOpenLanguagePicker,
          testTag = "settings_language_row"
        )
        ClickableSettingRow(
          icon = AppIcons.Description,
          title = strings.quickTutorial,
          valueText = "Guide",
          onClick = onOpenQuickTutorial,
          testTag = "settings_tutorial_row"
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = { onOpenPolicy(PolicyDocument.PRIVACY_POLICY) },
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
          ) {
            Text("Privacy & Policy", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
          }
          PillButton(
            onClick = onOpenSupport,
            primary = true,
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
          ) {
            Text("Support artSie", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
internal fun ClickableSettingRow(
  icon: ImageVector,
  title: String,
  valueText: String,
  badgeText: String? = null,
  onClick: () -> Unit,
  testTag: String = ""
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 48.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 6.dp)
      .then(if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      modifier = Modifier.weight(1f).padding(end = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(icon, contentDescription = null, tint = palette.text, modifier = Modifier.size(16.dp))
      Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
      if (!badgeText.isNullOrBlank()) {
        Surface(
          shape = CircleShape,
          color = palette.accent.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
        ) {
          Text(
            text = badgeText,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.accent,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
          )
        }
      }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(valueText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.accent)
      Icon(AppIcons.ChevronRight, contentDescription = null, tint = palette.muted, modifier = Modifier.size(16.dp))
    }
  }
}

@Composable
internal fun SwitchSettingRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String = ""
) {
  val palette = LocalPlayerPalette.current
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 48.dp)
      .padding(vertical = 2.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
      Text(subtitle, fontSize = 10.5.sp, color = palette.muted, lineHeight = 13.5.sp)
    }
    StyledSwitch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag.isNotBlank()) Modifier.testTag(testTag) else Modifier
    )
  }
}
