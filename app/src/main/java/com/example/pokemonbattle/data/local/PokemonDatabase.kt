package com.example.pokemonbattle.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.pokemonbattle.data.local.dao.PokemonDao
import com.example.pokemonbattle.data.local.dao.TeamDao
import com.example.pokemonbattle.data.local.dao.TrainerDao
import com.example.pokemonbattle.data.local.entity.PokemonEntity
import com.example.pokemonbattle.data.local.entity.TeamEntity
import com.example.pokemonbattle.data.local.entity.TeamMemberEntity
import com.example.pokemonbattle.data.local.entity.TrainerEntity

@Database(
    entities = [
        PokemonEntity::class,
        TeamEntity::class,
        TeamMemberEntity::class,
        TrainerEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class PokemonDatabase : RoomDatabase() {
    abstract fun pokemonDao(): PokemonDao
    abstract fun teamDao(): TeamDao
    abstract fun trainerDao(): TrainerDao
}
