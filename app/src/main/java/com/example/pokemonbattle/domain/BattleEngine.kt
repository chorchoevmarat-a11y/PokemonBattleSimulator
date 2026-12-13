package com.example.pokemonbattle.domain

import com.example.pokemonbattle.domain.model.BagItem
import com.example.pokemonbattle.domain.model.BattleCombatant
import com.example.pokemonbattle.domain.model.BattleFrame
import com.example.pokemonbattle.domain.model.BattleOutcome
import com.example.pokemonbattle.domain.model.BattleState
import com.example.pokemonbattle.domain.model.Difficulty
import com.example.pokemonbattle.domain.model.ItemRarity
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.domain.model.Trainer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Kotlin turn-based 3-on-3 Pokémon battle engine.
 * Handles named Pokémon moves, type multipliers (2x / 0.5x), rarity-weighted randomized Bag items,
 * switching, and automatic faint cycling.
 */
object BattleEngine {

    private data class LootEntry(
        val id: String,
        val name: String,
        val description: String,
        val rarity: ItemRarity,
        val weight: Int
    )

    private val lootTable: List<LootEntry> = listOf(
        // Common (higher probability)
        LootEntry("potion", "Potion", "Restores 25 HP", ItemRarity.COMMON, 20),
        LootEntry("super_potion", "Super Potion", "Restores 50 HP", ItemRarity.COMMON, 16),
        LootEntry("x_attack", "X Attack", "Boosts Attack by 1.5x", ItemRarity.COMMON, 12),
        // Uncommon
        LootEntry("hyper_potion", "Hyper Potion", "Restores 90 HP", ItemRarity.UNCOMMON, 11),
        LootEntry("x_defense", "X Defense", "Cuts incoming damage by 35%", ItemRarity.UNCOMMON, 10),
        LootEntry("dire_hit", "Dire Hit", "Next attack is a 1.5x Critical Hit", ItemRarity.UNCOMMON, 9),
        // Rare
        LootEntry("max_potion", "Max Potion", "Restores full HP", ItemRarity.RARE, 8),
        LootEntry("full_restore", "Full Restore", "Full HP + 1.3x Attack boost", ItemRarity.RARE, 6),
        // Ultra Rare
        LootEntry("max_revive", "Max Revive", "Revives a fainted ally at full HP", ItemRarity.ULTRA_RARE, 4)
    )

    /** The 18-type chart: attacking type to the defending types it hits for 2x, 0.5x and 0x. */
    private val superEffectiveMap: Map<String, Set<String>> = mapOf(
        "normal" to emptySet(),
        "fire" to setOf("grass", "ice", "bug", "steel"),
        "water" to setOf("fire", "ground", "rock"),
        "electric" to setOf("water", "flying"),
        "grass" to setOf("water", "ground", "rock"),
        "ice" to setOf("grass", "ground", "flying", "dragon"),
        "fighting" to setOf("normal", "ice", "rock", "dark", "steel"),
        "poison" to setOf("grass", "fairy"),
        "ground" to setOf("fire", "electric", "poison", "rock", "steel"),
        "flying" to setOf("grass", "fighting", "bug"),
        "psychic" to setOf("fighting", "poison"),
        "bug" to setOf("grass", "psychic", "dark"),
        "rock" to setOf("fire", "ice", "flying", "bug"),
        "ghost" to setOf("psychic", "ghost"),
        "dragon" to setOf("dragon"),
        "dark" to setOf("psychic", "ghost"),
        "steel" to setOf("ice", "rock", "fairy"),
        "fairy" to setOf("fighting", "dragon", "dark")
    )

    private val notVeryEffectiveMap: Map<String, Set<String>> = mapOf(
        "normal" to setOf("rock", "steel"),
        "fire" to setOf("fire", "water", "rock", "dragon"),
        "water" to setOf("water", "grass", "dragon"),
        "electric" to setOf("electric", "grass", "dragon"),
        "grass" to setOf("fire", "grass", "poison", "flying", "bug", "dragon", "steel"),
        "ice" to setOf("fire", "water", "ice", "steel"),
        "fighting" to setOf("poison", "flying", "psychic", "bug", "fairy"),
        "poison" to setOf("poison", "ground", "rock", "ghost"),
        "ground" to setOf("grass", "bug"),
        "flying" to setOf("electric", "rock", "steel"),
        "psychic" to setOf("psychic", "steel"),
        "bug" to setOf("fire", "fighting", "poison", "flying", "ghost", "steel", "fairy"),
        "rock" to setOf("fighting", "ground", "steel"),
        "ghost" to setOf("dark"),
        "dragon" to setOf("steel"),
        "dark" to setOf("fighting", "dark", "fairy"),
        "steel" to setOf("fire", "water", "electric", "steel"),
        "fairy" to setOf("fire", "poison", "steel")
    )

