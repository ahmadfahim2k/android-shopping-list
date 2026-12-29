# Shopping List

A small native Android app for keeping shopping lists on your phone. It works completely offline: no account, no sign-in, no internet connection needed. Your lists are stored on the phone.

**Why I built it:** I use a supermarket app's built-in shopping list a lot. After an update it changed in ways I did not like, it needed an internet connection, and the list took 2-3 taps to reach, which was a hassle when I was switching to the app's coupons. So I made my own: it opens straight to your lists, works offline, and is quick to use. The layout is inspired by that app, so it may feel familiar.

It is deliberately small, so that every part of it is something I can explain.

| | Home | A list | Adding an item |
|---|------|--------|----------------|
| Light | ![Home screen with five lists, some with icons](docs/screenshots/home.jpg) | ![A list with a Done section](docs/screenshots/list.jpg) | ![The add panel above the keyboard](docs/screenshots/add-panel.jpg) |
| Dark | ![Home screen in dark mode](docs/screenshots/home-dark.jpg) | ![A list in dark mode](docs/screenshots/list-dark.jpg) | ![The add panel in dark mode](docs/screenshots/add-panel-dark.jpg) |

## How to use

**Your lists.** Open the app to see all your lists, newest first, each showing how many items are left to buy. Tap **+** to create a list: give it a name and, if you like, choose an icon from the ready-made emoji. Lists without an icon show the first two letters of their name. Tap a list to open it.

**Adding and ticking items.** Tap **+** to add items. The panel stays open, so you can add several in a row. Tap an item to tick it and it moves down to the "Done" section. Tap it again to put it back where it was. "Clear done" removes all ticked items at once.

**Editing and deleting.** Long-press an item to edit it. Ticked items have a bin button to delete them. The three-dot menu lets you edit a list's name and icon, or delete the list.

List names must be unique and up to 50 characters. The app follows your phone's light or dark setting.

## Download

The signed APK (about 1.4 MB) is on the [Releases page](https://github.com/ahmadfahim2k/android-shopping-list/releases/latest). Open it on an Android 8.0 or newer phone and allow installs from the app you opened it with. It is not from the Play Store, so Play Protect may ask you to confirm.

## Technologies used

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

The code has two layers: a data layer (Room database and a repository that holds the app's rules) and a UI layer (a ViewModel per screen feeding Compose screens). Exact library versions are in `gradle/libs.versions.toml`.

The release build, with code and resource shrinking turned on, is about 1.4 MB.

## Tests

| Kind | Count | Runs |
|------|-------|------|
| Unit tests | 102 | On every push (GitHub Actions) and locally |
| Instrumented tests | 50 | On a physical Android 16 phone |

- Unit tests use the real repository over in-memory fake DAOs, with no mocking libraries.
- Instrumented tests cover the DAOs on real SQLite, Compose UI tests of both screens, and one end-to-end flow.
- GitHub Actions also builds the app and runs lint on every push.
- Upgrading from the first database version was verified by installing the new version over existing data.

## Accessibility

- Items are announced by TalkBack as checkboxes with their ticked state, and the decorative letter tile is hidden so it is not read twice.
- The bin button is announced with the item name ("Delete Milk"), and the "Done (n)" header is a heading.
- Touch targets are at least 48dp, and the icon choices are announced as a group of radio buttons.
- The text colour of ticked items was checked for contrast with Google's Accessibility Scanner.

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

## Project structure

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

## Future work

- **Reorder items by dragging.**
- **Optional wallpaper-based colours** (Android's dynamic colour).

## Licence

MIT. See the [LICENSE](LICENSE) file.
