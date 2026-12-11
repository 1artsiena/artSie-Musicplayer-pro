package com.example.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalAppSettings
import com.example.ui.theme.LocalModalViewportBounds
import com.example.ui.theme.LocalPlayerPalette
import kotlin.math.abs
import kotlin.math.roundToInt

fun isTvDevice(context: Context): Boolean {
  val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
  if (uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION) {
    return true
  }
  val pm = context.packageManager
  return pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) &&
    !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
}

fun Modifier.tvFocusHighlight(
  shape: Shape = RoundedCornerShape(10.dp),
  focusedBorderWidth: Dp = 2.dp
): Modifier = composed {
  val palette = LocalPlayerPalette.current
  var isFocused by remember { mutableStateOf(false) }
  this
    .onFocusChanged { isFocused = it.isFocused }
    .drawWithContent {
      drawContent()
      if (isFocused) {
        val outline = shape.createOutline(size, layoutDirection, this)
        drawOutline(
          outline = outline,
          color = palette.accent.copy(alpha = 0.16f)
        )
        drawOutline(
          outline = outline,
          color = palette.accent,
          style = Stroke(width = focusedBorderWidth.toPx())
        )
      }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.interactiveTap(
  focusShape: Shape = RoundedCornerShape(12.dp),
  onLongClick: (() -> Unit)? = null,
  onClick: () -> Unit
): Modifier {
  val interactionSource = remember { MutableInteractionSource() }
  val palette = LocalPlayerPalette.current
  val clickableModifier = if (onLongClick != null) {
    Modifier.combinedClickable(
      interactionSource = interactionSource,
      indication = ripple(color = palette.accent),
      onClick = onClick,
      onLongClick = onLongClick
    )
  } else {
    Modifier.clickable(
      interactionSource = interactionSource,
      indication = ripple(color = palette.accent),
      onClick = onClick
    )
  }
  return this
    .tvFocusHighlight(shape = focusShape)
    .then(clickableModifier)
}

/**
 * Single-pass rounded gradient card modifier that applies outer shadow ONLY when opaque
 * (so hardware shadow never bleeds behind translucent surfaces) and matches clip & border shape.
 */
fun Modifier.cleanGradientCard(
  shape: Shape,
  brush: Brush,
  borderWidth: Dp = 1.dp,
  borderColor: Color,
  shadowElevation: Dp = 0.dp,
  allowShadow: Boolean = true,
  shadowColor: Color = Color(0x1A0F172A)
): Modifier = this
  .then(
    if (allowShadow && shadowElevation > 0.dp) {
      Modifier.shadow(
        elevation = shadowElevation,
        shape = shape,
        clip = false,
        ambientColor = shadowColor,
        spotColor = shadowColor
      )
    } else {
      Modifier
    }
  )
  .clip(shape)
  .background(brush)
  .border(borderWidth, borderColor, shape)

@Composable
fun PillButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  primary: Boolean = false,
  danger: Boolean = false,
  enabled: Boolean = true,
  minHeight: Dp = 34.dp,
  contentPadding: PaddingValues = PaddingValues(horizontal = 13.dp, vertical = 7.dp),
  content: @Composable RowScope.() -> Unit
) {
  val palette = LocalPlayerPalette.current
  val alphaFactor = if (enabled) 1f else 0.45f
  val dangerColor = Color(0xFFEF4444)
  val topColor = when {
    danger -> dangerColor.copy(alpha = alphaFactor)
    primary -> palette.accent.copy(alpha = alphaFactor)
    else -> palette.elevatedSurfaceTop.copy(alpha = if (enabled) palette.elevatedSurfaceTop.alpha else alphaFactor * palette.elevatedSurfaceTop.alpha)
  }
  val bottomColor = when {
    danger -> Color(0xFFDC2626).copy(alpha = alphaFactor)
    primary -> Color(
      red = (palette.accent.red * 0.88f).coerceIn(0f, 1f),
      green = (palette.accent.green * 0.88f).coerceIn(0f, 1f),
      blue = (palette.accent.blue * 0.88f).coerceIn(0f, 1f),
      alpha = alphaFactor
    )
    else -> palette.elevatedSurfaceBottom.copy(alpha = if (enabled) palette.elevatedSurfaceBottom.alpha else alphaFactor * palette.elevatedSurfaceBottom.alpha)
  }
  val fg = when {
    danger -> Color.White.copy(alpha = alphaFactor)
    primary -> palette.onAccent.copy(alpha = alphaFactor)
    else -> palette.text.copy(alpha = alphaFactor)
  }
  val borderColor = when {
    danger -> dangerColor.copy(alpha = alphaFactor)
    primary -> palette.accent.copy(alpha = alphaFactor)
    else -> palette.glassBorder
  }
  val pillBrush = remember(topColor, bottomColor) {
    Brush.verticalGradient(listOf(topColor, bottomColor))
  }
  val canDrawShadow = enabled && (primary || danger || !palette.isGlassActive)
  val shadowElev = when {
    !canDrawShadow -> 0.dp
    primary || danger -> 2.5.dp
    !palette.isDark -> 1.5.dp
    else -> 0.dp
  }

  Box(
    modifier = modifier
      .defaultMinSize(minHeight = minHeight)
      .cleanGradientCard(
        shape = CircleShape,
        brush = pillBrush,
        borderWidth = 1.dp,
        borderColor = borderColor,
        shadowElevation = shadowElev,
        allowShadow = canDrawShadow,
        shadowColor = palette.softShadowColor
      )
      .then(
        if (enabled) Modifier.interactiveTap(focusShape = CircleShape, onClick = onClick)
        else Modifier
      ),
    contentAlignment = Alignment.Center
  ) {
    androidx.compose.runtime.CompositionLocalProvider(
      androidx.compose.material3.LocalContentColor provides fg
    ) {
      Row(
        modifier = Modifier.padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        content = content
      )
    }
  }
}

@Composable
fun CompactPillTextField(
  value: String,
  onValueChange: (String) -> Unit,
  placeholder: String,
  modifier: Modifier = Modifier,
  leadingIcon: (@Composable () -> Unit)? = null,
  trailingIcon: (@Composable () -> Unit)? = null
) {
  val palette = LocalPlayerPalette.current
  val fieldBrush = remember(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom) {
    Brush.verticalGradient(
      listOf(palette.elevatedSurfaceTop, palette.elevatedSurfaceBottom)
    )
  }
  Box(
    modifier = modifier
      .height(36.dp)
      .cleanGradientCard(
        shape = CircleShape,
        brush = fieldBrush,
        borderWidth = 1.dp,
        borderColor = palette.glassBorder,
        shadowElevation = if (palette.isDark || palette.isGlassActive) 0.dp else 1.5.dp,
        allowShadow = !palette.isGlassActive,
        shadowColor = palette.softShadowColor
      ),
    contentAlignment = Alignment.CenterStart
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      leadingIcon?.invoke()
      Box(
        modifier = Modifier.weight(1f),
        contentAlignment = Alignment.CenterStart
      ) {
        if (value.isEmpty()) {
          Text(
            text = placeholder,
            fontSize = 12.5.sp,
            color = palette.muted,
            maxLines = 1
          )
        }
        BasicTextField(
          value = value,
          onValueChange = onValueChange,
          singleLine = true,
          textStyle = TextStyle(
            color = palette.text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium
          ),
          cursorBrush = SolidColor(palette.accent),
          modifier = Modifier.fillMaxWidth()
        )
      }
      trailingIcon?.invoke()
    }
  }
}

