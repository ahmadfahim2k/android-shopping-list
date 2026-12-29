package com.ahmadfahim.shoppinglist.ui.home

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.height
import com.ahmadfahim.shoppinglist.data.local.ShoppingListSummary
import com.ahmadfahim.shoppinglist.ui.common.NameError
import com.ahmadfahim.shoppinglist.ui.theme.ShoppingListTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * UI tests for the home screen. They run on the phone.
 *
 * They draw the stateless HomeScreen from a state we write by hand, so they check what the
 * user SEES for each state, with no database involved. The rules that produce those states are
 * tested separately in the ViewModel unit tests.
 */
class HomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    // A shopping cart emoji, written as an escape so the file does not depend on its encoding.
    private val cart = "\uD83D\uDED2"

    private fun summary(id: Long, name: String, unticked: Int, total: Int, emoji: String? = null) =
        ShoppingListSummary(id = id, name = name, createdAt = id, unticked = unticked, total = total, emoji = emoji)

    private fun show(
        state: HomeUiState,
        onAddClick: () -> Unit = {},
        onListClick: (Long) -> Unit = {},
        onCreateConfirm: (String, String?) -> Unit = { _, _ -> },
    ) {
        composeRule.setContent {
            ShoppingListTheme {
                HomeScreen(
                    state = state,
                    onAddClick = onAddClick,
                    onListClick = onListClick,
                    onNameChange = {},
                    onCreateConfirm = onCreateConfirm,
                    onDialogDismiss = {},
                )
            }
        }
    }

    @Test
    fun withNoLists_showsTheEmptyMessage() {
        show(HomeUiState(isLoading = false))

        composeRule.onNodeWithText("Tap + to create your first list").assertIsDisplayed()
    }

    @Test
    fun whileLoading_doesNotFlashTheEmptyMessage() {
        show(HomeUiState(isLoading = true))

        composeRule.onNodeWithText("Tap + to create your first list").assertDoesNotExist()
    }

    @Test
    fun header_showsTheAppName() {
        show(HomeUiState(isLoading = false))

        composeRule.onNodeWithText("Shopping List").assertIsDisplayed()
    }

    @Test
    fun eachRow_showsItsNameAndTheRightStatus() {
        show(
            HomeUiState(
                isLoading = false,
                lists = listOf(
                    summary(1, "Weekly shop", unticked = 5, total = 7),
                    summary(2, "Party", unticked = 0, total = 3),
                    summary(3, "Ideas", unticked = 0, total = 0),
                ),
            ),
        )

        composeRule.onNodeWithText("Weekly shop").assertIsDisplayed()
        composeRule.onNodeWithText("5 to buy").assertIsDisplayed()
        composeRule.onNodeWithText("All done").assertIsDisplayed()
        composeRule.onNodeWithText("No items").assertIsDisplayed()
    }

    @Test
    fun eachRow_showsATileWithTheFirstTwoLetters_butTalkBackDoesNotReadIt() {
        show(HomeUiState(isLoading = false, lists = listOf(summary(1, "weekly shop", 5, 7))))

        composeRule.onNodeWithText("WE", useUnmergedTree = true).assertIsDisplayed()
        // Hidden from the merged tree, which is what TalkBack reads.
        composeRule.onNodeWithText("WE").assertDoesNotExist()
    }

    @Test
    fun aListWithAnIcon_showsItInTheTile_insteadOfLetters() {
        show(HomeUiState(isLoading = false, lists = listOf(summary(1, "weekly shop", 5, 7, emoji = cart))))

        composeRule.onNodeWithText(cart, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("WE", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun tappingARow_opensThatList() {
        var opened: Long? = null
        show(
            HomeUiState(
                isLoading = false,
                lists = listOf(summary(1, "Weekly shop", 5, 7), summary(2, "Party", 1, 1)),
            ),
            onListClick = { opened = it },
        )

        composeRule.onNodeWithText("Party").performClick()

        assertEquals(2L, opened)
    }

    @Test
    fun plusButton_hasASpokenLabel_andReportsTaps() {
        var taps = 0
        show(HomeUiState(isLoading = false), onAddClick = { taps++ })

        // Found by its spoken label (what TalkBack reads), not by looking for the icon.
        composeRule.onNodeWithContentDescription("New list").assertHasClickAction().performClick()

        assertEquals(1, taps)
    }

    @Test
    fun aVeryLongName_staysOnOneLine() {
        val longName = "W".repeat(200)
        show(
            HomeUiState(
                isLoading = false,
                lists = listOf(
                    summary(1, "Short", unticked = 1, total = 1),
                    summary(2, longName, unticked = 1, total = 1),
                ),
            ),
        )

        // If the long name wrapped onto more lines, its row would be about a text line (20dp or
        // more) taller than the short one. The heights are floating-point numbers, so allow a
        // tiny difference (half a dp) instead of demanding they are exactly equal.
        val shortHeight = composeRule.onNodeWithText("Short").getUnclippedBoundsInRoot().height
        val longHeight = composeRule.onNodeWithText(longName).getUnclippedBoundsInRoot().height
        assertEquals(shortHeight.value, longHeight.value, 0.5f)
    }

    @Test
    fun createBox_showsTheRepositorysErrorMessage() {
        show(
            HomeUiState(
                isLoading = false,
                dialog = NameDialogState(error = NameError.Duplicate),
            ),
        )

        composeRule.onNodeWithText("You already have a list with that name").assertIsDisplayed()
    }

    @Test
    fun createBox_passesTheNameAndTheIconTogether() {
        var savedName: String? = null
        var savedIcon: String? = "not called"
        show(
            HomeUiState(isLoading = false, dialog = NameDialogState()),
            onCreateConfirm = { name, icon ->
                savedName = name
                savedIcon = icon
            },
        )

        composeRule.onNodeWithText("List name").performTextInput("Weekly shop")
        composeRule.onNode(hasText(cart) and isSelectable()).performClick()
        composeRule.onNodeWithText("Create").performClick()

        assertEquals("Weekly shop", savedName)
        assertEquals(cart, savedIcon)
    }

    @Test
    fun createBox_tappingASuggestedIcon_passesItOn_andTappingAgainClearsIt() {
        var savedIcon: String? = "not called"
        show(
            HomeUiState(isLoading = false, dialog = NameDialogState()),
            onCreateConfirm = { _, icon -> savedIcon = icon },
        )

        val suggestedCart = hasText(cart) and isSelectable()
        composeRule.onNodeWithText("List name").performTextInput("Weekly shop")
        composeRule.onNode(suggestedCart).performClick()
        composeRule.onNode(suggestedCart).assertIsSelected()
        composeRule.onNodeWithText("Create").performClick()
        assertEquals(cart, savedIcon)

        // Tap the chosen one again: no icon.
        composeRule.onNode(suggestedCart).performClick()
        composeRule.onNode(suggestedCart).assertIsNotSelected()
        composeRule.onNodeWithText("Create").performClick()
        assertEquals(null, savedIcon)
    }

    @Test
    fun createBox_leftWithoutAnIcon_passesNull() {
        var savedIcon: String? = "not called"
        show(
            HomeUiState(isLoading = false, dialog = NameDialogState()),
            onCreateConfirm = { _, icon -> savedIcon = icon },
        )

        composeRule.onNodeWithText("List name").performTextInput("Weekly shop")
        composeRule.onNodeWithText("Create").performClick()

        assertEquals(null, savedIcon)
    }

    @Test
    fun createBox_isShownOnlyWhileOpen() {
        show(HomeUiState(isLoading = false, dialog = null))

        composeRule.onNodeWithText("Create").assertDoesNotExist()
    }
}
