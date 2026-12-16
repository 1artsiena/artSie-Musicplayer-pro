package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

object AppIcons {
  private fun buildVector(
    name: String,
    pathData: String,
    autoMirror: Boolean = false
  ): ImageVector {
    val nodes = PathParser().parsePathString(pathData).toNodes()
    return ImageVector.Builder(
      name = name,
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
      autoMirror = autoMirror
    ).apply {
      addPath(
        pathData = nodes,
        pathFillType = PathFillType.NonZero,
        fill = SolidColor(Color.Black)
      )
    }.build()
  }

  val Album: ImageVector by lazy {
    buildVector(
      "Album",
      "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM12,7.5c-2.49,0 -4.5,2.01 -4.5,4.5s2.01,4.5 4.5,4.5 4.5,-2.01 4.5,-4.5 -2.01,-4.5 -4.5,-4.5zM12,13c-0.55,0 -1,-0.45 -1,-1s0.45,-1 1,-1 1,0.45 1,1 -0.45,1 -1,1z"
    )
  }

  val Bedtime: ImageVector by lazy {
    buildVector(
      "Bedtime",
      "M12.34,2.02C6.59,1.82 2,6.42 2,12c0,5.52 4.48,10 10,10 3.71,0 6.93,-2.02 8.66,-5.02 -7.51,-0.25 -12.09,-8.43 -8.32,-14.96zM12,20c-4.41,0 -8,-3.59 -8,-8 0,-4.4 3.55,-7.97 7.94,-8 -1.87,5.32 0.89,11.04 5.93,13.09C16.37,18.92 14.3,20 12,20z"
    )
  }

  val CheckCircle: ImageVector by lazy {
    buildVector(
      "CheckCircle",
      "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8l-9,9z"
    )
  }

  val ChevronLeft: ImageVector by lazy {
    buildVector("ChevronLeft", "M15.41,7.41L14,6l-6,6 6,6 1.41,-1.41L10.83,12z")
  }

  val ChevronRight: ImageVector by lazy {
    buildVector("ChevronRight", "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z")
  }

  val ClearAll: ImageVector by lazy {
    buildVector("ClearAll", "M5,13h14v-2H5V13zM3,17h14v-2H3V17zM7,7v2h14V7H7z")
  }

  val ContentCopy: ImageVector by lazy {
    buildVector(
      "ContentCopy",
      "M16,1H4c-1.1,0 -2,0.9 -2,2v14h2V3h12V1zm3,4H8c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h11c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zm0,16H8V7h11v14z"
    )
  }

  val DeleteOutline: ImageVector by lazy {
    buildVector(
      "DeleteOutline",
      "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM8,9h8v10H8V9zM15.5,4l-1,-1h-5l-1,1H5v2h14V4H15.5z"
    )
  }

  val Description: ImageVector by lazy {
    buildVector(
      "Description",
      "M14,2H6C4.9,2 4,2.9 4,4v16c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V8L14,2zM18,20H6V4h7v5h5V20zM8,16h8v2H8V16zM8,12h8v2H8V12z"
    )
  }

  val Download: ImageVector by lazy {
    buildVector("Download", "M5,20h14v-2H5V20zM19,9h-4V3H9v6H5l7,7L19,9z")
  }

  val DragIndicator: ImageVector by lazy {
    buildVector(
      "DragIndicator",
      "M11,18c0,1.1 -0.9,2 -2,2s-2,-0.9 -2,-2 0.9,-2 2,-2 2,0.9 2,2zM9,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM9,4C7.9,4 7,4.9 7,6s0.9,2 2,2 2,-0.9 2,-2S10.1,4 9,4zM15,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM15,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM15,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z"
    )
  }

  val ErrorOutline: ImageVector by lazy {
    buildVector(
      "ErrorOutline",
      "M11,15h2v2h-2v-2zM11,7h2v6h-2V7zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z"
    )
  }

  val FastForward: ImageVector by lazy {
    buildVector("FastForward", "M4,18l8.5,-6L4,6v12zm9,-12v12l8.5,-6L13,6z")
  }

  val FastRewind: ImageVector by lazy {
    buildVector("FastRewind", "M11,18V6l-8.5,6 8.5,6zm0.5,-6l8.5,6V6l-8.5,6z")
  }

