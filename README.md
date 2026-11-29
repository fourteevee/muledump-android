# Muledump for Android

A native Android app (Kotlin, Jetpack Compose, Material 3) for [Muledump (Exalt update)](https://github.com/fourteevee/muledump): your RotMG accounts' characters, vaults and storages, item totals and ST set collection, built for phones, tablets and foldables.

It uses Muledump's game data (item table, sprite sheets, enchantments, ST sets) and talks to RotMG's servers directly, the same requests Muledump makes. No browser or CORS extension is involved.

**Download:** get the APK from the [Releases page](../../releases) and open it on your phone (allow installs from your browser or file manager when asked). Android 8.0 or later.

## Features

- **Accounts:** add, edit, reorder, disable and delete accounts. Reload one account or all of them; the last loaded data is cached, so accounts show instantly and offline.
- **Account view:** account fame, gold and character slots, then every character with equipment, enchantments, quickslots, inventory, backpack and extender, stats with maxed stats highlighted (`8/8`). Below that: vault, gift chest, temporary gifts, potion storage, material storage and pets.
- **Items:** tier labels (T13, UT, ST), enchantment rarity as a colored border with one pip per enchantment. Tap an item for its type, tier, soulbound, fame bonus, feed power, each enchantment with its icon and description, and how many you own, broken down by location and account.
- **Totals:** every owned item with counts, search, category filters (weapons, abilities, armor, rings, UT, ST, consumables), and a choice of which locations to count and whether to include seasonal characters.
- **Views:** a hub of special views:
  - **ST sets:** set completion across your accounts, pieces in weapon, ability, armor, ring order, with filters (complete, in progress, missing one, none owned, legacy sets, class).
  - **UT collection:** every UT weapon, ability, armor and ring in the game, owned or missing, grouped by slot with per-slot counts and search. Variants sharing a name count once.
  - **Characters:** every character across accounts, sortable by fame, stats maxed, potions needed, level or class, with the potions each one still needs and a total per stat.
  - **Gifts & storage:** gift chests, temporary gifts, potion and material storage, combined or per account.

### Foldables and large screens

- **Phone or cover screen:** bottom navigation bar, one pane at a time.
- **Unfolded or tablet:** navigation rail; accounts show as list and detail side by side, and Totals and the views get a filter column.
- **Book posture** (half-open, vertical fold): the account list and the account sit on either side of the hinge; Totals and the views put filters on the left half and items on the right. Item details open on the right half. Nothing is drawn across the hinge.
- **Tabletop posture** (half-open, horizontal fold): items above the fold, search and filters below it on the "keyboard" half; item details open above the fold.
- Folding, unfolding and rotating keep the app's state (`configChanges`), and it runs in split screen, freeform windows and on the cover display.
- Edge-to-edge, with system bar, cutout and keyboard insets, and predictive back.

## Privacy

- Passwords are encrypted with AES-GCM using a key in the Android Keystore that never leaves the device. Emails and the cached account data are in app-private storage.
- App data is excluded from Android cloud backup and device-to-device transfer (`allowBackup="false"` and `data_extraction_rules.xml`).
- The app only contacts `https://www.realmofthemadgod.com` (cleartext traffic is disabled).
- The build copies only Muledump's generated data files (`constants.js`, `stsets.js`, `renders.png`, `enchantments.png`), never `accounts.js`.

## Building

Requirements: JDK 17, the Android SDK (platform 35, build-tools 35) and a checkout of the Muledump web app for its data files.

1. Clone [Muledump (Exalt update)](https://github.com/fourteevee/muledump) next to this project as `../muledump`, or set `muledump.webDir` in `gradle.properties`.
2. Point the build at your Android SDK, either with `ANDROID_HOME` or a `local.properties` file containing `sdk.dir=/path/to/Android/Sdk`.
3. Build a debug APK with the included Gradle wrapper:

```bash
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Install it on a device with USB debugging on:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The `syncMuledumpData` task copies Muledump's data into the APK's assets at build time and cuts `renders.png` into 400 px strips, so a sprite loads without decoding the whole 18,000 px sheet. Rebuild after updating Muledump's data.

## How it fits together

| Piece | What it does |
|---|---|
| `data/GameData.kt` | Parses Muledump's `constants.js` (items, classes, enchantments) and `stsets.js` |
| `data/Sprites.kt` | Item sprites from the sheet strips, and enchantment icons, with LRU caches |
| `data/RealmApi.kt` | `account/verify` then `char/list` (with `muleDump=true` for vault and storages) |
| `data/CharListParser.kt` | The char/list XML: characters, vault, gifts, storages, pets, and enchantments decoded from `ItemData` |
| `data/AccountStore.kt` | Saved accounts with Keystore-encrypted passwords, and the response cache |
| `data/Totals.kt` | Item totals by location and account, and ST set progress |
| `ui/MuledumpViewModel.kt` | App state, loading and refreshing accounts (two at a time) |
| `ui/Fold.kt` | Hinge-aware two-pane layout and overlay for book and tabletop postures |
| `ui/AccountsScreen.kt` | Accounts as a Material 3 adaptive list/detail layout |
| `data/Collections.kt` | UT collection, potions needed per character, storage stacks |
| `ui/TotalsScreen.kt`, `ui/SettingsScreen.kt` | The Totals and Settings tabs |
| `ui/ViewsScreen.kt` | The Views hub; `StSetsScreen.kt`, `UtCollectionScreen.kt`, `CharactersScreen.kt`, `StorageScreen.kt` are its views |
| `ui/Items.kt`, `ui/ItemDetail.kt` | Item slots and the item details panel |

## License

To the extent possible under law, fourteevee has waived all copyright and related rights to this project under [CC0 1.0 Universal](https://creativecommons.org/publicdomain/zero/1.0/); see [LICENSE](LICENSE). Use it for anything, no credit needed.

The game data and sprites built into the APK come from [Muledump](https://github.com/fourteevee/muledump) (BSD 3-Clause) and Realm of the Mad God, and stay under their own terms. Realm of the Mad God is a trademark of its owners; this project is not affiliated with them.
