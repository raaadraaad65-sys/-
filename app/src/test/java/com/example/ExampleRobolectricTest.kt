package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Auto Doctor Pro", appName)
  }

  @Test
  fun `dashboard renders on launch`() {
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_primary_cta").assertIsDisplayed()
    composeRule.onNodeWithTag("dashboard_screen").performScrollToNode(hasTestTag("dashboard_priority_telemetry_grid"))
    composeRule.onNodeWithTag("dashboard_priority_telemetry_grid").assertIsDisplayed()
    composeRule.onNodeWithTag("priority_tile_010C").assertIsDisplayed()
  }
}
