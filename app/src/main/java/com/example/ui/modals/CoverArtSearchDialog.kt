package com.example.ui.modals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.Track
import com.example.model.YouTubeSearchFilter
import com.example.model.YouTubeTrackItem
import com.example.ui.components.CoverArtImage
import com.example.ui.components.PillButton
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import com.example.viewmodel.CoverSearchUiState

@Composable
fun CoverArtSearchDialog(
  track: Track,
  state: CoverSearchUiState,
  onQueryChange: (String) -> Unit,
  onSelectFilter: (YouTubeSearchFilter) -> Unit,
  onSearch: () -> Unit,
  onSaveCandidate: (YouTubeTrackItem) -> Unit,
  onDismiss: () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  val keyboardController = LocalSoftwareKeyboardController.current
  var selectedCandidate by remember(track.id, state.results) {
    mutableStateOf(state.results.firstOrNull())
  }

  Dialog(
    onDismissRequest = { if (!state.isSaving) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      modifier = Modifier
        .width(modalBounds.modalWidth(0.94f, maxWidth = 520.dp))
        .height(modalBounds.modalMaxHeight(620.dp))
        .testTag("cover_art_search_dialog"),
      shape = RoundedCornerShape(22.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "Search Cover Art",
              fontSize = 18.sp,
              fontWeight = FontWeight.ExtraBold,
              color = palette.text
            )
            Text(
              text = "YT Music Online • ${track.title}",
              fontSize = 11.5.sp,
              fontWeight = FontWeight.Medium,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          IconButton(
            onClick = { if (!state.isSaving) onDismiss() },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("cover_search_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close cover art search",
              tint = palette.text
            )
          }
        }

        // Search input + action button
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = {
              Text(
                text = "Song, artist, or album",
                fontSize = 13.sp,
                color = palette.muted
              )
            },
            leadingIcon = {
              Icon(
                imageVector = AppIcons.Search,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(18.dp)
              )
            },
            trailingIcon = {
              if (state.query.isNotEmpty() && !state.isSaving) {
                IconButton(
                  onClick = { onQueryChange("") },
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search query",
                    tint = palette.muted,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
              onSearch = {
                keyboardController?.hide()
                onSearch()
              }
            ),
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = palette.accent,
              unfocusedBorderColor = palette.border,
              focusedTextColor = palette.text,
              unfocusedTextColor = palette.text,
              cursorColor = palette.accent
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("cover_search_input")
          )

          PillButton(
            onClick = {
              keyboardController?.hide()
              onSearch()
            },
            primary = true,
            enabled = !state.isSearching && !state.isSaving,
            minHeight = 48.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("cover_search_submit_button")
          ) {
            Text(
              text = "Search",
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }

        // Filter row: Songs vs All
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          listOf(YouTubeSearchFilter.SONGS, YouTubeSearchFilter.ALL).forEach { filterOption ->
            val selected = state.filter == filterOption
            PillButton(
              onClick = { if (!state.isSaving) onSelectFilter(filterOption) },
              primary = selected,
              minHeight = 36.dp,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("cover_search_filter_${filterOption.name.lowercase()}")
            ) {
              Text(
                text = if (filterOption == YouTubeSearchFilter.SONGS) "Songs & Albums" else "All Results",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
              )
            }
          }
        }

        // Main results viewport
        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        ) {
          when {
            state.isSearching -> {
              Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                CircularProgressIndicator(color = palette.accent)
                Text(
                  text = "Searching YT Music Online…",
                  fontSize = 12.5.sp,
                  color = palette.muted
                )
              }
            }

            state.results.isEmpty() -> {
              Column(
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = AppIcons.Album,
                  contentDescription = null,
                  tint = palette.muted,
                  modifier = Modifier.size(34.dp)
                )
                Text(
                  text = state.errorMessage ?: "Search YT Music Online to pick crisp cover art.",
                  fontSize = 12.5.sp,
                  color = palette.muted
                )
                PillButton(
                  onClick = onSearch,
                  minHeight = 40.dp
                ) {
                  Text("Retry Search", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            else -> {
              LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 128.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("cover_search_results_grid")
              ) {
                items(state.results, key = { it.videoId }) { item ->
                  val isSelected = selectedCandidate?.videoId == item.videoId
                  Column(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .background(if (isSelected) palette.accentSoft else palette.tileSurface)
                      .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) palette.accent else palette.border,
                        shape = RoundedCornerShape(14.dp)
                      )
                      .clickable(enabled = !state.isSaving) {
                        selectedCandidate = item
                      }
                      .padding(8.dp)
                      .testTag("cover_search_item_${item.videoId}"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Box(
                      modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(10.dp))
                    ) {
                      CoverArtImage(
                        artworkPath = item.thumbnailUrl,
                        contentDescription = "${item.title} cover art",
                        highQuality = true,
                        modifier = Modifier.fillMaxSize()
                      )
                      if (isSelected) {
                        Box(
                          modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(palette.accent),
                          contentAlignment = Alignment.Center
                        ) {
                          Icon(
                            imageVector = AppIcons.CheckCircle,
                            contentDescription = "Selected cover art",
                            tint = palette.onAccent,
                            modifier = Modifier.size(16.dp)
                          )
                        }
                      }
                    }

                    Text(
                      text = item.title,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      color = palette.text,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      text = item.artist,
                      fontSize = 10.5.sp,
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

        if (!state.errorMessage.isNullOrBlank() && state.results.isNotEmpty()) {
          Text(
            text = state.errorMessage,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.error,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }

        HorizontalDivider(thickness = 0.5.dp, color = palette.border)

        // Footer action bar
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val activeSel = selectedCandidate
          if (activeSel != null) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
            ) {
              CoverArtImage(
                artworkPath = activeSel.thumbnailUrl,
                contentDescription = "Selected cover preview",
                highQuality = true,
                modifier = Modifier.fillMaxSize()
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
              Text(
                text = activeSel.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = activeSel.artist,
                fontSize = 10.5.sp,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          } else {
            Spacer(modifier = Modifier.weight(1f))
          }

          PillButton(
            onClick = { if (!state.isSaving) onDismiss() },
            enabled = !state.isSaving,
            minHeight = 44.dp
          ) {
            Text("Cancel", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
          }

          PillButton(
            onClick = {
              selectedCandidate?.let { onSaveCandidate(it) }
            },
            primary = true,
            enabled = selectedCandidate != null && !state.isSaving && !state.isSearching,
            minHeight = 44.dp,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier.testTag("cover_search_save_button")
          ) {
            if (state.isSaving) {
              CircularProgressIndicator(
                color = palette.onAccent,
                strokeWidth = 2.dp,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Saving…", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            } else {
              Text("Save Cover", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}