    private val noEffectMap: Map<String, Set<String>> = mapOf(
        "normal" to setOf("ghost"),
        "electric" to setOf("ground"),
        "fighting" to setOf("ghost"),
        "poison" to setOf("steel"),
        "ground" to setOf("flying"),
        "psychic" to setOf("dark"),
        "ghost" to setOf("normal"),
        "dragon" to setOf("fairy")
    )

    /** Real move powers (40-150) are scaled down to fit this game's HP pool. */
    private const val DAMAGE_SCALE = 0.4

    fun generateRandomBag(random: Random = Random.Default): List<BagItem> {
        val counts = linkedMapOf<String, Int>()
        // Guarantee at least 1 healing item so the player always has recovery options
        val guaranteedHeal = if (random.nextFloat() < 0.65f) "potion" else "super_potion"
        counts[guaranteedHeal] = 1

        val totalWeight = lootTable.sumOf { it.weight }
        repeat(5) {
            var roll = random.nextInt(totalWeight)
            var picked = lootTable.first()
            for (entry in lootTable) {
                roll -= entry.weight
                if (roll < 0) {
                    picked = entry
                    break
                }
            }
            counts[picked.id] = (counts[picked.id] ?: 0) + 1
        }

        val entryById = lootTable.associateBy { it.id }
        return counts.entries.mapNotNull { (id, count) ->
            val e = entryById[id] ?: return@mapNotNull null
            BagItem(e.id, e.name, e.description, count, e.rarity)
        }.sortedByDescending { it.rarity.ordinal }
    }

    fun typeMultiplier(attackType: String, defenderType: String): Double {
        val atk = attackType.lowercase()
        val def = defenderType.lowercase()
        return when {
            noEffectMap[atk]?.contains(def) == true -> 0.0
            superEffectiveMap[atk]?.contains(def) == true -> 2.0
            notVeryEffectiveMap[atk]?.contains(def) == true -> 0.5
            else -> 1.0
        }
    }

    /** A dual-type defender multiplies both matchups, giving 4x, 0.25x or 0x. */
    fun typeMultiplier(attackType: String, defender: Pokemon): Double =
        typeMultiplier(attackType, defender.primaryType) *
            (defender.secondaryType?.let { typeMultiplier(attackType, it) } ?: 1.0)

    fun calculateDamage(
        attacker: Pokemon,
        defender: Pokemon,
        move: PokemonMove,
        attackBoost: Double = 1.0,
        defenseBoost: Double = 1.0,
        isCritical: Boolean = false
    ): Pair<Int, Double> {
        val multiplier = typeMultiplier(move.type, defender)
        val critMult = if (isCritical) 1.5 else 1.0
        val statRatio = (attacker.attack * attackBoost) / max(20.0, defender.defense * defenseBoost)
        val damage = if (multiplier == 0.0) {
            0
        } else {
            max(5, (move.power * DAMAGE_SCALE * statRatio * multiplier * critMult).roundToInt())
        }
        return damage to multiplier
    }

    fun createInitialState(
        trainer: Trainer,
        playerTeam: List<Pokemon>,
        trainerTeam: List<Pokemon>,
        bagItems: List<BagItem> = generateRandomBag()
    ): BattleState {
        val playerCombatants = playerTeam.take(3).map { p ->
            val maxHp = max(60, p.hp * 2)
            BattleCombatant(p, maxHp, maxHp)
        }
        val trainerCombatants = trainerTeam.take(3).map { base ->
            val p = TrainerMovesets.of(trainer.name, base.id)?.let { base.copy(moves = it) } ?: base
            val maxHp = max(60, p.hp * 2)
            BattleCombatant(p, maxHp, maxHp)
        }
        return BattleState(
            trainer = trainer,
            playerSquad = playerCombatants,
            trainerSquad = trainerCombatants,
            bagItems = bagItems,
            log = listOf("${trainer.name} sent out ${trainerCombatants.first().pokemon.name}! Your Bag was stocked with randomized items.")
        )
    }