@Composable
fun StyledSlider(
  value: Float,
  onValueChange: (Float) -> Unit,
  valueRange: ClosedFloatingPointRange<Float>,
  modifier: Modifier = Modifier,
  accentColor: Color = LocalPlayerPalette.current.accent
) {
  val palette = LocalPlayerPalette.current
  val currentOnValueChange by rememberUpdatedState(onValueChange)
  var draggingValue by remember { mutableStateOf<Float?>(null) }
  val displayValue = (draggingValue ?: value).coerceIn(valueRange.start, valueRange.endInclusive)

  val step = ((valueRange.endInclusive - valueRange.start) / 20f).coerceAtLeast(0.001f)

  Slider(
    value = displayValue,
    onValueChange = { next ->
      val clamped = next.coerceIn(valueRange.start, valueRange.endInclusive)
      draggingValue = clamped
      currentOnValueChange(clamped)
    },
    onValueChangeFinished = {
      draggingValue = null
    },
    valueRange = valueRange,
    modifier = modifier
      .height(22.dp)
      .tvFocusHighlight(shape = CircleShape, focusedBorderWidth = 1.5.dp)
      .onPreviewKeyEvent { keyEvent ->
        if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (keyEvent.key) {
          Key.DirectionLeft -> {
            val next = (displayValue - step).coerceIn(valueRange.start, valueRange.endInclusive)
            currentOnValueChange(next)
            true
          }
          Key.DirectionRight -> {
            val next = (displayValue + step).coerceIn(valueRange.start, valueRange.endInclusive)
            currentOnValueChange(next)
            true
          }
          else -> false
        }
      },
    colors = SliderDefaults.colors(
      thumbColor = accentColor,
      activeTrackColor = accentColor,
      inactiveTrackColor = palette.border
    )
  )
}

