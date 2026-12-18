package com.example

import android.Manifest
import android.app.Activity
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import com.example.model.Track
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.LocalLibraryRepository
import com.example.data.local.TrackExportDraft
import com.example.model.AttachedMidi
import com.example.model.MainTab
import com.example.model.PlayerSheetTab
import com.example.ui.components.isTvDevice
import com.example.ui.screens.MainShellScreen
import com.example.ui.theme.LocalPlayerPalette
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.MusicPlayerViewModel
import com.example.voice.VoiceListeningMode

private class CreateDocumentWithMimeContract : ActivityResultContract<Pair<String, String>, Uri?>() {
  override fun createIntent(context: Context, input: Pair<String, String>): Intent {
    val (mimeType, suggestedName) = input
    return Intent(Intent.ACTION_CREATE_DOCUMENT)
      .addCategory(Intent.CATEGORY_OPENABLE)
      .setType(mimeType)
      .putExtra(Intent.EXTRA_TITLE, suggestedName)
  }

  override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
    return intent.takeIf { resultCode == Activity.RESULT_OK }?.data
  }
}

class MainActivity : ComponentActivity() {

  private val pendingSearchIntentState = mutableStateOf<Intent?>(null)
  private val pendingAudioViewUriState = mutableStateOf<Uri?>(null)

  private fun extractAudioViewUri(intent: Intent?): Uri? {
    if (intent?.action != Intent.ACTION_VIEW) return null
    return intent.data ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !isTvDevice(this)) {
      runCatching {
        splashScreen.setOnExitAnimationListener { splashScreenView ->
          splashScreenView.remove()
        }
      }
    }
    enableEdgeToEdge()
    val isTv = isTvDevice(this)
    if (!isTv) {
      requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
      pendingSearchIntentState.value = intent
    }
    extractAudioViewUri(intent)?.let { uri ->
      pendingAudioViewUriState.value = uri
    }

    setContent {
      val viewModel: MusicPlayerViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
      val themeConfig by viewModel.themeConfig.collectAsStateWithLifecycle()
      val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
      val ytState by viewModel.youtubeState.collectAsStateWithLifecycle()
      val context = LocalContext.current
      val lifecycleOwner = LocalLifecycleOwner.current

      val wantNowPlayingLandscape = uiState.isFullScreenOpen && uiState.isNowPlayingLandscape
      LaunchedEffect(wantNowPlayingLandscape, isTv) {
        if (!isTv) {
          val desiredOrientation = if (wantNowPlayingLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
          } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
          }
          if (requestedOrientation != desiredOrientation) {
            requestedOrientation = desiredOrientation
          }
        }
      }

      fun safeLaunch(unavailableMsg: String, block: () -> Unit) {
        runCatching(block).onFailure {
          viewModel.showToast(unavailableMsg)
        }
      }

      var pendingLrcCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
      var pendingMidiCallback by remember { mutableStateOf<((AttachedMidi) -> Unit)?>(null) }
      var pendingExportDraft by remember { mutableStateOf<TrackExportDraft?>(null) }
      var pendingDeleteDeviceTrack by remember { mutableStateOf<Track?>(null) }
      var audioDeniedInSession by remember { mutableStateOf(false) }
      var micDeniedInSession by remember { mutableStateOf(false) }
      var pendingOneShotMic by remember { mutableStateOf(false) }

