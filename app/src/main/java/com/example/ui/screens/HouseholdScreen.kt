package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Household
import com.example.data.UserPreferences
import com.example.data.VaultGroup
import com.example.ui.components.VaultGroupsAndDefaultsSection
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HouseholdScreen(
    currentUserId: String,
    userEmail: String?,
    households: List<Household>,
    selectedVaultId: String?,
    isBusy: Boolean,
    errorMessage: String?,
    vaultGroups: List<VaultGroup>,
    preferences: UserPreferences,
    onClearError: () -> Unit,
    onCreateHousehold: (String) -> Unit,
    onJoinHousehold: (String) -> Unit,
    onSelectVault: (String?) -> Unit,
    onRegenerateInvite: (Household) -> Unit,
    onCopyPersonalData: (Household, (String) -> Unit) -> Unit,
    onCopySharedToPersonal: (Household, (String) -> Unit) -> Unit,
    onSaveGroup: (VaultGroup) -> Unit,
    onDeleteGroup: (String) -> Unit,
    onSaveDefaults: (List<String>, List<String>, List<String>, List<String>, List<String>, List<String>) -> Unit,
    onLeaveOrDelete: (Household) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val isPreview = currentUserId == "preview"
    var householdName by remember { mutableStateOf("Our Household") }
    var joinCode by remember { mutableStateOf("") }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var householdPendingLeave by remember { mutableStateOf<Household?>(null) }
    var showAddHouseholdForm by remember(households.size) { mutableStateOf(households.isEmpty()) }
    var managedHouseholdId by remember(selectedVaultId, households) {
        mutableStateOf(
            selectedVaultId?.takeIf { id -> households.any { it.id == id } }
                ?: households.firstOrNull()?.id
        )
    }

    val managedHousehold = remember(households, managedHouseholdId) {
        households.firstOrNull { it.id == managedHouseholdId } ?: households.firstOrNull()
    }

    fun copyInvite(code: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SnapLedger Invite Code", code))
        statusNotice = "Invite code copied to clipboard."
    }

    fun shareInvite(hh: Household) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                "Join my shared SnapLedger household \"${hh.name}\" so we can sync our gas receipts, cars, groceries, transit, and cards!\n\nInvite code: ${hh.inviteCode}\n\nOpen SnapLedger → Vaults & Households → Join with Invite Code."
            )
        }
        context.startActivity(Intent.createChooser(intent, "Share Household Invite"))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .displayCutoutPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("household_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vaults & Households",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Multiple households, auto-sync, groups & scan defaults",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!isPreview && households.isNotEmpty() && !showAddHouseholdForm) {
                        TextButton(
                            onClick = { showAddHouseholdForm = true },
                            modifier = Modifier.testTag("household_add_another_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearError) { Text("OK") }
                        }
                    }
                }

                if (!statusNotice.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (households.isEmpty()) {
                    // Intro Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = if (isPreview) {
                                    "You're in Preview Mode. Sign in with Google to create or join Shared Households for partner, kids, or business expenses."
                                } else {
                                    "Create separate Shared Households for your partner, kids, business, or roommates — and switch between them anytime from your ledger."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                } else {
                    // Active Vault & Household Picker
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Your Vaults (${households.size + 1})", style = MaterialTheme.typography.titleMedium)
                                TextButton(
                                    onClick = { showAddHouseholdForm = !showAddHouseholdForm },
                                    modifier = Modifier.testTag("household_toggle_add_form")
                                ) {
                                    Icon(
                                        if (showAddHouseholdForm) Icons.Rounded.Close else Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (showAddHouseholdForm) "Hide Form" else "New / Join")
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = selectedVaultId == null,
                                    onClick = { onSelectVault(null) },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Personal Vault") },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("household_screen_vault_personal")
                                )
                                households.forEach { hh ->
                                    val isViewingThis = selectedVaultId == hh.id
                                    FilterChip(
                                        selected = isViewingThis,
                                        onClick = {
                                            managedHouseholdId = hh.id
                                            onSelectVault(hh.id)
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                        label = { Text(hh.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.testTag("household_screen_vault_${hh.id}")
                                    )
                                }
                            }
                            val activeLabel = households.firstOrNull { it.id == selectedVaultId }?.name ?: "Personal Vault"
                            Text(
                                text = "Active ledger workspace: \"$activeLabel\". Any receipt saved to multiple vaults automatically syncs edits and photo changes across all of them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (showAddHouseholdForm || households.isEmpty()) {
                    // Create Household Card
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
                            Text(
                                text = if (households.isEmpty()) "Create Shared Household" else "Create Another Shared Household",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = householdName,
                                onValueChange = { householdName = it.take(80) },
                                label = { Text("Household / Group Name") },
                                placeholder = { Text("e.g. Partner, Kids, Business") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("household_name_input")
                            )
                            Button(
                                onClick = {
                                    statusNotice = null
                                    onCreateHousehold(householdName)
                                    householdName = ""
                                    showAddHouseholdForm = false
                                },
                                enabled = !isPreview && !isBusy && householdName.isNotBlank(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("household_create_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Create & Get Invite Code")
                                }
                            }
                        }
                    }

                    // Join Household Card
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
                            Text("Join with Invite Code", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Enter the 8-character code shared by a household member.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = { input ->
                                    joinCode = input.uppercase(Locale.US)
                                        .filter { it.isLetterOrDigit() }
                                        .take(8)
                                },
                                label = { Text("Invite Code") },
                                placeholder = { Text("e.g. SNAP7K2M") },
                                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("household_join_code_input")
                            )
                            OutlinedButton(
                                onClick = {
                                    statusNotice = null
                                    onJoinHousehold(joinCode)
                                    joinCode = ""
                                    showAddHouseholdForm = false
                                },
                                enabled = !isPreview && !isBusy && joinCode.length == 8,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("household_join_button")
                            ) {
                                Text("Join Shared Household")
                            }
                        }
                    }
                }

                if (managedHousehold != null) {
                    val isOwner = managedHousehold.ownerUid == currentUserId
                    var inviteCodeVisible by remember(managedHousehold.id) { mutableStateOf(false) }

                    if (households.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Managing: ${managedHousehold.name}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${managedHousehold.memberUids.size} members",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            households.forEach { hh ->
                                FilterChip(
                                    selected = hh.id == managedHousehold.id,
                                    onClick = { managedHouseholdId = hh.id },
                                    label = { Text(hh.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                        }
                    }

                    // Invite Code Card (masked by default for privacy)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Invite Code • ${managedHousehold.name}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Spacer(Modifier.size(48.dp))
                                    Text(
                                        text = if (inviteCodeVisible) managedHousehold.inviteCode else "••••••••",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 4.sp,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("household_invite_code_text")
                                    )
                                    IconButton(
                                        onClick = { inviteCodeVisible = !inviteCodeVisible },
                                        modifier = Modifier.testTag("household_toggle_invite_visibility")
                                    ) {
                                        Icon(
                                            imageVector = if (inviteCodeVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (inviteCodeVisible) "Hide invite code" else "Reveal invite code",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { copyInvite(managedHousehold.inviteCode) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("household_copy_code_button")
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { shareInvite(managedHousehold) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("household_share_code_button")
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                            if (isOwner) {
                                TextButton(
                                    onClick = {
                                        statusNotice = null
                                        onRegenerateInvite(managedHousehold)
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("household_regenerate_code_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Regenerate Code")
                                }
                            }
                        }
                    }

                    // Members Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Members (${managedHousehold.memberUids.size})", style = MaterialTheme.typography.titleMedium)
                            managedHousehold.memberEmails.forEachIndexed { idx, email ->
                                val memberUid = managedHousehold.memberUids.getOrNull(idx).orEmpty()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (memberUid == managedHousehold.ownerUid) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = "Owner",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else if (memberUid == currentUserId || email == userEmail) {
                                        Text("You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (idx < managedHousehold.memberEmails.lastIndex) HorizontalDivider()
                            }
                        }
                    }

                    // Two-Way Sync Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Bulk Sync & Auto-Sync", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Edits and added photos on receipts in multiple vaults auto-sync automatically. Use bulk copy below to seed existing items between Personal Vault and \"${managedHousehold.name}\" without creating duplicates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    statusNotice = null
                                    onCopyPersonalData(managedHousehold) { msg -> statusNotice = msg }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("household_copy_personal_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Copy Personal → ${managedHousehold.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    statusNotice = null
                                    onCopySharedToPersonal(managedHousehold) { msg -> statusNotice = msg }
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("household_copy_shared_to_personal_button")
                            ) {
                                Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Copy ${managedHousehold.name} → Personal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    // Leave / Disband button for this household
                    OutlinedButton(
                        onClick = { householdPendingLeave = managedHousehold },
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("household_leave_button")
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (isOwner) "Disband \"${managedHousehold.name}\"" else "Leave \"${managedHousehold.name}\"")
                    }
                }

                VaultGroupsAndDefaultsSection(
                    households = households,
                    vaultGroups = vaultGroups,
                    preferences = preferences,
                    onSaveGroup = onSaveGroup,
                    onDeleteGroup = onDeleteGroup,
                    onSaveDefaults = onSaveDefaults
                )

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    householdPendingLeave?.let { targetHh ->
        val isOwner = targetHh.ownerUid == currentUserId
        AlertDialog(
            onDismissRequest = { householdPendingLeave = null },
            title = { Text(if (isOwner) "Disband \"${targetHh.name}\"?" else "Leave \"${targetHh.name}\"?") },
            text = {
                Text(
                    if (isOwner) "Members will lose access to \"${targetHh.name}\" and its invite code will stop working. Your Personal Vault and other households remain untouched."
                    else "You will lose access to \"${targetHh.name}\". Your Personal Vault and other households remain untouched."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        householdPendingLeave = null
                        onLeaveOrDelete(targetHh)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(if (isOwner) "Disband" else "Leave") }
            },
            dismissButton = {
                TextButton(onClick = { householdPendingLeave = null }) { Text("Cancel") }
            }
        )
    }
}