  val Folder: ImageVector by lazy {
    buildVector(
      "Folder",
      "M10,4H4C2.9,4 2.01,4.9 2.01,6L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8L10,4z"
    )
  }

  val FolderOpen: ImageVector by lazy {
    buildVector(
      "FolderOpen",
      "M20,6h-8l-2,-2H4C2.9,4 2.01,4.9 2.01,6L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8C22,6.9 21.1,6 20,6zM20,18H4V8h16V18z"
    )
  }

  val Forward10: ImageVector by lazy {
    buildVector(
      "Forward10",
      "M18,13c0,3.31 -2.69,6 -6,6s-6,-2.69 -6,-6 2.69,-6 6,-6v4l5,-5 -5,-5v4c-4.42,0 -8,3.58 -8,8s3.58,8 8,8 8,-3.58 8,-8h-2zm-7.1,3H10v-3.3L9,13v-0.7l1.8,-0.6h0.1V16zm3.8,-1.5c0,0.4 -0.1,0.8 -0.3,1.1 -0.2,0.3 -0.6,0.4 -1,0.4 -0.4,0 -0.8,-0.1 -1,-0.4 -0.2,-0.3 -0.3,-0.6 -0.3,-1.1v-1.2c0,-0.4 0.1,-0.8 0.3,-1.1 0.2,-0.3 0.6,-0.4 1,-0.4 0.4,0 0.8,0.1 1,0.4 0.2,0.3 0.3,0.6 0.3,1.1v1.2zm-0.8,-1.3c0,-0.3 0,-0.5 -0.1,-0.6 -0.1,-0.1 -0.2,-0.2 -0.4,-0.2s-0.3,0.1 -0.4,0.2c-0.1,0.1 -0.1,0.3 -0.1,0.6v1.4c0,0.3 0,0.5 0.1,0.6 0.1,0.1 0.2,0.2 0.4,0.2s0.3,-0.1 0.4,-0.2c0.1,-0.1 0.1,-0.3 0.1,-0.6v-1.4z"
    )
  }

  val GraphicEq: ImageVector by lazy {
    buildVector(
      "GraphicEq",
      "M7,18h2V6H7v12zm4,4h2V2h-2v20zm-8,-8h2v-4H3v4zm12,4h2V6h-2v12zm4,-8v4h2v-4h-2z"
    )
  }

  val Headphones: ImageVector by lazy {
    buildVector(
      "Headphones",
      "M12,3c-4.97,0 -9,4.03 -9,9v7c0,1.1 0.9,2 2,2h4v-8H5v-1c0,-3.87 3.13,-7 7,-7s7,3.13 7,7v1h-4v8h4c1.1,0 2,-0.9 2,-2v-7C21,7.03 16.97,3 12,3z"
    )
  }

  val InfoOutline: ImageVector by lazy {
    buildVector(
      "InfoOutline",
      "M11,7h2v2h-2V7zM11,11h2v6h-2V11zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z"
    )
  }

  val LayoutSwitch: ImageVector by lazy {
    buildVector(
      "LayoutSwitch",
      "M4,13h6c0.55,0 1,-0.45 1,-1V4c0,-0.55 -0.45,-1 -1,-1H4c-0.55,0 -1,0.45 -1,1v8c0,0.55 0.45,1 1,1zM4,21h6c0.55,0 1,-0.45 1,-1v-4c0,-0.55 -0.45,-1 -1,-1H4c-0.55,0 -1,0.45 -1,1v4c0,0.55 0.45,1 1,1zM14,21h6c0.55,0 1,-0.45 1,-1v-8c0,-0.55 -0.45,-1 -1,-1h-6c-0.55,0 -1,0.45 -1,1v8c0,0.55 0.45,1 1,1zM13,4v4c0,0.55 0.45,1 1,1h6c0.55,0 1,-0.45 1,-1V4c0,-0.55 -0.45,-1 -1,-1h-6c-0.55,0 -1,0.45 -1,1z"
    )
  }

  val LibraryMusic: ImageVector by lazy {
    buildVector(
      "LibraryMusic",
      "M20,2H8C6.9,2 6,2.9 6,4v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4C22,2.9 21.1,2 20,2zM18,7h-3v5.5c0,1.38 -1.12,2.5 -2.5,2.5S10,13.88 10,12.5s1.12,-2.5 2.5,-2.5c0.57,0 1.08,0.19 1.5,0.51V5h4V7zM4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z"
    )
  }

