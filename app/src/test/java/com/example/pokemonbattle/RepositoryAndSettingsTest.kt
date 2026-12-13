package com.example.pokemonbattle

import com.example.pokemonbattle.data.local.ThemeMode
import com.example.pokemonbattle.data.local.UserPreferences
import com.example.pokemonbattle.data.local.dao.PokemonDao
import com.example.pokemonbattle.data.local.entity.PokemonEntity
import com.example.pokemonbattle.data.remote.PokeApiService
import com.example.pokemonbattle.data.remote.dto.EvolutionChainResponseDto
import com.example.pokemonbattle.data.remote.dto.MoveDetailDto
import com.example.pokemonbattle.data.remote.dto.MoveSlotDto
import com.example.pokemonbattle.data.remote.dto.MoveVersionDto
import com.example.pokemonbattle.data.remote.dto.NamedResourceDto
import com.example.pokemonbattle.data.remote.dto.PokemonDetailDto
import com.example.pokemonbattle.data.remote.dto.PokemonListResponseDto
import com.example.pokemonbattle.data.remote.dto.PokemonSpeciesDto
import com.example.pokemonbattle.data.remote.dto.SpritesDto
import com.example.pokemonbattle.data.remote.dto.StatSlotDto
import com.example.pokemonbattle.data.remote.dto.TypeDetailDto
import com.example.pokemonbattle.data.remote.dto.TypeMemberDto
import com.example.pokemonbattle.data.remote.dto.TypeSlotDto
import com.example.pokemonbattle.data.repository.PokemonRepositoryImpl
import com.example.pokemonbattle.data.repository.SettingsRepository
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.ui.settings.SettingsViewModel
import com.example.pokemonbattle.ui.team.TeamEditorViewModel
import com.example.pokemonbattle.worker.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class RepositoryAndSettingsTest {

    @Before fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun refreshStoresStubsFromApiList() = runTest {
        val dao = FakeDao()
        val api = FakeApi(
            list = PokemonListResponseDto(
                count = 3,
                results = listOf(
                    NamedResourceDto("bulbasaur", "https://pokeapi.co/api/v2/pokemon/1/"),
                    NamedResourceDto("ivysaur", "https://pokeapi.co/api/v2/pokemon/2/"),
                    NamedResourceDto("mr-mime", "https://pokeapi.co/api/v2/pokemon/122/")
                )
            )
        )
        val repo = PokemonRepositoryImpl(api, dao)

        val result = repo.refreshPokedex(limit = 3)

        assertTrue(result.isSuccess)
        val names = repo.observePokedex().first().map { it.name }
        assertEquals(listOf("Bulbasaur", "Ivysaur", "Mr Mime"), names)
        assertTrue(repo.observePokedex().first().none { it.isDetailed })
    }

    @Test
    fun refreshFillsInRealTypesForEveryStub() = runTest {
        val url = "https://pokeapi.co/api/v2/pokemon/81/"
        val api = FakeApi(
            list = PokemonListResponseDto(1, listOf(NamedResourceDto("magnemite", url))),
            types = mapOf(
                "steel" to TypeDetailDto("steel", listOf(TypeMemberDto(2, NamedResourceDto("magnemite", url)))),
                "electric" to TypeDetailDto("electric", listOf(TypeMemberDto(1, NamedResourceDto("magnemite", url))))
            )
        )
        val repo = PokemonRepositoryImpl(api, FakeDao())

        repo.refreshPokedex(limit = 1)

        val magnemite = repo.observePokedex().first().single()
        assertEquals("electric", magnemite.primaryType)
        assertEquals("steel", magnemite.secondaryType)
    }

    @Test
    fun refreshFailsWhenApiListCallFails() = runTest {
        val repo = PokemonRepositoryImpl(FakeApi(listError = IOException("offline")), FakeDao())

        val result = repo.refreshPokedex(limit = 3)

        assertTrue(result.isFailure)
    }

    @Test
    fun ensureDetailedUsesCacheWithoutCallingApi() = runTest {
        val dao = FakeDao()
        dao.upsert(entity(25, "Pikachu", detailed = true).copy(movesCsv = "Spark:electric:65"))
        val api = FakeApi()
        val repo = PokemonRepositoryImpl(api, dao)

        val result = repo.ensurePokemonDetailed(25)

        assertEquals("Pikachu", result.getOrThrow().name)
        assertEquals(0, api.detailCalls)
    }

    @Test
    fun ensureDetailedFetchesAndCachesStub() = runTest {
        val dao = FakeDao()
        dao.upsert(entity(25, "Pikachu", detailed = false))
        val api = FakeApi(detail = pikachuDetail())
        val repo = PokemonRepositoryImpl(api, dao)

        val pokemon = repo.ensurePokemonDetailed(25).getOrThrow()

        assertEquals("electric", pokemon.primaryType)
        assertEquals(35, pokemon.hp)
        assertEquals(1, api.detailCalls)
        assertTrue(dao.getById(25)?.isDetailed == true)
    }

    @Test
    fun picksLevelUpMovesWithRealPowerAndType() = runTest {
        val detail = pikachuDetail().copy(
            moves = listOf(
                learned("thunderbolt", 30),
                learned("quick-attack", 10),
                learned("growl", 1),
                learned("explosion", 40),
                MoveSlotDto(NamedResourceDto("surf", ""), listOf(MoveVersionDto(0, NamedResourceDto("machine", ""))))
            )
        )
        val api = FakeApi(
            detail = detail,
            moves = mapOf(
                "thunderbolt" to MoveDetailDto("thunderbolt", 90, NamedResourceDto("electric", "")),
                "quick-attack" to MoveDetailDto("quick-attack", 40, NamedResourceDto("normal", "")),
                "growl" to MoveDetailDto("growl", null, NamedResourceDto("normal", ""))
            )
        )
        val repo = PokemonRepositoryImpl(api, FakeDao())

        val moves = repo.ensurePokemonDetailed(25).getOrThrow().moves

        assertEquals(4, moves.size)
        assertEquals(PokemonMove("Thunderbolt", "electric", 90), moves[0])
        assertEquals(PokemonMove("Quick Attack", "normal", 40), moves[1])
        assertTrue(moves.none { it.name == "Growl" || it.name == "Explosion" || it.name == "Surf" })
    }

    @Test
    fun oldCachedRowStillWorksOffline() = runTest {
        val dao = FakeDao()
        dao.upsert(entity(25, "Pikachu", detailed = true).copy(movesCsv = "Mega Punch|Pay Day"))
        val repo = PokemonRepositoryImpl(FakeApi(), dao)

        val pokemon = repo.ensurePokemonDetailed(25).getOrThrow()

        assertEquals("Pikachu", pokemon.name)
        assertEquals(4, pokemon.moves.size)
    }

    private fun learned(name: String, level: Int) = MoveSlotDto(
        NamedResourceDto(name, ""),
        listOf(MoveVersionDto(level, NamedResourceDto("level-up", "")))
    )

    @Test
    fun settingsViewModelExposesPreferencesAndStartsSync() = runTest {
        val settings = FakeSettings()
        val scheduler = FakeScheduler()
        val vm = SettingsViewModel(settings, scheduler)

        vm.setThemeMode(ThemeMode.DARK)
        settings.setLastSyncForTest(1234L)
        val state = vm.uiState.first { it.themeMode == ThemeMode.DARK && it.lastSyncTimestamp == 1234L }
        vm.syncNow()

        assertEquals(ThemeMode.DARK, state.themeMode)
        assertEquals(1, scheduler.syncCalls)
    }

    @Test
    fun teamEditorLoadsExistingTeamForEditing() = runTest {
        val team = BattleTeam(
            teamId = 7L,
            teamName = "Kanto Trio",
            strategyNote = "Balanced",
            members = listOf(Pokemon(1, "Bulbasaur", "grass", 45, 49, 49, 45, ""))
        )
        val vm = TeamEditorViewModel(FakeTeams(team), FakePokemonSource())

        vm.loadTeam(7L)

        assertEquals("Kanto Trio", vm.existingTeam.value?.teamName)
        assertEquals(listOf(1), vm.existingTeam.value?.members?.map { it.id })
    }

    @Test
    fun teamEditorStaysEmptyWhenCreatingNewTeam() = runTest {
        val vm = TeamEditorViewModel(FakeTeams(null), FakePokemonSource())

        vm.loadTeam(null)

        assertEquals(null, vm.existingTeam.value)
    }

    private fun entity(id: Int, name: String, detailed: Boolean) = PokemonEntity(
        id = id, name = name, primaryType = "normal", hp = 60, attack = 60, defense = 55, speed = 55,
        spriteUrl = "", frontSpriteUrl = "", backSpriteUrl = "", isDetailed = detailed
    )

    private fun pikachuDetail() = PokemonDetailDto(
        id = 25,
        name = "pikachu",
        stats = listOf(
            StatSlotDto(35, NamedResourceDto("hp", "")),
            StatSlotDto(55, NamedResourceDto("attack", "")),
            StatSlotDto(40, NamedResourceDto("defense", "")),
            StatSlotDto(90, NamedResourceDto("speed", ""))
        ),
        types = listOf(TypeSlotDto(1, NamedResourceDto("electric", ""))),
        sprites = SpritesDto(frontDefault = "front.png"),
        species = NamedResourceDto("pikachu", "https://pokeapi.co/api/v2/pokemon-species/25/")
    )
}

