package com.example.pokemonbattle.domain

import com.example.pokemonbattle.domain.model.BattleCombatant
import com.example.pokemonbattle.domain.model.BattleState
import com.example.pokemonbattle.domain.model.Difficulty
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonMove
import kotlin.random.Random

/** What the opposing trainer spends its turn on. */
sealed interface TrainerAction {
    data class Attack(val move: PokemonMove) : TrainerAction
    data object Heal : TrainerAction
    data class Switch(val index: Int) : TrainerAction
}

/** Decides what the opposing trainer does on its turn. */
object TrainerAi {

    /** Below this share of HP a Hard trainer uses its one potion. */
    private const val HEAL_BELOW = 0.3f

    fun pickAction(state: BattleState, random: Random): TrainerAction {
        val move = pickMove(state, random)
        // Only Hard trainers heal or switch, and never when they can knock you out right now.
        if (state.trainer.difficulty != Difficulty.HARD ||
            expectedDamage(state, move) >= state.activePlayer.currentHp
        ) {
            return TrainerAction.Attack(move)
        }
        if (state.trainerHealsLeft > 0 && state.activeTrainer.hpFraction < HEAL_BELOW) {
            return TrainerAction.Heal
        }
        if (state.trainerSwitchesLeft > 0 && isBadMatchup(state)) {
            val better = bestMatchup(state.trainerSquad, state.activePlayer.pokemon, state.trainerActiveIndex)
            if (better != null && threatTo(state.trainerSquad[better].pokemon, state.activePlayer.pokemon) < 2.0) {
                return TrainerAction.Switch(better)
            }
        }
        return TrainerAction.Attack(move)
    }

    /** The healthy squad member that the player's types hurt least, ignoring `except`. */
    fun bestMatchup(squad: List<BattleCombatant>, player: Pokemon, except: Int? = null): Int? =
        squad.indices
            .filter { it != except && !squad[it].isFainted }
            .minByOrNull { threatTo(squad[it].pokemon, player) }

    private fun threatTo(target: Pokemon, attacker: Pokemon): Double =
        listOfNotNull(attacker.primaryType, attacker.secondaryType)
            .maxOf { BattleEngine.typeMultiplier(it, target) }

    /** The player's type is super effective and nothing the trainer has is. */
    private fun isBadMatchup(state: BattleState): Boolean {
        val own = state.activeTrainer.pokemon
        val player = state.activePlayer.pokemon
        return threatTo(own, player) >= 2.0 &&
            own.moves.all { BattleEngine.typeMultiplier(it.type, player) <= 1.0 }
    }

    fun pickMove(state: BattleState, random: Random): PokemonMove {
        val moves = state.activeTrainer.pokemon.moves
        return when (state.trainer.difficulty) {
            // Easy: no thought at all.
            Difficulty.EASY -> moves.random(random)
            Difficulty.NORMAL, Difficulty.HARD -> bestScoredMove(state, random)
        }
    }

    /**
     * Scores every move like the classic games do: start at 100, adjust, take the highest.
     * Equal scores are picked at random.
     */
    private fun bestScoredMove(state: BattleState, random: Random): PokemonMove {
        val moves = state.activeTrainer.pokemon.moves
        val damage = moves.associateWith { expectedDamage(state, it) }
        val strongest = damage.values.maxOrNull() ?: 0
        val scores = moves.associateWith { move ->
            val dealt = damage.getValue(move)
            var score = 100
            if (dealt == 0) score -= 10
            if (dealt >= state.activePlayer.currentHp) score += 4
            if (dealt < strongest) score -= 1
            score
        }
        val top = scores.values.maxOrNull()
        return moves.filter { scores[it] == top }.random(random)
    }

    fun expectedDamage(state: BattleState, move: PokemonMove): Int =
        BattleEngine.calculateDamage(
            attacker = state.activeTrainer.pokemon,
            defender = state.activePlayer.pokemon,
            move = move,
            defenseBoost = state.playerDefenseBoost
        ).first
}
