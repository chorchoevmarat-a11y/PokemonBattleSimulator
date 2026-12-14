package com.example.pokemonbattle.ui.battle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pokemonbattle.domain.model.BattleCombatant
import com.example.pokemonbattle.domain.model.BattleOutcome
import com.example.pokemonbattle.domain.model.BattleState
import com.example.pokemonbattle.domain.model.PokemonMove
import com.example.pokemonbattle.ui.components.ErrorView
import com.example.pokemonbattle.ui.components.LoadingView
import com.example.pokemonbattle.ui.components.PokemonArtwork
import com.example.pokemonbattle.ui.components.UiState
import com.example.pokemonbattle.ui.theme.onTypeColor
import com.example.pokemonbattle.ui.theme.typeColor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BattleScreen(
    onBack: () -> Unit,
    viewModel: BattleViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var menuMode by rememberSaveable { mutableStateOf("ROOT") }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.setPaused(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.setPaused(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("2D Battle Arena") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit battle")
                    }
                }
            )
        }
    ) { innerPadding ->
        when (val s = state) {
            UiState.Loading -> LoadingView(Modifier.padding(innerPadding))
            is UiState.Error -> ErrorView(s.message, onRetry = viewModel::startBattle, modifier = Modifier.padding(innerPadding))
            UiState.Empty -> ErrorView("Battle unavailable.", onRetry = onBack, modifier = Modifier.padding(innerPadding), actionLabel = "Go back")
            is UiState.Success -> {
                val battle = s.data
                Classic2DBattleContent(
                    battle = battle,
                    menuMode = menuMode,
                    onMenuModeChange = { menuMode = it },
                    onMove = { move ->
                        menuMode = "ROOT"
                        viewModel.useMove(move)
                    },
                    onUseItem = { itemId ->
                        menuMode = "ROOT"
                        viewModel.useItem(itemId)
                    },
                    onSwitch = { index ->
                        menuMode = "ROOT"
                        viewModel.switchTo(index)
                    },
                    onRunOrFinish = onBack,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                )
            }
        }
    }
}

