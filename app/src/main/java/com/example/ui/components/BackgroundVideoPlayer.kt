package com.example.ui.components

import android.net.Uri
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun BackgroundVideoPlayer(
  videoFile: File,
  isPlayingAllowed: Boolean,
  blurDp: Float,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var videoAspectRatio by remember { mutableFloatStateOf(0f) }
  var hasRenderedFirstFrame by remember { mutableStateOf(false) }
  var isLifecycleStarted by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }

  val exoPlayer = remember(context) {
    val trackSelector = DefaultTrackSelector(context).apply {
      setParameters(
        buildUponParameters()
          .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
      )
    }
    ExoPlayer.Builder(context)
      .setTrackSelector(trackSelector)
      .build()
      .apply {
        setAudioAttributes(AudioAttributes.DEFAULT, false)
        volume = 0f
        repeatMode = Player.REPEAT_MODE_ONE
      }
  }

  DisposableEffect(exoPlayer) {
    val listener = object : Player.Listener {
      override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
          val ratio = (videoSize.width.toFloat() * videoSize.pixelWidthHeightRatio) / videoSize.height.toFloat()
          if (ratio > 0f) {
            videoAspectRatio = ratio
          }
        }
      }

      override fun onRenderedFirstFrame() {
        hasRenderedFirstFrame = true
      }
    }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  DisposableEffect(lifecycleOwner, exoPlayer) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isLifecycleStarted = true
        Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(videoFile.absolutePath) {
    hasRenderedFirstFrame = false
    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(videoFile)))
    exoPlayer.prepare()
    exoPlayer.playWhenReady = isPlayingAllowed && isLifecycleStarted
  }

  LaunchedEffect(isPlayingAllowed, isLifecycleStarted) {
    exoPlayer.playWhenReady = isPlayingAllowed && isLifecycleStarted
  }

  val frameAlpha by animateFloatAsState(
    targetValue = if (hasRenderedFirstFrame) 1f else 0f,
    animationSpec = tween(durationMillis = 240),
    label = "bgvFrameAlpha"
  )

  val blurModifier = if (blurDp >= 0.5f) {
    Modifier.blur(blurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .clipToBounds()
      .then(blurModifier)
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .alpha(frameAlpha),
      contentAlignment = Alignment.Center
    ) {
      val containerW = maxWidth
      val containerH = maxHeight
      val (targetW, targetH) = if (videoAspectRatio > 0f && containerW > 0.dp && containerH > 0.dp) {
        val containerAspect = containerW.value / containerH.value
        if (videoAspectRatio > containerAspect) {
          (containerH * videoAspectRatio) to containerH
        } else {
          containerW to (containerW / videoAspectRatio)
        }
      } else {
        containerW to containerH
      }

      AndroidView(
        factory = { ctx ->
          TextureView(ctx).also { textureView ->
            exoPlayer.setVideoTextureView(textureView)
          }
        },
        onRelease = { textureView ->
          exoPlayer.clearVideoTextureView(textureView)
        },
        modifier = Modifier.size(width = targetW, height = targetH)
      )
    }
  }
}
