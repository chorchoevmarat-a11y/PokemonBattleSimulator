package com.example.pokemonbattle.data.repository

import com.example.pokemonbattle.data.local.ThemeMode
import com.example.pokemonbattle.data.local.UserPreferences
import com.example.pokemonbattle.data.local.UserPreferencesStore
import com.example.pokemonbattle.data.local.dao.PokemonDao
import com.example.pokemonbattle.data.local.dao.TeamDao
import com.example.pokemonbattle.data.local.dao.TrainerDao
import com.example.pokemonbattle.data.local.entity.PokemonEntity
import com.example.pokemonbattle.data.local.entity.TeamEntity
import com.example.pokemonbattle.data.local.entity.TeamMemberEntity
import com.example.pokemonbattle.data.local.entity.TrainerEntity
import com.example.pokemonbattle.data.remote.PokeApiService
import com.example.pokemonbattle.data.remote.dto.ChainLinkDto
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.EvolutionStage
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonForm
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.domain.model.PokemonSpeciesInfo
import com.example.pokemonbattle.domain.model.Trainer
import com.example.pokemonbattle.domain.model.defaultMovesFor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface PokemonRepository {
    fun observePokedex(): Flow<List<Pokemon>>
    fun observePokemon(id: Int): Flow<Pokemon?>
    suspend fun getPokemonByIds(ids: List<Int>): List<Pokemon>
    suspend fun refreshPokedex(limit: Int = 1025): Result<Unit>
    suspend fun ensurePokemonDetailed(id: Int): Result<Pokemon>
    suspend fun getPokemonSpeciesInfo(id: Int): Result<PokemonSpeciesInfo>
}

interface TeamRepository {
    fun observeTeams(): Flow<List<BattleTeam>>
    suspend fun getTeam(teamId: Long): BattleTeam?
    suspend fun saveTeam(teamId: Long?, name: String, note: String, pokemonIds: List<Int>): Long
    suspend fun addPokemonToTeam(teamId: Long?, pokemonId: Int, isShiny: Boolean, replaceSlotIndex: Int? = null): Long
    suspend fun deleteTeam(teamId: Long)
}

interface TrainerRepository {
    fun observeTrainers(): Flow<List<Trainer>>
    suspend fun ensureDefaultTrainers()
    suspend fun getTrainer(trainerId: Int): Trainer?
    suspend fun markDefeated(trainerId: Int)
}

interface SettingsRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun updateLastSync(timestamp: Long)
}

