# Shopping List

A small native Android app for keeping shopping lists on your phone. It works completely offline: no account, no sign-in, no internet connection needed.

I built it as a portfolio project to learn native Android development properly (Kotlin, Jetpack Compose, Room), coming from three years of React front-end work. It is deliberately small, so that every part of it is something I can explain.

**Status:** version 1.0, in development. It is not published on Google Play.

| | Home | A list | Adding an item |
|---|------|--------|----------------|
| Light | ![Home screen with five lists, some with icons](docs/screenshots/home.jpg) | ![A list with a Done section](docs/screenshots/list.jpg) | ![The add panel above the keyboard](docs/screenshots/add-panel.jpg) |
| Dark | ![Home screen in dark mode](docs/screenshots/home-dark.jpg) | ![A list in dark mode](docs/screenshots/list-dark.jpg) | ![The add panel in dark mode](docs/screenshots/add-panel-dark.jpg) |

## What it does

**Home screen**
- Shows all your lists, newest first. Each row has a square tile on the left, the list name, and either "N to buy", "All done" or "No items".
- The tile shows the list's icon if you chose one, and otherwise the first two letters of its name in capitals.
- Tap a list to open it. The + button creates a new list and opens it straight away.
- List names must not be blank and must not repeat an existing name (capital letters and spaces at the ends are ignored). Names are limited to 50 characters.
- Long names show on one line with "…".

**List screen**
- Every item has a square tile with the first two letters of its text, so you can find an item at a glance.
- Tap an item to tick it. It moves below a line headed "Done (n)", which has a "Clear done" button, and its tile and text turn grey (the text is also struck through). Tap it again to untick it, and it goes back to where it was.
- The + button opens an input panel above the keyboard. It stays open after each add, so you can add several items in a row. New items go to the top of the unticked section.
- Long-press an item to edit it. Only ticked items have a bin button, with a confirmation. To delete an unticked item, tick it first.
- Blank items and duplicates are refused. Adding something that matches a ticked item moves it back to the unticked section and says so.
- The three-dot menu has "Edit list" and "Delete list". Deleting asks first, and names the list and how many items go with it.
- Light and dark mode follow the phone's setting.

**Choosing an icon for a list**
- "Add list" and "Edit list" show the name field and an optional icon, chosen from 24 ready-made emoji (food, household, parties, and so on). It works like a set of radio buttons: tap one to choose it, tap it again to clear it.
- You cannot type your own emoji. I chose a fixed set to keep the box simple, and to avoid adding a library for a full emoji picker.

## Tech

| Area | Choice |
|------|--------|
| Language and UI | Kotlin, Jetpack Compose, Material 3 |
| Navigation | Navigation 3, a single activity |
| Storage | Room (SQLite) |
| Async and state | Coroutines, Flow, StateFlow |
| Dependency injection | Written by hand (`AppContainer`), no framework |
| Build | Gradle with a version catalog, KSP for Room |
| CI | GitHub Actions |
| Minimum / target Android | 8.0 (API 26) / API 37 |

Exact library versions are in `gradle/libs.versions.toml`.

## How it is built

The code is in two layers.

**Data layer (`data/`)**: Room entities and DAOs, and a repository that is the only place where the app's rules live (no blank or duplicate names, moving a ticked duplicate back, the 50 character limit, keeping a list's icon to a single symbol). The repository does not throw exceptions for expected problems. It returns small result types (for example `AddItemResult`), so the screen has to handle every outcome and the compiler checks that it does.

**UI layer (`ui/`)**: each screen has a ViewModel that exposes one `StateFlow` of UI state, and a stateless Composable that draws that state and reports taps through callbacks. Keeping the screens stateless means they can be tested by handing them a state written by hand.

Decisions worth explaining:

- **Business rules in the repository, not the ViewModels.** Both screens share the rules, and the repository can be tested without any Android code. A `Mutex` makes "check for a duplicate, then write" one step, so two quick taps cannot create a duplicate.
- **Result types instead of exceptions** for things that are expected to happen (a user typing a duplicate is not an error in the program).
- **Manual dependency injection.** With two screens and one repository, a framework would add more to explain than it saves. `AppContainer` builds the database and repository once, and takes the database as a parameter so the end-to-end test can use an in-memory one. Hilt is an option later, once the rest is solid.
- **One-off events as state.** For events such as "open this list" or "scroll to top", the ViewModel puts the event in its state and the screen reports back when it has handled it. That way the event is part of the state that survives rotation, rather than something that can be missed or fired twice.
- **A fixed colour palette** (Material 3 baseline) rather than dynamic colour from the wallpaper, so the app looks the same on every phone and the contrast could be checked.
- **Time is injected** (`java.time.Clock`) so tests do not depend on the real clock.
- **A database migration with Room's auto-migration.** Adding the optional icon changed the list table (database version 1 to 2). Room generates the migration from the exported schema files in `app/schemas/`, which are committed. The column is nullable, so existing lists simply have no icon.

