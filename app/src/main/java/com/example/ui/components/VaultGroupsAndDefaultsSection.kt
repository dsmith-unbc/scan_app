package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsTransit
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ShoppingBasket
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.unit.dp
import com.example.data.Household
import com.example.data.TARGET_GROUP_PREFIX
import com.example.data.TARGET_PERSONAL
import com.example.data.UserPreferences
import com.example.data.VAULT_GROUP_COLORS
import com.example.data.VaultGroup
import com.example.data.groupTargetToken
import com.example.data.householdTargetToken
import com.example.ui.theme.FuelAmber
import com.example.ui.theme.GrocerySage
import com.example.ui.theme.TransitBlue

fun vaultGroupColor(colorKey: String): Color = when (colorKey.uppercase()) {
    "AMBER" -> Color(0xFFD97706)
    "BLUE" -> Color(0xFF2563EB)
    "ROSE" -> Color(0xFFE11D48)
    "VIOLET" -> Color(0xFF7C3AED)
    "SLATE" -> Color(0xFF475569)
    else -> Color(0xFF0F766E)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VaultGroupsAndDefaultsSection(
    households: List<Household>,
    vaultGroups: List<VaultGroup>,
    preferences: UserPreferences,
    onSaveGroup: (VaultGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onSaveDefaults: (gasTargets: List<String>, groceryTargets: List<String>, transitTargets: List<String>) -> Unit
) {
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var groupPendingDelete by remember { mutableStateOf<VaultGroup?>(null) }

    val validGroupIds = remember(vaultGroups) { vaultGroups.map { it.id }.toSet() }
    val validHouseholdIds = remember(households) { households.map { it.id }.toSet() }
    val fallbackHouseholdId = households.firstOrNull()?.id

    val gasSelected = remember(preferences, validHouseholdIds, fallbackHouseholdId, validGroupIds) {
        preferences.targetsForType(
            com.example.data.ReceiptType.GAS,
            validHouseholdIds,
            fallbackHouseholdId,
            validGroupIds
        )
    }
    val grocerySelected = remember(preferences, validHouseholdIds, fallbackHouseholdId, validGroupIds) {
        preferences.targetsForType(
            com.example.data.ReceiptType.GROCERY,
            validHouseholdIds,
            fallbackHouseholdId,
            validGroupIds
        )
    }
    val transitSelected = remember(preferences, validHouseholdIds, fallbackHouseholdId, validGroupIds) {
        preferences.targetsForType(
            com.example.data.ReceiptType.TRANSIT,
            validHouseholdIds,
            fallbackHouseholdId,
            validGroupIds
        )
    }

    fun toggleToken(current: Set<String>, token: String): List<String> {
        val next = current.toMutableSet()
        if (token in next) {
            next.remove(token)
            if (token == TARGET_PERSONAL) {
                next.removeAll { it.startsWith(TARGET_GROUP_PREFIX) }
            }
        } else {
            next.add(token)
            if (token.startsWith(TARGET_GROUP_PREFIX)) {
                next.add(TARGET_PERSONAL)
            }
        }
        return next.toList()
    }

    // Personal Sub-Groups Card
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text("Personal Sub-Groups", style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = { showCreateGroupDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("vault_add_group_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }

            Text(
                text = "Create private groupings inside your Personal Vault (e.g., Work, Road Trips, Tax 2026). Assign any receipt to one or multiple groups without sharing them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (vaultGroups.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No personal sub-groups yet. Tap New to create one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                vaultGroups.forEachIndexed { idx, group ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(vaultGroupColor(group.colorKey))
                        )
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { groupPendingDelete = group },
                            modifier = Modifier.testTag("vault_delete_group_${group.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete group ${group.name}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (idx < vaultGroups.lastIndex) HorizontalDivider()
                }
            }
        }
    }

    // Default Scan Destinations Card
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text("Default Scan Destinations", style = MaterialTheme.typography.titleMedium)
            }
            Text(
                text = "Automatically pre-select where newly scanned or batch-imported gas, grocery, and transit receipts save. Pick one or multiple destinations — changes save immediately.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Default Gas
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.LocalGasStation, contentDescription = null, tint = FuelAmber, modifier = Modifier.size(18.dp))
                Text("Default for Gas Receipts", style = MaterialTheme.typography.labelLarge, color = FuelAmber)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                households.forEach { hh ->
                    val token = householdTargetToken(hh.id)
                    FilterChip(
                        selected = token in gasSelected,
                        onClick = {
                            onSaveDefaults(
                                toggleToken(gasSelected, token),
                                grocerySelected.toList(),
                                transitSelected.toList()
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(hh.name.ifBlank { "Shared" }) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("default_gas_hh_${hh.id}_chip")
                    )
                }
                FilterChip(
                    selected = TARGET_PERSONAL in gasSelected,
                    onClick = {
                        onSaveDefaults(
                            toggleToken(gasSelected, TARGET_PERSONAL),
                            grocerySelected.toList(),
                            transitSelected.toList()
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Personal Vault") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("default_gas_personal_chip")
                )
                vaultGroups.forEach { group ->
                    val token = groupTargetToken(group.id)
                    FilterChip(
                        selected = token in gasSelected,
                        onClick = {
                            onSaveDefaults(
                                toggleToken(gasSelected, token),
                                grocerySelected.toList(),
                                transitSelected.toList()
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(vaultGroupColor(group.colorKey))
                            )
                        },
                        label = { Text(group.name) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = vaultGroupColor(group.colorKey).copy(alpha = 0.16f)
                        )
                    )
                }
            }

            HorizontalDivider()

            // Default Grocery
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.ShoppingBasket, contentDescription = null, tint = GrocerySage, modifier = Modifier.size(18.dp))
                Text("Default for Grocery Receipts", style = MaterialTheme.typography.labelLarge, color = GrocerySage)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                households.forEach { hh ->
                    val token = householdTargetToken(hh.id)
                    FilterChip(
                        selected = token in grocerySelected,
                        onClick = {
                            onSaveDefaults(
                                gasSelected.toList(),
                                toggleToken(grocerySelected, token),
                                transitSelected.toList()
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(hh.name.ifBlank { "Shared" }) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("default_grocery_hh_${hh.id}_chip")
                    )
                }
                FilterChip(
                    selected = TARGET_PERSONAL in grocerySelected,
                    onClick = {
                        onSaveDefaults(
                            gasSelected.toList(),
                            toggleToken(grocerySelected, TARGET_PERSONAL),
                            transitSelected.toList()
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Personal Vault") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("default_grocery_personal_chip")
                )
                vaultGroups.forEach { group ->
                    val token = groupTargetToken(group.id)
                    FilterChip(
                        selected = token in grocerySelected,
                        onClick = {
                            onSaveDefaults(
                                gasSelected.toList(),
                                toggleToken(grocerySelected, token),
                                transitSelected.toList()
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(vaultGroupColor(group.colorKey))
                            )
                        },
                        label = { Text(group.name) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = vaultGroupColor(group.colorKey).copy(alpha = 0.16f)
                        )
                    )
                }
            }

            HorizontalDivider()

            // Default Transit
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.DirectionsTransit, contentDescription = null, tint = TransitBlue, modifier = Modifier.size(18.dp))
                Text("Default for Transit Receipts", style = MaterialTheme.typography.labelLarge, color = TransitBlue)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                households.forEach { hh ->
                    val token = householdTargetToken(hh.id)
                    FilterChip(
                        selected = token in transitSelected,
                        onClick = {
                            onSaveDefaults(
                                gasSelected.toList(),
                                grocerySelected.toList(),
                                toggleToken(transitSelected, token)
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(hh.name.ifBlank { "Shared" }) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("default_transit_hh_${hh.id}_chip")
                    )
                }
                FilterChip(
                    selected = TARGET_PERSONAL in transitSelected,
                    onClick = {
                        onSaveDefaults(
                            gasSelected.toList(),
                            grocerySelected.toList(),
                            toggleToken(transitSelected, TARGET_PERSONAL)
                        )
                    },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Personal Vault") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("default_transit_personal_chip")
                )
                vaultGroups.forEach { group ->
                    val token = groupTargetToken(group.id)
                    FilterChip(
                        selected = token in transitSelected,
                        onClick = {
                            onSaveDefaults(
                                gasSelected.toList(),
                                grocerySelected.toList(),
                                toggleToken(transitSelected, token)
                            )
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(vaultGroupColor(group.colorKey))
                            )
                        },
                        label = { Text(group.name) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = vaultGroupColor(group.colorKey).copy(alpha = 0.16f)
                        )
                    )
                }
            }

            if (gasSelected.isEmpty() && grocerySelected.isEmpty() && transitSelected.isEmpty()) {
                Text(
                    text = "Tip: Leave empty to follow whichever vault you are currently viewing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showCreateGroupDialog) {
        CreateVaultGroupDialog(
            onDismiss = { showCreateGroupDialog = false },
            onConfirm = { name, colorKey ->
                showCreateGroupDialog = false
                onSaveGroup(VaultGroup(name = name, colorKey = colorKey))
            }
        )
    }

    groupPendingDelete?.let { grp ->
        AlertDialog(
            onDismissRequest = { groupPendingDelete = null },
            title = { Text("Delete \"${grp.name}\"?") },
            text = {
                Text("This removes the group label only. All receipts saved in your Personal Vault will remain safe.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        groupPendingDelete = null
                        onDeleteGroup(grp.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { groupPendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CreateVaultGroupDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, colorKey: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var colorKey by remember { mutableStateOf("EMERALD") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Personal Group") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(60) },
                    label = { Text("Group Name") },
                    placeholder = { Text("e.g. Work Expenses, Road Trips") },
                    leadingIcon = { Icon(Icons.Rounded.FolderShared, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_group_name_input")
                )
                Text("Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VAULT_GROUP_COLORS.forEach { key ->
                        val selected = colorKey == key
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(vaultGroupColor(key))
                                .then(
                                    if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorKey = key }
                        ) {}
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), colorKey) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("vault_group_confirm_button")
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
