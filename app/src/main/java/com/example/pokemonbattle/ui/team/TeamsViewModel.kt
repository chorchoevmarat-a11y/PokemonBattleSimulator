package com.example.pokemonbattle.ui.team

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.data.repository.TrainerRepository
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.Trainer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TeamsUiState(
    val teams: List<BattleTeam> = emptyList(),
    val trainers: List<Trainer> = emptyList(),
    val selectedTeamId: Long? = null
)

@HiltViewModel
class TeamsViewModel @Inject constructor(
    private val teamRepository: TeamRepository,
    private val trainerRepository: TrainerRepository
) : ViewModel() {

    private val selectedTeamId = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<TeamsUiState> = combine(
        teamRepository.observeTeams(),
        trainerRepository.observeTrainers(),
        selectedTeamId
    ) { teams, trainers, selected ->
        val activeId = selected?.takeIf { id -> teams.any { it.teamId == id } } ?: teams.firstOrNull()?.teamId
        TeamsUiState(teams = teams, trainers = trainers, selectedTeamId = activeId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TeamsUiState())

    init {
        viewModelScope.launch { trainerRepository.ensureDefaultTrainers() }
    }

    fun selectTeam(teamId: Long) {
        selectedTeamId.value = teamId
    }

    fun deleteTeam(teamId: Long) {
        viewModelScope.launch { teamRepository.deleteTeam(teamId) }
    }
}

@HiltViewModel
class TeamEditorViewModel @Inject constructor(
    private val teamRepository: TeamRepository,
    pokemonRepository: PokemonRepository
) : ViewModel() {

    val allPokemon: StateFlow<List<Pokemon>> = pokemonRepository.observePokedex()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    /** The Pokémon matching the search box, by name, number or type. */
    val availablePokemon: StateFlow<List<Pokemon>> =
        combine(pokemonRepository.observePokedex(), _searchQuery) { list, query ->
            val q = query.trim().lowercase().removePrefix("#")
            if (q.isEmpty()) {
                list
            } else {
                list.filter {
                    q in it.name.lowercase() || it.id.toString() == q ||
                        q == it.primaryType || q == it.secondaryType
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    private val _validationError = MutableStateFlow<String?>(null)
    val validationError: StateFlow<String?> = _validationError

    private val _existingTeam = MutableStateFlow<BattleTeam?>(null)
    /** The team being edited, or null when creating a new one. */
    val existingTeam: StateFlow<BattleTeam?> = _existingTeam

    fun loadTeam(teamId: Long?) {
        if (teamId == null) return
        viewModelScope.launch { _existingTeam.value = teamRepository.getTeam(teamId) }
    }

    fun saveTeam(
        teamId: Long?,
        name: String,
        note: String,
        selectedIds: List<Int>,
        onSaved: () -> Unit
    ) {
        if (name.isBlank()) {
            _validationError.value = "Please enter a team name."
            return
        }
        if (selectedIds.size != 3) {
            _validationError.value = "Select exactly 3 Pokémon for your battle squad."
            return
        }
        _validationError.value = null
        viewModelScope.launch {
            teamRepository.saveTeam(teamId, name, note, selectedIds)
            onSaved()
        }
    }
}
