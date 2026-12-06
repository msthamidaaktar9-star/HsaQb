package com.mindnest.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityFeatureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun appStartsAndShowsPrimaryWorkspace() {
        compose.onNodeWithText("MindNest").assertIsDisplayed()
        compose.onNodeWithText("Offline workspace").assertIsDisplayed()
        compose.onNodeWithText("Maps").assertIsDisplayed()
    }

    @Test fun bottomNavigationOpensEveryWorkspaceArea() {
        compose.onNodeWithText("Docs").performClick()
        compose.onNodeWithText("Documents").assertIsDisplayed()

        compose.onNodeWithText("Tasks").performClick()
        compose.onNodeWithText("Priorities, due dates and progress").assertIsDisplayed()

        compose.onNodeWithText("Sheets").performClick()
        compose.onNodeWithText("Simple offline CSV tables").assertIsDisplayed()

        compose.onNodeWithText("More").performClick()
        compose.onNodeWithText("Backup & restore").assertIsDisplayed()
        compose.onNodeWithText("No INTERNET permission · No account · No cloud sync · No ads · No premium tier · No AI.").assertIsDisplayed()
    }

    @Test fun userCanCreateAMindMapFromTheMapsScreen() {
        compose.onNodeWithText("New map").performClick()
        compose.onNodeWithText("New mind map").assertIsDisplayed()
        compose.onNodeWithText("Save").performClick()
        compose.onAllNodesWithText("Untitled mind map").onFirst().assertIsDisplayed()
    }
}