## Tests

| Kind | Count | Where it runs |
|------|-------|---------------|
| Unit tests | 102 | On every push, in GitHub Actions (and locally) |
| Instrumented tests | 50 | Manually, on a real phone |

**Unit tests** cover the repository (36 tests), both ViewModels (14 for Home, 37 for List), and two small helpers that decide what a tile shows (15). They use the real repository on top of in-memory fake DAOs, so the rules are tested for real. There are no mocking libraries.

**Instrumented tests** run on a device and cover:
- the DAOs on real SQLite (9)
- Compose UI tests of both screens (14 for Home, 26 for List)
- one end-to-end test that creates a list, adds and ticks an item, using an in-memory Room database (1)

**Important:**
- GitHub Actions runs the build, the unit tests and lint on every push. It does **not** run the instrumented tests. I ran those by hand on a Motorola Edge 50 Neo running Android 16, and they passed there. I have not run them on other devices or Android versions, and I have not used an emulator.
- **The database migration has no automated test.** I checked it by hand: I installed the earlier version, loaded sample lists, installed this version over it, and confirmed the lists were still there. I have not tested any other upgrade path.

## Accessibility

<!-- TODO: re-run these checks on the final version, then replace the paragraph below. -->
What I checked, by hand, on the Motorola Edge 50 Neo (Android 16): TalkBack, large font size, large display size, light and dark mode, and Google's Accessibility Scanner on the list screen. I did this on an earlier version of the screens, before the letter tiles, the icon choices and the bin being limited to ticked items, and I have not re-run it since.

What is built in:
- Items are read by TalkBack as checkboxes, with their ticked state. The letter tile on each item is hidden from TalkBack so the letters are not read out as well.
- The bin button on a ticked item is announced with the item's name ("Delete Milk").
- The "Done (n)" header is marked as a heading.
- Item rows, bin buttons and the icon choices are at least 48dp.
- The icon choices are marked as a group of radio buttons, so TalkBack says which one is chosen.
- Messages in the add panel are announced politely.
- Ticked items use the theme's secondary text colour. My first version faded them to 60% opacity, which the Scanner measured at 4.42:1 against the 4.5:1 minimum, so I changed it.

This is a manual check on one device, not a full accessibility audit, and I am not claiming compliance with any standard.

## Build and run

You need Android Studio and a phone or emulator running Android 8.0 or newer.

```
git clone https://github.com/ahmadfahim2k/android-shopping-list.git
```

Open the folder in Android Studio, let Gradle sync, and run the `app` configuration.

From the command line (the same commands CI runs):

```
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Instrumented tests need a connected device. They uninstall the app and delete its data:

```
./gradlew connectedDebugAndroidTest
```

## Project layout

```
app/src/main/java/com/ahmadfahim/shoppinglist/
  data/          Room entities, DAOs, repository (the rules live here), list icons
  navigation/    Navigation 3 routes and back stack
  ui/home/       Home screen and its ViewModel
  ui/list/       List screen and its ViewModel
  ui/common/     Shared pieces (the list name and icon dialog, the letter/icon tile)
  ui/theme/      Colours, typography, theme
  AppContainer.kt, ShoppingListApp.kt, MainActivity.kt
app/schemas/           Room's exported database schemas (used for the migration)
app/src/test/          Unit tests and fakes
app/src/androidTest/   Instrumented tests
```

## Not done (on purpose)

Version 1 is offline only and does not have: accounts, sync or backup to a server, sharing lists, categories, quantities, images, barcodes, prices, notifications, widgets, or undo. Items cannot be reordered by hand; they stay in the order they were added. Reordering by dragging is planned as a later update, because it needs a stored order in the database and a migration. These were left out to keep the scope small enough to finish and explain.

Other known limits:
- List icons come from a fixed set of 24; you cannot type your own.
- The app allows Android's standard backup of its data (`allowBackup` is on, with the default rules). I have not tested restoring from a backup.
- No Hilt: dependency injection is manual (see above).
- The colour palette is fixed; dynamic colour is switched off.
- Some older library versions from the project template are still in use.

## Licence

MIT. See the [LICENSE](LICENSE) file.
