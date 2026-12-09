package com.example.ui.modals

import android.accounts.AccountManager
import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.PillButton
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette

private const val YT_SIGN_IN_URL =
  "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeSignInDialog(
  onDismiss: () -> Unit,
  onSignedIn: (String) -> Unit
) {
  val palette = LocalPlayerPalette.current
  val modalBounds = LocalModalViewportBounds.current
  var isLoading by remember { mutableStateOf(true) }
  var deliveredAuth by remember { mutableStateOf(false) }
  var webViewRef by remember { mutableStateOf<WebView?>(null) }

  val pickAccountLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val email = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim().orEmpty()
      if (email.isNotBlank()) {
        val url = "https://accounts.google.com/ServiceLogin?service=youtube&Email=${Uri.encode(email)}&continue=https%3A%2F%2Fmusic.youtube.com%2F"
        webViewRef?.loadUrl(url)
      }
    }
  }

  fun readMergedYouTubeCookies(): String {
    val cm = CookieManager.getInstance()
    val yt = cm.getCookie("https://www.youtube.com").orEmpty()
    val ytm = cm.getCookie("https://music.youtube.com").orEmpty()
    val merged = LinkedHashMap<String, String>()
    for (source in listOf(yt, ytm)) {
      for (part in source.split(';')) {
        val trimmed = part.trim()
        val idx = trimmed.indexOf('=')
        if (idx > 0) {
          val name = trimmed.substring(0, idx).trim()
          val value = trimmed.substring(idx + 1).trim()
          if (name.isNotEmpty() && value.isNotEmpty()) {
            merged[name] = value
          }
        }
      }
    }
    return merged.entries.joinToString("; ") { "${it.key}=${it.value}" }
  }

  fun hasSessionTokens(cookie: String): Boolean {
    return cookie.contains("SAPISID=") ||
      cookie.contains("__Secure-3PAPISID=") ||
      cookie.contains("__Secure-1PAPISID=")
  }

  DisposableEffect(Unit) {
    onDispose {
      webViewRef?.let { wv ->
        wv.stopLoading()
        wv.destroy()
      }
      webViewRef = null
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 18.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.96f))
        .heightIn(min = 420.dp, max = modalBounds.modalMaxHeight(680.dp))
        .testTag("youtube_signin_dialog")
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Sign in to YouTube",
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold,
              color = palette.text
            )
            Text(
              text = "Bypasses YouTube bot checks when streaming",
              fontSize = 11.sp,
              color = palette.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            PillButton(
              onClick = {
                val cookies = readMergedYouTubeCookies()
                if (hasSessionTokens(cookies) && !deliveredAuth) {
                  deliveredAuth = true
                  onSignedIn(cookies)
                } else {
                  onDismiss()
                }
              },
              primary = true,
              minHeight = 32.dp,
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
              modifier = Modifier.testTag("youtube_signin_done_button")
            ) {
              Text("Done", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("youtube_signin_close_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close YouTube sign-in",
                tint = palette.text
              )
            }
          }
        }
        HorizontalDivider(color = palette.border)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = "Autofill email from this phone",
            fontSize = 11.sp,
            color = palette.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp)
          )
          PillButton(
            onClick = {
              runCatching {
                val intent = AccountManager.newChooseAccountIntent(
                  null,
                  null,
                  arrayOf("com.google"),
                  null,
                  null,
                  null,
                  null
                )
                pickAccountLauncher.launch(intent)
              }
            },
            minHeight = 30.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.testTag("youtube_pick_gmail_button")
          ) {
            Text("Pick Gmail", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
          }
        }
        HorizontalDivider(color = palette.border)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
          AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
              WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                  ViewGroup.LayoutParams.MATCH_PARENT,
                  ViewGroup.LayoutParams.MATCH_PARENT
                )
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
                webViewClient = object : WebViewClient() {
                  override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    isLoading = true
                  }

                  override fun onPageFinished(view: WebView?, url: String?) {
                    isLoading = false
                    val currentUrl = url.orEmpty()
                    if (currentUrl.contains("youtube.com")) {
                      CookieManager.getInstance().flush()
                      val cookies = readMergedYouTubeCookies()
                      if (hasSessionTokens(cookies) && !deliveredAuth) {
                        deliveredAuth = true
                        onSignedIn(cookies)
                      }
                    }
                  }
                }
                loadUrl(YT_SIGN_IN_URL)
                webViewRef = this
              }
            }
          )
          if (isLoading) {
            CircularProgressIndicator(
              color = palette.accent,
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(22.dp)
            )
          }
        }
      }
    }
  }
}