@Singleton
class PokemonRepositoryImpl @Inject constructor(
    private val api: PokeApiService,
    private val pokemonDao: PokemonDao
) : PokemonRepository {

    override fun observePokedex(): Flow<List<Pokemon>> =
        pokemonDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observePokemon(id: Int): Flow<Pokemon?> =
        pokemonDao.observeById(id).map { it?.toDomain() }

    override suspend fun getPokemonByIds(ids: List<Int>): List<Pokemon> {
        val byId = pokemonDao.getByIds(ids).associateBy { it.id }
        return ids.mapNotNull { byId[it]?.toDomain() }
    }

    override suspend fun refreshPokedex(limit: Int): Result<Unit> = runCatching {
        // 1. Fetch all 1,025 Pokémon names & IDs in one lightweight call so the full National Dex is searchable immediately
        val listResponse = api.getPokemonList(limit = limit, offset = 0)
        val stubs = listResponse.results.mapNotNull { res ->
            val id = res.url.extractTrailingId() ?: return@mapNotNull null
            stubEntity(id, res.name)
        }
        pokemonDao.insertStubsIfMissing(stubs)

        // 2. Eagerly hydrate starters + Gym Leader roster in parallel batches so initial battles work right away
        val priorityIds = (1..25).toList() + listOf(37, 58, 74, 95, 120, 121, 131, 143)
        val existing = pokemonDao.getByIds(priorityIds).associateBy { it.id }
        val toFetch = priorityIds.distinct().filter { existing[it]?.isDetailed != true }
        toFetch.chunked(8).forEach { batch ->
            val hydrated = coroutineScope {
                batch.map { id ->
                    async { runCatching { fetchAndMapDetail(id) }.getOrNull() }
                }.awaitAll().filterNotNull()
            }
            if (hydrated.isNotEmpty()) {
                pokemonDao.upsertAll(hydrated)
            }
        }
    }

    override suspend fun ensurePokemonDetailed(id: Int): Result<Pokemon> = runCatching {
        val cached = pokemonDao.getById(id)
        if (cached != null && cached.isDetailed) {
            return@runCatching cached.toDomain()
        }
        val entity = fetchAndMapDetail(id)
        pokemonDao.upsert(entity)
        entity.toDomain()
    }

    override suspend fun getPokemonSpeciesInfo(id: Int): Result<PokemonSpeciesInfo> = runCatching {
        val cached = pokemonDao.getById(id)
        val speciesId = cached?.speciesId ?: run {
            val detail = fetchAndMapDetail(id)
            pokemonDao.upsert(detail)
            detail.speciesId
        }
        val species = api.getPokemonSpecies(speciesId)

        val evolutions = mutableListOf<EvolutionStage>()
        val chainUrl = species.evolutionChain?.url
        if (!chainUrl.isNullOrBlank()) {
            val chainResp = api.getEvolutionChain(chainUrl)
            chainResp.chain?.let { collectEvolutions(it, evolutions) }
        }

        val forms = species.varieties.mapNotNull { variety ->
            val formId = variety.pokemon.url.extractTrailingId() ?: return@mapNotNull null
            PokemonForm(
                id = formId,
                name = formatPokemonName(variety.pokemon.name),
                isDefault = variety.isDefault,
                spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$formId.png"
            )
        }
        PokemonSpeciesInfo(
            evolutions = evolutions.distinctBy { it.id },
            forms = forms
        )
    }

    private fun collectEvolutions(node: ChainLinkDto, out: MutableList<EvolutionStage>) {
        val id = node.species.url.extractTrailingId()
        if (id != null) {
            out += EvolutionStage(
                id = id,
                name = formatPokemonName(node.species.name),
                spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png"
            )
        }
        node.evolvesTo.forEach { child -> collectEvolutions(child, out) }
    }

    private suspend fun fetchAndMapDetail(id: Int): PokemonEntity {
        val detail = api.getPokemonDetail(id)
        val statMap = detail.stats.associate { it.stat.name to it.baseStat }
        val official = detail.sprites.other?.officialArtwork?.frontDefault
            ?: detail.sprites.frontDefault
            ?: "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png"
        val frontSprite = detail.sprites.frontDefault
            ?: "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png"
        val backSprite = detail.sprites.backDefault
            ?: frontSprite
        val shinyFront = detail.sprites.frontShiny
            ?: "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/shiny/$id.png"
        val shinyBack = detail.sprites.backShiny
            ?: shinyFront
        val primaryType = detail.types.minByOrNull { it.slot }?.type?.name ?: "normal"
        val secondaryType = detail.types.sortedBy { it.slot }.getOrNull(1)?.type?.name
        val apiMoveNames = detail.moves.take(4).map { slot ->
            formatPokemonName(slot.move.name)
        }
        val speciesId = detail.species?.url?.extractTrailingId() ?: id
        return PokemonEntity(
            id = detail.id,
            name = formatPokemonName(detail.name),
            primaryType = primaryType,
            secondaryType = secondaryType,
            hp = statMap["hp"] ?: 55,
            attack = statMap["attack"] ?: 55,
            defense = statMap["defense"] ?: 55,
            speed = statMap["speed"] ?: 55,
            spriteUrl = official,
            frontSpriteUrl = frontSprite,
            backSpriteUrl = backSprite,
            shinyFrontSpriteUrl = shinyFront,
            shinyBackSpriteUrl = shinyBack,
            movesCsv = apiMoveNames.joinToString("|"),
            speciesId = speciesId,
            isDetailed = true
        )
    }

    private fun stubEntity(id: Int, rawName: String): PokemonEntity = PokemonEntity(
        id = id,
        name = formatPokemonName(rawName),
        primaryType = "normal",
        hp = 60,
        attack = 60,
        defense = 55,
        speed = 55,
        spriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/other/official-artwork/$id.png",
        frontSpriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/$id.png",
        backSpriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/back/$id.png",
        shinyFrontSpriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/shiny/$id.png",
        shinyBackSpriteUrl = "https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon/back/shiny/$id.png",
        movesCsv = "",
        speciesId = id,
        isDetailed = false
    )
}