    fun executePlayerMove(
        state: BattleState,
        move: PokemonMove,
        random: Random = Random.Default,
        onFrame: (BattleFrame) -> Unit = {}
    ): BattleState {
        if (state.outcome != BattleOutcome.ONGOING) return state

        val logs = mutableListOf<String>()
        var current = state
        val action = TrainerAi.pickAction(current, random)
        // Healing and switching happen before any attack, as in the games.
        if (action !is TrainerAction.Attack) {
            current = applyTrainerAction(current, action, logs, onFrame)
            current = applyAttack(current, attackerIsPlayer = true, move = move, logs = logs, onFrame = onFrame)
            return current.copy(
                log = (current.log + logs).takeLast(6),
                turnCounter = state.turnCounter + 1
            )
        }
        val enemyMove = action.move

        // A Pokemon sent in to replace a fainted one waits for the next turn, so the second
        // attack only happens if the same Pokemon is still out.
        val playerFirst = current.activePlayer.pokemon.speed >= current.activeTrainer.pokemon.speed
        if (playerFirst) {
            current = applyAttack(current, attackerIsPlayer = true, move = move, logs = logs, onFrame = onFrame)
            if (current.outcome == BattleOutcome.ONGOING && current.trainerActiveIndex == state.trainerActiveIndex) {
                current = applyAttack(current, attackerIsPlayer = false, move = enemyMove, logs = logs, onFrame = onFrame)
            }
        } else {
            current = applyAttack(current, attackerIsPlayer = false, move = enemyMove, logs = logs, onFrame = onFrame)
            if (current.outcome == BattleOutcome.ONGOING && current.playerActiveIndex == state.playerActiveIndex) {
                current = applyAttack(current, attackerIsPlayer = true, move = move, logs = logs, onFrame = onFrame)
            }
        }

        return current.copy(
            log = (current.log + logs).takeLast(6),
            turnCounter = state.turnCounter + 1
        )
    }

    fun useItem(
        state: BattleState,
        itemId: String,
        random: Random = Random.Default,
        onFrame: (BattleFrame) -> Unit = {}
    ): BattleState {
        if (state.outcome != BattleOutcome.ONGOING) return state
        val item = state.bagItems.find { it.id == itemId && it.count > 0 } ?: return state

        val logs = mutableListOf<String>()
        val updatedBag = state.bagItems.map {
            if (it.id == itemId) it.copy(count = it.count - 1) else it
        }
        var updated = state.copy(bagItems = updatedBag)

        when (itemId) {
            "potion", "super_potion", "hyper_potion", "max_potion" -> {
                val active = updated.activePlayer
                val healAmount = when (itemId) {
                    "potion" -> 25
                    "super_potion" -> 50
                    "hyper_potion" -> 90
                    else -> active.maxHp
                }
                val healedHp = min(active.maxHp, active.currentHp + healAmount)
                val gained = healedHp - active.currentHp
                val newSquad = updated.playerSquad.toMutableList()
                newSquad[updated.playerActiveIndex] = active.copy(currentHp = healedHp)
                updated = updated.copy(playerSquad = newSquad)
                logs += "You used ${item.name}! ${active.pokemon.name} recovered $gained HP."
            }
            "full_restore" -> {
                val active = updated.activePlayer
                val newSquad = updated.playerSquad.toMutableList()
                newSquad[updated.playerActiveIndex] = active.copy(currentHp = active.maxHp)
                updated = updated.copy(
                    playerSquad = newSquad,
                    playerAttackBoost = max(updated.playerAttackBoost, 1.3)
                )
                logs += "You used Full Restore! ${active.pokemon.name} healed to full HP & Attack rose!"
            }
            "x_attack" -> {
                updated = updated.copy(playerAttackBoost = max(updated.playerAttackBoost, 1.5))
                logs += "You used X Attack! ${updated.activePlayer.pokemon.name}'s Attack sharply rose!"
            }
            "x_defense" -> {
                updated = updated.copy(playerDefenseBoost = max(updated.playerDefenseBoost, 1.55))
                logs += "You used X Defense! ${updated.activePlayer.pokemon.name}'s Defense rose!"
            }
            "dire_hit" -> {
                updated = updated.copy(guaranteedCritNext = true)
                logs += "You used Dire Hit! Next attack will be a Critical Hit!"
            }
            "max_revive" -> {
                val faintedIdx = updated.playerSquad.indexOfFirst { it.isFainted }
                val newSquad = updated.playerSquad.toMutableList()
                if (faintedIdx != -1) {
                    val ally = newSquad[faintedIdx]
                    newSquad[faintedIdx] = ally.copy(currentHp = ally.maxHp)
                    updated = updated.copy(playerSquad = newSquad)
                    logs += "You used Max Revive! ${ally.pokemon.name} was revived at full HP!"
                } else {
                    val active = updated.activePlayer
                    newSquad[updated.playerActiveIndex] = active.copy(currentHp = active.maxHp)
                    updated = updated.copy(
                        playerSquad = newSquad,
                        playerAttackBoost = max(updated.playerAttackBoost, 1.5)
                    )
                    logs += "You used Max Revive! ${active.pokemon.name} fully healed & Attack surged!"
                }
            }
        }

        // Chosen from the state before your action, so the trainer cannot react to it.
        // Show what you did before the trainer answers.
        onFrame(BattleFrame(updated.copy(log = (updated.log + logs).takeLast(6))))
        updated = applyTrainerAction(updated, TrainerAi.pickAction(state, random), logs, onFrame)
        return updated.copy(
            log = (updated.log + logs).takeLast(6),
            turnCounter = state.turnCounter + 1
        )
    }

