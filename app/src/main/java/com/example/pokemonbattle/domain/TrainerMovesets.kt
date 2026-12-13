package com.example.pokemonbattle.domain

import com.example.pokemonbattle.domain.model.PokemonMove

/**
 * The damaging moves each ladder trainer's Pokémon know in the games, keyed by National Dex number.
 * Status moves are left out because the battle system has no status effects yet.
 * Type and power are PokéAPI's current values; keeping them here also works offline.
 */
object TrainerMovesets {

    private fun move(name: String, type: String, power: Int) = PokemonMove(name, type, power)

    private val movesets: Map<String, Map<Int, List<PokemonMove>>> = mapOf(
        // Gold/Silver gym battle.
        "Whitney" to mapOf(
            35 to listOf(move("Double Slap", "normal", 15)),
            241 to listOf(move("Rollout", "rock", 30), move("Stomp", "normal", 65))
        ),
        // Yellow, Viridian Gym.
        "Giovanni" to mapOf(
            53 to listOf(move("Fury Swipes", "normal", 18), move("Slash", "normal", 70)),
            34 to listOf(
                move("Earthquake", "ground", 100), move("Thunder", "electric", 110),
                move("Double Kick", "fighting", 30)
            ),
            112 to listOf(
                move("Rock Slide", "rock", 75), move("Fury Attack", "normal", 15),
                move("Earthquake", "ground", 100)
            )
        ),
        // Yellow, Elite Four.
        "Lance" to mapOf(
            130 to listOf(move("Hydro Pump", "water", 110), move("Hyper Beam", "normal", 150)),
            142 to listOf(
                move("Wing Attack", "flying", 60), move("Swift", "normal", 60),
                move("Fly", "flying", 90), move("Hyper Beam", "normal", 150)
            ),
            149 to listOf(
                move("Blizzard", "ice", 110), move("Fire Blast", "fire", 110),
                move("Thunder", "electric", 110), move("Hyper Beam", "normal", 150)
            )
        ),
        // Platinum champion battle.
        "Cynthia" to mapOf(
            442 to listOf(
                move("Dark Pulse", "dark", 80), move("Psychic", "psychic", 90),
                move("Silver Wind", "bug", 60), move("Shadow Ball", "ghost", 80)
            ),
            350 to listOf(
                move("Surf", "water", 90), move("Ice Beam", "ice", 90),
                move("Dragon Pulse", "dragon", 85)
            ),
            445 to listOf(
                move("Dragon Rush", "dragon", 100), move("Earthquake", "ground", 100),
                move("Flamethrower", "fire", 90), move("Giga Impact", "normal", 150)
            )
        ),
        // Gold/Silver, Mt. Silver.
        "Red" to mapOf(
            25 to listOf(
                move("Quick Attack", "normal", 40), move("Thunderbolt", "electric", 90),
                move("Thunder", "electric", 110)
            ),
            143 to listOf(move("Body Slam", "normal", 85)),
            6 to listOf(
                move("Flamethrower", "fire", 90), move("Wing Attack", "flying", 60),
                move("Slash", "normal", 70), move("Fire Spin", "fire", 35)
            )
        )
    )

    /** Null for trainers or Pokémon that are not listed; they keep their usual moves. */
    fun of(trainerName: String, pokemonId: Int): List<PokemonMove>? = movesets[trainerName]?.get(pokemonId)
}
