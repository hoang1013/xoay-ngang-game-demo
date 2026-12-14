package com.example.ui.sheets

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.KnowledgeCatalog
import com.example.model.ParentDifficultyMode
import com.example.model.SpeciesId
import com.example.model.TreeStage
import com.example.model.WorldUiState
import com.example.ui.components.ProfileAvatarView
import com.example.ui.components.SpeciesSprite2D
import com.example.ui.theme.Baloo2FontFamily
import com.example.ui.theme.BerryPink
import com.example.ui.theme.ForestInk
import com.example.ui.theme.ForestMuted
import com.example.ui.theme.HoneyOrange
import com.example.ui.theme.LeafGreen
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunYellow
import kotlin.math.roundToInt

@Composable
fun ProfileModal(
    state: WorldUiState,
    onProfileNameChange: (String) -> Unit,
    onSelectAvatar: (SpeciesId) -> Unit,
    onPickAvatarPhoto: (Uri) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    var nameDraft by remember(state.profileName) { mutableStateOf(state.profileName) }

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onPickAvatarPhoto(uri)
        }
    }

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
                color = Color(0xFFFFFDF7),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(2.5.dp, HoneyOrange.copy(alpha = 0.6f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = maxDialogHeight)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // Sticky top header: Name + Settings gear + Close button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = nameDraft.trim().ifBlank { stringResource(R.string.profile_default_name) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ForestInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = HoneyOrange.copy(alpha = 0.16f),
                                contentColor = HoneyOrange,
                            ),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("profile_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings_gear),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color(0xFFF3ECE0),
                                contentColor = ForestInk,
                            ),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.parent_close),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    // Two-column landscape body (scrollable vertically as fallback on tiny heights)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        // Left column: Highest Stage + XP Progress + Name Input + Photo Picker
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1.1f),
                        ) {
                            Surface(
                                color = SunYellow.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.5.dp, HoneyOrange.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_highest_stage_card"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = null,
                                        tint = HoneyOrange,
                                        modifier = Modifier.size(26.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.profile_highest_stage_label),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ForestMuted,
                                        )
                                        Text(
                                            text = state.highestTreeStage.titleVi,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ForestInk,
                                        )
                                    }
                                }
                            }

                            val nextThreshold = when (state.treeStage) {
                                TreeStage.SEEDLING -> TreeStage.SAPLING.minXp
                                TreeStage.SAPLING -> TreeStage.WOODY_MATURE.minXp
                                TreeStage.WOODY_MATURE -> TreeStage.ANCIENT.minXp
                                TreeStage.ANCIENT -> TreeStage.GIANT_GREAT.minXp
                                TreeStage.GIANT_GREAT -> 900
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = stringResource(R.string.profile_current_stage, state.treeStage.titleVi),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ForestMuted,
                                )
                                LinearProgressIndicator(
                                    progress = { (state.xp.toFloat() / nextThreshold.toFloat()).coerceIn(0f, 1f) },
                                    color = LeafGreen,
                                    trackColor = LeafGreen.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(CircleShape),
                                )
                            }

                            OutlinedTextField(
                                value = nameDraft,
                                onValueChange = { raw ->
                                    val cleaned = raw.take(24)
                                    nameDraft = cleaned
                                    onProfileNameChange(cleaned)
                                },
                                label = { Text(stringResource(R.string.profile_name_label)) },
                                placeholder = { Text(stringResource(R.string.profile_default_name)) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_name_input"),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    color = Color(0xFFF6F9F2),
                                    shape = CircleShape,
                                    border = BorderStroke(2.5.dp, HoneyOrange),
                                    modifier = Modifier.size(54.dp),
                                ) {
                                    ProfileAvatarView(
                                        species = state.selectedAvatar,
                                        customAvatarPath = state.customAvatarPath,
                                        contentDescription = state.displayProfileName,
                                        modifier = Modifier.size(54.dp),
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("profile_pick_photo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.profile_pick_photo),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Right column: Preset Animal Icon 3x2 Grid (non-nested so scroll stays crisp)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(0.9f),
                        ) {
                            Text(
                                text = stringResource(R.string.profile_animal_icons_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = ForestMuted,
                            )
                            val avatarRows = remember { KnowledgeCatalog.avatarChoices.chunked(3) }
                            avatarRows.forEach { rowChoices ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    rowChoices.forEach { sp ->
                                        val selected = state.customAvatarPath == null && sp == state.selectedAvatar
                                        Surface(
                                            color = if (selected) SunYellow.copy(alpha = 0.30f) else Color.White,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(2.dp, if (selected) HoneyOrange else Color(0xFFE0E5DC)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(68.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { onSelectAvatar(sp) }
                                                .testTag("avatar_choice_${sp.name.lowercase()}"),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                SpeciesSprite2D(
                                                    species = sp,
                                                    modifier = Modifier.size(48.dp),
                                                )
                                            }
                                        }
                                    }
                                    repeat(3 - rowChoices.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = HoneyOrange, contentColor = Color.White),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                            ) {
                                Text(stringResource(R.string.parent_close))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsModal(
    state: WorldUiState,
    onToggleTts: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onVoiceVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onToggleBgm: (Boolean) -> Unit = {},
    onBgmVolumeChange: (Float) -> Unit = {},
    onSelectParentMode: (ParentDifficultyMode) -> Unit,
    onChangeParentPin: (String) -> Unit,
    onChangeFrogDelays: (small: Float, large: Float) -> Unit,
    onResetWorld: () -> Unit,
    onDismiss: () -> Unit,
) {
    var parentUnlocked by remember { mutableStateOf(false) }
    var showPinEntry by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    var showChangePin by remember { mutableStateOf(false) }
    var newPinDraft by remember { mutableStateOf("") }
    var pinSavedMessage by remember { mutableStateOf(false) }
    var resetConfirmed by remember { mutableStateOf(false) }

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
                color = Color(0xFFFFFDF7),
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(2.5.dp, SkyBlue.copy(alpha = 0.6f)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .widthIn(max = 540.dp)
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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    // Sticky top header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = ForestInk,
                        )
                        IconButton(
                            onClick = onDismiss,
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = Color(0xFFF3ECE0),
                                contentColor = ForestInk,
                            ),
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.parent_close),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    // Scrollable settings body
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                // 1. Voice (TTS) toggle + Volume slider
                Surface(
                    color = Color(0xFFF8FBF5),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2EAD9)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    tint = LeafGreen,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_voice_volume,
                                        (state.voiceVolume * 100f).roundToInt(),
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestInk,
                                )
                            }
                            Switch(checked = state.ttsEnabled, onCheckedChange = onToggleTts)
                        }
                        Slider(
                            value = state.voiceVolume,
                            onValueChange = onVoiceVolumeChange,
                            enabled = state.ttsEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = LeafGreen,
                                activeTrackColor = LeafGreen,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_voice_volume_slider"),
                        )

                        HorizontalDivider(color = Color(0xFFE6ECE0))

                        // 2. Background Music (BGM) toggle + Volume slider (default 45%)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = if (state.bgmEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                                    contentDescription = null,
                                    tint = if (state.bgmEnabled) HoneyOrange else ForestMuted,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_bgm_volume,
                                        (state.bgmVolume * 100f).roundToInt(),
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestInk,
                                )
                            }
                            Switch(
                                checked = state.bgmEnabled,
                                onCheckedChange = onToggleBgm,
                                modifier = Modifier.testTag("settings_bgm_toggle"),
                            )
                        }
                        Slider(
                            value = state.bgmVolume,
                            onValueChange = onBgmVolumeChange,
                            enabled = state.bgmEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = HoneyOrange,
                                activeTrackColor = HoneyOrange,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_bgm_volume_slider"),
                        )

                        HorizontalDivider(color = Color(0xFFE6ECE0))

                        // 3. SFX toggle + Volume slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = null,
                                    tint = SkyBlue,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.settings_music_volume,
                                        (state.musicVolume * 100f).roundToInt(),
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ForestInk,
                                )
                            }
                            Switch(checked = state.sfxEnabled, onCheckedChange = onToggleSfx)
                        }
                        Slider(
                            value = state.musicVolume,
                            onValueChange = onMusicVolumeChange,
                            enabled = state.sfxEnabled,
                            colors = SliderDefaults.colors(
                                thumbColor = SkyBlue,
                                activeTrackColor = SkyBlue,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_music_volume_slider"),
                        )
                    }
                }

                // 3. Parent Controls section protected by 4-digit PIN
                Surface(
                    color = if (parentUnlocked) Color(0xFFFFFBF2) else Color(0xFFF5F3FA),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        1.5.dp,
                        if (parentUnlocked) HoneyOrange.copy(alpha = 0.6f) else Color(0xFFD5CFE8),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (!parentUnlocked) {
                                        showPinEntry = !showPinEntry
                                        pinInput = ""
                                        pinError = false
                                    }
                                }
                                .padding(vertical = 4.dp)
                                .testTag("parent_controls_header"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (parentUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (parentUnlocked) HoneyOrange else Color(0xFF5E35B1),
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = stringResource(R.string.parent_controls_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ForestInk,
                                )
                            }
                            if (!parentUnlocked) {
                                Text(
                                    text = stringResource(R.string.parent_pin_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF5E35B1),
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        if (!parentUnlocked && showPinEntry) {
                            PinKeypadSection(
                                pinInput = pinInput,
                                pinError = pinError,
                                showDefaultHint = state.parentPin == "1234",
                                onDigit = { d ->
                                    if (pinInput.length < 4) {
                                        val next = pinInput + d
                                        pinInput = next
                                        pinError = false
                                        if (next.length == 4) {
                                            if (next == state.parentPin) {
                                                parentUnlocked = true
                                                showPinEntry = false
                                                pinInput = ""
                                            } else {
                                                pinError = true
                                                pinInput = ""
                                            }
                                        }
                                    }
                                },
                                onBackspace = {
                                    if (pinInput.isNotEmpty()) {
                                        pinInput = pinInput.dropLast(1)
                                        pinError = false
                                    }
                                },
                            )
                        }

                        if (parentUnlocked) {
                            Text(
                                text = stringResource(R.string.parent_mode_section_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ForestInk,
                            )

                            ParentDifficultyMode.entries.forEach { mode ->
                                val selected = state.parentMode == mode
                                Surface(
                                    color = if (selected) SunYellow.copy(alpha = 0.25f) else Color.White,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) HoneyOrange else Color(0xFFE0E4DC),
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectParentMode(mode) }
                                        .testTag("parent_mode_${mode.name.lowercase()}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (selected) HoneyOrange else ForestMuted,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(20.dp),
                                        )
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Text(
                                                text = mode.titleVi,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = ForestInk,
                                            )
                                            Text(
                                                text = mode.ageTagVi,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color(0xFFB85A00) else Color(0xFF2E7D32),
                                                modifier = Modifier.testTag("parent_mode_age_${mode.name.lowercase()}"),
                                            )
                                            Text(
                                                text = mode.descriptionVi,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = ForestMuted,
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = Color(0xFFEEE3CC))

                            // Frog reflex timers
                            Column {
                                Text(
                                    text = stringResource(R.string.parent_small_frog_delay, state.smallFrogDelaySec),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ForestInk,
                                )
                                Slider(
                                    value = state.smallFrogDelaySec,
                                    onValueChange = { onChangeFrogDelays(it, state.largeFrogDelaySec) },
                                    valueRange = 0.8f..2.5f,
                                )
                            }

                            Column {
                                Text(
                                    text = stringResource(R.string.parent_large_frog_delay, state.largeFrogDelaySec),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ForestInk,
                                )
                                Slider(
                                    value = state.largeFrogDelaySec,
                                    onValueChange = { onChangeFrogDelays(state.smallFrogDelaySec, it) },
                                    valueRange = 0.5f..1.5f,
                                )
                            }

                            // Change 4-digit PIN option
                            OutlinedButton(
                                onClick = {
                                    showChangePin = !showChangePin
                                    newPinDraft = ""
                                    pinSavedMessage = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                            ) {
                                Text(stringResource(R.string.parent_change_pin))
                            }

                            if (showChangePin) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedTextField(
                                        value = newPinDraft,
                                        onValueChange = { raw ->
                                            newPinDraft = raw.filter(Char::isDigit).take(4)
                                            pinSavedMessage = false
                                        },
                                        placeholder = { Text("4 số mới") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Button(
                                        onClick = {
                                            if (newPinDraft.length == 4) {
                                                onChangeParentPin(newPinDraft)
                                                pinSavedMessage = true
                                                showChangePin = false
                                                newPinDraft = ""
                                            }
                                        },
                                        enabled = newPinDraft.length == 4,
                                        colors = ButtonDefaults.buttonColors(containerColor = LeafGreen, contentColor = Color.White),
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("Lưu")
                                    }
                                }
                            }
                            if (pinSavedMessage) {
                                Text(
                                    text = stringResource(R.string.parent_pin_updated),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LeafGreen,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    onResetWorld()
                                    resetConfirmed = true
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BerryPink),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("parent_reset_world_button"),
                            ) {
                                Text(
                                    if (resetConfirmed) {
                                        stringResource(R.string.parent_reset_done)
                                    } else {
                                        stringResource(R.string.parent_reset_world)
                                    },
                                )
                            }
                        }
                    }
                }
            }
                    // Sticky footer Close action (never clipped on 360dp landscape)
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
private fun PinKeypadSection(
    pinInput: String,
    pinError: Boolean,
    showDefaultHint: Boolean,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_pin_pad"),
    ) {
        Text(
            text = stringResource(R.string.parent_pin_prompt),
            style = MaterialTheme.typography.bodyMedium,
            color = ForestInk,
            textAlign = TextAlign.Center,
        )
        if (showDefaultHint) {
            Text(
                text = stringResource(R.string.parent_pin_default_hint),
                style = MaterialTheme.typography.labelMedium,
                color = ForestMuted,
            )
        }

        // 4 PIN Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (idx in 0 until 4) {
                val filled = idx < pinInput.length
                Surface(
                    color = when {
                        pinError -> BerryPink
                        filled -> HoneyOrange
                        else -> Color.White
                    },
                    shape = CircleShape,
                    border = BorderStroke(2.dp, if (pinError) BerryPink else HoneyOrange),
                    modifier = Modifier.size(16.dp),
                ) {}
            }
        }

        if (pinError) {
            Text(
                text = stringResource(R.string.parent_pin_wrong),
                style = MaterialTheme.typography.bodySmall,
                color = BerryPink,
                fontWeight = FontWeight.Bold,
            )
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "DEL"),
        )
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                row.forEach { key ->
                    when (key) {
                        "" -> Spacer(modifier = Modifier.size(56.dp, 46.dp))
                        "DEL" -> Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFD8D4E6)),
                            modifier = Modifier
                                .size(56.dp, 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onBackspace)
                                .testTag("pin_key_del"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                    contentDescription = "Xóa",
                                    tint = ForestInk,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        else -> Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color(0xFFD8D4E6)),
                            modifier = Modifier
                                .size(56.dp, 46.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onDigit(key) }
                                .testTag("pin_key_$key"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = key,
                                    fontFamily = Baloo2FontFamily,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ForestInk,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
