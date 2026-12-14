package com.example

import com.example.ui.components.calculatePowerOfTwoSampleSize
import com.example.ui.components.fastUiImageCacheKey
import com.example.ui.components.normalizeImageCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import java.io.File

class LocalImageLoaderTest {

  @Test
  fun calculatePowerOfTwoSampleSize_scalesDownOversizedImages() {
    assertEquals(1, calculatePowerOfTwoSampleSize(640, 640, 640))
    assertEquals(1, calculatePowerOfTwoSampleSize(800, 800, 640))
    assertEquals(1, calculatePowerOfTwoSampleSize(1440, 1440, 1440))
    assertEquals(1, calculatePowerOfTwoSampleSize(1920, 1920, 1440))
    assertEquals(2, calculatePowerOfTwoSampleSize(1200, 1200, 640))
    assertEquals(4, calculatePowerOfTwoSampleSize(3000, 2000, 640))
    assertEquals(8, calculatePowerOfTwoSampleSize(4096, 4096, 512))
  }

  @Test
  fun calculatePowerOfTwoSampleSize_guardsInvalidDimensions() {
    assertEquals(1, calculatePowerOfTwoSampleSize(0, 0, 640))
    assertEquals(1, calculatePowerOfTwoSampleSize(-100, 200, 640))
    assertEquals(1, calculatePowerOfTwoSampleSize(1200, 1200, 0))
  }

  @Test
  fun normalizeImageCacheKey_distinguishesTargetSizeAndColorConfig() {
    val resKeyThumb = normalizeImageCacheKey(12345, targetPx = 120, allowRgb565 = true)
    val resKeyFull = normalizeImageCacheKey(12345, targetPx = 1080, allowRgb565 = false)
    assertNotEquals(resKeyThumb, resKeyFull)

    val tempFile = File.createTempFile("artsie_cover_test", ".jpg").apply {
      writeBytes(byteArrayOf(1, 2, 3))
      deleteOnExit()
    }
    val fileKeyBefore = normalizeImageCacheKey(tempFile, targetPx = 640, allowRgb565 = true)
    tempFile.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
    val fileKeyAfter = normalizeImageCacheKey(tempFile, targetPx = 640, allowRgb565 = true)
    assertNotEquals(fileKeyBefore, fileKeyAfter)
  }

  @Test
  fun fastUiImageCacheKey_preservesPathAndDistinguishesThumbTokens() {
    val nonExistentFile = File("/nonexistent/artsie/thumb.jpg")
    val fastKey1 = fastUiImageCacheKey(nonExistentFile, targetPx = 120, allowRgb565 = true)
    val fastKey2 = fastUiImageCacheKey(nonExistentFile, targetPx = 120, allowRgb565 = true)
    assertEquals(fastKey1, fastKey2)

    val thumbA = fastUiImageCacheKey("msthumb://101/22", targetPx = 120, allowRgb565 = true)
    val thumbB = fastUiImageCacheKey("msthumb://102/22", targetPx = 120, allowRgb565 = true)
    assertNotEquals(thumbA, thumbB)
  }
}