private class FakeApi(
    private val list: PokemonListResponseDto = PokemonListResponseDto(),
    private val listError: Throwable? = null,
    private val detail: PokemonDetailDto? = null,
    private val moves: Map<String, MoveDetailDto> = emptyMap(),
    private val types: Map<String, TypeDetailDto> = emptyMap()
) : PokeApiService {
    var detailCalls = 0

    override suspend fun getPokemonList(limit: Int, offset: Int): PokemonListResponseDto {
        listError?.let { throw it }
        return list
    }

    override suspend fun getPokemonDetail(id: Int): PokemonDetailDto {
        detailCalls++
        return detail ?: throw IOException("no detail for $id")
    }

    override suspend fun getPokemonSpecies(id: Int): PokemonSpeciesDto = throw UnsupportedOperationException()
    override suspend fun getEvolutionChain(url: String): EvolutionChainResponseDto = throw UnsupportedOperationException()
    override suspend fun getMove(name: String): MoveDetailDto = moves[name] ?: throw IOException("no move $name")
    override suspend fun getTypeDetail(name: String): TypeDetailDto = types[name] ?: throw IOException("no type $name")
}

private class FakeDao : PokemonDao {
    private val items = MutableStateFlow<Map<Int, PokemonEntity>>(emptyMap())

