package com.example.dualtone.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.dualtone.R
import com.example.dualtone.data.RingtoneSelection
import com.example.dualtone.data.SetupStatus
import com.example.dualtone.data.SimSlotInfo
import com.example.dualtone.ui.theme.DualToneTheme

data class DualToneUiState(
    val simSlots: List<SimSlotInfo>,
    val setupStatus: SetupStatus,
    val systemDefaultTitle: String?,
    val previewingSlotIndex: Int?,
    val lastRoutedSummary: String?,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DualToneScreen(
    uiState: DualToneUiState,
    snackbarHostState: SnackbarHostState,
    onChangeRingtone: (SimSlotInfo) -> Unit,
    onResetRingtone: (SimSlotInfo) -> Unit,
    onTogglePreview: (SimSlotInfo) -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val layoutDirection = LocalLayoutDirection.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            LargeFlexibleTopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                    )
                },
                subtitle = {
                    Text(
                        text = stringResource(R.string.app_subtitle),
                    )
                },
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top,
                ),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .consumeWindowInsets(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(
                start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "status_card") {
                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                    SetupStatusCard(
                        setupStatus = uiState.setupStatus,
                        lastRoutedSummary = uiState.lastRoutedSummary,
                        onRequestCallScreeningRole = onRequestCallScreeningRole,
                        onRequestWriteSettings = onRequestWriteSettings,
                        onRequestPhonePermission = onRequestPhonePermission,
                        onRequestContactsPermission = onRequestContactsPermission,
                    )
                }
            }

            items(
                items = uiState.simSlots,
                key = { (slotIndex) -> "sim_slot_$slotIndex" },
            ) { slot ->
                Box(modifier = Modifier.widthIn(max = 640.dp)) {
                    SimRingtoneCard(
                        slot = slot,
                        systemDefaultTitle = uiState.systemDefaultTitle,
                        hasPhonePermission = uiState.setupStatus.hasPhonePermission,
                        isPreviewing = uiState.previewingSlotIndex == slot.slotIndex,
                        onChangeRingtone = { onChangeRingtone(slot) },
                        onResetRingtone = { onResetRingtone(slot) },
                        onTogglePreview = { onTogglePreview(slot) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SetupStatusCard(
    setupStatus: SetupStatus,
    lastRoutedSummary: String?,
    onRequestCallScreeningRole: () -> Unit,
    onRequestWriteSettings: () -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestContactsPermission: () -> Unit,
) {
    if (setupStatus.isFullyReady) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(46.dp),
                        shape = MaterialShapes.Cookie7Sided.toShape(),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check_circle),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.status_ready_title),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.status_ready_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (!lastRoutedSummary.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Text(
                            text = stringResource(R.string.last_routed_label, lastRoutedSummary),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
        return
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val badgeBg = if (setupStatus.isCoreReady) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
                val badgeFg = if (setupStatus.isCoreReady) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }

                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = MaterialShapes.SoftBurst.toShape(),
                    color = badgeBg,
                    contentColor = badgeFg,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_warning),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.setup_title),
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.setup_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PermissionRequirementRow(
                    title = stringResource(R.string.perm_call_screening_title),
                    description = stringResource(R.string.perm_call_screening_desc),
                    granted = setupStatus.hasCallScreeningRole,
                    onGrant = onRequestCallScreeningRole,
                )

                PermissionRequirementRow(
                    title = stringResource(R.string.perm_write_settings_title),
                    description = stringResource(R.string.perm_write_settings_desc),
                    granted = setupStatus.canWriteSettings,
                    onGrant = onRequestWriteSettings,
                )

                PermissionRequirementRow(
                    title = stringResource(R.string.perm_phone_title),
                    description = stringResource(R.string.perm_phone_desc),
                    granted = setupStatus.hasPhonePermission,
                    onGrant = onRequestPhonePermission,
                )

                PermissionRequirementRow(
                    title = stringResource(R.string.perm_contacts_title),
                    description = stringResource(R.string.perm_contacts_desc),
                    granted = setupStatus.hasContactsPermission,
                    onGrant = onRequestContactsPermission,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PermissionRequirementRow(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (granted) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check_circle),
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = stringResource(R.string.granted_label),
                            style = MaterialTheme.typography.labelMediumEmphasized,
                        )
                    }
                }
            } else {
                val grantLabel = stringResource(R.string.grant_action)
                FilledTonalButton(
                    onClick = onGrant,
                    shapes = ButtonDefaults.shapes(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.semantics {
                        contentDescription = "$grantLabel: $title"
                    },
                ) {
                    Text(text = grantLabel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SimRingtoneCard(
    slot: SimSlotInfo,
    systemDefaultTitle: String?,
    hasPhonePermission: Boolean,
    isPreviewing: Boolean,
    onChangeRingtone: () -> Unit,
    onResetRingtone: () -> Unit,
    onTogglePreview: () -> Unit,
) {
    val simNumber = slot.slotIndex + 1
    val badgeContainerColor = if (slot.slotIndex == 0) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeContentColor = if (slot.slotIndex == 0) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val avatarShape = if (slot.slotIndex == 0) {
        MaterialShapes.Clover4Leaf.toShape()
    } else {
        MaterialShapes.Cookie6Sided.toShape()
    }

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
            ),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        // No drop shadow: in light mode it shows up as a grey smear under the rounded corners.
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Expressive SIM Header with organic MaterialShapes avatar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = avatarShape,
                    color = badgeContainerColor,
                    contentColor = badgeContentColor,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sim_card),
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val slotLabel = stringResource(R.string.sim_slot_label, simNumber)
                    val headline = if (slot.isActive && slot.displayName != slotLabel) {
                        "$slotLabel • ${slot.displayName}"
                    } else {
                        slotLabel
                    }
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val subtitle = when {
                            slot.isActive && !slot.carrierName.isNullOrBlank() -> slot.carrierName
                            !hasPhonePermission -> stringResource(
                                R.string.sim_permission_needed_carrier,
                            )

                            else -> stringResource(R.string.sim_not_detected)
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )

                        if (slot.isActive) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            ) {
                                Text(
                                    text = if (slot.isEmbedded) {
                                        stringResource(R.string.sim_esim_badge)
                                    } else {
                                        stringResource(R.string.sim_physical_badge)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(
                                        horizontal = 10.dp,
                                        vertical = 4.dp,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Highlighted Ringtone Display Container
            val isSilent = slot.selection is RingtoneSelection.Silent
            val isCustom = slot.selection is RingtoneSelection.Custom
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = if (isCustom) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSilent) {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        } else {
                            badgeContainerColor.copy(alpha = 0.7f)
                        },
                        contentColor = if (isSilent) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            badgeContentColor
                        },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(
                                    if (isSilent) {
                                        R.drawable.ic_notifications_off
                                    } else {
                                        R.drawable.ic_music_note
                                    },
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ringtone_section_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val ringtoneText = when (val selection = slot.selection) {
                            RingtoneSelection.SystemDefault -> {
                                if (!systemDefaultTitle.isNullOrBlank()) {
                                    stringResource(
                                        R.string.ringtone_system_default_with_name,
                                        systemDefaultTitle,
                                    )
                                } else {
                                    stringResource(R.string.ringtone_system_default)
                                }
                            }

                            RingtoneSelection.Silent -> stringResource(R.string.ringtone_silent)
                            is RingtoneSelection.Custom -> selection.title
                        }
                        Text(
                            text = ringtoneText,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!isSilent) {
                        val previewCd = stringResource(
                            if (isPreviewing) {
                                R.string.stop_preview_cd
                            } else {
                                R.string.preview_ringtone_cd
                            },
                            simNumber,
                        )
                        FilledTonalIconToggleButton(
                            checked = isPreviewing,
                            onCheckedChange = { onTogglePreview() },
                            shapes = IconToggleButtonShapes(
                                shape = CircleShape,
                                pressedShape = RoundedCornerShape(12.dp),
                                checkedShape = RoundedCornerShape(14.dp),
                            ),
                            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                                checkedContainerColor = MaterialTheme.colorScheme.primary,
                                checkedContentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.semantics { contentDescription = previewCd },
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isPreviewing) R.drawable.ic_stop else R.drawable.ic_play_arrow,
                                ),
                                contentDescription = null,
                            )
                        }
                    }
                }
            }

            // Expressive Morphing Action Buttons
            val changeCd = stringResource(R.string.change_ringtone_cd, simNumber)
            val resetCd = stringResource(R.string.reset_to_default_cd, simNumber)
            val mediumButtonHeight = ButtonDefaults.MediumContainerHeight
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onChangeRingtone,
                    shapes = ButtonDefaults.shapesFor(mediumButtonHeight),
                    contentPadding = ButtonDefaults.contentPaddingFor(
                        buttonHeight = mediumButtonHeight,
                        hasStartIcon = true,
                    ),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .height(mediumButtonHeight)
                        .widthIn(min = 160.dp, max = 320.dp)
                        .semantics { contentDescription = changeCd },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_music_note),
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.iconSizeFor(mediumButtonHeight)),
                    )
                    Spacer(modifier = Modifier.width(ButtonDefaults.iconSpacingFor(mediumButtonHeight)))
                    Text(
                        text = stringResource(R.string.change_ringtone),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                if (slot.selection !is RingtoneSelection.SystemDefault) {
                    OutlinedButton(
                        onClick = onResetRingtone,
                        shapes = ButtonDefaults.shapesFor(mediumButtonHeight),
                        contentPadding = ButtonDefaults.contentPaddingFor(
                            buttonHeight = mediumButtonHeight,
                            hasStartIcon = true,
                        ),
                        modifier = Modifier
                            .height(mediumButtonHeight)
                            .semantics { contentDescription = resetCd },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_refresh),
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.iconSizeFor(mediumButtonHeight)),
                        )
                        Spacer(
                            modifier = Modifier.width(
                                ButtonDefaults.iconSpacingFor(mediumButtonHeight),
                            ),
                        )
                        Text(text = stringResource(R.string.reset_to_default))
                    }
                }
            }
        }
    }
}

