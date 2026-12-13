package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.lyrics.LyricsProvider
import com.example.data.lyrics.ProviderFetchState
import com.example.data.lyrics.TrackOnlineLyricsState
import com.example.model.Track
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette

@Composable
fun LyricsProviderDialog(
  track: Track?,
  onlineState: TrackOnlineLyricsState?,
  onSelectOrFetch: (LyricsProvider) -> Unit,
  onRefreshAll: () -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.1f).coerceAtLeast(16f).dp
  val totalProviders = LyricsProvider.entries.size
  val foundCount = onlineState?.entries?.values?.count {
    it.state == ProviderFetchState.FOUND && it.lyrics != null
  } ?: 0
  val searchingCount = onlineState?.entries?.values?.count {
    it.state == ProviderFetchState.FETCHING
  } ?: 0
  val isSearching = onlineState?.isAutoSearching == true || searchingCount > 0

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(modalRadius),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.92f))
        .heightIn(max = modalBounds.modalMaxHeight(640.dp))
        .testTag("lyrics_provider_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "Choose lyrics provider",
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            if (track != null) {
              Text(
                text = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" • "),
                fontSize = 12.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Text(
              text = if (isSearching) {
                "$foundCount ready • Searching $searchingCount sources..."
              } else {
                "$foundCount of $totalProviders sources ready"
              },
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = if (isSearching) palette.accent else palette.teal,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(
              onClick = onRefreshAll,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.bg)
                .border(1.dp, palette.border, CircleShape)
                .testTag("lyrics_provider_refresh_button")
            ) {
              Icon(
                imageVector = AppIcons.Refresh,
                contentDescription = "Refresh all lyrics providers",
                tint = palette.accent,
                modifier = Modifier.size(18.dp)
              )
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(36.dp)
                .clip(CircleShape)
                .background(palette.bg)
                .border(1.dp, palette.border, CircleShape)
                .testTag("lyrics_provider_close_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close lyrics provider picker",
                tint = palette.text,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        if (isSearching) {
          LinearProgressIndicator(
            color = palette.accent,
            trackColor = palette.border.copy(alpha = 0.4f),
            modifier = Modifier
              .fillMaxWidth()
              .clip(CircleShape)
          )
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          for (provider in LyricsProvider.entries) {
            val entry = onlineState?.entries?.get(provider)
            val fetchState = entry?.state ?: ProviderFetchState.NOT_FETCHED
            val isCurrent = onlineState?.activeProvider == provider && entry?.lyrics != null
            val lyricsInfo = entry?.lyrics

            LyricsProviderRow(
              provider = provider,
              fetchState = fetchState,
              isCurrent = isCurrent,
              isWordSynced = lyricsInfo?.isWordSynced == true,
              isLineSynced = lyricsInfo?.isSynced == true,
              accent = palette.accent,
              teal = palette.teal,
              onAccent = palette.onAccent,
              surfaceColor = if (isCurrent) palette.accentSoft else palette.bg,
              borderColor = if (isCurrent) palette.accent.copy(alpha = 0.65f) else palette.border,
              textColor = palette.text,
              mutedColor = palette.muted,
              onClick = { onSelectOrFetch(provider) }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LyricsProviderRow(
  provider: LyricsProvider,
  fetchState: ProviderFetchState,
  isCurrent: Boolean,
  isWordSynced: Boolean,
  isLineSynced: Boolean,
  accent: Color,
  teal: Color,
  onAccent: Color,
  surfaceColor: Color,
  borderColor: Color,
  textColor: Color,
  mutedColor: Color,
  onClick: () -> Unit
) {
  val statusLabel = when {
    isCurrent -> "Current provider"
    fetchState == ProviderFetchState.FOUND -> "Lyrics found • Tap to use"
    fetchState == ProviderFetchState.FETCHING -> "Searching source..."
    fetchState == ProviderFetchState.NOT_FOUND -> "Lyrics not found • Tap to retry"
    else -> "Tap to fetch"
  }
  val qualityBadge = when {
    fetchState != ProviderFetchState.FOUND -> null
    isWordSynced -> "Word Sync"
    isLineSynced -> "Synced"
    else -> "Plain"
  }

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = surfaceColor,
    border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, borderColor),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .minimumInteractiveComponentSize()
      .testTag("lyrics_provider_row_${provider.name.lowercase()}")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      val badgeBg = when {
        isCurrent -> accent
        fetchState == ProviderFetchState.FOUND -> teal.copy(alpha = 0.22f)
        else -> textColor.copy(alpha = 0.08f)
      }
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(CircleShape)
          .background(badgeBg),
        contentAlignment = Alignment.Center
      ) {
        when (fetchState) {
          ProviderFetchState.FETCHING -> {
            CircularProgressIndicator(
              strokeWidth = 2.2.dp,
              color = accent,
              modifier = Modifier.size(18.dp)
            )
          }
          ProviderFetchState.FOUND -> {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = "Lyrics available from ${provider.displayName}",
              tint = if (isCurrent) onAccent else teal,
              modifier = Modifier.size(19.dp)
            )
          }
          ProviderFetchState.NOT_FOUND -> {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Lyrics not found on ${provider.displayName}",
              tint = mutedColor,
              modifier = Modifier.size(18.dp)
            )
          }
          ProviderFetchState.NOT_FETCHED -> {
            Icon(
              imageVector = AppIcons.Search,
              contentDescription = "Fetch lyrics from ${provider.displayName}",
              tint = textColor.copy(alpha = 0.78f),
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = provider.displayName,
          fontSize = 15.5.sp,
          fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
          color = textColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = statusLabel,
          fontSize = 12.5.sp,
          color = when {
            isCurrent -> accent
            fetchState == ProviderFetchState.FOUND -> teal
            else -> mutedColor
          },
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      if (qualityBadge != null) {
        val badgeColor = when {
          isWordSynced -> accent
          isLineSynced -> teal
          else -> mutedColor
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = badgeColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
        ) {
          Text(
            text = qualityBadge,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = badgeColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }
    }
  }
}