  val Link: ImageVector by lazy {
    buildVector(
      "Link",
      "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7C5.29,15.1 3.9,13.71 3.9,12zM8,13h8v-2H8V13zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5S19.76,7 17,7z"
    )
  }

  val Lyrics: ImageVector by lazy {
    buildVector(
      "Lyrics",
      "M14,9c0,-2.04 1.24,-3.79 3,-4.57V4c0,-1.1 -0.9,-2 -2,-2H4C2.9,2 2.01,2.9 2.01,4L2,22l4,-4h9c1.1,0 2,-0.9 2,-2v-2.42C15.24,12.8 14,11.05 14,9zM10,14H6v-2h4V14zM13,11H6V9h7V11zM13,8H6V6h7V8zM20,6.18C19.69,6.07 19.35,6 19,6c-1.66,0 -3,1.34 -3,3 0,1.66 1.34,3 3,3 1.66,0 3,-1.34 3,-3V3h2V1h-4V6.18z"
    )
  }

  val Mic: ImageVector by lazy {
    buildVector(
      "Mic",
      "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zm5.3,-3c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
    )
  }

  val MicNone: ImageVector by lazy {
    buildVector(
      "MicNone",
      "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zm-1.2,-9.1c0,-0.66 0.54,-1.2 1.2,-1.2 0.66,0 1.2,0.54 1.2,1.2l-0.01,6.2c0,0.66 -0.53,1.2 -1.19,1.2 -0.66,0 -1.2,-0.54 -1.2,-1.2V4.9zm6.5,6.1c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z"
    )
  }

  val MoreHoriz: ImageVector by lazy {
    buildVector(
      "MoreHoriz",
      "M6,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zm12,0c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zm-6,0c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z"
    )
  }

  val MusicNote: ImageVector by lazy {
    buildVector(
      "MusicNote",
      "M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3H12z"
    )
  }

  val NotificationsNone: ImageVector by lazy {
    buildVector(
      "NotificationsNone",
      "M12,22c1.1,0 2,-0.9 2,-2h-4C10,21.1 10.9,22 12,22zM18,16v-5c0,-3.07 -1.63,-5.64 -4.5,-6.32V4c0,-0.83 -0.67,-1.5 -1.5,-1.5S10.5,3.17 10.5,4v0.68C7.64,5.36 6,7.92 6,11v5l-2,2v1h16v-1L18,16zM16,17H8v-6c0,-2.48 1.51,-4.5 4,-4.5s4,2.02 4,4.5V17z"
    )
  }

  val Pause: ImageVector by lazy {
    buildVector("Pause", "M6,19h4V5H6v14zM14,5v14h4V5h-4z")
  }

  val PersonOutline: ImageVector by lazy {
    buildVector(
      "PersonOutline",
      "M12,5.9c1.16,0 2.1,0.94 2.1,2.1s-0.94,2.1 -2.1,2.1S9.9,9.16 9.9,8s0.94,-2.1 2.1,-2.1zM12,14.9c2.97,0 6.1,1.46 6.1,2.1v1.1H5.9V17c0,-0.64 3.13,-2.1 6.1,-2.1zM12,4C9.79,4 8,5.79 8,8s1.79,4 4,4 4,-1.79 4,-4 -1.79,-4 -4,-4zM12,13c-2.67,0 -8,1.34 -8,4v3h16v-3c0,-2.66 -5.33,-4 -8,-4z"
    )
  }

  val Piano: ImageVector by lazy {
    buildVector(
      "Piano",
      "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3zM14,14.5h0.25V19h-4.5v-4.5H10c0.55,0 1,-0.45 1,-1V5h2v8.5C13,14.05 13.45,14.5 14,14.5zM5,5h2v8.5c0,0.55 0.45,1 1,1h0.25V19H5V5zM19,19h-3.25v-4.5H16c0.55,0 1,-0.45 1,-1V5h2V19z"
    )
  }

  val PlaylistAdd: ImageVector by lazy {
    buildVector(
      "PlaylistAdd",
      "M14,10H3v2h11V10zM14,6H3v2h11V6zM18,14v-4h-2v4h-4v2h4v4h2v-4h4v-2H18zM3,16h7v-2H3V16z",
      autoMirror = true
    )
  }