@Singleton
class TeamRepositoryImpl @Inject constructor(
    private val teamDao: TeamDao,
    private val pokemonDao: PokemonDao,
    private val pokemonRepository: PokemonRepository
) : TeamRepository {

    override fun observeTeams(): Flow<List<BattleTeam>> =
        combine(teamDao.observeTeamsWithMembers(), pokemonDao.observeAll()) { teams, allPokemon ->
            val map = allPokemon.associateBy { it.id }
            teams.map { rel ->
                val members = rel.members.sortedBy { it.slotIndex }.mapNotNull { ref ->
                    val entity = map[ref.pokemonId] ?: pokemonDao.getById(ref.pokemonId)
                    entity?.toDomain(isShiny = ref.isShiny)
                }
                BattleTeam(
                    teamId = rel.team.teamId,
                    teamName = rel.team.teamName,
                    strategyNote = rel.team.strategyNote,
                    members = members
                )
            }
        }

    override suspend fun getTeam(teamId: Long): BattleTeam? {
        val rel = teamDao.getTeamWithMembers(teamId) ?: return null
        val sortedRefs = rel.members.sortedBy { it.slotIndex }
        val byId = pokemonDao.getByIds(sortedRefs.map { it.pokemonId }).associateBy { it.id }
        return BattleTeam(
            teamId = rel.team.teamId,
            teamName = rel.team.teamName,
            strategyNote = rel.team.strategyNote,
            members = sortedRefs.mapNotNull { ref -> byId[ref.pokemonId]?.toDomain(isShiny = ref.isShiny) }
        )
    }

    override suspend fun saveTeam(teamId: Long?, name: String, note: String, pokemonIds: List<Int>): Long {
        pokemonIds.take(3).forEach { id -> pokemonRepository.ensurePokemonDetailed(id) }
        val savedId = teamDao.upsertTeam(
            TeamEntity(
                teamId = teamId ?: 0L,
                teamName = name.trim(),
                strategyNote = note.trim(),
                createdAt = System.currentTimeMillis()
            )
        )
        val actualId = if (teamId != null && teamId > 0L) teamId else savedId
        teamDao.deleteMembersForTeam(actualId)
        teamDao.insertMembers(
            pokemonIds.take(3).mapIndexed { index, pokeId ->
                TeamMemberEntity(teamId = actualId, pokemonId = pokeId, slotIndex = index, isShiny = false)
            }
        )
        return actualId
    }

    override suspend fun addPokemonToTeam(
        teamId: Long?,
        pokemonId: Int,
        isShiny: Boolean,
        replaceSlotIndex: Int?
    ): Long {
        pokemonRepository.ensurePokemonDetailed(pokemonId)
        val targetTeamId = if (teamId != null && teamId > 0L) {
            teamId
        } else {
            teamDao.upsertTeam(
                TeamEntity(
                    teamId = 0L,
                    teamName = "My Pokédex Squad",
                    strategyNote = "Picked from Pokédex",
                    createdAt = System.currentTimeMillis()
                )
            )
        }

        val existing = teamDao.getTeamWithMembers(targetTeamId)?.members?.sortedBy { it.slotIndex }.orEmpty().toMutableList()
        if (existing.size < 3 && replaceSlotIndex == null) {
            existing.add(TeamMemberEntity(targetTeamId, pokemonId, existing.size, isShiny))
        } else {
            val slot = (replaceSlotIndex ?: 0).coerceIn(0, 2)
            if (slot < existing.size) {
                existing[slot] = TeamMemberEntity(targetTeamId, pokemonId, slot, isShiny)
            } else {
                existing.add(TeamMemberEntity(targetTeamId, pokemonId, existing.size, isShiny))
            }
        }
        val normalized = existing.take(3).mapIndexed { idx, m -> m.copy(slotIndex = idx) }
        teamDao.deleteMembersForTeam(targetTeamId)
        teamDao.insertMembers(normalized)
        return targetTeamId
    }

    override suspend fun deleteTeam(teamId: Long) {
        teamDao.deleteTeam(teamId)
    }
}

