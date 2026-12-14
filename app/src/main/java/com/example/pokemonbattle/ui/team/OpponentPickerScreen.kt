package com.example.pokemonbattle.ui.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Choose the 3 Pokémon you want to fight against. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpponentPickerScreen(
    onBack: () -> Unit,
    onStart: (opponentIds: List<Int>) -> Unit,
    viewModel: TeamEditorViewModel = hiltViewModel()
) {
    val availablePokemon by viewModel.availablePokemon.collectAsStateWithLifecycle()
    val allPokemon by viewModel.allPokemon.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    var selectedIds by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Custom Opponent") },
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
            Text(
                text = "Pick the 3 Pokémon to battle against (${selectedIds.size}/3 selected)",
                style = MaterialTheme.typography.titleSmall
            )
            PokemonPicker(
                selectedIds = selectedIds,
                onSelectedChange = { selectedIds = it },
                availablePokemon = availablePokemon,
                allPokemon = allPokemon,
                searchQuery = searchQuery,
                onSearchChange = viewModel::updateSearch
            )
            Button(
                enabled = selectedIds.size == 3,
                onClick = { onStart(selectedIds) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Battle")
            }
        }
    }
}
