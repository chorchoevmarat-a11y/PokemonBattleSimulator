package com.example.pokemonbattle.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "pokemon")
data class PokemonEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val primaryType: String,
    val hp: Int,
    val attack: Int,
    val defense: Int,
    val speed: Int,
    val spriteUrl: String,
    val frontSpriteUrl: String,
    val backSpriteUrl: String,
    val shinyFrontSpriteUrl: String = frontSpriteUrl,
    val shinyBackSpriteUrl: String = backSpriteUrl,
    val movesCsv: String = "",
    val speciesId: Int = id,
    val isDetailed: Boolean = false,
    val secondaryType: String? = null
)

@Entity(tableName = "teams")
data class TeamEntity(
    @PrimaryKey(autoGenerate = true) val teamId: Long = 0L,
    val teamName: String,
    val strategyNote: String,
    val createdAt: Long
)

@Entity(
    tableName = "team_members",
    primaryKeys = ["teamId", "slotIndex"],
    foreignKeys = [
        ForeignKey(
            entity = TeamEntity::class,
            parentColumns = ["teamId"],
            childColumns = ["teamId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PokemonEntity::class,
            parentColumns = ["id"],
            childColumns = ["pokemonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("teamId"), Index("pokemonId")]
)
data class TeamMemberEntity(
    val teamId: Long,
    val pokemonId: Int,
    val slotIndex: Int,
    val isShiny: Boolean = false
)

@Entity(tableName = "trainers")
data class TrainerEntity(
    @PrimaryKey val trainerId: Int,
    val name: String,
    val title: String,
    val specialtyType: String,
    val squadIdsCsv: String,
    val isDefeated: Boolean = false
)

data class TeamWithMemberRefs(
    @Embedded val team: TeamEntity,
    @Relation(
        parentColumn = "teamId",
        entityColumn = "teamId"
    )
    val members: List<TeamMemberEntity>
)
