package com.example.pokemonbattle.ui.team

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.domain.model.BattleTeam
import com.example.pokemonbattle.domain.model.Pokemon

@Composable
fun TeamEditorRoute(
    teamId: Long?,
    onDone: () -> Unit,
    viewModel: TeamEditorViewModel = hiltViewModel()
) {
    val pokemonList by viewModel.availablePokemon.collectAsStateWithLifecycle()
    val error by viewModel.validationError.collectAsStateWithLifecycle()
    val existingTeam by viewModel.existingTeam.collectAsStateWithLifecycle()
    val allPokemon by viewModel.allPokemon.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    LaunchedEffect(teamId) { viewModel.loadTeam(teamId) }

    TeamEditorScreen(
        availablePokemon = pokemonList,
        validationError = error,
        initialTeam = existingTeam,
        allPokemon = allPokemon,
        searchQuery = searchQuery,
        onSearchChange = viewModel::updateSearch,
        onBack = onDone,
        onSave = { name, note, ids ->
            viewModel.saveTeam(teamId, name, note, ids, onDone)
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamEditorScreen(
    availablePokemon: List<Pokemon>,
    validationError: String?,
    onBack: () -> Unit,
    onSave: (name: String, note: String, selectedIds: List<Int>) -> Unit,
    initialTeam: BattleTeam? = null,
    allPokemon: List<Pokemon> = availablePokemon,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {}
) {
    // Keyed by the loaded team so the form is pre-filled once an existing team arrives.
    var teamName by rememberSaveable(initialTeam?.teamId) { mutableStateOf(initialTeam?.teamName ?: "") }
    var strategyNote by rememberSaveable(initialTeam?.teamId) { mutableStateOf(initialTeam?.strategyNote ?: "") }
    var selectedIds by rememberSaveable(initialTeam?.teamId) {
        mutableStateOf<List<Int>>(initialTeam?.members?.map { it.id }.orEmpty())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (initialTeam != null) "Edit Team" else "Team Editor") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = teamName,
                onValueChange = { teamName = it },
                label = { Text("Team Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = strategyNote,
                onValueChange = { strategyNote = it },
                label = { Text("Strategy Note (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            if (validationError != null) {
                Text(text = validationError, color = MaterialTheme.colorScheme.error)
            }
            Text(
                text = "Pick 3 Pokémon (${selectedIds.size}/3 selected)",
                style = MaterialTheme.typography.titleSmall
            )
            PokemonPicker(
                selectedIds = selectedIds,
                onSelectedChange = { selectedIds = it },
                availablePokemon = availablePokemon,
                allPokemon = allPokemon,
                searchQuery = searchQuery,
                onSearchChange = onSearchChange
            )
            Button(
                onClick = { onSave(teamName, strategyNote, selectedIds) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Team")
            }
        }
    }
}

/** The picked chips, search box and checklist for choosing up to 3 Pokémon. */
@Composable
internal fun ColumnScope.PokemonPicker(
    selectedIds: List<Int>,
    onSelectedChange: (List<Int>) -> Unit,
    availablePokemon: List<Pokemon>,
    allPokemon: List<Pokemon>,
    searchQuery: String,
    onSearchChange: (String) -> Unit
) {
    if (selectedIds.isNotEmpty()) {
        // The picks stay visible while searching; tap one to remove it.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(selectedIds, key = { it }) { id ->
                val name = allPokemon.find { it.id == id }?.name ?: "#$id"
                InputChip(
                    selected = true,
                    onClick = { onSelectedChange(selectedIds - id) },
                    label = { Text(name) },
                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove $name") }
                )
            }
        }
    }
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search name, # or type") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                }
            }
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    if (availablePokemon.isEmpty()) {
        Text(
            text = if (searchQuery.isNotBlank()) "No Pokémon match your search."
            else "No Pokémon cached yet. Open the Pokédex while online to download them.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    } else {
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(availablePokemon, key = { it.id }) { p ->
                val checked = selectedIds.contains(p.id)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (checked) onSelectedChange(selectedIds - p.id)
                        else if (selectedIds.size < 3) onSelectedChange(selectedIds + p.id)
                    }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text("${p.name} (${p.typeLabel.lowercase()})", modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}
