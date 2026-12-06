package com.example.pokemonbattle

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.ui.components.UiState
import com.example.pokemonbattle.ui.pokedex.PokedexData
import com.example.pokemonbattle.ui.pokedex.PokedexScreen
import com.example.pokemonbattle.ui.team.TeamEditorScreen
import com.example.pokemonbattle.ui.theme.PokemonTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PokemonComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun pokedexScreenShowsErrorAndInvokesRetry() {
        var retried = false
        composeRule.setContent {
            PokemonTheme {
                PokedexScreen(
                    state = UiState.Error("Offline error"),
                    onTypeSelected = {},
                    onRefresh = { retried = true },
                    onPokemonClick = {}
                )
            }
        }
        composeRule.onNodeWithText("Offline error").assertIsDisplayed()
        composeRule.onNodeWithText("Retry").performClick()
        assertTrue(retried)
    }

    @Test
    fun pokedexScreenDisplaysPokemonCardAndHandlesClick() {
        var clickedId = -1
        val sample = listOf(Pokemon(25, "Pikachu", "electric", 35, 55, 40, 90, ""))
        composeRule.setContent {
            PokemonTheme {
                PokedexScreen(
                    state = UiState.Success(PokedexData(sample, null, listOf("electric"), false)),
                    onTypeSelected = {},
                    onRefresh = {},
                    onPokemonClick = { clickedId = it }
                )
            }
        }
        composeRule.onNodeWithText("Pikachu").assertIsDisplayed().performClick()
        assertEquals(25, clickedId)
    }

    @Test
    fun teamEditorSubmitsNameAndSelectedPokemon() {
        var savedName = ""
        var savedIds = emptyList<Int>()
        val sample = listOf(
            Pokemon(1, "Bulbasaur", "grass", 45, 49, 49, 45, ""),
            Pokemon(4, "Charmander", "fire", 39, 52, 43, 65, ""),
            Pokemon(7, "Squirtle", "water", 44, 48, 65, 43, "")
        )
        composeRule.setContent {
            PokemonTheme {
                TeamEditorScreen(
                    availablePokemon = sample,
                    validationError = null,
                    onBack = {},
                    onSave = { name, _, ids ->
                        savedName = name
                        savedIds = ids
                    }
                )
            }
        }
        composeRule.onNodeWithText("Team Name").performTextInput("Starter Trio")
        composeRule.onNodeWithText("Bulbasaur (grass)").performClick()
        composeRule.onNodeWithText("Charmander (fire)").performClick()
        composeRule.onNodeWithText("Squirtle (water)").performClick()
        composeRule.onNodeWithText("Save Team").performClick()

        assertEquals("Starter Trio", savedName)
        assertEquals(listOf(1, 4, 7), savedIds)
    }
}
