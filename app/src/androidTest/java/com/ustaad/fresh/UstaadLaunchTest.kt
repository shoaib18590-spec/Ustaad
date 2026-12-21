package com.ustaad.fresh

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UstaadLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun homeShowsTheTwoFixedPlayersAndCanStartALiveMatch() {
        composeRule.onNodeWithText("USTAAD").assertIsDisplayed()
        composeRule.onNodeWithText("THE TABLE IS YOURS").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Start a new match").performClick()
        composeRule.onNodeWithText("FRAME 1").assertIsDisplayed()
        composeRule.onNodeWithText("AT THE TABLE: SHOAIB").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("red ball, 1 points").performClick()
        composeRule.onNodeWithContentDescription("Return home").performClick()
        composeRule.onNodeWithText("THE TABLE IS YOURS").assertIsDisplayed()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitUntilAtLeastOneExists(androidx.compose.ui.test.hasContentDescription("Resume unfinished match"), 10_000)
        composeRule.onNodeWithContentDescription("Resume unfinished match").performClick()
        composeRule.onNodeWithText("AT THE TABLE: SHOAIB").assertIsDisplayed()
    }
}
