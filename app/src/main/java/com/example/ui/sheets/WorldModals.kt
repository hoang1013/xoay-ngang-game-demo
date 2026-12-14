package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Eco
import com.example.model.planting.PlantSeedType
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.SpeciesId
import com.example.model.WorldUiState
import com.example.ui.theme.CardAccentPalette
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestMuted
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen

@Composable
fun WoodenChestModal(
    state: WorldUiState,
    onTapLetter: (String) -> Unit,
    onPlantKnowledgeSeed: () -> Unit,
    onSelectPlantSeed: (PlantSeedType) -> Unit,
    onPlantSeedLockedHint: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x780D1B12))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            val maxDialogHeight = (maxHeight - 8.dp).coerceAtLeast(240.dp)
            Surface(
                color = Color(0xFFFFFCF5),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(2.5.dp, Color(0xFF7B5639)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth(0.92f)
                    .heightIn(max = maxDialogHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    // Sticky compact header with open iron-bound wooden chest art
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.chest_open),
                            contentDescription = stringResource(R.string.chest_title),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(48.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.chest_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = ForestInk,
                            )
                            Text(
                                text = stringResource(R.string.chest_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = ForestMuted,
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = HoneyOrange.copy(alpha = 0.16f),
                                contentColor = HoneyOrange,
                            ),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.parent_close),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // Scrollable landscape body (seeds + 6-column letter grid)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        // Knowledge Tree Seeds row (70%)
                        if (state.chestSeeds > 0) {
                            Surface(
                                color = LeafGreen.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onPlantKnowledgeSeed()
                                        onDismiss()
                                    }
                                    .testTag("chest_plant_seed"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Rounded.Eco, contentDescription = null, tint = LeafGreen, modifier = Modifier.size(28.dp))
                                    Text(
                                        text = if (state.isTreeDead) {
                                            "Hạt giống Cây Tri Thức (x${state.chestSeeds}) — Chạm trồng lại cây!"
                                        } else {
                                            "Hạt giống Cây Tri Thức (x${state.chestSeeds}) — Chạm bón cây!"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ForestInk,
                                    )
                                }
                            }
                        }

                        // 5-type Plant Seed Inventory Section (Mushroom, Vine, Meadow Flower, Reed Grass, Dandelion)
                        PlantSeedChestSection(
                            state = state,
                            onSelectPlantSeed = { seedType ->
                                onSelectPlantSeed(seedType)
                                onDismiss()
                            },
                            onLockedHint = onPlantSeedLockedHint,
                        )

                        val collected = state.chestLetters.toList().sorted()
                        if (collected.isEmpty()) {
                            Surface(
                                color = Color(0xFFF6F2E6),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.chest_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ForestMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        } else {
                            val rows = remember(collected) { collected.chunked(6) }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                rows.forEach { rowLetters ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        rowLetters.forEach { letter ->
                                            val accent = CardAccentPalette[letter.hashCode().let { if (it < 0) -it else it } % CardAccentPalette.size]
                                            val qty = state.letterCounts[letter] ?: 1
                                            Surface(
                                                color = accent.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(2.dp, accent),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(54.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { onTapLetter(letter) }
                                                    .testTag("chest_letter_$letter"),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = letter,
                                                        fontSize = 23.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = accent,
                                                    )
                                                    if (qty > 1) {
                                                        Surface(
                                                            color = accent,
                                                            shape = CircleShape,
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .padding(3.dp),
                                                        ) {
                                                            Text(
                                                                text = "x$qty",
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = Color.White,
                                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        repeat(6 - rowLetters.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Sticky bottom Close action (never clipped at 360dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = HoneyOrange, contentColor = Color.White),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(stringResource(R.string.parent_close))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreatureJournalModal(
    state: WorldUiState,
    onPlaySpeciesSound: (SpeciesId) -> Unit,
    onSpeakPrompt: (String) -> Unit,
    onMasteredSpecies: (SpeciesId) -> Unit,
    onDismiss: () -> Unit,
    onPageTurn: (Int) -> Unit = {},
    parrotVoiceEngine: com.example.audio.ParrotVoiceMimicEngine? = null,
    audioManager: com.example.audio.AudioFeedbackManager? = null,
    onJournalSpeciesSpoken: (SpeciesId?, String) -> Unit = { species, _ ->
        if (species != null) onMasteredSpecies(species)
    },
    onOpenColoring: (String) -> Unit = {},
) {
    CreatureJournalBookOverlay(
        unlockedEntryIds = state.unlockedJournalIds + state.unlockedKeystoneIds,
        masteredEntryIds = state.unlockedSongEntryIds,
        spokenMasteredSpecies = state.spokenMasteredSpecies,
        parentMode = state.parentMode,
        treePanoramaState = JournalTreePanoramaState(
            treeLevel = state.treeLevel,
            treeStage = state.treeStage,
            hiddenHealth = state.hiddenHealth,
            isTreeDead = state.isTreeDead,
            helperVineActive = state.helperVineSec > 0f,
        ),
        parrotVoiceEngine = parrotVoiceEngine,
        audioManager = audioManager,
        onPlaySpeciesSound = onPlaySpeciesSound,
        onSpeakPrompt = onSpeakPrompt,
        onJournalSpeciesSpoken = onJournalSpeciesSpoken,
        onOpenColoring = onOpenColoring,
        onDismiss = onDismiss,
        onPageTurn = onPageTurn,
    )
}