    fun switchPlayerPokemon(
        state: BattleState,
        targetIndex: Int,
        random: Random = Random.Default,
        onFrame: (BattleFrame) -> Unit = {}
    ): BattleState {
        if (state.outcome != BattleOutcome.ONGOING) return state
        if (targetIndex !in state.playerSquad.indices) return state
        if (targetIndex == state.playerActiveIndex || state.playerSquad[targetIndex].isFainted) return state

        val logs = mutableListOf("Go, ${state.playerSquad[targetIndex].pokemon.name}!")
        var updated = state.copy(playerActiveIndex = targetIndex)
        // Chosen from the state before your action, so the trainer cannot react to it.
        // Show what you did before the trainer answers.
        onFrame(BattleFrame(updated.copy(log = (updated.log + logs).takeLast(6))))
        updated = applyTrainerAction(updated, TrainerAi.pickAction(state, random), logs, onFrame)
        return updated.copy(
            log = (updated.log + logs).takeLast(6),
            turnCounter = state.turnCounter + 1
        )
    }

    private fun applyTrainerAction(
        state: BattleState,
        action: TrainerAction,
        logs: MutableList<String>,
        onFrame: (BattleFrame) -> Unit
    ): BattleState = when (action) {
        is TrainerAction.Attack -> applyAttack(state, attackerIsPlayer = false, move = action.move, logs = logs, onFrame = onFrame)
        TrainerAction.Heal -> {
            val active = state.activeTrainer
            val healed = min(active.maxHp, active.currentHp + active.maxHp / 2)
            val squad = state.trainerSquad.toMutableList()
            squad[state.trainerActiveIndex] = active.copy(currentHp = healed)
            logs += "${state.trainer.name} used a Potion! ${active.pokemon.name} recovered ${healed - active.currentHp} HP."
            state.copy(trainerSquad = squad, trainerHealsLeft = state.trainerHealsLeft - 1)
                .also { onFrame(BattleFrame(it.copy(log = (it.log + logs).takeLast(6)))) }
        }
        is TrainerAction.Switch -> {
            val incoming = state.trainerSquad[action.index].pokemon.name
            logs += "${state.trainer.name} withdrew ${state.activeTrainer.pokemon.name} and sent out $incoming!"
            state.copy(trainerActiveIndex = action.index, trainerSwitchesLeft = state.trainerSwitchesLeft - 1)
                .also { onFrame(BattleFrame(it.copy(log = (it.log + logs).takeLast(6)))) }
        }
    }

