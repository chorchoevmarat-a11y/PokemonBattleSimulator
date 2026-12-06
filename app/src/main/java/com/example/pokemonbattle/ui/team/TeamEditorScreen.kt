package com.example.pokemonbattle.ui.team

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.domain.model.Pokemon

@Composable
fun TeamEditorRoute(
    teamId: Long?,
    onDone: () -> Unit,
    viewModel: TeamEditorViewModel = hiltViewModel()
) {
    val pokemonList by viewModel.availablePokemon.collectAsStateWithLifecycle()
    val error by viewModel.validationError.collectAsStateWithLifecycle()

    TeamEditorScreen(
        availablePokemon = pokemonList,
        validationError = error,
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
    onSave: (name: String, note: String, selectedIds: List<Int>) -> Unit
) {
    var teamName by rememberSaveable { mutableStateOf("") }
    var strategyNote by rememberSaveable { mutableStateOf("") }
    var selectedIds by rememberSaveable { mutableStateOf(listOf<Int>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Team Editor") },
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
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(availablePokemon, key = { it.id }) { p ->
                    val checked = selectedIds.contains(p.id)
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            selectedIds = if (checked) selectedIds - p.id
                            else if (selectedIds.size < 3) selectedIds + p.id
                            else selectedIds
                        }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text("${p.name} (${p.primaryType})", modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            Button(
                onClick = { onSave(teamName, strategyNote, selectedIds) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Team")
            }
        }
    }
}