@Preview(name = "Expressive Setup Required (Light)", showSystemUi = true)
@Composable
private fun DualToneScreenSetupPreview() {
    DualToneTheme(darkTheme = false, dynamicColor = false) {
        DualToneScreen(
            uiState = DualToneUiState(
                simSlots = listOf(
                    SimSlotInfo(
                        slotIndex = 0,
                        subscriptionId = 1,
                        displayName = "Personal",
                        carrierName = "Google Fi",
                        isEmbedded = false,
                        isActive = true,
                        selection = RingtoneSelection.Custom(
                            uriString = "content://media/internal/audio/media/1",
                            title = "Your New Adventure",
                        ),
                    ),
                    SimSlotInfo(
                        slotIndex = 1,
                        subscriptionId = 2,
                        displayName = "Work",
                        carrierName = "T-Mobile",
                        isEmbedded = true,
                        isActive = true,
                        selection = RingtoneSelection.SystemDefault,
                    ),
                ),
                setupStatus = SetupStatus(
                    hasCallScreeningRole = false,
                    canWriteSettings = true,
                    hasPhonePermission = true,
                    hasContactsPermission = false,
                ),
                systemDefaultTitle = "Pixel Sounds",
                previewingSlotIndex = 0,
                lastRoutedSummary = null,
            ),
            snackbarHostState = SnackbarHostState(),
            onChangeRingtone = {},
            onResetRingtone = {},
            onTogglePreview = {},
            onRequestCallScreeningRole = {},
            onRequestWriteSettings = {},
            onRequestPhonePermission = {},
            onRequestContactsPermission = {},
        )
    }
}

