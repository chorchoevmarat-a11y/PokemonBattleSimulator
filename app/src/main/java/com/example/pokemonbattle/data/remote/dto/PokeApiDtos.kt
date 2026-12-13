package com.example.pokemonbattle.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PokemonListResponseDto(
    val count: Int = 0,
    val results: List<NamedResourceDto> = emptyList()
)

@Serializable
data class NamedResourceDto(
    val name: String,
    val url: String
)

@Serializable
data class PokemonDetailDto(
    val id: Int,
    val name: String,
    val stats: List<StatSlotDto> = emptyList(),
    val types: List<TypeSlotDto> = emptyList(),
    val moves: List<MoveSlotDto> = emptyList(),
    val sprites: SpritesDto = SpritesDto(),
    val species: NamedResourceDto? = null
)

@Serializable
data class StatSlotDto(
    @SerialName("base_stat") val baseStat: Int,
    val stat: NamedResourceDto
)

@Serializable
data class TypeSlotDto(
    val slot: Int,
    val type: NamedResourceDto
)

@Serializable
data class MoveSlotDto(
    val move: NamedResourceDto,
    @SerialName("version_group_details") val versionDetails: List<MoveVersionDto> = emptyList()
)

@Serializable
data class MoveVersionDto(
    @SerialName("level_learned_at") val level: Int = 0,
    @SerialName("move_learn_method") val method: NamedResourceDto
)

@Serializable
data class MoveDetailDto(
    val name: String,
    val power: Int? = null,
    val type: NamedResourceDto
)

@Serializable
data class SpritesDto(
    @SerialName("front_default") val frontDefault: String? = null,
    @SerialName("back_default") val backDefault: String? = null,
    @SerialName("front_shiny") val frontShiny: String? = null,
    @SerialName("back_shiny") val backShiny: String? = null,
    val other: OtherSpritesDto? = null
)

@Serializable
data class OtherSpritesDto(
    @SerialName("official-artwork") val officialArtwork: ArtworkDto? = null
)

@Serializable
data class ArtworkDto(
    @SerialName("front_default") val frontDefault: String? = null,
    @SerialName("front_shiny") val frontShiny: String? = null
)

@Serializable
data class PokemonSpeciesDto(
    val id: Int,
    val name: String,
    @SerialName("evolution_chain") val evolutionChain: UrlRefDto? = null,
    val varieties: List<PokemonVarietyDto> = emptyList()
)

@Serializable
data class UrlRefDto(
    val url: String
)

@Serializable
data class PokemonVarietyDto(
    @SerialName("is_default") val isDefault: Boolean = false,
    val pokemon: NamedResourceDto
)

@Serializable
data class EvolutionChainResponseDto(
    val id: Int = 0,
    val chain: ChainLinkDto? = null
)

@Serializable
data class ChainLinkDto(
    val species: NamedResourceDto,
    @SerialName("evolves_to") val evolvesTo: List<ChainLinkDto> = emptyList()
)

@Serializable
data class TypeDetailDto(
    val name: String,
    val pokemon: List<TypeMemberDto> = emptyList(),
    @SerialName("damage_relations") val damageRelations: DamageRelationsDto = DamageRelationsDto()
)

@Serializable
data class TypeMemberDto(
    val slot: Int,
    val pokemon: NamedResourceDto
)

@Serializable
data class DamageRelationsDto(
    @SerialName("double_damage_to") val doubleDamageTo: List<NamedResourceDto> = emptyList(),
    @SerialName("half_damage_to") val halfDamageTo: List<NamedResourceDto> = emptyList()
)