@Singleton
class TrainerRepositoryImpl @Inject constructor(
    private val trainerDao: TrainerDao
) : TrainerRepository {

    override fun observeTrainers(): Flow<List<Trainer>> =
        trainerDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureDefaultTrainers() {
        if (trainerDao.count() > 0) return
        trainerDao.upsertAll(
            listOf(
                TrainerEntity(1, "Brock", "Pewter Gym Leader", "rock", "74,95,74", false),
                TrainerEntity(2, "Misty", "Cerulean Gym Leader", "water", "120,7,121", false),
                TrainerEntity(3, "Lt. Surge", "Vermilion Gym Leader", "electric", "25,25,25", false),
                TrainerEntity(4, "Blaine", "Cinnabar Gym Leader", "fire", "37,58,4", false),
                TrainerEntity(5, "Champion Blue", "Indigo Plateau Champion", "water", "1,4,131", false)
            )
        )
    }

    override suspend fun getTrainer(trainerId: Int): Trainer? =
        trainerDao.getById(trainerId)?.toDomain()

    override suspend fun markDefeated(trainerId: Int) {
        trainerDao.setDefeated(trainerId, true)
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val store: UserPreferencesStore
) : SettingsRepository {
    override val preferences: Flow<UserPreferences> = store.preferences
    override suspend fun setThemeMode(mode: ThemeMode) = store.setThemeMode(mode)
    override suspend fun updateLastSync(timestamp: Long) = store.setLastSyncTimestamp(timestamp)
}

private fun String.extractTrailingId(): Int? =
    trimEnd('/').substringAfterLast('/').toIntOrNull()

private fun formatPokemonName(raw: String): String =
    raw.split("-").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

private fun PokemonEntity.toDomain(isShiny: Boolean = false): Pokemon {
    val rawNames = movesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val parsedMoves = if (rawNames.size >= 4) {
        listOf(
            PokemonMove(rawNames[0], "normal", 20),
            PokemonMove(rawNames[1], primaryType, 26),
            PokemonMove(rawNames[2], "normal", 24),
            PokemonMove(rawNames[3], primaryType, 32)
        )
    } else {
        defaultMovesFor(primaryType)
    }
    return Pokemon(
        id = id,
        name = name,
        primaryType = primaryType,
        hp = hp,
        attack = attack,
        defense = defense,
        speed = speed,
        spriteUrl = spriteUrl,
        frontSpriteUrl = frontSpriteUrl,
        backSpriteUrl = backSpriteUrl,
        shinyFrontSpriteUrl = shinyFrontSpriteUrl,
        shinyBackSpriteUrl = shinyBackSpriteUrl,
        moves = parsedMoves,
        speciesId = speciesId,
        isDetailed = isDetailed,
        isShiny = isShiny,
        secondaryType = secondaryType
    )
}

private fun TrainerEntity.toDomain() = Trainer(
    trainerId = trainerId,
    name = name,
    title = title,
    specialtyType = specialtyType,
    squadIds = squadIdsCsv.split(",").mapNotNull { it.trim().toIntOrNull() },
    isDefeated = isDefeated
)
