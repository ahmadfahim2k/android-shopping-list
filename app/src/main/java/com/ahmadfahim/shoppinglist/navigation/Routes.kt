package com.ahmadfahim.shoppinglist.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * Each screen is identified by a key. The keys are plain data, and @Serializable lets the
 * back stack be saved and restored if Android kills the app in the background.
 */
@Serializable
data object Home : NavKey

/** Only the id travels in the key. The screen loads the list itself from the repository. */
@Serializable
data class ListDetail(val listId: Long) : NavKey
