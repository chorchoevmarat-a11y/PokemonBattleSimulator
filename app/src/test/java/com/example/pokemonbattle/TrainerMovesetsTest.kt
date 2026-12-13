package com.example.pokemonbattle

import com.example.pokemonbattle.domain.BattleEngine
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.Trainer
import org.junit.Assert.assertEquals
import org.junit.Test

class TrainerMovesetsTest {

    private val miltank = Pokemon(241, "Miltank", "normal", 95, 80, 105, 100, spriteUrl = "")

    @Test
    fun ladderTrainerUsesTheGameMovesetButThePlayerDoesNot() {
        val whitney = Trainer(2, "Whitney", "Gym Leader", "normal", listOf(241), false)

        val state = BattleEngine.createInitialState(whitney, listOf(miltank), listOf(miltank))

        assertEquals(listOf("Rollout", "Stomp"), state.activeTrainer.pokemon.moves.map { it.name })
        assertEquals(miltank.moves, state.activePlayer.pokemon.moves)
    }
}
