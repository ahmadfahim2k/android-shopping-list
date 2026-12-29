package com.ahmadfahim.shoppinglist

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.ahmadfahim.shoppinglist.data.local.ShoppingDatabase
import com.ahmadfahim.shoppinglist.navigation.AppNavigation
import com.ahmadfahim.shoppinglist.ui.theme.ShoppingListTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * One end-to-end test: the real screens, ViewModels, repository and Room, wired together by
 * the real navigation. Only the database is swapped for an in-memory one, which disappears when
 * the test ends, so it never touches the data of the app installed on the phone.
 *
 * It follows one short journey: create a list, add an item, tick it, go back.
 */
class AppFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var database: ShoppingDatabase

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            ShoppingDatabase::class.java,
        ).build()
        // One container for the whole test, as in the real app.
        val container = AppContainer(database)
        composeRule.setContent {
            ShoppingListTheme { AppNavigation(container) }
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    /** The database answers on a background thread, so wait for the screen to catch up. */
    private fun waitForText(text: String) {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun createAList_addAnItem_tickIt_andSeeItOnTheHomeScreen() {
        // Home starts empty.
        waitForText("Tap + to create your first list")

        // Create a list. The new list opens straight away.
        composeRule.onNodeWithContentDescription("New list").performClick()
        // The box now has two fields (name and icon), so pick the name field by its label.
        composeRule.onNodeWithText("List name").performTextInput("Weekly shop")
        composeRule.onNodeWithText("Create").performClick()
        waitForText("Tap + to add your first item")

        // Add an item. The panel stays open and the item appears in the list.
        composeRule.onNodeWithContentDescription("Add item").performClick()
        composeRule.onNode(hasSetTextAction()).performTextInput("Milk")
        composeRule.onNodeWithText("Add").performClick()
        // While typing, "Milk" is also in the text box, so look for the tickable row.
        val milkRow = hasText("Milk") and isToggleable()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodes(milkRow).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNode(milkRow).assertIsOff()

        // Tick it: it moves below the separator.
        composeRule.onNode(milkRow).performClick()
        waitForText("Done (1)")
        composeRule.onNode(milkRow).assertIsOn()

        // Back to Home: the list shows that everything is done.
        composeRule.onNodeWithContentDescription("Back").performClick()
        waitForText("All done")
        composeRule.onNodeWithText("Weekly shop").assertIsDisplayed()
    }
}