@Composable
fun StyledSwitch(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true
) {
  val palette = LocalPlayerPalette.current
  Box(
    modifier = modifier.height(28.dp),
    contentAlignment = Alignment.Center
  ) {
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      enabled = enabled,
      modifier = Modifier.scale(0.8f),
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.accent,
        uncheckedThumbColor = Color.White,
        uncheckedTrackColor = palette.border,
        uncheckedBorderColor = Color.Transparent,
        disabledCheckedThumbColor = Color.White.copy(alpha = 0.7f),
        disabledCheckedTrackColor = palette.accent.copy(alpha = 0.45f),
        disabledUncheckedThumbColor = Color.White.copy(alpha = 0.7f),
        disabledUncheckedTrackColor = palette.border.copy(alpha = 0.5f)
      )
    )
  }
}

@Composable
fun SettingsGroupCard(
  title: String,
  modifier: Modifier = Modifier,
  trailing: (@Composable () -> Unit)? = null,
  content: @Composable () -> Unit
) {
  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val radius = (settings.cornerRadiusDp * 0.6f).coerceAtLeast(6f).dp

  Surface(
    shape = RoundedCornerShape(radius),
    color = palette.bg,
    border = BorderStroke(1.dp, palette.border),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = title.uppercase(),
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.6.sp,
          color = palette.muted
        )
        trailing?.invoke()
      }
      content()
    }
  }
}

@Composable
fun ColorSwatchButton(
  label: String,
  colorHex: Long,
  onColorSelected: (Long) -> Unit
) {
  val palette = LocalPlayerPalette.current
  var showDialog by remember { mutableStateOf(false) }

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier
      .clip(RoundedCornerShape(6.dp))
      .clickable { showDialog = true }
      .padding(horizontal = 3.dp, vertical = 2.dp)
  ) {
    Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = palette.text)
    Box(
      modifier = Modifier
        .size(width = 22.dp, height = 16.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(Color(colorHex))
        .border(1.dp, palette.border, RoundedCornerShape(4.dp))
    )
  }

  if (showDialog) {
    ColorPickerDialog(
      title = "Pick $label Color",
      initialColorHex = colorHex,
      onDismiss = { showDialog = false },
      onConfirm = { newHex ->
        onColorSelected(newHex)
        showDialog = false
      }
    )
  }
}

