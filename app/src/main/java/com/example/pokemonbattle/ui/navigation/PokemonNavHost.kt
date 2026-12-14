package com.example.pokemonbattle.ui.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CatchingPokemon
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pokemonbattle.ui.battle.BattleScreen
import com.example.pokemonbattle.ui.detail.PokemonDetailScreen
import com.example.pokemonbattle.ui.pokedex.PokedexRoute
import com.example.pokemonbattle.domain.model.CUSTOM_TRAINER_ID
import com.example.pokemonbattle.ui.team.OpponentPickerScreen
import com.example.pokemonbattle.ui.settings.SettingsScreen
import com.example.pokemonbattle.ui.team.TeamEditorRoute
import com.example.pokemonbattle.ui.team.TeamsScreen

private enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    POKEDEX("pokedex", "Pokédex", Icons.Default.CatchingPokemon),
    TEAMS("teams", "Battle", Icons.Default.Groups),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun PokemonNavHost() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        // Each screen's own Scaffold already applies the system-bar insets; applying them here too
        // doubled the gap above every top bar.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (BottomTab.entries.any { it.route == currentRoute }) {
                NavigationBar {
                    BottomTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.POKEDEX.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomTab.POKEDEX.route) {
                PokedexRoute(onPokemonClick = { id -> navController.navigate("pokemon/$id") })
            }
            composable(BottomTab.TEAMS.route) {
                TeamsScreen(
                    onCreateTeam = { navController.navigate("team/edit?teamId=-1") },
                    onEditTeam = { id -> navController.navigate("team/edit?teamId=$id") },
                    onStartBattle = { teamId, trainerId -> navController.navigate("battle/$teamId/$trainerId") },
                    onCustomBattle = { teamId -> navController.navigate("opponent/$teamId") }
                )
            }
            composable(BottomTab.SETTINGS.route) {
                SettingsScreen()
            }
            composable(
                route = "pokemon/{pokemonId}",
                arguments = listOf(navArgument("pokemonId") { type = NavType.IntType })
            ) {
                PokemonDetailScreen(
                    onBack = { navController.popBackStack() },
                    onPokemonClick = { nextId -> navController.navigate("pokemon/$nextId") }
                )
            }
            composable(
                route = "team/edit?teamId={teamId}",
                arguments = listOf(navArgument("teamId") { type = NavType.LongType; defaultValue = -1L })
            ) { entry ->
                val rawId = entry.arguments?.getLong("teamId") ?: -1L
                TeamEditorRoute(
                    teamId = rawId.takeIf { it > 0L },
                    onDone = { navController.popBackStack() }
                )
            }
            composable(
                route = "opponent/{teamId}",
                arguments = listOf(navArgument("teamId") { type = NavType.LongType })
            ) { entry ->
                val teamId = entry.arguments?.getLong("teamId") ?: -1L
                OpponentPickerScreen(
                    onBack = { navController.popBackStack() },
                    onStart = { ids ->
                        val opponents = ids.joinToString(",")
                        navController.navigate("battle/$teamId/$CUSTOM_TRAINER_ID?opponents=$opponents")
                    }
                )
            }
            composable(
                route = "battle/{teamId}/{trainerId}?opponents={opponents}",
                arguments = listOf(
                    navArgument("teamId") { type = NavType.LongType },
                    navArgument("trainerId") { type = NavType.IntType },
                    navArgument("opponents") { type = NavType.StringType; defaultValue = "" }
                )
            ) {
                BattleScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
