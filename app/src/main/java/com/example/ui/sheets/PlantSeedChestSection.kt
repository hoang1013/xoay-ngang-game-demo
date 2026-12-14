package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TreeGeometryHelper
import com.example.model.WorldUiState
import com.example.model.planting.PlantSeedType
import com.example.ui.components.PlantSeedIcon
import com.example.ui.components.plantSeedAccentColor
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestMuted

/**
 * Landscape 5-slot plant seed inventory section inside the Wooden Chest Modal:
 * 1. Hạt mầm Nấm bệ gỗ
 * 2. Hạt mầm Cây dây leo
 * 3. Hạt mầm Hoa thảm cỏ
 * 4. Hạt mầm Bông lau
 * 5. Hạt mầm Hoa bồ công anh
 */
@Composable
fun PlantSeedChestSection(
    state: WorldUiState,
    onSelectPlantSeed: (PlantSeedType) -> Unit,
    onLockedHint: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Hạt mầm gieo trồng",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = ForestInk,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            PlantSeedType.entries.forEach { seedType ->
                val count = state.plantSeedCounts[seedType] ?: 0
                val accent = plantSeedAccentColor(seedType)
                val levelUnlocked = state.treeLevel >= seedType.minTreeLevel
                val allMushroomSlotsFilled = seedType == PlantSeedType.WOOD_SHELF_MUSHROOM &&
                    levelUnlocked &&
                    TreeGeometryHelper.treeMushroomPlatforms(
                        treeLevel = state.treeLevel,
                        aspectRatio = state.viewportAspectRatio,
                        cameraZoom = state.cameraZoom,
                        plantedTiers = null,
                    ).all { it.tierIndex in state.plantedMushroomTiers }
                val alreadyMaxed = (seedType == PlantSeedType.CLIMBING_VINE && state.isVinePlanted) ||
                    allMushroomSlotsFilled
                val canTapPlant = count > 0 && levelUnlocked && !alreadyMaxed && !state.isTreeDead
                val statusHint = when {
                    count <= 0 -> "Chưa có hạt"
                    state.isTreeDead -> "Cứu cây trước"
                    !levelUnlocked -> "Cấp ${seedType.minTreeLevel}+"
                    alreadyMaxed -> "Đã trồng"
                    else -> "Chạm gieo"
                }

                Surface(
                    color = if (canTapPlant) accent.copy(alpha = 0.14f) else Color(0xFFF3EFE6),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        width = if (canTapPlant) 2.dp else 1.2.dp,
                        color = if (canTapPlant) accent else Color(0xFFD5CCB9),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 84.dp)
                        .alpha(if (count > 0) 1f else 0.58f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            when {
                                canTapPlant -> onSelectPlantSeed(seedType)
                                count <= 0 -> onLockedHint("Bé đập bọ hoặc chạm chim sẻ để tìm thêm ${seedType.titleVi} nhé!")
                                state.isTreeDead -> onLockedHint("Cây đang héo rồi, bé hãy hồi sinh cây trước nhé!")
                                !levelUnlocked -> onLockedHint("${seedType.titleVi} cần Cây Tri Thức đạt cấp ${seedType.minTreeLevel}!")
                                alreadyMaxed -> onLockedHint(
                                    if (seedType == PlantSeedType.WOOD_SHELF_MUSHROOM) {
                                        "Thân cây đã đầy nấm bệ gỗ rồi, lên cấp cao hơn sẽ có thêm chỗ trồng nhé!"
                                    } else {
                                        "Cây dây leo đã mọc xanh tốt trên cây rồi!"
                                    },
                                )
                            }
                        }
                        .testTag("chest_seed_${seedType.id}"),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PlantSeedIcon(
                                seedType = seedType,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = seedType.shortTitleVi,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = ForestInk,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = statusHint,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (canTapPlant) accent else ForestMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                            )
                        }

                        if (count > 0) {
                            Surface(
                                color = accent,
                                shape = CircleShape,
                                modifier = Modifier.align(Alignment.TopEnd),
                            ) {
                                Text(
                                    text = "x$count",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
