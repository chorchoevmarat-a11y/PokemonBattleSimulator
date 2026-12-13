package com.example.pokemonbattle

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pokemonbattle.data.local.PokemonDatabase
import com.example.pokemonbattle.data.local.entity.PokemonEntity
import com.example.pokemonbattle.data.local.entity.TeamEntity
import com.example.pokemonbattle.data.local.entity.TeamMemberEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class TeamMemberTest {

    private val bulbasaur = PokemonEntity(
        id = 1, name = "Bulbasaur", primaryType = "grass", hp = 45, attack = 49, defense = 49, speed = 45,
        spriteUrl = "", frontSpriteUrl = "", backSpriteUrl = ""
    )

    @Test
    fun updatingACachedPokemonKeepsItInItsTeam() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            PokemonDatabase::class.java
        ).build()
        db.pokemonDao().upsert(bulbasaur)
        db.teamDao().upsertTeam(TeamEntity(teamId = 1, teamName = "Kanto", strategyNote = "", createdAt = 0))
        db.teamDao().insertMembers(listOf(TeamMemberEntity(teamId = 1, pokemonId = 1, slotIndex = 0)))

        // What a later download does to an already cached row, singly and in a batch.
        db.pokemonDao().upsert(bulbasaur.copy(isDetailed = true))
        db.pokemonDao().upsertAll(listOf(bulbasaur.copy(hp = 50)))

        val members = db.teamDao().getTeamWithMembers(1)?.members
        db.close()
        assertEquals(1, members?.size)
    }
}
