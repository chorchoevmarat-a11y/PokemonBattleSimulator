package com.example.pokemonbattle

import com.example.pokemonbattle.domain.BattleEngine
import com.example.pokemonbattle.domain.TrainerAction
import com.example.pokemonbattle.domain.TrainerAi
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.domain.model.Trainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TrainerAiTest {

    private val tackle = PokemonMove("Tackle", "normal", 40)
    private val spark = PokemonMove("Spark", "electric", 65)

    private val squirtle = Pokemon(7, "Squirtle", "water", 44, 48, 65, 43, spriteUrl = "")
    private val pikachu = Pokemon(25, "Pikachu", "electric", 35, 55, 40, 90, spriteUrl = "", moves = listOf(tackle, spark))

    // Trainer ids decide the level: 1 is Easy, 2 is Normal, 4 is Hard.
    private fun trainer(id: Int) = Trainer(id, "Rival", "Trainer", "normal", emptyList(), false)

    private val bulbasaur = Pokemon(1, "Bulbasaur", "grass", 45, 49, 49, 45, spriteUrl = "")
    private val charmander = Pokemon(4, "Charmander", "fire", 39, 52, 43, 65, spriteUrl = "")

    @Test
    fun hardTrainerHealsOnceWhenLow() {
        val start = BattleEngine.createInitialState(trainer(4), listOf(squirtle), listOf(pikachu))
        val low = start.copy(trainerSquad = listOf(start.trainerSquad[0].copy(currentHp = 5)))

        assertEquals(TrainerAction.Heal, TrainerAi.pickAction(low, Random(1)))
        assertTrue(TrainerAi.pickAction(low.copy(trainerHealsLeft = 0), Random(1)) is TrainerAction.Attack)
    }

    @Test
    fun hardTrainerSwitchesOutOfABadMatchup() {
        val state = BattleEngine.createInitialState(trainer(4), listOf(charmander), listOf(bulbasaur, squirtle))

        assertEquals(TrainerAction.Switch(1), TrainerAi.pickAction(state, Random(1)))
    }

    @Test
    fun normalTrainerPicksTheMostDamagingMove() {
        val state = BattleEngine.createInitialState(trainer(2), listOf(squirtle), listOf(pikachu))

        repeat(20) { seed -> assertEquals(spark, TrainerAi.pickMove(state, Random(seed))) }
    }
}
