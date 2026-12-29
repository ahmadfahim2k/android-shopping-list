package com.ahmadfahim.shoppinglist.ui.list

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.ahmadfahim.shoppinglist.data.local.ShoppingItem
import com.ahmadfahim.shoppinglist.ui.theme.ShoppingListTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/**
 * UI tests for the list screen. They run on the phone.
 *
 * Like the home screen tests, they draw the stateless ListScreen from a state written by hand,
 * so they check what the user sees and which callbacks fire. The rules behind the states
 * are tested in the ViewModel unit tests.
 */
class ListScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun item(id: Long, text: String, done: Boolean = false) =
        ShoppingItem(id = id, listId = 1, text = text, done = done, createdAt = id, doneAt = if (done) id else null)

    private fun content(
        unticked: List<ShoppingItem> = emptyList(),
        done: List<ShoppingItem> = emptyList(),
        listName: String = "Weekly shop",
        panel: ItemPanel? = null,
        message: PanelMessage? = null,
        dialog: ListDialog? = null,
        listEmoji: String? = null,
    ) = ListUiState.Content(
        listName = listName,
        unticked = unticked,
        done = done,
        panel = panel,
        message = message,
        dialog = dialog,
        listEmoji = listEmoji,
    )

    private fun show(
        state: ListUiState,
        onItemClick: (ShoppingItem) -> Unit = {},
        onItemLongClick: (ShoppingItem) -> Unit = {},
        onItemDeleteClick: (ShoppingItem) -> Unit = {},
        onClearDoneClick: () -> Unit = {},
        onAddClick: () -> Unit = {},
    ) {
        composeRule.setContent {
            ShoppingListTheme {
                ListScreen(
                    state = state,
                    onBack = {},
                    onItemClick = onItemClick,
                    onItemLongClick = onItemLongClick,
                    onAddClick = onAddClick,
                    onPanelTextChange = {},
                    onPanelSubmit = {},
                    onPanelDismiss = {},
                    onScrollHandled = {},
                    onRenameClick = {},
                    onDeleteListClick = {},
                    onItemDeleteClick = onItemDeleteClick,
                    onClearDoneClick = onClearDoneClick,
                    onRenameTextChange = {},
                    onRenameConfirm = { _, _ -> },
                    onDeleteListConfirm = {},
                    onDeleteItemConfirm = {},
                    onClearDoneConfirm = {},
                    onDialogDismiss = {},
                )
            }
        }
    }

    // ---- what is on screen -------------------------------------------------------

    @Test
    fun header_showsTheListName_andTheEmptyMessage() {
        show(content())

        composeRule.onNodeWithText("Weekly shop").assertIsDisplayed()
        composeRule.onNodeWithText("Tap + to add your first item").assertIsDisplayed()
    }

    @Test
    fun withNothingTicked_thereIsNoDoneSeparator() {
        show(content(unticked = listOf(item(1, "Milk"))))

        composeRule.onNodeWithText("Milk").assertIsDisplayed()
        composeRule.onNodeWithText("Clear done").assertDoesNotExist()
        composeRule.onNodeWithText("Done (1)").assertDoesNotExist()
    }

    @Test
    fun withTickedItems_showsTheDoneCount_andClearDone() {
        show(
            content(
                unticked = listOf(item(1, "Milk")),
                done = listOf(item(2, "Eggs", done = true), item(3, "Bread", done = true)),
            ),
        )

        composeRule.onNodeWithText("Done (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Clear done").assertIsDisplayed().assertHasClickAction()
    }

    @Test
    fun doneHeader_isExposedAsAHeading() {
        show(content(done = listOf(item(1, "Eggs", done = true))))

        // The top bar title is a heading too, so look at this one node by its text.
        composeRule.onNodeWithText("Done (1)")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun clearDone_reportsTheTap() {
        var taps = 0
        show(content(done = listOf(item(2, "Eggs", done = true))), onClearDoneClick = { taps++ })

        composeRule.onNodeWithText("Clear done").performClick()

        assertEquals(1, taps)
    }

    @Test
    fun aLongItem_isShownInFull() {
        val longText = "Organic semi-skimmed milk, two cartons, the one with the green lid " +
            "and not the blue one, from the chilled aisle at the back of the shop"
        show(content(unticked = listOf(item(1, longText))))

        // It is not cut short with "...": the whole text is there, wrapped over several lines.
        composeRule.onNodeWithText(longText).assertIsDisplayed()
    }

    // ---- ticking, editing, deleting ----------------------------------------------

    @Test
    fun anItem_announcesItselfAsAnUntickedOrTickedCheckbox() {
        show(content(unticked = listOf(item(1, "Milk")), done = listOf(item(2, "Eggs", done = true))))

        composeRule.onNodeWithText("Milk").assertIsOff()
        composeRule.onNodeWithText("Eggs").assertIsOn()
    }

    @Test
    fun everyItem_showsItsFirstTwoLettersInATile_butTalkBackDoesNotReadThem() {
        show(
            content(
                unticked = listOf(item(1, "cocoa snaps")),
                done = listOf(item(2, "granola", done = true)),
            ),
        )

        // The tile is hidden from the merged tree, which is what TalkBack reads...
        composeRule.onNodeWithText("CO").assertDoesNotExist()
        composeRule.onNodeWithText("GR").assertDoesNotExist()
        // ...but it is drawn, on ticked and unticked rows alike.
        composeRule.onNodeWithText("CO", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("GR", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun tappingAnItem_reportsThatItem() {
        var tapped: ShoppingItem? = null
        show(
            content(unticked = listOf(item(1, "Milk"), item(2, "Eggs"))),
            onItemClick = { tapped = it },
        )

        composeRule.onNodeWithText("Eggs").performClick()

        assertEquals(2L, tapped?.id)
    }

    @Test
    fun longPressingAnItem_reportsItForEditing_andDoesNotTickIt() {
        var longPressed: ShoppingItem? = null
        var tapped: ShoppingItem? = null
        show(
            content(unticked = listOf(item(1, "Milk"))),
            onItemClick = { tapped = it },
            onItemLongClick = { longPressed = it },
        )

        composeRule.onNodeWithText("Milk").performTouchInput { longClick() }

        assertEquals(1L, longPressed?.id)
        assertNull(tapped)
    }

    @Test
    fun theBin_hasASpokenLabelNamingTheItem_andDoesNotTickIt() {
        var deleted: ShoppingItem? = null
        var tapped: ShoppingItem? = null
        show(
            content(done = listOf(item(1, "Milk", done = true), item(2, "Eggs", done = true))),
            onItemClick = { tapped = it },
            onItemDeleteClick = { deleted = it },
        )

        composeRule.onNodeWithContentDescription("Delete Eggs").assertHasClickAction().performClick()

        assertEquals(2L, deleted?.id)
        assertNull(tapped)
    }

    @Test
    fun onlyTickedItems_haveABin() {
        show(content(unticked = listOf(item(1, "Milk")), done = listOf(item(2, "Eggs", done = true))))

        composeRule.onNodeWithContentDescription("Delete Eggs").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete Milk").assertDoesNotExist()
    }

    // ---- the add button and the panel --------------------------------------------

    @Test
    fun plusButton_hasASpokenLabel_andReportsTaps() {
        var taps = 0
        show(content(), onAddClick = { taps++ })

        composeRule.onNodeWithContentDescription("Add item").assertHasClickAction().performClick()

        assertEquals(1, taps)
    }

    @Test
    fun whileThePanelIsOpen_thePlusButtonIsHidden() {
        show(content(panel = ItemPanel.Add))

        composeRule.onNodeWithContentDescription("Add item").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Close").assertIsDisplayed()
    }

    @Test
    fun panel_showsItsMessages() {
        show(content(panel = ItemPanel.Add, message = PanelMessage.AlreadyOnList))
        composeRule.onNodeWithText("Already on your list").assertIsDisplayed()
    }

    @Test
    fun panel_showsTheMovedBackMessage() {
        show(content(panel = ItemPanel.Add, message = PanelMessage.MovedBack))
        composeRule.onNodeWithText("Already on your list, moved back").assertIsDisplayed()
    }

    @Test
    fun editPanel_isFilledWithTheItemText_andOffersSave() {
        show(content(unticked = listOf(item(1, "Milk")), panel = ItemPanel.Edit(1, "Milk")))

        composeRule.onNodeWithText("Save").assertIsDisplayed()
        composeRule.onNodeWithText("Edit item").assertIsDisplayed()
    }

    // ---- the menu and the questions ----------------------------------------------

    @Test
    fun threeDotMenu_offersEditAndDelete() {
        show(content())

        composeRule.onNodeWithContentDescription("More options").performClick()

        composeRule.onNodeWithText("Edit list").assertIsDisplayed()
        composeRule.onNodeWithText("Delete list").assertIsDisplayed()
    }

    @Test
    fun editBox_highlightsTheListsCurrentIcon() {
        // A shopping cart emoji, written as an escape so the file does not depend on its encoding.
        val cart = "\uD83D\uDED2"
        show(content(listEmoji = cart, dialog = ListDialog.Rename()))

        composeRule.onNode(hasText(cart) and isSelectable()).assertIsSelected()
        composeRule.onNodeWithText("Save").assertIsDisplayed()
    }

    @Test
    fun editBox_withNoIcon_hasNothingSelected() {
        show(content(listEmoji = null, dialog = ListDialog.Rename()))

        composeRule.onAllNodes(isSelectable() and isSelected()).assertCountEquals(0)
    }

    @Test
    fun editBox_showsAnIconThatIsNotAPreset_soItCanBeCleared() {
        // A tent emoji: not one of the presets.
        val tent = "\u26FA"
        show(content(listEmoji = tent, dialog = ListDialog.Rename()))

        composeRule.onNode(hasText(tent) and isSelectable()).assertIsSelected()
    }

    @Test
    fun deleteListQuestion_namesTheListAndCountsItsItems() {
        show(
            content(
                unticked = listOf(item(1, "Milk"), item(2, "Eggs")),
                done = listOf(item(3, "Bread", done = true)),
                dialog = ListDialog.DeleteList,
            ),
        )

        composeRule.onNodeWithText("Delete 'Weekly shop' and its 3 items?").assertIsDisplayed()
    }

    @Test
    fun deleteListQuestion_saysItemForExactlyOne_andNothingForAnEmptyList() {
        show(content(unticked = listOf(item(1, "Milk")), dialog = ListDialog.DeleteList))
        composeRule.onNodeWithText("Delete 'Weekly shop' and its 1 item?").assertIsDisplayed()
    }

    @Test
    fun deleteListQuestion_forAnEmptyList_doesNotMentionItems() {
        show(content(dialog = ListDialog.DeleteList))
        composeRule.onNodeWithText("Delete 'Weekly shop'?").assertIsDisplayed()
    }

    @Test
    fun deleteItemQuestion_namesTheItem() {
        show(
            content(
                unticked = listOf(item(1, "Milk")),
                dialog = ListDialog.DeleteItem(itemId = 1, text = "Milk"),
            ),
        )

        composeRule.onNodeWithText("Delete 'Milk'?").assertIsDisplayed()
    }

    @Test
    fun clearDoneQuestion_countsTheDoneItems() {
        show(
            content(
                done = listOf(item(2, "Eggs", done = true), item(3, "Bread", done = true)),
                dialog = ListDialog.ClearDone,
            ),
        )

        composeRule.onNodeWithText("Remove 2 done items?").assertIsDisplayed()
    }
}
