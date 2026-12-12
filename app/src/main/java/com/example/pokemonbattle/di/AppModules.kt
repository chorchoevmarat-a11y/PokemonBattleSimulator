package com.example.pokemonbattle.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.example.pokemonbattle.data.local.MIGRATION_2_3
import com.example.pokemonbattle.data.local.PokemonDatabase
import com.example.pokemonbattle.data.local.dao.PokemonDao
import com.example.pokemonbattle.data.local.dao.TeamDao
import com.example.pokemonbattle.data.local.dao.TrainerDao
import com.example.pokemonbattle.data.remote.PokeApiService
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.PokemonRepositoryImpl
import com.example.pokemonbattle.data.repository.SettingsRepository
import com.example.pokemonbattle.data.repository.SettingsRepositoryImpl
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.data.repository.TeamRepositoryImpl
import com.example.pokemonbattle.data.repository.TrainerRepository
import com.example.pokemonbattle.data.repository.TrainerRepositoryImpl
import com.example.pokemonbattle.worker.SyncScheduler
import com.example.pokemonbattle.worker.WorkManagerSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import javax.inject.Singleton

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "pokemon_prefs")

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder().build()

    @Provides
    @Singleton
    fun providePokeApiService(okHttpClient: OkHttpClient, json: Json): PokeApiService =
        Retrofit.Builder()
            .baseUrl("https://pokeapi.co/api/v2/")
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(PokeApiService::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PokemonDatabase =
        Room.databaseBuilder(context, PokemonDatabase::class.java, "pokemon_battle.db")
            .addMigrations(MIGRATION_2_3)
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun providePokemonDao(db: PokemonDatabase): PokemonDao = db.pokemonDao()

    @Provides
    fun provideTeamDao(db: PokemonDatabase): TeamDao = db.teamDao()

    @Provides
    fun provideTrainerDao(db: PokemonDatabase): TrainerDao = db.trainerDao()
}

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.userPrefsDataStore
}

@Module
@InstallIn(SingletonComponent::class)
abstract class WorkModule {
    @Binds @Singleton
    abstract fun bindSyncScheduler(impl: WorkManagerSyncScheduler): SyncScheduler
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton
    abstract fun bindPokemonRepository(impl: PokemonRepositoryImpl): PokemonRepository

    @Binds @Singleton
    abstract fun bindTeamRepository(impl: TeamRepositoryImpl): TeamRepository

    @Binds @Singleton
    abstract fun bindTrainerRepository(impl: TrainerRepositoryImpl): TrainerRepository

    @Binds @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
