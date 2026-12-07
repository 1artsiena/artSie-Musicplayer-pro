package com.example

import android.app.Application
import com.example.ui.components.LocalBitmapCache

class ArtSieApplication : Application() {

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    LocalBitmapCache.onTrimMemory(level)
  }
}
