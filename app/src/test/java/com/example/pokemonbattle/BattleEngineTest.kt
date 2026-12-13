package com.example.pokemonbattle

import com.example.pokemonbattle.domain.BattleEngine
import com.example.pokemonbattle.domain.model.BagItem
import com.example.pokemonbattle.domain.model.BattleOutcome
import com.example.pokemonbattle.domain.model.ItemRarity
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.domain.model.Trainer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BattleEngineTest {

    private val squirtle = Pokemon(7, "Squirtle", "water", hp = 44, attack = 48, defense = 65, speed = 60, spriteUrl = "")
    private val charizard = Pokemon(6, "Charizard", "fire", hp = 78, attack = 84, defense = 78, speed = 100, spriteUrl = "")
    private val onix = Pokemon(95, "Onix", "rock", hp = 35, attack = 45, defense = 80, speed = 40, spriteUrl = "")
    private val brock = Trainer(1, "Brock", "Gym Leader", "rock", listOf(95, 95, 95), false)

    @Test
    fun waterTypeMoveIsSuperEffectiveAgainstRock() {
        assertEquals(2.0, BattleEngine.typeMultiplier("water", "rock"), 0.001)
        assertEquals(0.5, BattleEngine.typeMultiplier("fire", "water"), 0.001)
    }

    @Test
    fun chartHasResistancesAndImmunities() {
        assertEquals(0.5, BattleEngine.typeMultiplier("ice", "water"), 0.001)
        assertEquals(0.5, BattleEngine.typeMultiplier("fairy", "steel"), 0.001)
        assertEquals(0.0, BattleEngine.typeMultiplier("electric", "ground"), 0.001)
        assertEquals(0.0, BattleEngine.typeMultiplier("normal", "ghost"), 0.001)
    }

    @Test
    fun dualTypesMultiplyBothMatchups() {
        val geodude = Pokemon(74, "Geodude", "rock", 40, 80, 100, 20, spriteUrl = "", secondaryType = "ground")
        assertEquals(4.0, BattleEngine.typeMultiplier("water", geodude), 0.001)
        assertEquals(0.0, BattleEngine.typeMultiplier("electric", geodude), 0.001)
    }

    @Test
    fun immuneTargetTakesNoDamage() {
        val (damage, _) = BattleEngine.calculateDamage(squirtle, charizard.copy(secondaryType = "ground"), PokemonMove("Spark", "electric", 65))
        assertEquals(0, damage)
    }

    @Test
    fun faintingCyclesToNextTrainerPokemonUntilVictory() {
        var state = BattleEngine.createInitialState(brock, listOf(squirtle, squirtle, squirtle), listOf(onix, onix))
        val waterGun = PokemonMove("Water Gun", "water", 26)
        var guard = 0
        while (state.outcome == BattleOutcome.ONGOING && guard < 30) {
            state = BattleEngine.executePlayerMove(state, waterGun)
            guard++
        }
        assertEquals(BattleOutcome.PLAYER_WON, state.outcome)
        assertTrue(state.trainerSquad.all { it.isFainted })
    }

    @Test
    fun trainerReplacementDoesNotAttackOnTheTurnItEnters() {
        val start = BattleEngine.createInitialState(brock, listOf(charizard), listOf(onix, onix))
        val weakened = start.copy(
            trainerSquad = listOf(start.trainerSquad[0].copy(currentHp = 1), start.trainerSquad[1])
        )

        val after = BattleEngine.executePlayerMove(weakened, PokemonMove("Surf", "water", 90))

        assertEquals(1, after.trainerActiveIndex)
        assertEquals(after.playerSquad[0].maxHp, after.playerSquad[0].currentHp)
    }

    @Test
    fun playerReplacementDoesNotAttackOnTheTurnItEnters() {
        // Onix is slower than Squirtle, so the player is the slow one here.
        val start = BattleEngine.createInitialState(brock, listOf(onix, onix), listOf(squirtle))
        val weakened = start.copy(
            playerSquad = listOf(start.playerSquad[0].copy(currentHp = 1), start.playerSquad[1])
        )

        val after = BattleEngine.executePlayerMove(weakened, PokemonMove("Rock Slide", "rock", 75))

        assertEquals(1, after.playerActiveIndex)
        assertEquals(after.trainerSquad[0].maxHp, after.trainerSquad[0].currentHp)
    }

    @Test
    fun aTurnIsReportedOneAttackAtATime() {
        val start = BattleEngine.createInitialState(brock, listOf(charizard), listOf(onix))
        val attackers = mutableListOf<Boolean?>()

        BattleEngine.executePlayerMove(start, PokemonMove("Scratch", "normal", 20)) {
            attackers += it.playerAttacking
        }

        // Charizard is faster, so your hit is shown before the reply.
        assertEquals(listOf(true, false), attackers)
    }

    @Test
    fun usingPotionConsumesItemAndHealsPokemon() {
        val fixedBag = listOf(BagItem("potion", "Potion", "Restores 25 HP", 3, ItemRarity.COMMON))
        val initial = BattleEngine.createInitialState(brock, listOf(squirtle), listOf(onix), fixedBag)
        val damaged = initial.copy(
            playerSquad = listOf(initial.playerSquad.first().copy(currentHp = 40))
        )
        val afterPotion = BattleEngine.useItem(damaged, "potion")
        val remainingPotions = afterPotion.bagItems.first { it.id == "potion" }.count
        assertEquals(2, remainingPotions)
        assertTrue(afterPotion.log.any { it.contains("Potion") })
    }

    @Test
    fun randomBagAlwaysContainsHealingAndValidCounts() {
        val bag = BattleEngine.generateRandomBag(Random(42))
        assertTrue(bag.isNotEmpty())
        assertTrue(bag.sumOf { it.count } == 6)
        assertTrue(bag.any { it.id == "potion" || it.id == "super_potion" })
    }

    @Test
    fun maxReviveRestoresFaintedTeammateToFullHp() {
        val bag = listOf(BagItem("max_revive", "Max Revive", "Revives a fainted ally", 1, ItemRarity.ULTRA_RARE))
        val initial = BattleEngine.createInitialState(brock, listOf(squirtle, charizard), listOf(onix), bag)
        val withFaintedAlly = initial.copy(
            playerSquad = listOf(
                initial.playerSquad[0],
                initial.playerSquad[1].copy(currentHp = 0)
            )
        )
        val afterRevive = BattleEngine.useItem(withFaintedAlly, "max_revive")
        assertFalse(afterRevive.playerSquad[1].isFainted)
        assertEquals(afterRevive.playerSquad[1].maxHp, afterRevive.playerSquad[1].currentHp)
    }
}
