package com.example.pokemonbattle.ui.team

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.ui.components.PokemonArtwork

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    onCreateTeam: () -> Unit,
    onEditTeam: (Long) -> Unit,
    onStartBattle: (teamId: Long, trainerId: Int) -> Unit,
    onCustomBattle: (teamId: Long) -> Unit,
    viewModel: TeamsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Battle & Teams") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateTeam) {
                Icon(Icons.Default.Add, contentDescription = "Create new team")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            // Extra space at the bottom so the + button never covers the last Battle button.
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("YOUR 3-POKÉMON TEAMS", style = MaterialTheme.typography.titleMedium)
            }
            if (state.teams.isEmpty()) {
                item {
                    Text(
                        text = "No teams yet. Tap + to build a 3-Pokémon squad!",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.teams, key = { it.teamId }) { team ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp).fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.selectedTeamId == team.teamId,
                                onClick = { viewModel.selectTeam(team.teamId) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(team.teamName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    team.members.joinToString(" · ") { it.name },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onEditTeam(team.teamId) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit ${team.teamName}")
                            }
                            IconButton(onClick = { viewModel.deleteTeam(team.teamId) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete ${team.teamName}")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "GYM TRAINER LADDER",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            item {
                Button(
                    enabled = state.selectedTeamId != null,
                    onClick = { state.selectedTeamId?.let(onCustomBattle) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("CUSTOM BATTLE: PICK YOUR OPPONENT")
                }
            }
            items(state.trainers, key = { it.trainerId }) { trainer ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PokemonArtwork(
                            url = trainer.pictureUrl,
                            name = trainer.name,
                            pixelated = true,
                            modifier = Modifier.padding(end = 10.dp).size(64.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val badge = if (trainer.isDefeated) " [BADGE]" else ""
                            Text("${trainer.name}$badge", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${trainer.title} · ${trainer.specialtyType.uppercase()} type · ${trainer.difficulty.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            enabled = state.selectedTeamId != null,
                            onClick = {
                                state.selectedTeamId?.let { teamId ->
                                    onStartBattle(teamId, trainer.trainerId)
                                }
                            }
                        ) {
                            Text("BATTLE")
                        }
                    }
                }
            }
        }
    }
}
