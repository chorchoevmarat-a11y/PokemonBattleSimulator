package com.example.pokemonbattle.ui.pokedex

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.domain.model.Pokemon
import com.example.pokemonbattle.domain.model.UNKNOWN_TYPE
import com.example.pokemonbattle.ui.components.EmptyView
import com.example.pokemonbattle.ui.components.ErrorView
import com.example.pokemonbattle.ui.components.LoadingView
import com.example.pokemonbattle.ui.components.PokemonArtwork
import com.example.pokemonbattle.ui.components.UiState

@Composable
fun PokedexRoute(
    onPokemonClick: (Int) -> Unit,
    viewModel: PokedexViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onAppResumed() }
    PokedexScreen(
        state = state,
        onTypeSelected = viewModel::selectType,
        onRefresh = viewModel::refresh,
        onPokemonClick = onPokemonClick,
        onSearchQueryChange = viewModel::updateSearch,
        onGenerationSelected = viewModel::selectGeneration
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PokedexScreen(
    state: UiState<PokedexData>,
    onTypeSelected: (String?) -> Unit,
    onRefresh: () -> Unit,
    onPokemonClick: (Int) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onGenerationSelected: (Int?) -> Unit = {}
) {
    Scaffold(
        topBar = {
            val countLabel = (state as? UiState.Success)?.data?.let { " (${it.pokemon.size}/${it.totalCount})" } ?: ""
            TopAppBar(
                title = { Text("Pokédex$countLabel") },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Pokédex")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (state) {
                UiState.Loading -> LoadingView()
                is UiState.Error -> ErrorView(message = state.message, onRetry = onRefresh)
                UiState.Empty -> EmptyView("No Pokémon cached yet.", "Fetch Pokédex", onRefresh)
                is UiState.Success -> {
                    OutlinedTextField(
                        value = state.data.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search all Pokémon by name or #...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (state.data.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                    // Generation filter chips (All + Gen 1 Kanto through Gen 9 Paldea)
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = state.data.selectedGeneration == null,
                                onClick = { onGenerationSelected(null) },
                                label = { Text("All Gens") }
                            )
                        }
                        items(PokemonGeneration.entries) { gen ->
                            FilterChip(
                                selected = state.data.selectedGeneration == gen.number,
                                onClick = { onGenerationSelected(gen.number) },
                                label = { Text(gen.label) }
                            )
                        }
                    }
                    // Type filter chips
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.data.availableTypes) { type ->
                            FilterChip(
                                selected = state.data.selectedType == type,
                                onClick = { onTypeSelected(type) },
                                label = { Text(type.replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 150.dp),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.data.pokemon, key = { it.id }) { pokemon ->
                            PokemonGridCard(pokemon = pokemon, onClick = { onPokemonClick(pokemon.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PokemonGridCard(pokemon: Pokemon, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PokemonArtwork(
                url = pokemon.frontSpriteUrl,
                name = pokemon.name,
                pixelated = true,
                modifier = Modifier.size(88.dp)
            )
            Text(text = pokemon.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "#${pokemon.id}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pokemon.primaryType != UNKNOWN_TYPE) {
                    Text(
                        text = pokemon.typeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
