package com.example.pokemonbattle.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.PokemonSpeciesInfo
import com.example.pokemonbattle.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PokemonDetailData(
    val pokemon: Pokemon,
    val speciesInfo: PokemonSpeciesInfo? = null,
    val isShiny: Boolean = false,
    val teams: List<BattleTeam> = emptyList(),
    val addedMessage: String? = null
)

@HiltViewModel
class PokemonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val pokemonRepository: PokemonRepository,
    private val teamRepository: TeamRepository
) : ViewModel() {

    private val pokemonId: Int = checkNotNull(savedStateHandle["pokemonId"])

    private val speciesInfo = MutableStateFlow<PokemonSpeciesInfo?>(null)
    private val isShiny = MutableStateFlow(false)
    private val addedMessage = MutableStateFlow<String?>(null)
    private val loadError = MutableStateFlow<String?>(null)

    private val metaState = combine(speciesInfo, isShiny, addedMessage, loadError) { info, shiny, msg, err ->
        MetaState(info, shiny, msg, err)
    }

    val uiState: StateFlow<UiState<PokemonDetailData>> = combine(
        pokemonRepository.observePokemon(pokemonId),
        teamRepository.observeTeams(),
        metaState
    ) { pokemon, teams, meta ->
        when {
            pokemon != null -> UiState.Success(
                PokemonDetailData(
                    pokemon = pokemon.copy(isShiny = meta.isShiny),
                    speciesInfo = meta.speciesInfo,
                    isShiny = meta.isShiny,
                    teams = teams,
                    addedMessage = meta.addedMessage
                )
            )
            meta.loadError != null -> UiState.Error(meta.loadError)
            else -> UiState.Loading
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private data class MetaState(
        val speciesInfo: PokemonSpeciesInfo?,
        val isShiny: Boolean,
        val addedMessage: String?,
        val loadError: String?
    )

    init {
        loadFullDetails()
    }

    fun loadFullDetails() {
        viewModelScope.launch {
            loadError.value = null
            val detailRes = pokemonRepository.ensurePokemonDetailed(pokemonId)
            if (detailRes.isFailure) {
                loadError.value = "Could not load Pokémon details. Check connection and retry."
                return@launch
            }
            pokemonRepository.getPokemonSpeciesInfo(pokemonId).onSuccess { info ->
                speciesInfo.value = info
            }
        }
    }

    fun toggleShiny(shiny: Boolean) {
        isShiny.value = shiny
    }

    fun addToTeam(teamId: Long?, replaceSlotIndex: Int? = null) {
        viewModelScope.launch {
            teamRepository.addPokemonToTeam(
                teamId = teamId,
                pokemonId = pokemonId,
                isShiny = isShiny.value,
                replaceSlotIndex = replaceSlotIndex
            )
            val label = if (isShiny.value) "Shiny version added to your team!" else "Added to your battle team!"
            addedMessage.value = label
        }
    }

    fun clearMessage() {
        addedMessage.value = null
    }
}