  val PlaylistRemove: ImageVector by lazy {
    buildVector(
      "PlaylistRemove",
      "M14,10H3v2h11V10zM14,6H3v2h11V6zM3,16h7v-2H3V16zM14.41,22L17,19.41L19.59,22L21,20.59L18.41,18L21,15.41L19.59,14L17,16.59L14.41,14L13,15.41L15.59,18L13,20.59L14.41,22z",
      autoMirror = true
    )
  }

  val Podcasts: ImageVector by lazy {
    buildVector(
      "Podcasts",
      "M12,1c-4.97,0 -9,4.03 -9,9 0,3.26 1.75,6.12 4.37,7.69l0.99,-1.74C6.34,14.72 5,12.52 5,10c0,-3.86 3.14,-7 7,-7s7,3.14 7,7c0,2.52 -1.34,4.72 -3.36,5.95l0.99,1.74C19.25,16.12 21,13.26 21,10 21,5.03 16.97,1 12,1zM12,5c-2.76,0 -5,2.24 -5,5 0,1.63 0.79,3.07 2,3.98l1.02,-1.73C9.4,11.68 9,10.89 9,10c0,-1.65 1.35,-3 3,-3s3,1.35 3,3c0,0.89 -0.4,1.68 -1.02,2.25l1.02,1.73c1.21,-0.91 2,-2.35 2,-3.98 0,-2.76 -2.24,-5 -5,-5zM11,10c0,0.55 0.45,1 1,1s1,-0.45 1,-1 -0.45,-1 -1,-1 -1,0.45 -1,1zM10.5,14l-1.5,8h6l-1.5,-8h-3z"
    )
  }

  val Policy: ImageVector by lazy {
    buildVector(
      "Policy",
      "M21,5l-9,-4 -9,4v6c0,5.55 3.84,10.74 9,12 2.3,-0.56 4.33,-1.9 5.88,-3.71l-3.12,-3.12c-1.94,1.29 -4.58,1.07 -6.29,-0.64 -1.95,-1.95 -1.95,-5.12 0,-7.07 1.95,-1.95 5.12,-1.95 7.07,0 1.71,1.71 1.92,4.35 0.64,6.29l2.9,2.9C20.29,15.69 21,13.38 21,11V5zM12,15c1.66,0 3,-1.34 3,-3s-1.34,-3 -3,-3 -3,1.34 -3,3 1.34,3 3,3z"
    )
  }

  val QueueMusic: ImageVector by lazy {
    buildVector(
      "QueueMusic",
      "M15,6H3v2h12V6zM15,10H3v2h12V10zM3,16h8v-2H3V16zM17,6v8.18c-0.31,-0.11 -0.65,-0.18 -1,-0.18 -1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3V8h3V6H17z",
      autoMirror = true
    )
  }

  val Refresh: ImageVector by lazy {
    buildVector(
      "Refresh",
      "M17.65,6.35C16.2,4.9 14.21,4 12,4c-4.42,0 -7.99,3.58 -7.99,8s3.57,8 7.99,8c3.73,0 6.84,-2.55 7.73,-6h-2.08c-0.82,2.33 -3.04,4 -5.65,4 -3.31,0 -6,-2.69 -6,-6s2.69,-6 6,-6c1.66,0 3.14,0.69 4.22,1.78L13,11h7V4l-2.35,2.35z"
    )
  }

  val RemoveCircleOutline: ImageVector by lazy {
    buildVector(
      "RemoveCircleOutline",
      "M7,11v2h10v-2H7zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z"
    )
  }

  val Repeat: ImageVector by lazy {
    buildVector(
      "Repeat",
      "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zm10,10H7v-3l-4,4 4,4v-3h12v-6h-2v4z"
    )
  }

  val RepeatOne: ImageVector by lazy {
    buildVector(
      "RepeatOne",
      "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zm10,10H7v-3l-4,4 4,4v-3h12v-6h-2v4zm-4,-2V9h-1l-2,1v1h1.5v4H13z"
    )
  }