    private fun applyAttack(
        state: BattleState,
        attackerIsPlayer: Boolean,
        move: PokemonMove,
        logs: MutableList<String>,
        onFrame: (BattleFrame) -> Unit
    ): BattleState {
        val attacker = if (attackerIsPlayer) state.activePlayer else state.activeTrainer
        val defender = if (attackerIsPlayer) state.activeTrainer else state.activePlayer
        val atkBoost = if (attackerIsPlayer) state.playerAttackBoost else 1.0
        val defBoost = if (attackerIsPlayer) 1.0 else state.playerDefenseBoost
        val isCrit = attackerIsPlayer && state.guaranteedCritNext

        val (damage, mult) = calculateDamage(
            attacker = attacker.pokemon,
            defender = defender.pokemon,
            move = move,
            attackBoost = atkBoost,
            defenseBoost = defBoost,
            isCritical = isCrit
        )
        val critNote = if (isCrit) " Critical hit!" else ""
        val effNote = when {
            mult == 0.0 -> " It doesn't affect ${defender.pokemon.name}..."
            mult > 1.0 -> " It's super effective!"
            mult < 1.0 -> " It's not very effective..."
            else -> ""
        }
        logs += "${attacker.pokemon.name} used ${move.name} (-$damage HP).$critNote$effNote"

        val baseState = if (isCrit) state.copy(guaranteedCritNext = false) else state
        val newHp = max(0, defender.currentHp - damage)
        // The hit is shown first, with the defender still out even if it is about to faint.
        val hitSquad = (if (attackerIsPlayer) baseState.trainerSquad else baseState.playerSquad).toMutableList()
        hitSquad[if (attackerIsPlayer) baseState.trainerActiveIndex else baseState.playerActiveIndex] =
            defender.copy(currentHp = newHp)
        val hit = if (attackerIsPlayer) baseState.copy(trainerSquad = hitSquad) else baseState.copy(playerSquad = hitSquad)
        onFrame(BattleFrame(hit.copy(log = (hit.log + logs).takeLast(6)), attackerIsPlayer))

        val result = if (attackerIsPlayer) {
            val newSquad = baseState.trainerSquad.toMutableList()
            newSquad[baseState.trainerActiveIndex] = defender.copy(currentHp = newHp)
            if (newHp == 0) {
                logs += "${baseState.trainer.name}'s ${defender.pokemon.name} fainted!"
                // A Hard trainer sends the best answer to you; the others go in party order.
                val nextIndex = if (baseState.trainer.difficulty == Difficulty.HARD) {
                    TrainerAi.bestMatchup(newSquad, attacker.pokemon) ?: -1
                } else {
                    newSquad.indexOfFirst { !it.isFainted }
                }
                if (nextIndex == -1) {
                    logs += "You defeated ${baseState.trainer.name}!"
                    baseState.copy(trainerSquad = newSquad, outcome = BattleOutcome.PLAYER_WON)
                } else {
                    logs += "${baseState.trainer.name} sent out ${newSquad[nextIndex].pokemon.name}!"
                    baseState.copy(trainerSquad = newSquad, trainerActiveIndex = nextIndex)
                }
            } else {
                baseState.copy(trainerSquad = newSquad)
            }
        } else {
            val newSquad = baseState.playerSquad.toMutableList()
            newSquad[baseState.playerActiveIndex] = defender.copy(currentHp = newHp)
            if (newHp == 0) {
                logs += "Your ${defender.pokemon.name} fainted!"
                val nextIndex = newSquad.indexOfFirst { !it.isFainted }
                if (nextIndex == -1) {
                    logs += "${baseState.trainer.name} won the battle."
                    baseState.copy(playerSquad = newSquad, outcome = BattleOutcome.TRAINER_WON)
                } else {
                    logs += "Go, ${newSquad[nextIndex].pokemon.name}!"
                    baseState.copy(playerSquad = newSquad, playerActiveIndex = nextIndex)
                }
            } else {
                baseState.copy(playerSquad = newSquad)
            }
        }
        if (newHp == 0) onFrame(BattleFrame(result.copy(log = (result.log + logs).takeLast(6))))
        return result
    }
}
