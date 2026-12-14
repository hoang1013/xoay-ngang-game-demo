package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Cây Tri Thức", appName)
  }

  @Test
  fun `splash play button launches onboarding bugs visibly without stalling`() {
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.mainClock.advanceTimeBy(100L)

    composeTestRule.onNodeWithTag("splash_play_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("splash_play_button").performClick()

    // Advance main looper + Compose clock past the 20 * 22ms (~440ms) splash pan coroutine
    repeat(30) {
      shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(30))
      composeTestRule.mainClock.advanceTimeBy(30L)
    }

    // Play button must dismiss and onboarding bugs must render visibly during ONBOARDING_BUGS
    assertEquals(
      "Splash Play button should dismiss after starting",
      0,
      composeTestRule.onAllNodesWithTag("splash_play_button").fetchSemanticsNodes().size,
    )
    val firstBugCount = composeTestRule.onAllNodesWithTag("bug_1").fetchSemanticsNodes().size
    assertTrue("First onboarding bug must render visibly during ONBOARDING_BUGS", firstBugCount >= 1)
  }
}
