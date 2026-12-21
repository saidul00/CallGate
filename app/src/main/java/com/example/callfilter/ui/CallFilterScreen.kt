package com.example.callfilter.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhoneDisabled
import androidx.compose.material.icons.rounded.PhoneLocked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.callfilter.R
import com.example.callfilter.data.system.PermissionsSnapshot
import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.BypassState
import com.example.callfilter.domain.model.ScreeningMode
import com.example.callfilter.ui.theme.CallFilterTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallFilterScreen(
    uiState: MainUiState,
    onToggleAllowUnknown: (Boolean) -> Unit,
    onToggleBlockAllCalls: (Boolean) -> Unit,
    onToggleOnlyAllowUnsaved: (Boolean) -> Unit,
    onSelectBypassDuration: (AllowUnknownMode) -> Unit,
    onRequestCallScreeningRole: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProtectionHeroCard(uiState = uiState)

                AllowUnknownCard(
                    isAllowingUnknown = uiState.bypassState.isAllowingUnknown,
                    selectedDuration = if (uiState.bypassState.isAllowingUnknown) {
                        uiState.bypassState.mode
                    } else {
                        uiState.selectedBypassDuration
                    },
                    onToggleAllowUnknown = onToggleAllowUnknown,
                    onSelectDuration = onSelectBypassDuration,
                )

                ModeToggleCard(
                    title = stringResource(R.string.only_unsaved_title),
                    subtitle = stringResource(R.string.only_unsaved_subtitle),
                    checked = uiState.onlyAllowUnsaved,
                    checkedIcon = Icons.Rounded.PersonOff,
                    isDestructive = false,
                    onCheckedChange = onToggleOnlyAllowUnsaved,
                )

                ModeToggleCard(
                    title = stringResource(R.string.block_all_title),
                    subtitle = stringResource(R.string.block_all_subtitle),
                    checked = uiState.blockAllCalls,
                    checkedIcon = Icons.Rounded.Block,
                    isDestructive = true,
                    onCheckedChange = onToggleBlockAllCalls,
                )

                PermissionsHealthCard(
                    permissions = uiState.permissions,
                    onRequestCallScreeningRole = onRequestCallScreeningRole,
                    onRequestContactsPermission = onRequestContactsPermission,
                )

                PrivacyAndStatsFooter(
                    blockedCallsCount = uiState.blockedCallsCount,
                )

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ProtectionHeroCard(
    uiState: MainUiState,
    modifier: Modifier = Modifier,
) {
    val targetContainerColor = when (uiState.protectionStatus) {
        ProtectionStatus.ACTIVE -> MaterialTheme.colorScheme.primaryContainer
        ProtectionStatus.PAUSED -> MaterialTheme.colorScheme.tertiaryContainer
        ProtectionStatus.UNSAVED_ONLY -> MaterialTheme.colorScheme.secondaryContainer
        ProtectionStatus.BLOCK_ALL -> MaterialTheme.colorScheme.error
        ProtectionStatus.SETUP_REQUIRED -> MaterialTheme.colorScheme.errorContainer
    }
    val targetContentColor = when (uiState.protectionStatus) {
        ProtectionStatus.ACTIVE -> MaterialTheme.colorScheme.onPrimaryContainer
        ProtectionStatus.PAUSED -> MaterialTheme.colorScheme.onTertiaryContainer
        ProtectionStatus.UNSAVED_ONLY -> MaterialTheme.colorScheme.onSecondaryContainer
        ProtectionStatus.BLOCK_ALL -> MaterialTheme.colorScheme.onError
        ProtectionStatus.SETUP_REQUIRED -> MaterialTheme.colorScheme.onErrorContainer
    }

    val containerColor by animateColorAsState(
        targetValue = targetContainerColor,
        animationSpec = tween(durationMillis = 280),
        label = "heroContainerColor",
    )
    val contentColor by animateColorAsState(
        targetValue = targetContentColor,
        animationSpec = tween(durationMillis = 280),
        label = "heroContentColor",
    )

    val icon: ImageVector = when (uiState.protectionStatus) {
        ProtectionStatus.ACTIVE -> Icons.Rounded.VerifiedUser
        ProtectionStatus.PAUSED -> Icons.Rounded.NotificationsActive
        ProtectionStatus.UNSAVED_ONLY -> Icons.Rounded.PersonOff
        ProtectionStatus.BLOCK_ALL -> Icons.Rounded.PhoneDisabled
        ProtectionStatus.SETUP_REQUIRED -> Icons.Rounded.GppMaybe
    }

    val title = when (uiState.protectionStatus) {
        ProtectionStatus.ACTIVE -> stringResource(R.string.status_active_title)
        ProtectionStatus.PAUSED -> stringResource(R.string.status_paused_title)
        ProtectionStatus.UNSAVED_ONLY -> stringResource(R.string.status_unsaved_only_title)
        ProtectionStatus.BLOCK_ALL -> stringResource(R.string.status_block_all_title)
        ProtectionStatus.SETUP_REQUIRED -> stringResource(R.string.status_setup_title)
    }

    val subtitle = when (uiState.protectionStatus) {
        ProtectionStatus.ACTIVE -> stringResource(R.string.status_active_subtitle)
        ProtectionStatus.PAUSED -> {
            if (uiState.bypassState.mode == AllowUnknownMode.UNTIL_TURNED_OFF) {
                stringResource(R.string.status_paused_subtitle_indefinite)
            } else {
                stringResource(R.string.status_paused_subtitle_timed)
            }
        }
        ProtectionStatus.UNSAVED_ONLY -> stringResource(R.string.status_unsaved_only_subtitle)
        ProtectionStatus.BLOCK_ALL -> stringResource(R.string.status_block_all_subtitle)
        ProtectionStatus.SETUP_REQUIRED -> stringResource(R.string.status_setup_subtitle)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = contentColor.copy(alpha = 0.14f),
                    contentColor = contentColor,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = icon,
                            label = "heroIcon",
                        ) { targetIcon ->
                            Icon(
                                imageVector = targetIcon,
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.88f),
                    )
                }
            }

            if (uiState.protectionStatus == ProtectionStatus.PAUSED ||
                uiState.protectionStatus == ProtectionStatus.BLOCK_ALL ||
                uiState.protectionStatus == ProtectionStatus.UNSAVED_ONLY
            ) {
                val badgeIcon = when (uiState.protectionStatus) {
                    ProtectionStatus.BLOCK_ALL -> Icons.Rounded.Block
                    ProtectionStatus.UNSAVED_ONLY -> Icons.Rounded.PersonOff
                    else -> Icons.Rounded.Schedule
                }
                val badgeText = when {
                    uiState.protectionStatus == ProtectionStatus.BLOCK_ALL ->
                        stringResource(R.string.status_block_all_badge)
                    uiState.protectionStatus == ProtectionStatus.UNSAVED_ONLY ->
                        stringResource(R.string.status_unsaved_only_badge)
                    uiState.bypassState.mode == AllowUnknownMode.UNTIL_TURNED_OFF ->
                        stringResource(R.string.status_paused_until_off)
                    uiState.remainingMillis != null ->
                        stringResource(
                            R.string.status_paused_countdown,
                            formatRemainingTime(uiState.remainingMillis),
                        )
                    else -> null
                }
                if (badgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = contentColor.copy(alpha = 0.14f),
                        contentColor = contentColor,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = badgeIcon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllowUnknownCard(
    isAllowingUnknown: Boolean,
    selectedDuration: AllowUnknownMode,
    onToggleAllowUnknown: (Boolean) -> Unit,
    onSelectDuration: (AllowUnknownMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isAllowingUnknown) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 220),
        label = "overrideCardColor",
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .toggleable(
                        value = isAllowingUnknown,
                        role = Role.Switch,
                        onValueChange = onToggleAllowUnknown,
                    )
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.override_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.override_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Switch(
                    checked = isAllowingUnknown,
                    onCheckedChange = null,
                    thumbContent = {
                        Icon(
                            imageVector = if (isAllowingUnknown) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize),
                        )
                    },
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.override_duration_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val options = listOf(
                        AllowUnknownMode.TIMED_30_MIN to stringResource(R.string.duration_30_mins),
                        AllowUnknownMode.TIMED_1_HOUR to stringResource(R.string.duration_1_hour),
                        AllowUnknownMode.UNTIL_TURNED_OFF to stringResource(R.string.duration_until_off),
                    )
                    options.forEach { (mode, label) ->
                        val selected = selectedDuration == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDuration(mode) },
                            label = { Text(text = label) },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                                    )
                                }
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    checkedIcon: ImageVector,
    isDestructive: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetColor = when {
        checked && isDestructive -> MaterialTheme.colorScheme.errorContainer
        checked -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val containerColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 220),
        label = "modeToggleCardColor",
    )
    val contentColor = when {
        checked && isDestructive -> MaterialTheme.colorScheme.onErrorContainer
        checked -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = onCheckedChange,
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (checked) {
                        contentColor.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = if (isDestructive) {
                    SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onError,
                        checkedTrackColor = MaterialTheme.colorScheme.error,
                        checkedIconColor = MaterialTheme.colorScheme.error,
                    )
                } else {
                    SwitchDefaults.colors()
                },
                thumbContent = {
                    Icon(
                        imageVector = if (checked) checkedIcon else Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SwitchDefaults.IconSize),
                    )
                },
            )
        }
    }
}

