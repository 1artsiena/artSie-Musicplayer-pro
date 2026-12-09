package com.example.ui.modals

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.components.PillButton
import com.example.ui.components.SettingsGroupCard
import com.example.ui.icons.AppIcons
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DonationDialog(
  onDismiss: () -> Unit,
  onStatusMessage: (String) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current
  val modalRadius = (settings.cornerRadiusDp * 1.0f).coerceAtLeast(12f).dp
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isSaving by remember { mutableStateOf(false) }

  val saveDocumentLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("image/jpeg")
  ) { uri: Uri? ->
    if (uri != null) {
      scope.launch {
        isSaving = true
        val ok = saveQrDrawableToUri(context, uri)
        isSaving = false
        onStatusMessage(
          if (ok) "InstaPay QR saved" else "Could not save QR image"
        )
      }
    }
  }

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
        .width((modalBounds.modalWidth(0.96f, maxWidth = 540.dp) - 50.dp).coerceAtLeast(260.dp))
        .heightIn(max = modalBounds.modalMaxHeight(780.dp))
        .testTag("donation_modal_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.weight(1f)
          ) {
            Box(
              modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(palette.accentSoft)
                .border(1.dp, palette.accent.copy(alpha = 0.35f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Text(text = "☕", fontSize = 16.sp)
            }
            Column {
              Text(
                text = stringResource(R.string.donation_modal_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = palette.text
              )
              Text(
                text = "Voluntary tip via InstaPay QR",
                fontSize = 11.sp,
                color = palette.muted
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(32.dp)
              .clip(CircleShape)
              .background(palette.bg)
              .border(1.dp, palette.border, CircleShape)
              .testTag("donation_modal_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close Donation Dialog",
              tint = palette.text,
              modifier = Modifier.size(16.dp)
            )
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // Large, crisp QR Code Card with clean white framing for instant scanning
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color.White,
            border = BorderStroke(1.5.dp, palette.accent.copy(alpha = 0.4f)),
            shadowElevation = 2.dp,
            modifier = Modifier
              .sizeIn(maxWidth = 460.dp, maxHeight = 460.dp)
              .fillMaxWidth()
              .aspectRatio(1f)
              .testTag("donation_qr_card")
          ) {
            Image(
              painter = painterResource(id = R.drawable.qr_instapay),
              contentDescription = stringResource(R.string.donation_qr_cd),
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
            )
          }

          Surface(
            shape = CircleShape,
            color = palette.accentSoft,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.25f))
          ) {
            Text(
              text = "Scan with InstaPay • GCash • Maya • Any PH Bank",
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              color = palette.accent,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
          }

          SettingsGroupCard(title = "Thank You for Listening ☕") {
            Text(
              text = "artSie Music pro is private, lightweight, and 100% ad-free. If you enjoy the app and want to buy me a coffee to support future updates, scan or save the InstaPay QR code above.",
              fontSize = 11.5.sp,
              lineHeight = 16.sp,
              color = palette.muted
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PillButton(
            onClick = {
              if (isSaving) return@PillButton
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                scope.launch {
                  isSaving = true
                  val ok = saveQrToGalleryApi29Plus(context)
                  isSaving = false
                  onStatusMessage(
                    if (ok) "InstaPay QR saved to Pictures" else "Could not save QR image"
                  )
                }
              } else {
                saveDocumentLauncher.launch("MusicPlayerPro_InstaPay_QR.jpg")
              }
            },
            primary = true,
            enabled = !isSaving,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
            modifier = Modifier
              .weight(1f)
              .testTag("donation_save_qr_button")
          ) {
            Icon(AppIcons.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(
              text = if (isSaving) "Saving..." else "Save QR Image",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold
            )
          }

          PillButton(
            onClick = onDismiss,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
            modifier = Modifier.testTag("donation_done_button")
          ) {
            Text("Close", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

private suspend fun saveQrToGalleryApi29Plus(context: Context): Boolean = withContext(Dispatchers.IO) {
  runCatching {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, "MusicPlayerPro_InstaPay_QR.jpg")
      put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/artSie Music pro")
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
    }
    val itemUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
    try {
      context.resources.openRawResource(R.drawable.qr_instapay).use { input ->
        resolver.openOutputStream(itemUri)?.use { output ->
          input.copyTo(output)
        } ?: return@runCatching false
      }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(itemUri, values, null, null)
      }
      true
    } catch (t: Throwable) {
      resolver.delete(itemUri, null, null)
      false
    }
  }.getOrDefault(false)
}

private suspend fun saveQrDrawableToUri(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
  runCatching {
    context.resources.openRawResource(R.drawable.qr_instapay).use { input ->
      context.contentResolver.openOutputStream(uri)?.use { output ->
        input.copyTo(output)
      } ?: return@runCatching false
    }
    true
  }.getOrDefault(false)
}
