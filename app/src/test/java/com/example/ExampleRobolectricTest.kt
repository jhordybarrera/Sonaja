package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `watermark shows generic version for manual install`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val watermark = resolveAppVersionWatermark(context, isDebugBuild = false)
    assertEquals(context.getString(R.string.watermark_manual_version), watermark)
  }

  @Test
  fun `watermark shows store version when installed from Play Store`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val shadowPm = shadowOf(context.packageManager)
    shadowPm.setInstallSourceInfo(context.packageName, "com.android.vending", "com.android.vending")

    val watermark = resolveAppVersionWatermark(context, isDebugBuild = false)
    assertEquals(
      context.getString(R.string.watermark_store_version, BuildConfig.VERSION_NAME),
      watermark,
    )
  }
}