@Composable
fun ColorPickerDialog(
  title: String,
  initialColorHex: Long,
  onDismiss: () -> Unit,
  onConfirm: (Long) -> Unit
) {
  val initColor = Color(initialColorHex)
  var red by remember { mutableFloatStateOf(initColor.red * 255f) }
  var green by remember { mutableFloatStateOf(initColor.green * 255f) }
  var blue by remember { mutableFloatStateOf(initColor.blue * 255f) }
  var hexText by remember { mutableStateOf("#%06X".format(initialColorHex and 0xFFFFFFL)) }

  val currentColor = Color(
    red = (red / 255f).coerceIn(0f, 1f),
    green = (green / 255f).coerceIn(0f, 1f),
    blue = (blue / 255f).coerceIn(0f, 1f)
  )
  val currentHexLong = 0xFF000000L or
    ((red.roundToInt().toLong() and 0xFFL) shl 16) or
    ((green.roundToInt().toLong() and 0xFFL) shl 8) or
    (blue.roundToInt().toLong() and 0xFFL)

  val quickSwatches = listOf(
    0xFFF500D6, 0xFF00D8FF, 0xFFFFFFFF, 0xFF111827,
    0xFFF3F4F6, 0xFF9333EA, 0xFF0284C7, 0xFF059669,
    0xFFE11D48, 0xFFF97316, 0xFF00F5D4, 0xFF000000
  )

  val palette = LocalPlayerPalette.current
  val settings = LocalAppSettings.current
  val modalBounds = LocalModalViewportBounds.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Surface(
      shape = RoundedCornerShape((settings.cornerRadiusDp * 1.0f).coerceAtLeast(14f).dp),
      color = palette.card,
      border = BorderStroke(1.dp, palette.border),
      shadowElevation = 16.dp,
      modifier = Modifier
        .width(modalBounds.modalWidth(0.88f, maxWidth = 380.dp))
        .heightIn(max = modalBounds.modalMaxHeight(540.dp))
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = palette.text)

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(44.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(currentColor)
              .border(1.dp, Color.Gray.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            quickSwatches.take(6).forEach { hex ->
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                  .clickable {
                    val c = Color(hex)
                    red = c.red * 255f
                    green = c.green * 255f
                    blue = c.blue * 255f
                    hexText = "#%06X".format(hex and 0xFFFFFFL)
                  }
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            quickSwatches.drop(6).forEach { hex ->
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(CircleShape)
                  .background(Color(hex))
                  .border(1.dp, Color.Gray.copy(alpha = 0.4f), CircleShape)
                  .clickable {
                    val c = Color(hex)
                    red = c.red * 255f
                    green = c.green * 255f
                    blue = c.blue * 255f
                    hexText = "#%06X".format(hex and 0xFFFFFFL)
                  }
              )
            }
          }
          OutlinedTextField(
            value = hexText,
            onValueChange = { txt ->
              hexText = txt
              val clean = txt.removePrefix("#").trim()
              if (clean.length == 6 || clean.length == 8) {
                val rgbHex = if (clean.length == 8) clean.takeLast(6) else clean
                rgbHex.toLongOrNull(16)?.let { rgb ->
                  val full = 0xFF000000L or rgb
                  val c = Color(full)
                  red = c.red * 255f
                  green = c.green * 255f
                  blue = c.blue * 255f
                }
              }
            },
            label = { Text("Hex (#RRGGBB)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Text("R: ${red.roundToInt()}", fontSize = 11.sp, color = palette.text)
          Slider(
            value = red,
            onValueChange = {
              red = it
              hexText = "#%02X%02X%02X".format(red.roundToInt(), green.roundToInt(), blue.roundToInt())
            },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = Color.Red, activeTrackColor = Color.Red)
          )
          Text("G: ${green.roundToInt()}", fontSize = 11.sp, color = palette.text)
          Slider(
            value = green,
            onValueChange = {
              green = it
              hexText = "#%02X%02X%02X".format(red.roundToInt(), green.roundToInt(), blue.roundToInt())
            },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF10B981), activeTrackColor = Color(0xFF10B981))
          )
          Text("B: ${blue.roundToInt()}", fontSize = 11.sp, color = palette.text)
          Slider(
            value = blue,
            onValueChange = {
              blue = it
              hexText = "#%02X%02X%02X".format(red.roundToInt(), green.roundToInt(), blue.roundToInt())
            },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF3B82F6), activeTrackColor = Color(0xFF3B82F6))
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = { onConfirm(currentHexLong) },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
          ) { Text("Apply") }
        }
      }
    }
  }
}