  val Replay10: ImageVector by lazy {
    buildVector(
      "Replay10",
      "M11.99,5V1l-5,5 5,5V7c3.31,0 6,2.69 6,6s-2.69,6 -6,6 -6,-2.69 -6,-6h-2c0,4.42 3.58,8 8,8s8,-3.58 8,-8 -3.58,-8 -8,-8zm-1.1,11H10v-3.3L9,13v-0.7l1.8,-0.6h0.1V16zm3.8,-1.5c0,0.4 -0.1,0.8 -0.3,1.1 -0.2,0.3 -0.6,0.4 -1,0.4 -0.4,0 -0.8,-0.1 -1,-0.4 -0.2,-0.3 -0.3,-0.6 -0.3,-1.1v-1.2c0,-0.4 0.1,-0.8 0.3,-1.1 0.2,-0.3 0.6,-0.4 1,-0.4 0.4,0 0.8,0.1 1,0.4 0.2,0.3 0.3,0.6 0.3,1.1v1.2zm-0.8,-1.3c0,-0.3 0,-0.5 -0.1,-0.6 -0.1,-0.1 -0.2,-0.2 -0.4,-0.2s-0.3,0.1 -0.4,0.2c-0.1,0.1 -0.1,0.3 -0.1,0.6v1.4c0,0.3 0,0.5 0.1,0.6 0.1,0.1 0.2,0.2 0.4,0.2s0.3,-0.1 0.4,-0.2c0.1,-0.1 0.1,-0.3 0.1,-0.6v-1.4z"
    )
  }

  val Schedule: ImageVector by lazy {
    buildVector(
      "Schedule",
      "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8zM12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67V7z"
    )
  }

  val ScreenRotation: ImageVector by lazy {
    buildVector(
      "ScreenRotation",
      "M16.48,2.52c3.27,1.55 5.61,4.72 5.97,8.48h1.5C23.44,4.84 18.29,0 12,0l-0.66,0.03 3.81,3.81 1.33,-1.32zm-6.25,-0.77c-0.59,-0.59 -1.54,-0.59 -2.12,0L1.75,8.11c-0.59,0.59 -0.59,1.54 0,2.12l12.02,12.02c0.59,0.59 1.54,0.59 2.12,0l6.36,-6.36c0.59,-0.59 0.59,-1.54 0,-2.12L10.23,1.75zm4.6,19.44L2.81,9.17l6.36,-6.36 12.02,12.02 -6.36,6.36zm-7.31,0.29C4.25,19.94 1.91,16.76 1.55,13H0.05C0.56,19.16 5.71,24 12,24l0.66,-0.03 -3.81,-3.81 -1.33,1.32z"
    )
  }

  val Search: ImageVector by lazy {
    buildVector(
      "Search",
      "M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19L15.5,14zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z"
    )
  }

  val Shield: ImageVector by lazy {
    buildVector(
      "Shield",
      "M12,2L4,5v6.09c0,5.05 3.41,9.76 8,10.91 4.59,-1.15 8,-5.86 8,-10.91V5L12,2zM18,11.09c0,4 -2.55,7.7 -6,8.83 -3.45,-1.13 -6,-4.82 -6,-8.83V6.31l6,-2.12 6,2.12V11.09z"
    )
  }

  val Shuffle: ImageVector by lazy {
    buildVector(
      "Shuffle",
      "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zm0.33,9.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z"
    )
  }

  val SkipNext: ImageVector by lazy {
    buildVector("SkipNext", "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z")
  }

  val SkipPrevious: ImageVector by lazy {
    buildVector("SkipPrevious", "M6,6h2v12H6zm3.5,6l8.5,6V6z")
  }

  val Sort: ImageVector by lazy {
    buildVector(
      "Sort",
      "M3,18h6v-2H3V18zM3,6v2h18V6H3zM3,13h12v-2H3V13z",
      autoMirror = true
    )
  }

  val Settings: ImageVector by lazy {
    buildVector(
      "Settings",
      "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94 0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6 3.6,1.62 3.6,3.6 -1.62,3.6 -3.6,3.6z"
    )
  }

  val Star: ImageVector by lazy {
    buildVector(
      "Star",
      "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z"
    )
  }

  val StarOutline: ImageVector by lazy {
    buildVector(
      "StarOutline",
      "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z"
    )
  }

  val Sync: ImageVector by lazy {
    buildVector(
      "Sync",
      "M12,4V1L8,5l4,4V6c3.31,0 6,2.69 6,6 0,1.01 -0.25,1.97 -0.7,2.8l1.46,1.46C19.54,15.03 20,13.57 20,12c0,-4.42 -3.58,-8 -8,-8zm0,14c-3.31,0 -6,-2.69 -6,-6 0,-1.01 0.25,-1.97 0.7,-2.8L5.24,7.74C4.46,8.97 4,10.43 4,12c0,4.42 3.58,8 8,8v3l4,-4 -4,-4v3z"
    )
  }

