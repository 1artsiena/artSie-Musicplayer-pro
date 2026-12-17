package com.example.ui.modals

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.AppSettings
import com.example.ui.components.PillButton
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.launch

private data class TutorialStep(
  val icon: ImageVector,
  val tint: Color,
  val badge: String,
  val title: String,
  val description: String,
  val tips: List<String>
)

@Composable
fun QuickTutorialDialog(
  settings: AppSettings,
  onComplete: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val scope = rememberCoroutineScope()
  val modalRadius = settings.cornerRadiusDp.coerceAtLeast(14f).dp
  val innerRadius = (settings.cornerRadiusDp * 0.65f).coerceAtLeast(10f).dp

  val steps = remember(palette.accent, palette.teal) {
    listOf(
      TutorialStep(
        icon = AppIcons.LibraryMusic,
        tint = palette.accent,
        badge = "Library & Sync",
        title = "Local Library & Folder Sync",
        description = "Your device audio scans automatically so Online, Playlists, Songs, Artists, Folders, and Settings stay ready.",
        tips = listOf(
          "Swipe across tabs or pull down to refresh—open Settings anytime to sync, link SAF folders, exclude folders, or import files.",
          "Tracks saved from YT music beta go to Music/artSie/music and appear in Songs & Folders automatically."
        )
      ),
      TutorialStep(
        icon = AppIcons.Podcasts,
        tint = Color(0xFFEC4899),
        badge = "Online • YT music beta",
        title = "Stream & Save to artSie/music",
        description = "Explore the Online tab (YT music beta) to search songs, browse charts and moods, or queue continuous radio.",
        tips = listOf(
          "Tap any track for instant background audio, or tap Download to save offline M4A/Opus audio into Music/artSie/music.",
          "Listen without signing in anytime, or use optional Sign In if YouTube asks for verification."
        )
      ),
      TutorialStep(
        icon = AppIcons.LayoutSwitch,
        tint = palette.teal,
        badge = "Liquid Glass & Stages",
        title = "Swipe Stage & 3 Layouts",
        description = "Swipe up the Liquid Glass mini player to slide open Now Playing with your finger, or swipe down to dock back into the pill.",
        tips = listOf(
          "Pick Default (full cover), Vinyl (turntable with 7 finishes & draggable tonearm scrub), or Poster (curved art + headline) via ••• or Settings.",
          "Swipe left or right across the cover art or vinyl platter anytime to skip to the previous or next track."
        )
      ),
      TutorialStep(
        icon = AppIcons.Lyrics,
        tint = Color(0xFFF59E0B),
        badge = "Lyrics & MIDI",
        title = "Synced Lyrics, Offset & SF2",
        description = "Word-by-word Kinetic Spotlight and line-synced lyrics load automatically from 7 providers alongside local .LRC and .MID files.",
        tips = listOf(
          "Tap 'Lyrics by …' on the Lyrics stage to switch sources (YouLyPlus, BetterLyrics, SimpMusic, LRCLIB, YT Music, NetEase, Captions) or adjust Lyric Timing Offset.",
          "Tap any lyric line to seek, or open ••• to edit lyrics, attach .MID/.KAR + .SF2 SoundFonts, and export Safe Copies."
        )
      ),
      TutorialStep(
        icon = AppIcons.Usb,
        tint = Color(0xFF38BDF8),
        badge = "Hi-Res Audio",
        title = "Bit-Perfect USB DAC & 10-Band EQ",
        description = "Connect a USB DAC on supported Android 14+ devices for Bit-Perfect PCM output, or shape sound with the studio FX rack.",
        tips = listOf(
          "Lower external amp/DAC volume before enabling Bit-Perfect USB mode in Audio Settings.",
          "Fine-tune playback with the 10-band Equalizer, Bass Boost, Reverb, Crossfade, Playback Speed, and Sleep Timer."
        )
      ),
      TutorialStep(
        icon = AppIcons.Mic,
        tint = Color(0xFF10B981),
        badge = "Voice, Cover Art & Visuals",
        title = "Voice Control & Studio Theme",
        description = "Tap Voice in the header for tap-to-speak commands with optional Voice TalkBack announcements.",
        tips = listOf(
          "Open ••• -> Search Cover Art to fetch replacement artwork, or edit track tags and remove/delete files safely.",
          "Customize themes, Photo Picker wallpapers, BGV videos, .TTF/.OTF lyric fonts, and 3D tab transitions in Settings."
        )
      )
    )
  }

  val pagerState = rememberPagerState(pageCount = { steps.size })
  val currentPage = pagerState.currentPage
  val isLastPage = currentPage >= steps.lastIndex

  Dialog(
    onDismissRequest = onComplete,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f, maxWidth = 460.dp))
        .heightIn(max = modalBounds.modalMaxHeight(580.dp))
        .testTag("quick_tutorial_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header row: Badge + Skip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Surface(
            shape = CircleShape,
            color = palette.accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f))
          ) {
            Text(
              text = "QUICK GUIDE • ${currentPage + 1}/${steps.size}",
              fontSize = 10.5.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.6.sp,
              color = palette.accent,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
          }

          TextButton(
            onClick = onComplete,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("tutorial_skip_button")
          ) {
            Text(
              text = "Skip",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.muted
            )
          }
        }

        // Swipeable Tutorial Cards
        HorizontalPager(
          state = pagerState,
          modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
        ) { pageIdx ->
          val step = steps[pageIdx]
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(
                    listOf(
                      step.tint.copy(alpha = 0.24f),
                      palette.teal.copy(alpha = 0.16f)
                    )
                  )
                )
                .border(1.dp, step.tint.copy(alpha = 0.35f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = step.icon,
                contentDescription = null,
                tint = step.tint,
                modifier = Modifier.size(26.dp)
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = step.badge.uppercase(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                color = step.tint
              )
              Text(
                text = step.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.text,
                textAlign = TextAlign.Center
              )
              Text(
                text = step.description,
                fontSize = 12.5.sp,
                color = palette.muted,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
              )
            }

            Surface(
              shape = RoundedCornerShape(innerRadius),
              color = palette.bg,
              border = BorderStroke(1.dp, palette.border),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                step.tips.forEachIndexed { tipIndex, tip ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Box(
                      modifier = Modifier
                        .padding(top = 5.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (tipIndex == 0) step.tint else palette.teal)
                    )
                    Text(
                      text = tip,
                      fontSize = 11.8.sp,
                      color = palette.text,
                      lineHeight = 16.sp,
                      modifier = Modifier.weight(1f)
                    )
                  }
                }
              }
            }
          }
        }

        // Animated Page Indicator Dots
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          steps.indices.forEach { idx ->
            val selected = idx == currentPage
            val dotWidth by animateDpAsState(
              targetValue = if (selected) 20.dp else 7.dp,
              animationSpec = tween(220),
              label = "tutorialDotWidth"
            )
            Box(
              modifier = Modifier
                .padding(horizontal = 3.dp)
                .height(7.dp)
                .width(dotWidth)
                .clip(CircleShape)
                .background(
                  if (selected) palette.accent else palette.border.copy(alpha = 0.8f)
                )
            )
          }
        }

        // Footer Navigation Row: Back + Next / Get Started
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (currentPage > 0) {
            TextButton(
              onClick = {
                scope.launch {
                  pagerState.animateScrollToPage((currentPage - 1).coerceAtLeast(0))
                }
              },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .testTag("tutorial_back_button")
            ) {
              Text(
                text = "Back",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.muted
              )
            }
          } else {
            Spacer(Modifier.width(4.dp))
          }

          PillButton(
            onClick = {
              if (isLastPage) {
                onComplete()
              } else {
                scope.launch {
                  pagerState.animateScrollToPage((currentPage + 1).coerceAtMost(steps.lastIndex))
                }
              }
            },
            primary = true,
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .testTag("tutorial_next_button")
          ) {
            Text(
              text = if (isLastPage) "Get Started" else "Next",
              fontSize = 13.5.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
      }
    }
  }
}