      val deleteDeviceTrackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
      ) { result ->
        val targetTrack = pendingDeleteDeviceTrack
        pendingDeleteDeviceTrack = null
        if (targetTrack != null) {
          viewModel.completeDeleteTrackFromDevice(
            track = targetTrack,
            deleted = result.resultCode == Activity.RESULT_OK
          )
        }
      }

      val searchIntent = pendingSearchIntentState.value
      LaunchedEffect(searchIntent) {
        if (searchIntent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
          val extras = searchIntent.extras
          viewModel.handleAssistantMediaSearch(
            mediaFocus = extras?.getString(MediaStore.EXTRA_MEDIA_FOCUS),
            query = extras?.getString(SearchManager.QUERY),
            title = extras?.getString(MediaStore.EXTRA_MEDIA_TITLE),
            artist = extras?.getString(MediaStore.EXTRA_MEDIA_ARTIST),
            album = extras?.getString(MediaStore.EXTRA_MEDIA_ALBUM),
            playlist = extras?.getString(MediaStore.EXTRA_MEDIA_PLAYLIST)
          )
          pendingSearchIntentState.value = null
        }
      }

      val externalAudioUri = pendingAudioViewUriState.value
      LaunchedEffect(externalAudioUri) {
        if (externalAudioUri != null) {
          pendingAudioViewUriState.value = null
          viewModel.openExternalAudioUri(externalAudioUri)
        }
      }

      // Zero-permission Storage Access Framework: Link Persistent Music Folder
      val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
      ) { uri ->
        if (uri != null) {
          runCatching {
            contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
          }
          viewModel.linkFolderAndSync(uri)
        }
      }

      // Zero-permission SAF: Pick Multiple Local Audio Files
      val audioFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
      ) { uris ->
        if (uris.isNotEmpty()) {
          uris.forEach { uri ->
            runCatching {
              contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
              )
            }
          }
          viewModel.importAudioUris(uris)
        }
      }

      // Zero-permission SAF: Pick .LRC Lyrics File
      val lrcFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        val cb = pendingLrcCallback
        pendingLrcCallback = null
        if (uri != null) {
          val targetTrack = uiState.editingTrack ?: uiState.lyricsEditorTrack ?: viewModel.currentTrack.value
          viewModel.importLrcUriForTrack(uri, targetTrack, cb)
        }
      }

      // Zero-permission SAF: Pick Companion .MID File
      val midiFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        val cb = pendingMidiCallback
        pendingMidiCallback = null
        val targetTrack = uiState.editingTrack
        if (uri != null && targetTrack != null && cb != null) {
          viewModel.prepareMidiForTrack(uri, targetTrack, cb)
        }
      }

      // Zero-permission SAF: Pick Custom .SF2 SoundFont
      val soundFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) {
          viewModel.importSoundFont(uri)
        }
      }

      // Zero-permission SAF: Pick Custom .TTF / .OTF Lyrics Font
      val lyricsFontLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) {
          viewModel.importLyricsFont(uri)
        }
      }

      // Zero-permission SAF: Save Safe Copy As (MP3/FLAC/WAV embedded or ZIP bundle)
      val exportCopyLauncher = rememberLauncherForActivityResult(
        contract = CreateDocumentWithMimeContract()
      ) { uri ->
        val draft = pendingExportDraft
        pendingExportDraft = null
        if (uri != null && draft != null) {
          viewModel.exportTrackCopy(draft, uri)
        }
      }

      // Zero-permission SAF Storage Browser for Wallpaper & BGV; Photo Picker for Default Cover
      val wallpaperPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) viewModel.importWallpaperImage(uri)
      }

      val fallbackCoverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
      ) { uri ->
        if (uri != null) viewModel.importFallbackCoverImage(uri)
      }

      val bgVideoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) viewModel.importBgVideo(uri)
      }

      // Zero-permission SAF: Export & Import JSON Backup
      val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = CreateDocumentWithMimeContract()
      ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
      }

      val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
      ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
      }

      LaunchedEffect(appSettings.highPerformanceMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          runCatching {
            val activeDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
              this@MainActivity.display
            } else {
              @Suppress("DEPRECATION")
              windowManager.defaultDisplay
            } ?: return@runCatching
            val modes = activeDisplay.supportedModes
            if (modes.isNotEmpty()) {
              val targetMode = if (appSettings.highPerformanceMode) {
                modes.maxByOrNull { it.refreshRate }
              } else {
                modes.minByOrNull { kotlin.math.abs(it.refreshRate - 60f) }
              }
              if (targetMode != null) {
                val attrs: WindowManager.LayoutParams = window.attributes
                if (attrs.preferredDisplayModeId != targetMode.modeId) {
                  attrs.preferredDisplayModeId = targetMode.modeId
                  window.attributes = attrs
                }
              }
            }
          }
        }
      }

      // Scoped Audio Read Permission (READ_MEDIA_AUDIO on API 33+, READ_EXTERNAL_STORAGE on API <= 32)
      val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
      ) { granted ->
        audioDeniedInSession = !granted
        viewModel.onAudioPermissionResult(granted)
      }

      val requestAudioAccess: () -> Unit = {
        val permission = LocalLibraryRepository.requiredAudioPermission()
        when {
          LocalLibraryRepository.hasAudioReadPermission(context) -> {
            audioDeniedInSession = false
            viewModel.onAudioPermissionResult(true)
          }
          audioDeniedInSession && !ActivityCompat.shouldShowRequestPermissionRationale(this@MainActivity, permission) -> {
            // User previously chose "Don't ask again" — open App Settings so they can grant audio access if desired
            val intent = Intent(
              Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
              Uri.fromParts("package", packageName, null)
            )
            startActivity(intent)
          }
          else -> audioPermissionLauncher.launch(permission)
        }
      }

      // Android 13+ Media Notification Permission (sequenced after first-launch sync onboarding)
      val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
      ) { }

      // Microphone Permission for Tap-to-Speak Voice Commands
      val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
      ) { granted ->
        micDeniedInSession = !granted
        viewModel.onVoicePermissionResult(granted)
        val shouldStart = pendingOneShotMic
        pendingOneShotMic = false
        if (granted && shouldStart) {
          viewModel.startOneShotVoiceCommand()
        }
      }

      val requestMicForCommand: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        when {
          granted -> {
            micDeniedInSession = false
            viewModel.startOneShotVoiceCommand()
          }
          micDeniedInSession && !ActivityCompat.shouldShowRequestPermissionRationale(
            this@MainActivity,
            Manifest.permission.RECORD_AUDIO
          ) -> {
            viewModel.showToast("Enable Microphone permission in Settings for voice commands")
            safeLaunch("App Settings screen unavailable on this device") {
              val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", packageName, null)
              )
              startActivity(intent)
            }
          }
          else -> {
            pendingOneShotMic = true
            safeLaunch("Microphone permission prompt unavailable on this device") {
              recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          }
        }
      }

      var askedNotificationsThisSession by remember { mutableStateOf(false) }
      LaunchedEffect(
        appSettings.hasCompletedSyncOnboarding,
        uiState.showWelcomeSyncModal,
        uiState.showQuickTutorialModal,
        uiState.isSplashVisible
      ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          !uiState.isSplashVisible &&
          appSettings.hasCompletedSyncOnboarding &&
          !uiState.showWelcomeSyncModal &&
          !uiState.showQuickTutorialModal &&
          !askedNotificationsThisSession
        ) {
          askedNotificationsThisSession = true
          val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
          ) == PackageManager.PERMISSION_GRANTED
          if (!granted) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        }
      }

      // Auto-sync MediaStore & linked folders on resume if enabled
      val currentAutoSync by rememberUpdatedState(appSettings.autoSyncOnStart)
      val currentSyncDenied by rememberUpdatedState(uiState.syncPermissionDenied)
      DisposableEffect(lifecycleOwner) {
        var firstResume = true
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_START -> viewModel.setAppForeground(true)
            Lifecycle.Event.ON_STOP -> viewModel.setAppForeground(false)
            Lifecycle.Event.ON_RESUME -> {
              if (ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
              ) {
                micDeniedInSession = false
                viewModel.onVoicePermissionResult(true)
              }
              if (firstResume) {
                firstResume = false
              } else {
                if (currentSyncDenied && LocalLibraryRepository.hasAudioReadPermission(context)) {
                  audioDeniedInSession = false
                  viewModel.onAudioPermissionResult(true)
                } else if (currentAutoSync) {
                  viewModel.syncLibrary(silentIfEmpty = true, force = false)
                }
              }
            }
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          viewModel.setAppForeground(false)
          lifecycleOwner.lifecycle.removeObserver(observer)
        }
      }

      // Predictive Back Handling for Full-Screen Drawer, Sheet Tabs, SubFilters, and Online Tab
      BackHandler(
        enabled = uiState.isFullScreenOpen ||
          uiState.subFilter != null ||
          (uiState.activeTab == MainTab.ONLINE && (ytState.activePlaylist != null || ytState.showDownloadsTab))
      ) {
        when {
          uiState.isFullScreenOpen && uiState.activePlayerTab != PlayerSheetTab.NOW_PLAYING ->
            viewModel.selectPlayerTab(PlayerSheetTab.NOW_PLAYING)
          uiState.isFullScreenOpen -> viewModel.closeFullScreen()
          uiState.subFilter != null -> viewModel.clearSubFilter()
          uiState.activeTab == MainTab.ONLINE && ytState.activePlaylist != null ->
            viewModel.closeYouTubePlaylist()
          uiState.activeTab == MainTab.ONLINE && ytState.showDownloadsTab ->
            viewModel.setYouTubeDownloadsTab(false)
        }
      }

      MyApplicationTheme(
        themeConfig = themeConfig,
        appSettings = appSettings
      ) {
        val playerPalette = LocalPlayerPalette.current
        val currentView = LocalView.current
        val useLightStatusAndNavContent = uiState.isFullScreenOpen || playerPalette.isDark
        val hideStatusInPlayer = uiState.isFullScreenOpen && appSettings.hideStatusBarInPlayer
        if (!currentView.isInEditMode) {
          SideEffect {
            val window = (currentView.context as? Activity)?.window ?: this@MainActivity.window
            val controller = WindowCompat.getInsetsController(window, currentView)
            controller.isAppearanceLightStatusBars = !useLightStatusAndNavContent
            controller.isAppearanceLightNavigationBars = !useLightStatusAndNavContent
            if (hideStatusInPlayer) {
              controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
              controller.hide(WindowInsetsCompat.Type.statusBars())
            } else {
              controller.show(WindowInsetsCompat.Type.statusBars())
            }
          }
        }

        Box(
          modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
              if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
              when (keyEvent.key) {
                Key.MediaPlayPause -> {
                  viewModel.togglePlayPause()
                  true
                }
                Key.MediaPlay -> {
                  if (!viewModel.playbackState.value.isPlaying) viewModel.togglePlayPause()
                  true
                }
                Key.MediaPause, Key.MediaStop -> {
                  if (viewModel.playbackState.value.isPlaying) viewModel.togglePlayPause()
                  true
                }
                Key.MediaNext -> {
                  viewModel.playNext()
                  true
                }
                Key.MediaPrevious -> {
                  viewModel.playPrev()
                  true
                }
                Key.MediaFastForward -> {
                  viewModel.seekBy(10_000L)
                  true
                }
                Key.MediaRewind -> {
                  viewModel.seekBy(-10_000L)
                  true
                }
                else -> false
              }
            }
        ) {
          MainShellScreen(
            viewModel = viewModel,
            onPickAudioFiles = {
              safeLaunch("File picker unavailable on this device — use Auto-Scan instead") {
                audioFilesLauncher.launch(arrayOf("audio/*"))
              }
            },
            onPickFolderTree = {
              safeLaunch("Folder picker unavailable on this device — use Auto-Scan instead") {
                folderTreeLauncher.launch(null)
              }
            },
            onRequestAudioPermission = requestAudioAccess,
            onPickLrcFile = { onLoadedIntoEditor ->
              pendingLrcCallback = onLoadedIntoEditor
              safeLaunch("File picker unavailable on this device") {
                lrcFileLauncher.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
              }
            },
            onPickMidiFile = { onPrepared ->
              pendingMidiCallback = onPrepared
              safeLaunch("File picker unavailable on this device") {
                midiFileLauncher.launch(arrayOf("audio/midi", "audio/x-midi", "application/octet-stream", "*/*"))
              }
            },
            onPickSoundFont = {
              safeLaunch("File picker unavailable on this device") {
                soundFontLauncher.launch(arrayOf("application/octet-stream", "*/*"))
              }
            },
            onPickLyricsFont = {
              safeLaunch("File picker unavailable on this device") {
                lyricsFontLauncher.launch(
                  arrayOf(
                    "font/ttf",
                    "font/otf",
                    "application/x-font-ttf",
                    "application/x-font-opentype",
                    "application/font-sfnt",
                    "application/octet-stream",
                    "*/*"
                  )
                )
              }
            },
            onExportTrackCopy = { draft ->
              pendingExportDraft = draft
              val suggestion = viewModel.buildExportSuggestion(draft)
              safeLaunch("Save dialog unavailable on this device") {
                exportCopyLauncher.launch(suggestion.mimeType to suggestion.suggestedFileName)
              }
            },
            onRequestDeleteTrackFromDevice = { track ->
              viewModel.requestDeleteTrackFromDevice(track) { intentSender ->
                pendingDeleteDeviceTrack = track
                safeLaunch("Device delete confirmation unavailable") {
                  deleteDeviceTrackLauncher.launch(
                    IntentSenderRequest.Builder(intentSender).build()
                  )
                }
              }
            },
            onPickWallpaperImage = {
              safeLaunch("Image picker unavailable on this device") {
                wallpaperPickerLauncher.launch(arrayOf("image/*"))
              }
            },
            onPickFallbackCoverImage = {
              safeLaunch("Photo picker unavailable on this device") {
                fallbackCoverPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              }
            },
            onPickBgVideo = {
              safeLaunch("Video picker unavailable on this device") {
                bgVideoPickerLauncher.launch(arrayOf("video/*"))
              }
            },
            onMicTap = {
              if (voiceState.mode == VoiceListeningMode.ONE_SHOT) {
                viewModel.cancelVoiceListening()
              } else {
                requestMicForCommand()
              }
            },
            onExportBackup = {
              safeLaunch("Backup export unavailable on this device") {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                  .format(java.util.Date())
                exportBackupLauncher.launch("application/json" to "artSie-backup-$stamp.json")
              }
            },
            onImportBackup = {
              safeLaunch("Backup import unavailable on this device") {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
              }
            }
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    if (intent.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
      pendingSearchIntentState.value = intent
    }
    extractAudioViewUri(intent)?.let { uri ->
      pendingAudioViewUriState.value = uri
    }
  }
}