fun formatMillis(ms: Long): String {
  if (ms <= 0L) return "0:00"
  val totalSec = ms / 1000L
  val m = totalSec / 60L
  val s = totalSec % 60L
  return "%d:%02d".format(m, s)
}

fun computePagerTabFraction(
  pagerState: PagerState,
  tabCount: Int,
  wrapAround: Boolean
): Float {
  if (tabCount <= 1) return 0f
  val raw = pagerState.currentPage + pagerState.currentPageOffsetFraction
  return if (wrapAround) {
    val mod = ((raw % tabCount) + tabCount) % tabCount
    if (mod >= tabCount.toFloat()) 0f else mod
  } else {
    raw.coerceIn(0f, (tabCount - 1).toFloat())
  }
}

fun computePagerTabSelectionWeight(
  tabIdx: Int,
  pagerState: PagerState,
  tabCount: Int,
  wrapAround: Boolean
): Float {
  val frac = computePagerTabFraction(pagerState, tabCount, wrapAround)
  val diff = abs(tabIdx - frac)
  val dist = if (wrapAround) minOf(diff, tabCount - diff) else diff
  return (1f - dist).coerceIn(0f, 1f)
}

fun DrawScope.drawPagerSlidingPill(
  pagerState: PagerState,
  tabCount: Int,
  wrapAround: Boolean,
  slotLefts: FloatArray,
  slotWidths: FloatArray,
  gapPx: Float,
  accentColor: Color
) {
  if (tabCount <= 0 || slotWidths.isEmpty() || slotWidths[0] <= 0f) return
  val fracPos = computePagerTabFraction(pagerState, tabCount, wrapAround)
  val idxA = fracPos.toInt().coerceIn(0, tabCount - 1)
  val t = (fracPos - idxA).coerceIn(0f, 1f)
  val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
  val wA = slotWidths[idxA]
  if (wA <= 0f) return

  if (idxA < tabCount - 1) {
    val idxB = idxA + 1
    val wB = slotWidths[idxB]
    if (wB <= 0f) return
    val left = slotLefts[idxA] + (slotLefts[idxB] - slotLefts[idxA]) * t
    val width = wA + (wB - wA) * t
    drawRoundRect(
      color = accentColor,
      topLeft = Offset(left, 0f),
      size = Size(width, size.height),
      cornerRadius = corner
    )
  } else if (t <= 0.001f || !wrapAround || tabCount == 1) {
    drawRoundRect(
      color = accentColor,
      topLeft = Offset(slotLefts[idxA], 0f),
      size = Size(wA, size.height),
      cornerRadius = corner
    )
  } else {
    val outLeft = slotLefts[idxA] + t * (wA + gapPx)
    drawRoundRect(
      color = accentColor,
      topLeft = Offset(outLeft, 0f),
      size = Size(wA, size.height),
      cornerRadius = corner
    )
    val wFirst = slotWidths[0]
    if (wFirst > 0f) {
      val inLeft = slotLefts[0] - (1f - t) * (wFirst + gapPx)
      drawRoundRect(
        color = accentColor,
        topLeft = Offset(inLeft, 0f),
        size = Size(wFirst, size.height),
        cornerRadius = corner
      )
    }
  }
}
