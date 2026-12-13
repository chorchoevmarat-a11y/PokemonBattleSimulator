# Pokémon — Classic 2D Android Battle Simulator

A native Android 3-on-3 Pokémon battle simulator with a classic 2D GBA/DS-style diagonal battle stage, front/back pixel sprites, attack lunge/shake animations, and retro RPG dialogue UI built in **Kotlin + Jetpack Compose** for the Android Development final project (demo on 14.12).

## Track & Why

- **Track:** Native Android (Kotlin + Jetpack Compose, zero XML layouts)
- **Why:** Matches the official Android Jetpack stack (`ViewModel`, `StateFlow`, `Navigation Compose`, `Room`, `DataStore`, `Hilt`, `WorkManager`) and supports declarative Compose animations (`animateFloatAsState`, `Animatable`, `AnimatedVisibility`) for classic 2D battle scenes.

## API Used

- [PokéAPI v2](https://pokeapi.co/api/v2/) — public GET-only REST API (no API key required), supplying stats, types, front sprites, and back sprites.

## Setup Steps

1. Open `PokemonBattleSimulator/` in **Android Studio Ladybug (2024.2+)** with JDK 17.
2. Let Gradle sync download dependencies from Maven Central / Google.
3. Run on an Android emulator or device (API 26+; API 33+ recommended to test the notification permission prompt).
4. Run unit tests: `./gradlew test`
5. Run static analysis: `./gradlew lint`

## Screenshots

| Light Mode | Dark Mode |
| :---: | :---: |
| <img src="docs/screenshots/light-pokedex.png" width="300" alt="Pokédex in light mode"> | <img src="docs/screenshots/dark-pokedex.png" width="300" alt="Pokédex in dark mode"> |
| <img src="docs/screenshots/light-battle.png" width="300" alt="Battle screen in light mode"> | <img src="docs/screenshots/dark-battle.png" width="300" alt="Battle screen in dark mode"> |

## Core Requirements Mapping

| # | Area | File(s) |
| :--- | :--- | :--- |
| 1 | 4+ Screens (list, detail, form, 2D battle) | `ui/pokedex/PokedexScreen.kt`, `ui/detail/PokemonDetailScreen.kt`, `ui/team/TeamsScreen.kt`, `ui/team/TeamEditorScreen.kt`, `ui/battle/BattleScreen.kt`, `ui/settings/SettingsScreen.kt` |
| 2 | Lazy list & cached pixel sprites | `ui/pokedex/PokedexScreen.kt`, `ui/components/UiState.kt` |
| 3 | Material 3 Light & Dark retro theme | `ui/theme/Theme.kt` |
| 4–5 | Animation & Accessibility | `ui/battle/BattleScreen.kt`, `ui/detail/PokemonDetailScreen.kt`, `ui/components/UiState.kt` |
| 6 | Lifecycle | `ui/battle/BattleScreen.kt`, `ui/team/TeamEditorScreen.kt` |
| 7 | State holder (`ViewModel` + `StateFlow`) | `ui/pokedex/PokedexViewModel.kt`, `ui/team/TeamsViewModel.kt`, `ui/battle/BattleViewModel.kt`, `domain/BattleEngine.kt` |
| 8 | Navigation Compose + argument routes | `ui/navigation/PokemonNavHost.kt` |
| 9 | Async UI (`Loading`/`Error`/`Empty`/`Data`) | `ui/components/UiState.kt`, `ui/pokedex/PokedexScreen.kt` |
| 10 | REST API (`Retrofit` + `kotlinx.serialization`) | `data/remote/PokeApiService.kt`, `data/remote/dto/PokeApiDtos.kt` |
| 11 | Repository & Hilt DI | `data/repository/Repositories.kt`, `di/AppModules.kt` |
| 12 | Room (4 tables), DataStore & Offline Mode | `data/local/PokemonDatabase.kt`, `data/local/dao/Daos.kt`, `data/local/UserPreferencesStore.kt` |
| 13 | WorkManager & Android 13+ Notifications | `worker/DailyRivalSyncWorker.kt`, `worker/NotificationHelper.kt`, `ui/settings/SettingsScreen.kt` |