@Preview(name = "Expressive Active (Dark)", showSystemUi = true)
@Composable
private fun DualToneScreenReadyDarkPreview() {
    DualToneTheme(darkTheme = true, dynamicColor = false) {
        DualToneScreen(
            uiState = DualToneUiState(
                simSlots = listOf(
                    SimSlotInfo(
                        slotIndex = 0,
                        subscriptionId = 1,
                        displayName = "Personal",
                        carrierName = "Google Fi",
                        isEmbedded = false,
                        isActive = true,
                        selection = RingtoneSelection.Custom(
                            uriString = "content://media/internal/audio/media/1",
                            title = "Your New Adventure",
                        ),
                    ),
                    SimSlotInfo(
                        slotIndex = 1,
                        subscriptionId = 2,
                        displayName = "Work",
                        carrierName = "Verizon",
                        isEmbedded = true,
                        isActive = true,
                        selection = RingtoneSelection.Silent,
                    ),
                ),
                setupStatus = SetupStatus(
                    hasCallScreeningRole = true,
                    canWriteSettings = true,
                    hasPhonePermission = true,
                    hasContactsPermission = true,
                ),
                systemDefaultTitle = "Pixel Sounds",
                previewingSlotIndex = null,
                lastRoutedSummary = "SIM 1 • Your New Adventure (21:30)",
            ),
            snackbarHostState = SnackbarHostState(),
            onChangeRingtone = {},
            onResetRingtone = {},
            onTogglePreview = {},
            onRequestCallScreeningRole = {},
            onRequestWriteSettings = {},
            onRequestPhonePermission = {},
            onRequestContactsPermission = {},
        )
    }
}
