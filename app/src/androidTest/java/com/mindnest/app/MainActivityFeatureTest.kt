package com.mindnest.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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
        compose.onNodeWithText("MindMap").assertIsDisplayed()
    }

    @Test fun bottomNavigationOpensEveryWorkspaceArea() {
        compose.onNodeWithText("Doc").performClick()
        compose.onNodeWithText("Documents").assertIsDisplayed()

        compose.onNodeWithText("Todo").performClick()
        compose.onNodeWithText("Priorities, due dates and progress").assertIsDisplayed()

        compose.onNodeWithText("Sheet").performClick()
        compose.onNodeWithText("Simple offline CSV tables").assertIsDisplayed()

        compose.onNodeWithText("Mine").performClick()
        compose.onNodeWithText("Backup & restore").assertIsDisplayed()
        compose.onNodeWithText("No INTERNET permission · No account · No cloud sync · No ads · No premium tier · No AI.").assertIsDisplayed()
    }

    @Test fun userCanCreateAMindMapFromTheMapsScreen() {
        compose.onNodeWithText("New map").performClick()
        compose.onNodeWithText("New mind map").assertIsDisplayed()
        compose.onNodeWithText("Map name").performTextInput("Basic map create test")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithTag("topic-node-Basic map create test").assertIsDisplayed()
    }

    @Test fun mindMapEditorShowsVisualMapAndCanAddAChildTopic() {
        compose.onNodeWithText("New map").performClick()
        compose.onNodeWithText("Map name").performTextInput("Canvas map test")
        compose.onNodeWithText("Save").performClick()
        compose.onNodeWithTag("topic-node-Canvas map test").performClick()
        compose.onNodeWithText("Child").performClick()
        compose.onNodeWithText("Topic name").performTextInput("Planning")
        compose.onNodeWithText("Save topic").performClick()
        compose.onNodeWithTag("topic-node-Planning").assertIsDisplayed()
        compose.onNodeWithText("Outline").performClick()
        compose.onAllNodesWithText("Planning").onFirst().assertIsDisplayed()
        compose.onNodeWithText("Map view").performClick()
    }
}