  val Timer: ImageVector by lazy {
    buildVector(
      "Timer",
      "M15,1H9v2h6V1zM11,14h2V8h-2V14zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9 9,-4.03 9,-9C21,10.88 20.26,8.93 19.03,7.39zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7 7,3.13 7,7 -3.13,7 -7,7z"
    )
  }

  val Tune: ImageVector by lazy {
    buildVector(
      "Tune",
      "M3,17v2h6v-2H3zM3,5v2h10V5H3zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2H3v2h4v2h2V9H7zM21,13v-2H11v2h10zM15,9h2V7h4V5h-4V3h-2v6z"
    )
  }

  val UploadFile: ImageVector by lazy {
    buildVector(
      "UploadFile",
      "M14,2H6C4.9,2 4.01,2.9 4.01,4L4,20c0,1.1 0.89,2 1.99,2H18c1.1,0 2,-0.9 2,-2V8L14,2zM18,20H6V4h7v5h5V20zM8,15.01l1.41,1.41L11,14.84V19h2v-4.16l1.59,1.59L16,15.01 12.01,11 8,15.01z"
    )
  }

  val Usb: ImageVector by lazy {
    buildVector(
      "Usb",
      "M15,7v4h1v2h-3V5h2l-3,-4 -3,4h2v8H8v-2.07c0.7,-0.37 1.2,-1.08 1.2,-1.93 0,-1.21 -0.99,-2.2 -2.2,-2.2 -1.21,0 -2.2,0.99 -2.2,2.2 0,0.85 0.5,1.56 1.2,1.93V13c0,1.11 0.89,2 2,2h3v3.05c-0.71,0.37 -1.2,1.1 -1.2,1.95 0,1.22 0.99,2.2 2.2,2.2 1.21,0 2.2,-0.98 2.2,-2.2 0,-0.85 -0.49,-1.58 -1.2,-1.95V15h3c1.11,0 2,-0.89 2,-2v-2h1V7h-4z"
    )
  }

  val VerifiedUser: ImageVector by lazy {
    buildVector(
      "VerifiedUser",
      "M12,1L3,5v6c0,5.55 3.84,10.74 9,12 5.16,-1.26 9,-6.45 9,-12V5L12,1zM19,11c0,4.52 -2.98,8.69 -7,9.93 -4.02,-1.24 -7,-5.41 -7,-9.93V6.3l7,-3.11 7,3.11V11zM7.41,11.59L6,13l4,4 8,-8 -1.41,-1.42L10,14.17L7.41,11.59z"
    )
  }

  val VerticalAlignTop: ImageVector by lazy {
    buildVector("VerticalAlignTop", "M8,11h3v10h2V11h3l-4,-4L8,11zM4,3v2h16V3H4z")
  }

  val VolumeDown: ImageVector by lazy {
    buildVector(
      "VolumeDown",
      "M18.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM5,9v6h4l5,5V4L9,9H5z",
      autoMirror = true
    )
  }

  val VolumeOff: ImageVector by lazy {
    buildVector(
      "VolumeOff",
      "M16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v2.21l2.45,2.45c0.03,-0.2 0.05,-0.41 0.05,-0.63zm2.5,0c0,0.94 -0.2,1.82 -0.54,2.64l1.51,1.51C20.63,14.91 21,13.5 21,12c0,-4.28 -2.99,-7.86 -7,-8.77v2.06c2.89,0.86 5,3.54 5,6.71zM4.27,3L3,4.27 7.73,9H3v6h4l5,5v-6.73l4.25,4.25c-0.67,0.52 -1.42,0.93 -2.25,1.18v2.06c1.38,-0.31 2.63,-0.95 3.69,-1.81L19.73,21 21,19.73l-9,-9L4.27,3zM12,4L9.91,6.09 12,8.18V4z",
      autoMirror = true
    )
  }

  val VolumeUp: ImageVector by lazy {
    buildVector(
      "VolumeUp",
      "M3,9v6h4l5,5V4L7,9H3zm13.5,3c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z",
      autoMirror = true
    )
  }
}
