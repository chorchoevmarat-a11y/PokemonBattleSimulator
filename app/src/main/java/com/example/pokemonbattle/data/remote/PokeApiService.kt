package com.example.pokemonbattle.data.remote

import com.example.pokemonbattle.data.remote.dto.EvolutionChainResponseDto
import com.example.pokemonbattle.data.remote.dto.MoveDetailDto
import com.example.pokemonbattle.data.remote.dto.PokemonDetailDto
import com.example.pokemonbattle.data.remote.dto.PokemonListResponseDto
import com.example.pokemonbattle.data.remote.dto.PokemonSpeciesDto
import com.example.pokemonbattle.data.remote.dto.TypeDetailDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

interface PokeApiService {
    @GET("pokemon")
    suspend fun getPokemonList(
        @Query("limit") limit: Int = 1025,
        @Query("offset") offset: Int = 0
    ): PokemonListResponseDto

    @GET("pokemon/{id}")
    suspend fun getPokemonDetail(@Path("id") id: Int): PokemonDetailDto

    @GET("pokemon-species/{id}")
    suspend fun getPokemonSpecies(@Path("id") id: Int): PokemonSpeciesDto

    @GET
    suspend fun getEvolutionChain(@Url url: String): EvolutionChainResponseDto

    @GET("move/{name}")
    suspend fun getMove(@Path("name") name: String): MoveDetailDto

    @GET("type/{name}")
    suspend fun getTypeDetail(@Path("name") name: String): TypeDetailDto
}
