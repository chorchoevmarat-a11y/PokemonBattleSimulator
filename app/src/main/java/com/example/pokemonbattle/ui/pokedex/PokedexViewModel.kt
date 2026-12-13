package com.example.pokemonbattle.ui.pokedex

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.TrainerRepository
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.UNKNOWN_TYPE
import com.example.pokemonbattle.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val RESUME_REFRESH_AFTER_MS = 60_000L

enum class PokemonGeneration(val number: Int, val label: String, val range: IntRange) {
    GEN_1(1, "Gen 1 · Kanto", 1..151),
    GEN_2(2, "Gen 2 · Johto", 152..251),
    GEN_3(3, "Gen 3 · Hoenn", 252..386),
    GEN_4(4, "Gen 4 · Sinnoh", 387..493),
    GEN_5(5, "Gen 5 · Unova", 494..649),
    GEN_6(6, "Gen 6 · Kalos", 650..721),
    GEN_7(7, "Gen 7 · Alola", 722..809),
    GEN_8(8, "Gen 8 · Galar", 810..905),
    GEN_9(9, "Gen 9 · Paldea", 906..1025)
}

data class PokedexData(
    val pokemon: List<Pokemon>,
    val selectedType: String?,
    val availableTypes: List<String>,
    val isRefreshing: Boolean,
    val searchQuery: String = "",
    val totalCount: Int = pokemon.size,
    val selectedGeneration: Int? = null
)

@HiltViewModel
class PokedexViewModel @Inject constructor(
    private val pokemonRepository: PokemonRepository,
    private val trainerRepository: TrainerRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedType = MutableStateFlow<String?>(null)
    private val selectedGeneration = MutableStateFlow<Int?>(null)
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private var lastRefreshAt = System.currentTimeMillis()

    private val filterState = combine(searchQuery, selectedType, selectedGeneration) { q, t, g ->
        Triple(q, t, g)
    }

    val uiState: StateFlow<UiState<PokedexData>> = combine(
        pokemonRepository.observePokedex(),
        filterState,
        isRefreshing,
        errorMessage
    ) { list, (query, typeFilter, genFilter), refreshing, error ->
        when {
            list.isEmpty() && refreshing -> UiState.Loading
            list.isEmpty() && error != null -> UiState.Error(error)
            list.isEmpty() -> UiState.Empty
            else -> {
                val q = query.trim().lowercase()
                val genRange = PokemonGeneration.entries.find { it.number == genFilter }?.range
                val filtered = list.filter { p ->
                    val matchesGen = genRange == null || p.id in genRange
                    val matchesType = typeFilter == null || p.primaryType == typeFilter || p.secondaryType == typeFilter
                    val matchesQuery = q.isEmpty() || p.name.lowercase().contains(q) || p.id.toString() == q
                    matchesGen && matchesType && matchesQuery
                }
                val types = list.flatMap { listOfNotNull(it.primaryType, it.secondaryType) }.filter { it != UNKNOWN_TYPE }.distinct().sorted()
                UiState.Success(
                    PokedexData(
                        pokemon = filtered,
                        selectedType = typeFilter,
                        availableTypes = types,
                        isRefreshing = refreshing,
                        searchQuery = query,
                        totalCount = list.size,
                        selectedGeneration = genFilter
                    )
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    init {
        viewModelScope.launch {
            trainerRepository.ensureDefaultTrainers()
            refresh()
        }
    }

    fun updateSearch(query: String) {
        searchQuery.value = query
    }

    fun selectType(type: String?) {
        selectedType.value = if (selectedType.value == type) null else type
    }

    fun selectGeneration(gen: Int?) {
        selectedGeneration.value = if (selectedGeneration.value == gen) null else gen
    }

    /** Called when the app returns to the foreground; refreshes if the data is stale. */
    fun onAppResumed() {
        val stale = System.currentTimeMillis() - lastRefreshAt > RESUME_REFRESH_AFTER_MS
        if (stale && !isRefreshing.value) refresh()
    }

    fun refresh() {
        lastRefreshAt = System.currentTimeMillis()
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            val res = pokemonRepository.refreshPokedex()
            if (res.isFailure) {
                errorMessage.value = "Could not load Pokémon. Check connection and retry."
            }
            isRefreshing.value = false
        }
    }
}
