package com.example.pokemonbattle.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.ui.components.ErrorView
import com.example.pokemonbattle.ui.components.LoadingView
import com.example.pokemonbattle.ui.components.PokemonArtwork
import com.example.pokemonbattle.ui.components.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PokemonDetailScreen(
    onBack: () -> Unit,
    onPokemonClick: (Int) -> Unit = {},
    viewModel: PokemonDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTeamDialog by remember { mutableStateOf(false) }

    val successData = (state as? UiState.Success)?.data
    LaunchedEffect(successData?.addedMessage) {
        val msg = successData?.addedMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(successData?.pokemon?.name ?: "Pokémon Detail") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Navigate back")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val s = state) {
            UiState.Loading -> LoadingView(Modifier.padding(innerPadding))
            is UiState.Error -> ErrorView(s.message, onRetry = viewModel::loadFullDetails, modifier = Modifier.padding(innerPadding))
            UiState.Empty -> ErrorView("No data available.", onRetry = onBack, modifier = Modifier.padding(innerPadding), actionLabel = "Go back")
            is UiState.Success -> {
                val data = s.data
                val p = data.pokemon
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Sprite + Shiny toggle
                    PokemonArtwork(
                        url = p.activeFrontSprite,
                        name = p.name,
                        pixelated = true,
                        modifier = Modifier.size(156.dp)
                    )
                    Text(
                        text = "#${p.id} ${p.name}" + if (data.isShiny) " ★" else "",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "TYPE: ${p.primaryType.uppercase()}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = !data.isShiny,
                            onClick = { viewModel.toggleShiny(false) },
                            label = { Text("Normal") }
                        )
                        FilterChip(
                            selected = data.isShiny,
                            onClick = { viewModel.toggleShiny(true) },
                            leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Shiny") }
                        )
                    }

                    // Choose directly from Pokédex for your team
                    Button(
                        onClick = {
                            if (data.teams.isEmpty()) {
                                viewModel.addToTeam(teamId = null)
                            } else {
                                showTeamDialog = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.size(6.dp))
                        Text(if (data.isShiny) "Add Shiny ${p.name} to Team" else "Add ${p.name} to Team")
                    }

                    // Base Stats
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Base Stats", style = MaterialTheme.typography.titleMedium)
                        AnimatedStatBar("HP", p.hp)
                        AnimatedStatBar("ATTACK", p.attack)
                        AnimatedStatBar("DEFENSE", p.defense)
                        AnimatedStatBar("SPEED", p.speed)
                    }

                    // Real Named Attacks
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Battle Attacks", style = MaterialTheme.typography.titleMedium)
                        p.moves.chunked(2).forEach { rowMoves ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                rowMoves.forEach { move ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(move.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                            Text(
                                                "${move.type.uppercase()} · PWR ${move.power}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Evolution Chain
                    val evolutions = data.speciesInfo?.evolutions.orEmpty()
                    if (evolutions.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Evolutions (tap to view & pick)", style = MaterialTheme.typography.titleMedium)
                            LazyRow(
                                contentPadding = PaddingValues(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(evolutions, key = { it.id }) { evo ->
                                    val isCurrent = evo.id == p.id
                                    Card(
                                        border = BorderStroke(
                                            if (isCurrent) 2.dp else 1.dp,
                                            if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier.clickable {
                                            if (!isCurrent) onPokemonClick(evo.id)
                                        }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            PokemonArtwork(evo.spriteUrl, evo.name, pixelated = true, modifier = Modifier.size(64.dp))
                                            Text(evo.name, style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // All Versions / Forms (Mega, Gigantamax, Alolan, Galarian, Hisuian, etc.)
                    val forms = data.speciesInfo?.forms.orEmpty()
                    if (forms.size > 1) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("All Versions & Forms (${forms.size})", style = MaterialTheme.typography.titleMedium)
                            LazyRow(
                                contentPadding = PaddingValues(end = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(forms, key = { it.id }) { form ->
                                    val isCurrent = form.id == p.id
                                    Card(
                                        border = BorderStroke(
                                            if (isCurrent) 2.dp else 1.dp,
                                            if (isCurrent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier.clickable {
                                            if (!isCurrent) onPokemonClick(form.id)
                                        }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            PokemonArtwork(form.spriteUrl, form.name, pixelated = true, modifier = Modifier.size(64.dp))
                                            Text(form.name, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (showTeamDialog) {
                    PickTeamDialog(
                        teams = data.teams,
                        pokemonName = p.name,
                        onDismiss = { showTeamDialog = false },
                        onSelectTeam = { teamId, slot ->
                            showTeamDialog = false
                            viewModel.addToTeam(teamId, slot)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PickTeamDialog(
    teams: List<BattleTeam>,
    pokemonName: String,
    onDismiss: () -> Unit,
    onSelectTeam: (teamId: Long?, replaceSlotIndex: Int?) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add $pokemonName to a Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                teams.forEach { team ->
                    if (team.members.size < 3) {
                        Button(
                            onClick = { onSelectTeam(team.teamId, null) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${team.teamName} (${team.members.size}/3)")
                        }
                    } else {
                        Text(team.teamName, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            team.members.forEachIndexed { idx, member ->
                                OutlinedButton(
                                    onClick = { onSelectTeam(team.teamId, idx) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                                ) {
                                    Text("Swap ${member.name.take(7)}", maxLines = 1, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { onSelectTeam(null, null) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Start New Squad")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AnimatedStatBar(label: String, value: Int) {
    val progress by animateFloatAsState(
        targetValue = (value / 150f).coerceIn(0f, 1f),
        label = "$label stat bar"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = "$label: $value", style = MaterialTheme.typography.labelLarge)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp)
        )
    }
}
