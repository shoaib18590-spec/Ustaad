package com.ustaad.fresh

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UstaadLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeShowsTheTwoFixedPlayersAndCanStartALiveMatch() {
        composeRule.onNodeWithText("USTAAD").assertIsDisplayed()
        composeRule.onNodeWithText("THE TABLE IS YOURS").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Start a new match").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("FRAME 1").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("FRAME 1").assertIsDisplayed()
        composeRule.onNodeWithText("AT THE TABLE: SHOAIB").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("red ball, 1 points").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithText("1").fetchSemanticsNodes().size >= 2
        }
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onNodeWithContentDescription("Resume unfinished match").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription("Resume unfinished match").performClick()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onNodeWithText("AT THE TABLE: SHOAIB").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithText("1").fetchSemanticsNodes().size >= 2
        }
        composeRule.onNodeWithText("AT THE TABLE: SHOAIB").assertIsDisplayed()
    }
}
