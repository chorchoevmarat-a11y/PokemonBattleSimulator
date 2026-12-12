package com.example.pokemonbattle

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.pokemonbattle.data.local.MIGRATION_2_3
import com.example.pokemonbattle.data.local.PokemonDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DB_NAME = "migration-test.db"

class MigrationTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @After
    fun tearDown() {
        context.deleteDatabase(DB_NAME)
    }

    @Test
    fun migratingFromVersion2KeepsSavedTeams() = runBlocking {
        createVersion2Database()

        // No destructive fallback here: a wrong migration makes Room fail when it opens the database.
        val db = Room.databaseBuilder(context, PokemonDatabase::class.java, DB_NAME)
            .addMigrations(MIGRATION_2_3)
            .build()

        val team = db.teamDao().getTeamWithMembers(1L)
        val pokemon = db.pokemonDao().getById(1)
        db.close()

        assertEquals("Kanto", team?.team?.teamName)
        assertEquals(1, team?.members?.size)
        assertEquals("Bulbasaur", pokemon?.name)
        assertNull(pokemon?.secondaryType)
    }

    private fun createVersion2Database() {
        context.deleteDatabase(DB_NAME)
        val file = context.getDatabasePath(DB_NAME)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            VERSION_2_SCHEMA.forEach(db::execSQL)
            db.execSQL(
                "INSERT INTO pokemon VALUES (1,'Bulbasaur','grass',45,49,49,45,'','','','','','',1,1)"
            )
            db.execSQL("INSERT INTO teams VALUES (1,'Kanto','',0)")
            db.execSQL("INSERT INTO team_members VALUES (1,1,0,0)")
            db.version = 2
        }
    }

    private companion object {
        val VERSION_2_SCHEMA = listOf(
            "CREATE TABLE pokemon (id INTEGER NOT NULL, name TEXT NOT NULL, primaryType TEXT NOT NULL, " +
                "hp INTEGER NOT NULL, attack INTEGER NOT NULL, defense INTEGER NOT NULL, speed INTEGER NOT NULL, " +
                "spriteUrl TEXT NOT NULL, frontSpriteUrl TEXT NOT NULL, backSpriteUrl TEXT NOT NULL, " +
                "shinyFrontSpriteUrl TEXT NOT NULL, shinyBackSpriteUrl TEXT NOT NULL, movesCsv TEXT NOT NULL, " +
                "speciesId INTEGER NOT NULL, isDetailed INTEGER NOT NULL, PRIMARY KEY(id))",
            "CREATE TABLE teams (teamId INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, teamName TEXT NOT NULL, " +
                "strategyNote TEXT NOT NULL, createdAt INTEGER NOT NULL)",
            "CREATE TABLE team_members (teamId INTEGER NOT NULL, pokemonId INTEGER NOT NULL, " +
                "slotIndex INTEGER NOT NULL, isShiny INTEGER NOT NULL, PRIMARY KEY(teamId, slotIndex), " +
                "FOREIGN KEY(teamId) REFERENCES teams(teamId) ON UPDATE NO ACTION ON DELETE CASCADE, " +
                "FOREIGN KEY(pokemonId) REFERENCES pokemon(id) ON UPDATE NO ACTION ON DELETE CASCADE)",
            "CREATE INDEX index_team_members_teamId ON team_members (teamId)",
            "CREATE INDEX index_team_members_pokemonId ON team_members (pokemonId)",
            "CREATE TABLE trainers (trainerId INTEGER NOT NULL, name TEXT NOT NULL, title TEXT NOT NULL, " +
                "specialtyType TEXT NOT NULL, squadIdsCsv TEXT NOT NULL, isDefeated INTEGER NOT NULL, " +
                "PRIMARY KEY(trainerId))"
        )
    }
}
