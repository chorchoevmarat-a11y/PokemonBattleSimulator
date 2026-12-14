package com.example.pokemonbattle.domain.model

data class PokemonMove(
    val name: String,
    val type: String,
    val power: Int
)

enum class ItemRarity(val label: String) {
    COMMON("Common"),
    UNCOMMON("Uncommon"),
    RARE("Rare"),
    ULTRA_RARE("Ultra Rare")
}

data class BagItem(
    val id: String,
    val name: String,
    val description: String,
    val count: Int,
    val rarity: ItemRarity = ItemRarity.COMMON
) {
    /** The item's picture from PokéAPI's sprite set. */
    val pictureUrl: String
        get() = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/items/${id.replace('_', '-')}.png"
}

data class EvolutionStage(
    val id: Int,
    val name: String,
    val spriteUrl: String
)

data class PokemonForm(
    val id: Int,
    val name: String,
    val isDefault: Boolean,
    val spriteUrl: String
)

data class PokemonSpeciesInfo(
    val evolutions: List<EvolutionStage>,
    val forms: List<PokemonForm>
)

/** Type of a Pokémon whose types have not been downloaded yet. */
const val UNKNOWN_TYPE = "unknown"

data class Pokemon(
    val id: Int,
    val name: String,
    val primaryType: String,
    val hp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val spriteUrl: String,
    val frontSpriteUrl: String = spriteUrl,
    val backSpriteUrl: String = spriteUrl,
    val shinyFrontSpriteUrl: String = frontSpriteUrl,
    val shinyBackSpriteUrl: String = backSpriteUrl,
    val moves: List<PokemonMove> = defaultMovesFor(primaryType),
    val speciesId: Int = id,
    val isDetailed: Boolean = true,
    val isShiny: Boolean = false,
    val secondaryType: String? = null
) {
    val typeLabel: String get() = listOfNotNull(primaryType, secondaryType).joinToString("/") { it.uppercase() }
    val activeFrontSprite: String get() = if (isShiny) shinyFrontSpriteUrl else frontSpriteUrl
    val activeBackSprite: String get() = if (isShiny) shinyBackSpriteUrl else backSpriteUrl
}

fun defaultMovesFor(type: String): List<PokemonMove> {
    val primaryType = if (type == UNKNOWN_TYPE) "normal" else type
    return listOf(
    PokemonMove("Tackle", "normal", 40),
    PokemonMove("${primaryType.replaceFirstChar { it.uppercase() }} Strike", primaryType, 60),
    PokemonMove("Quick Attack", "normal", 40),
    PokemonMove("${primaryType.replaceFirstChar { it.uppercase() }} Blast", primaryType, 80)
    )
}

data class BattleTeam(
    val teamId: Long = 0L,
    val teamName: String,
    val strategyNote: String,
    val members: List<Pokemon>
)

/** How cleverly a trainer battles. */
enum class Difficulty { EASY, NORMAL, HARD }

/** Id of the opponent whose team the player picks; not a ladder trainer. */
const val CUSTOM_TRAINER_ID = 0

fun customTrainer(squadIds: List<Int>) =
    Trainer(CUSTOM_TRAINER_ID, "Rival", "Custom Opponent", "mixed", squadIds, isDefeated = false)

data class Trainer(
    val trainerId: Int,
    val name: String,
    val title: String,
    val specialtyType: String,
    val squadIds: List<Int>,
    val isDefeated: Boolean
) {
    /** Picture from the Pokémon Showdown sprite set, loaded and cached like the Pokémon sprites. */
    val pictureUrl: String
        get() = "https://play.pokemonshowdown.com/sprites/trainers/${name.lowercase()}.png"

    /** The ladder gets harder: Giovanni, then Whitney and Lance, then Cynthia and Red. */
    val difficulty: Difficulty
        get() = when (trainerId) {
            1 -> Difficulty.EASY
            CUSTOM_TRAINER_ID, 2, 3 -> Difficulty.NORMAL
            else -> Difficulty.HARD
        }
}

data class BattleCombatant(
    val pokemon: Pokemon,
    val maxHp: Int,
    val currentHp: Int
) {
    val isFainted: Boolean get() = currentHp <= 0
    val hpFraction: Float get() = if (maxHp <= 0) 0f else (currentHp.toFloat() / maxHp).coerceIn(0f, 1f)
}

enum class BattleOutcome {
    ONGOING,
    PLAYER_WON,
    TRAINER_WON
}

/** One step of a turn, so the screen can show a turn as a sequence. */
data class BattleFrame(val state: BattleState, val playerAttacking: Boolean? = null)

data class BattleState(
    val trainer: Trainer,
    val playerSquad: List<BattleCombatant>,
    val trainerSquad: List<BattleCombatant>,
    val playerActiveIndex: Int = 0,
    val trainerActiveIndex: Int = 0,
    val bagItems: List<BagItem> = defaultBagItems(),
    val playerAttackBoost: Double = 1.0,
    val playerDefenseBoost: Double = 1.0,
    val guaranteedCritNext: Boolean = false,
    val log: List<String> = emptyList(),
    val outcome: BattleOutcome = BattleOutcome.ONGOING,
    val turnCounter: Int = 0,
    val isPaused: Boolean = false,
    /** True while a turn is being played out on screen; input is ignored. */
    val isAnimating: Boolean = false,
    /** Who is attacking in the step on screen: true you, false the trainer, null nobody. */
    val playerAttacking: Boolean? = null,
    val actionId: Int = 0,
    val trainerHealsLeft: Int = 1,
    val trainerSwitchesLeft: Int = 1
) {
    val activePlayer: BattleCombatant get() = playerSquad[playerActiveIndex]
    val activeTrainer: BattleCombatant get() = trainerSquad[trainerActiveIndex]
}

fun defaultBagItems(): List<BagItem> = listOf(
    BagItem("potion", "Potion", "Restores 25 HP", 3, ItemRarity.COMMON),
    BagItem("super_potion", "Super Potion", "Restores 50 HP", 2, ItemRarity.COMMON),
    BagItem("x_attack", "X Attack", "Boosts Attack by 1.5x", 1, ItemRarity.COMMON)
)