@Composable
private fun Classic2DBattleContent(
    battle: BattleState,
    menuMode: String,
    onMenuModeChange: (String) -> Unit,
    onMove: (PokemonMove) -> Unit,
    onUseItem: (String) -> Unit,
    onSwitch: (Int) -> Unit,
    onRunOrFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playerX = remember { Animatable(0f) }
    val enemyX = remember { Animatable(0f) }
    val playerFlash = remember { Animatable(1f) }
    val enemyFlash = remember { Animatable(1f) }

    // The attacker lunges, then the target shakes and blinks while its HP bar drains.
    LaunchedEffect(battle.actionId) {
        val byPlayer = battle.playerAttacking ?: return@LaunchedEffect
        val attacker = if (byPlayer) playerX else enemyX
        val target = if (byPlayer) enemyX else playerX
        val targetFlash = if (byPlayer) enemyFlash else playerFlash
        val forward = if (byPlayer) 90f else -90f
        attacker.animateTo(forward, tween(180))
        attacker.animateTo(0f, tween(180))
        repeat(3) {
            targetFlash.snapTo(0.15f)
            target.animateTo(-22f, tween(50))
            targetFlash.snapTo(1f)
            target.animateTo(22f, tween(50))
        }
        target.animateTo(0f, tween(50))
    }

    // A fainted Pokémon fades out; a newly sent out one grows in.
    val playerPresence by animateFloatAsState(
        targetValue = if (battle.activePlayer.isFainted) 0f else 1f,
        animationSpec = tween(400, delayMillis = if (battle.activePlayer.isFainted) 700 else 0),
        label = "Your Pokémon fainting"
    )
    val enemyPresence by animateFloatAsState(
        targetValue = if (battle.activeTrainer.isFainted) 0f else 1f,
        animationSpec = tween(400, delayMillis = if (battle.activeTrainer.isFainted) 700 else 0),
        label = "Trainer Pokémon fainting"
    )
    val playerEntry = remember(battle.playerActiveIndex) { Animatable(0.3f) }
    val enemyEntry = remember(battle.trainerActiveIndex) { Animatable(0.3f) }
    LaunchedEffect(playerEntry) { playerEntry.animateTo(1f, tween(350)) }
    LaunchedEffect(enemyEntry) { enemyEntry.animateTo(1f, tween(350)) }

    val turfColor = MaterialTheme.colorScheme.tertiaryContainer
    val turfStroke = MaterialTheme.colorScheme.tertiary
    val stageBg = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Classic 2D Battle Stage (GBA/DS diagonal layout)
        Card(
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = stageBg),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Elliptical 2D battle turf platforms
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        color = turfColor,
                        topLeft = Offset(size.width * 0.48f, size.height * 0.28f),
                        size = Size(size.width * 0.48f, size.height * 0.16f)
                    )
                    drawOval(
                        color = turfStroke,
                        topLeft = Offset(size.width * 0.04f, size.height * 0.78f),
                        size = Size(size.width * 0.52f, size.height * 0.16f),
                        alpha = 0.28f
                    )
                }

                // Top-left: Opponent Trainer HUD
                RetroHudBox(
                    title = "${battle.trainer.name}'s ${battle.activeTrainer.pokemon.name}",
                    combatant = battle.activeTrainer,
                    squad = battle.trainerSquad,
                    showExactHp = false,
                    modifier = Modifier.align(Alignment.TopStart).fillMaxWidth(0.56f)
                )

                // Top-right: Opponent Front Pixel Sprite
                PokemonArtwork(
                    url = battle.activeTrainer.pokemon.frontSpriteUrl,
                    name = battle.activeTrainer.pokemon.name,
                    pixelated = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 18.dp, end = 12.dp)
                        .size(124.dp)
                        .offset { IntOffset(enemyX.value.roundToInt(), 0) }
                        .graphicsLayer {
                            alpha = enemyFlash.value * enemyPresence
                            scaleX = enemyEntry.value
                            scaleY = enemyEntry.value
                        }
                )

                // Bottom-left: Player Trainer Avatar + Back Pixel Sprite
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = "Your Trainer avatar",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    PokemonArtwork(
                        url = battle.activePlayer.pokemon.activeBackSprite,
                        name = "${battle.activePlayer.pokemon.name} back view",
                        pixelated = true,
                        modifier = Modifier
                            .size(134.dp)
                            .offset { IntOffset(playerX.value.roundToInt(), 0) }
                            .graphicsLayer {
                                alpha = playerFlash.value * playerPresence
                                scaleX = playerEntry.value
                                scaleY = playerEntry.value
                            }
                    )
                }

                // Bottom-right: Player HUD
                RetroHudBox(
                    title = battle.activePlayer.pokemon.name + if (battle.activePlayer.pokemon.isShiny) " ★" else "",
                    combatant = battle.activePlayer,
                    squad = battle.playerSquad,
                    showExactHp = true,
                    modifier = Modifier.align(Alignment.BottomEnd).fillMaxWidth(0.54f)
                )
            }
        }

        // Classic RPG Dialogue Box
        AnimatedVisibility(visible = battle.log.isNotEmpty()) {
            Card(
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    battle.log.takeLast(2).forEach { line ->
                        Text(text = line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Classic Pokémon Command Menu (FIGHT / BAG / POKÉMON / RUN), dimmed while a turn plays
        Column(modifier = Modifier.alpha(if (battle.isAnimating) 0.4f else 1f)) {
        if (battle.outcome == BattleOutcome.ONGOING) {
            when (menuMode) {
                "FIGHT" -> {
                    val moves = battle.activePlayer.pokemon.moves
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        moves.chunked(2).forEach { rowMoves ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                rowMoves.forEach { move ->
                                    Button(
                                        onClick = { onMove(move) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = typeColor(move.type),
                                            contentColor = onTypeColor(move.type)
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(move.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(move.type.uppercase(), style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { onMenuModeChange("ROOT") }, modifier = Modifier.fillMaxWidth()) {
                            Text("BACK")
                        }
                    }
                }
                "BAG" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Scrolls, so a full bag never squeezes the battle field away.
                        Column(
                            modifier = Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            battle.bagItems.forEach { item ->
                                OutlinedButton(
                                    enabled = item.count > 0,
                                    onClick = { onUseItem(item.id) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    PokemonArtwork(
                                        url = item.pictureUrl,
                                        name = item.name,
                                        pixelated = true,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text("${item.name} x${item.count}", maxLines = 1)
                                        Text(
                                            "${item.rarity.label} · ${item.description}",
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(onClick = { onMenuModeChange("ROOT") }, modifier = Modifier.fillMaxWidth()) {
                            Text("BACK")
                        }
                    }
                }
                "PARTY" -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            battle.playerSquad.forEachIndexed { idx, member ->
                                OutlinedButton(
                                    enabled = idx != battle.playerActiveIndex && !member.isFainted,
                                    onClick = { onSwitch(idx) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("${member.pokemon.name.take(8)} (${member.currentHp})")
                                }
                            }
                        }
                        OutlinedButton(onClick = { onMenuModeChange("ROOT") }, modifier = Modifier.fillMaxWidth()) {
                            Text("BACK")
                        }
                    }
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onMenuModeChange("FIGHT") },
                                modifier = Modifier.weight(1f)
                            ) { Text("FIGHT") }

                            Button(
                                onClick = { onMenuModeChange("BAG") },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                                modifier = Modifier.weight(1f)
                            ) { Text("BAG") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { onMenuModeChange("PARTY") },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                                modifier = Modifier.weight(1f)
                            ) { Text("POKÉMON") }

                            OutlinedButton(
                                onClick = onRunOrFinish,
                                modifier = Modifier.weight(1f)
                            ) { Text("RUN") }
                        }
                    }
                }
            }
        } else {
            Button(onClick = onRunOrFinish, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (battle.outcome == BattleOutcome.PLAYER_WON) "VICTORY! CLAIM BADGE"
                    else "DEFEAT — RETURN TO LADDER"
                )
            }
        }
        }
    }
}

@Composable
private fun RetroHudBox(
    title: String,
    combatant: BattleCombatant,
    squad: List<BattleCombatant>,
    showExactHp: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedHp by animateFloatAsState(
        targetValue = combatant.hpFraction,
        // Starts draining once the hit lands.
        animationSpec = tween(600, delayMillis = 360),
        label = "Retro HP bar"
    )
    val barColor = if (combatant.hpFraction > 0.3f) {
        MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.error
    }

    Card(
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                // The name takes the space left over, so long names wrap instead of pushing the team dots out.
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    squad.forEach { member ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (!member.isFainted) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
            }
            LinearProgressIndicator(
                progress = { animatedHp },
                color = barColor,
                modifier = Modifier.fillMaxWidth().height(7.dp)
            )
            if (showExactHp) {
                Text(
                    text = "HP ${combatant.currentHp}/${combatant.maxHp}",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
