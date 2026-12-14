package com.example.pokemonbattle.ui.battle

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pokemonbattle.data.repository.PokemonRepository
import com.example.pokemonbattle.data.repository.TeamRepository
import com.example.pokemonbattle.data.repository.TrainerRepository
import com.example.pokemonbattle.domain.BattleEngine
import com.example.pokemonbattle.domain.model.BattleFrame
import com.example.pokemonbattle.domain.model.BattleOutcome
import com.example.pokemonbattle.domain.model.BattleState
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.domain.model.CUSTOM_TRAINER_ID
import com.example.pokemonbattle.domain.model.customTrainer
import com.example.pokemonbattle.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** How long each step of a turn stays on screen. */
private const val STEP_MILLIS = 1_200L

@HiltViewModel
class BattleViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val teamRepository: TeamRepository,
    private val trainerRepository: TrainerRepository,
    private val pokemonRepository: PokemonRepository
) : ViewModel() {

    private val teamId: Long = checkNotNull(savedStateHandle["teamId"])
    private val trainerId: Int = checkNotNull(savedStateHandle["trainerId"])
    /** The squad picked for a custom battle, as comma-separated Dex numbers. */
    private val opponentIds: List<Int> = savedStateHandle.get<String>("opponents")
        ?.split(",")?.mapNotNull(String::toIntOrNull).orEmpty()

    private val _uiState = MutableStateFlow<UiState<BattleState>>(UiState.Loading)
    val uiState: StateFlow<UiState<BattleState>> = _uiState.asStateFlow()

    init {
        startBattle()
    }

    fun startBattle() {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            val team = teamRepository.getTeam(teamId)
            val trainer = if (trainerId == CUSTOM_TRAINER_ID) {
                customTrainer(opponentIds).takeIf { opponentIds.isNotEmpty() }
            } else {
                trainerRepository.getTrainer(trainerId)
            }
            if (team == null || team.members.isEmpty() || trainer == null) {
                _uiState.value = UiState.Error("Could not load team or Trainer for battle.")
                return@launch
            }
            // Guarantee every evolution/form in both squads has its real PokéAPI stats & 4 named attacks loaded
            val hydratedPlayer = team.members.map { member ->
                val detailed = pokemonRepository.ensurePokemonDetailed(member.id).getOrNull() ?: member
                detailed.copy(isShiny = member.isShiny)
            }
            val hydratedTrainer = trainer.squadIds.mapNotNull { id ->
                pokemonRepository.ensurePokemonDetailed(id).getOrNull()
            }
            // A custom squad must be exactly what the player picked.
            val incomplete = trainerId == CUSTOM_TRAINER_ID && hydratedTrainer.size < trainer.squadIds.size
            if (hydratedTrainer.isEmpty() || incomplete) {
                _uiState.value = UiState.Error("Trainer Pokémon not cached yet. Refresh Pokédex first.")
                return@launch
            }
            _uiState.value = UiState.Success(
                BattleEngine.createInitialState(trainer, hydratedPlayer, hydratedTrainer)
            )
        }
    }

    fun useMove(move: PokemonMove) = playTurn { state, onFrame ->
        BattleEngine.executePlayerMove(state, move, onFrame = onFrame)
    }

    fun useItem(itemId: String) = playTurn { state, onFrame ->
        BattleEngine.useItem(state, itemId, onFrame = onFrame)
    }

    fun switchTo(index: Int) = playTurn { state, onFrame ->
        BattleEngine.switchPlayerPokemon(state, index, onFrame = onFrame)
    }

    /** Resolves the whole turn at once, then shows it step by step. */
    private fun playTurn(turn: (BattleState, (BattleFrame) -> Unit) -> BattleState) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.isAnimating) return
        val frames = mutableListOf<BattleFrame>()
        val next = turn(current) { frames += it }
        if (next == current) return
        viewModelScope.launch {
            var actionId = current.actionId
            frames.forEach { frame ->
                show(frame.state.copy(isAnimating = true, playerAttacking = frame.playerAttacking, actionId = ++actionId))
                delay(STEP_MILLIS)
            }
            show(next.copy(isAnimating = false, playerAttacking = null, actionId = actionId))
            if (next.outcome == BattleOutcome.PLAYER_WON) {
                trainerRepository.markDefeated(next.trainer.trainerId)
            }
        }
    }

    /** Keeps the paused flag, which can change while a turn is playing. */
    private fun show(state: BattleState) {
        val paused = (_uiState.value as? UiState.Success)?.data?.isPaused ?: false
        _uiState.value = UiState.Success(state.copy(isPaused = paused))
    }

    /** The app went to the background (paused) or came back (resumed). */
    fun setPaused(paused: Boolean) {
        val current = (_uiState.value as? UiState.Success)?.data ?: return
        if (current.isPaused == paused) return
        val log = if (!paused) current.log + "Welcome back! The battle resumes." else current.log
        _uiState.value = UiState.Success(current.copy(isPaused = paused, log = log.takeLast(6)))
    }
}