    override fun observeAll(): Flow<List<PokemonEntity>> = items.map { it.values.sortedBy { e -> e.id } }
    override fun observeById(id: Int): Flow<PokemonEntity?> = items.map { it[id] }
    override suspend fun setStubTypes(id: Int, primary: String, secondary: String?) {
        val row = items.value[id] ?: return
        if (!row.isDetailed) items.value = items.value + (id to row.copy(primaryType = primary, secondaryType = secondary))
    }
    override suspend fun getById(id: Int): PokemonEntity? = items.value[id]
    override suspend fun getByIds(ids: List<Int>): List<PokemonEntity> = ids.mapNotNull { items.value[it] }
    override suspend fun count(): Int = items.value.size
    override suspend fun insertStubsIfMissing(items: List<PokemonEntity>) {
        this.items.value = this.items.value + items.filter { it.id !in this.items.value }.associateBy { it.id }
    }
    override suspend fun upsertAll(items: List<PokemonEntity>) {
        this.items.value = this.items.value + items.associateBy { it.id }
    }
    override suspend fun upsert(item: PokemonEntity) {
        items.value = items.value + (item.id to item)
    }
}

private class FakeSettings : SettingsRepository {
    private val prefs = MutableStateFlow(UserPreferences())
    override val preferences: Flow<UserPreferences> = prefs
    override suspend fun setThemeMode(mode: ThemeMode) { prefs.value = prefs.value.copy(themeMode = mode) }
    override suspend fun updateLastSync(timestamp: Long) { prefs.value = prefs.value.copy(lastSyncTimestamp = timestamp) }
    suspend fun setLastSyncForTest(timestamp: Long) = updateLastSync(timestamp)
}

private class FakeScheduler : SyncScheduler {
    var syncCalls = 0
    override val isSyncing: Flow<Boolean> = MutableStateFlow(false)
    override fun syncNow() { syncCalls++ }
}

private class FakeTeams(private val team: BattleTeam?) : TeamRepository {
    override fun observeTeams(): Flow<List<BattleTeam>> = MutableStateFlow(listOfNotNull(team))
    override suspend fun getTeam(teamId: Long): BattleTeam? = team?.takeIf { it.teamId == teamId }
    override suspend fun saveTeam(teamId: Long?, name: String, note: String, pokemonIds: List<Int>): Long = 1L
    override suspend fun addPokemonToTeam(teamId: Long?, pokemonId: Int, isShiny: Boolean, replaceSlotIndex: Int?): Long = 1L
    override suspend fun deleteTeam(teamId: Long) {}
}

private class FakePokemonSource : com.example.pokemonbattle.data.repository.PokemonRepository {
    override fun observePokedex(): Flow<List<Pokemon>> = MutableStateFlow(emptyList())
    override fun observePokemon(id: Int): Flow<Pokemon?> = MutableStateFlow(null)
    override suspend fun getPokemonByIds(ids: List<Int>): List<Pokemon> = emptyList()
    override suspend fun refreshPokedex(limit: Int): Result<Unit> = Result.success(Unit)
    override suspend fun ensurePokemonDetailed(id: Int): Result<Pokemon> = Result.failure(NoSuchElementException())
    override suspend fun getPokemonSpeciesInfo(id: Int) =
        Result.success(com.example.pokemonbattle.domain.model.PokemonSpeciesInfo(emptyList(), emptyList()))
}
