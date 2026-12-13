package com.example.pokemonbattle.data.repository

import com.example.pokemonbattle.data.local.entity.TrainerEntity

/**
 * The trainer ladder, weakest level first, with teams taken from the games.
 * Squads are National Dex numbers in send-out order, the signature Pokémon last.
 */
internal val TRAINER_ROSTER = listOf(
    // Yellow: Persian, Nidoking, Rhydon.
    TrainerEntity(1, "Giovanni", "Team Rocket Boss", "ground", "53,34,112", false),
    // Gold/Silver: Clefairy and the infamous Miltank.
    TrainerEntity(2, "Whitney", "Goldenrod Gym Leader", "normal", "35,241", false),
    // Yellow Elite Four: Gyarados, Aerodactyl, Dragonite.
    TrainerEntity(3, "Lance", "Dragon Master", "dragon", "130,142,149", false),
    // Diamond/Pearl/Platinum: Spiritomb, Milotic, Garchomp.
    TrainerEntity(4, "Cynthia", "Sinnoh Champion", "mixed", "442,350,445", false),
    // Gold/Silver on Mt. Silver: Pikachu, Snorlax, Charizard.
    TrainerEntity(5, "Red", "Legendary Trainer", "mixed", "25,143,6", false)
)

/** National Dex numbers of every Pokémon on the ladder. */
internal val ROSTER_POKEMON_IDS: List<Int> =
    TRAINER_ROSTER.flatMap { trainer -> trainer.squadIdsCsv.split(",").map(String::toInt) }