@Composable
private fun PermissionsHealthCard(
    permissions: PermissionsSnapshot,
    onRequestCallScreeningRole: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.permissions_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (permissions.allGranted) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    contentColor = if (permissions.allGranted) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                ) {
                    Text(
                        text = if (permissions.allGranted) {
                            stringResource(R.string.permissions_healthy_badge)
                        } else {
                            stringResource(R.string.permissions_action_badge)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            PermissionItemRow(
                icon = Icons.Rounded.PhoneLocked,
                title = stringResource(R.string.perm_role_title),
                description = when {
                    permissions.hasCallScreeningRole -> stringResource(R.string.perm_role_desc_granted)
                    !permissions.isCallScreeningRoleAvailable -> stringResource(R.string.perm_role_unavailable)
                    else -> stringResource(R.string.perm_role_desc_missing)
                },
                isGranted = permissions.hasCallScreeningRole,
                actionLabel = stringResource(R.string.action_enable),
                actionEnabled = !permissions.hasCallScreeningRole && permissions.isCallScreeningRoleAvailable,
                onActionClick = onRequestCallScreeningRole,
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            PermissionItemRow(
                icon = Icons.Rounded.Contacts,
                title = stringResource(R.string.perm_contacts_title),
                description = if (permissions.hasContactsPermission) {
                    stringResource(R.string.perm_contacts_desc_granted)
                } else {
                    stringResource(R.string.perm_contacts_desc_missing)
                },
                isGranted = permissions.hasContactsPermission,
                actionLabel = stringResource(R.string.action_allow),
                actionEnabled = !permissions.hasContactsPermission,
                onActionClick = onRequestContactsPermission,
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    actionEnabled: Boolean,
    onActionClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isGranted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.error
            },
            modifier = Modifier.size(24.dp),
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (isGranted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = stringResource(R.string.status_granted),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
        } else {
            FilledTonalButton(
                onClick = onActionClick,
                enabled = actionEnabled,
            ) {
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
private fun PrivacyAndStatsFooter(
    blockedCallsCount: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.blocked_calls_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = blockedCallsCount.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = stringResource(R.string.privacy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun formatRemainingTime(remainingMs: Long): String {
    val totalSeconds = (remainingMs / 1_000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (minutes >= 60L) {
        val hours = minutes / 60L
        val remMinutes = minutes % 60L
        String.format(Locale.getDefault(), "%dh %02dm", hours, remMinutes)
    } else {
        String.format(Locale.getDefault(), "%dm %02ds", minutes, seconds)
    }
}

@Preview(showBackground = true)
@Composable
private fun CallFilterScreenActivePreview() {
    CallFilterTheme(dynamicColor = false) {
        CallFilterScreen(
            uiState = MainUiState(
                permissions = PermissionsSnapshot(
                    hasContactsPermission = true,
                    hasCallScreeningRole = true,
                    isCallScreeningRoleAvailable = true,
                ),
                bypassState = BypassState.INACTIVE,
                selectedBypassDuration = AllowUnknownMode.TIMED_30_MIN,
                blockedCallsCount = 42,
                isLoaded = true,
            ),
            onToggleAllowUnknown = {},
            onToggleBlockAllCalls = {},
            onToggleOnlyAllowUnsaved = {},
            onSelectBypassDuration = {},
            onRequestCallScreeningRole = {},
            onRequestContactsPermission = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CallFilterScreenBlockAllPreview() {
    CallFilterTheme(dynamicColor = false) {
        CallFilterScreen(
            uiState = MainUiState(
                permissions = PermissionsSnapshot(
                    hasContactsPermission = true,
                    hasCallScreeningRole = true,
                    isCallScreeningRoleAvailable = true,
                ),
                screeningMode = ScreeningMode.BLOCK_ALL,
                bypassState = BypassState.INACTIVE,
                selectedBypassDuration = AllowUnknownMode.TIMED_30_MIN,
                blockedCallsCount = 58,
                isLoaded = true,
            ),
            onToggleAllowUnknown = {},
            onToggleBlockAllCalls = {},
            onToggleOnlyAllowUnsaved = {},
            onSelectBypassDuration = {},
            onRequestCallScreeningRole = {},
            onRequestContactsPermission = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CallFilterScreenUnsavedOnlyPreview() {
    CallFilterTheme(dynamicColor = false) {
        CallFilterScreen(
            uiState = MainUiState(
                permissions = PermissionsSnapshot(
                    hasContactsPermission = true,
                    hasCallScreeningRole = true,
                    isCallScreeningRoleAvailable = true,
                ),
                screeningMode = ScreeningMode.UNSAVED_ONLY,
                bypassState = BypassState.INACTIVE,
                selectedBypassDuration = AllowUnknownMode.TIMED_30_MIN,
                blockedCallsCount = 24,
                isLoaded = true,
            ),
            onToggleAllowUnknown = {},
            onToggleBlockAllCalls = {},
            onToggleOnlyAllowUnsaved = {},
            onSelectBypassDuration = {},
            onRequestCallScreeningRole = {},
            onRequestContactsPermission = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CallFilterScreenPausedPreview() {
    CallFilterTheme(dynamicColor = false, darkTheme = true) {
        CallFilterScreen(
            uiState = MainUiState(
                permissions = PermissionsSnapshot(
                    hasContactsPermission = true,
                    hasCallScreeningRole = true,
                    isCallScreeningRoleAvailable = true,
                ),
                screeningMode = ScreeningMode.ALLOW_ALL,
                bypassState = BypassState(
                    mode = AllowUnknownMode.TIMED_30_MIN,
                    expiresAtEpochMs = 1_800_000L,
                    isAllowingUnknown = true,
                ),
                selectedBypassDuration = AllowUnknownMode.TIMED_30_MIN,
                remainingMillis = 1_654_000L,
                blockedCallsCount = 17,
                isLoaded = true,
            ),
            onToggleAllowUnknown = {},
            onToggleBlockAllCalls = {},
            onToggleOnlyAllowUnsaved = {},
            onSelectBypassDuration = {},
            onRequestCallScreeningRole = {},
            onRequestContactsPermission = {},
        )
    }
}
