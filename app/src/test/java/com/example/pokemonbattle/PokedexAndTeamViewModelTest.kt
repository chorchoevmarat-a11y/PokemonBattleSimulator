package com.example.pokemonbattle

import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.data.repository.TrainerRepository
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonSpeciesInfo
import com.example.pokemonbattle.domain.model.Trainer
import com.example.pokemonbattle.ui.components.UiState
import com.example.pokemonbattle.ui.pokedex.PokedexViewModel
import com.example.pokemonbattle.ui.team.TeamEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PokedexAndTeamViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun pokedexViewModelFiltersByType() = runTest {
        val fakeRepo = FakePokemonRepository(
            listOf(
                Pokemon(4, "Charmander", "fire", 39, 52, 43, 65, ""),
                Pokemon(7, "Squirtle", "water", 44, 48, 65, 43, "")
            )
        )
        val vm = PokedexViewModel(fakeRepo, FakeTrainerRepository())
        advanceUntilIdle()
        vm.selectType("water")
        val state = vm.uiState.first { it is UiState.Success } as UiState.Success
        assertEquals(1, state.data.pokemon.size)
        assertEquals("Squirtle", state.data.pokemon.first().name)
    }

    @Test
    fun teamEditorSearchFindsByNameNumberOrType() = runTest {
        val vm = TeamEditorViewModel(
            FakeTeamRepository(),
            FakePokemonRepository(
                listOf(
                    Pokemon(4, "Charmander", "fire", 39, 52, 43, 65, ""),
                    Pokemon(906, "Sprigatito", "grass", 40, 61, 54, 65, "")
                )
            )
        )

        for (query in listOf("sprig", "#906", "grass")) {
            vm.updateSearch(query)
            val found = vm.availablePokemon.first { it.size == 1 }
            assertEquals("Sprigatito", found.single().name)
        }
    }

    @Test
    fun teamEditorRejectsBlankNameAndWrongSquadSize() = runTest {
        val fakeTeamRepo = FakeTeamRepository()
        val vm = TeamEditorViewModel(fakeTeamRepo, FakePokemonRepository(emptyList()))
        var saved = false

        vm.saveTeam(null, "   ", "", listOf(1, 4, 7)) { saved = true }
        assertNotNull(vm.validationError.value)
        assertTrue(!saved)

        vm.saveTeam(null, "Kanto Trio", "Balanced", listOf(1, 4)) { saved = true }
        assertNotNull(vm.validationError.value)
        assertTrue(!saved)
    }

    @Test
    fun teamEditorSavesValidThreePokemonTeam() = runTest {
        val fakeTeamRepo = FakeTeamRepository()
        val vm = TeamEditorViewModel(fakeTeamRepo, FakePokemonRepository(emptyList()))
        var saved = false

        vm.saveTeam(null, "Kanto Trio", "Balanced", listOf(1, 4, 7)) { saved = true }
        advanceUntilIdle()

        assertNull(vm.validationError.value)
        assertTrue(saved)
        assertEquals(1, fakeTeamRepo.savedCount)
    }
}

private class FakePokemonRepository(initial: List<Pokemon>) : PokemonRepository {
    private val flow = MutableStateFlow(initial)
    override fun observePokedex(): Flow<List<Pokemon>> = flow
    override fun observePokemon(id: Int): Flow<Pokemon?> = flow.map { list -> list.find { it.id == id } }
    override suspend fun getPokemonByIds(ids: List<Int>): List<Pokemon> = flow.value.filter { it.id in ids }
    override suspend fun refreshPokedex(limit: Int): Result<Unit> = Result.success(Unit)
    override suspend fun ensurePokemonDetailed(id: Int): Result<Pokemon> =
        flow.value.find { it.id == id }?.let { Result.success(it) } ?: Result.failure(NoSuchElementException())
    override suspend fun getPokemonSpeciesInfo(id: Int): Result<PokemonSpeciesInfo> =
        Result.success(PokemonSpeciesInfo(emptyList(), emptyList()))
}

private class FakeTrainerRepository : TrainerRepository {
    private val flow = MutableStateFlow<List<Trainer>>(emptyList())
    override fun observeTrainers(): Flow<List<Trainer>> = flow
    override suspend fun ensureDefaultTrainers() {}
    override suspend fun getTrainer(trainerId: Int): Trainer? = null
    override suspend fun markDefeated(trainerId: Int) {}
}

private class FakeTeamRepository : TeamRepository {
    var savedCount = 0
    override fun observeTeams(): Flow<List<BattleTeam>> = MutableStateFlow(emptyList())
    override suspend fun getTeam(teamId: Long): BattleTeam? = null
    override suspend fun saveTeam(teamId: Long?, name: String, note: String, pokemonIds: List<Int>): Long {
        savedCount++
        return savedCount.toLong()
    }
    override suspend fun addPokemonToTeam(teamId: Long?, pokemonId: Int, isShiny: Boolean, replaceSlotIndex: Int?): Long {
        savedCount++
        return savedCount.toLong()
    }
    override suspend fun deleteTeam(teamId: Long) {}
}
