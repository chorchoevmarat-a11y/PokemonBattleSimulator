package com.example.pokemonbattle.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.example.pokemonbattle.data.local.entity.PokemonEntity
import com.example.pokemonbattle.data.local.entity.TeamEntity
import com.example.pokemonbattle.data.local.entity.TeamMemberEntity
import com.example.pokemonbattle.data.local.entity.TeamWithMemberRefs
import com.example.pokemonbattle.data.local.entity.TrainerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PokemonDao {
    @Query("SELECT * FROM pokemon WHERE id <= 1025 ORDER BY id ASC")
    fun observeAll(): Flow<List<PokemonEntity>>

    @Query("SELECT * FROM pokemon WHERE id = :id")
    fun observeById(id: Int): Flow<PokemonEntity?>

    @Query("SELECT * FROM pokemon WHERE id = :id")
    suspend fun getById(id: Int): PokemonEntity?

    @Query("SELECT * FROM pokemon WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Int>): List<PokemonEntity>

    @Query("SELECT COUNT(*) FROM pokemon")
    suspend fun count(): Int

    /** Updates in place, so a Pokémon that is in a team stays in it. Detailed rows are left alone. */
    @Query("UPDATE pokemon SET primaryType = :primary, secondaryType = :secondary WHERE id = :id AND isDetailed = 0")
    suspend fun setStubTypes(id: Int, primary: String, secondary: String?)

    @Transaction
    suspend fun setAllStubTypes(types: Map<Int, List<String>>) {
        types.forEach { (id, names) -> setStubTypes(id, names[0], names.getOrNull(1)) }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertStubsIfMissing(items: List<PokemonEntity>)

    // @Upsert updates an existing row in place. REPLACE would delete it first, and the delete
    // cascades to team_members, silently removing the Pokémon from saved teams.
    @Upsert
    suspend fun upsertAll(items: List<PokemonEntity>)

    @Upsert
    suspend fun upsert(item: PokemonEntity)
}

@Dao
interface TeamDao {
    @Transaction
    @Query("SELECT * FROM teams ORDER BY createdAt DESC")
    fun observeTeamsWithMembers(): Flow<List<TeamWithMemberRefs>>

    @Transaction
    @Query("SELECT * FROM teams WHERE teamId = :teamId")
    suspend fun getTeamWithMembers(teamId: Long): TeamWithMemberRefs?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeam(team: TeamEntity): Long

    @Query("DELETE FROM team_members WHERE teamId = :teamId")
    suspend fun deleteMembersForTeam(teamId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<TeamMemberEntity>)

    @Query("DELETE FROM teams WHERE teamId = :teamId")
    suspend fun deleteTeam(teamId: Long)
}

@Dao
interface TrainerDao {
    @Query("SELECT * FROM trainers ORDER BY trainerId ASC")
    fun observeAll(): Flow<List<TrainerEntity>>

    @Query("SELECT * FROM trainers WHERE trainerId = :trainerId")
    suspend fun getById(trainerId: Int): TrainerEntity?

    @Query("SELECT COUNT(*) FROM trainers")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(trainers: List<TrainerEntity>)

    @Query("UPDATE trainers SET isDefeated = :defeated WHERE trainerId = :trainerId")
    suspend fun setDefeated(trainerId: Int, defeated: Boolean)
}
