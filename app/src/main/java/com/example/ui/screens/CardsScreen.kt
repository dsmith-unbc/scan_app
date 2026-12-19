package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.CardProfile
import com.example.data.formatCurrency
import com.example.ui.LedgerUiState
import com.example.ui.theme.GrocerySage
import com.example.ui.theme.GrocerySageSoft
import com.example.ui.theme.monoAmountStyle
import java.util.Locale

@Composable
fun CardsScreen(
    cardProfiles: List<CardProfile>,
    uiState: LedgerUiState,
    onSaveCard: (CardProfile, () -> Unit) -> Unit,
    onDeleteCard: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val allReceipts = (uiState as? LedgerUiState.Success)?.receipts.orEmpty()
    var showDialog by remember { mutableStateOf(false) }
    var editingCard by remember { mutableStateOf<CardProfile?>(null) }
    var deleteCandidate by remember { mutableStateOf<CardProfile?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cards & People",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Auto-fill buyer initials from card last 4 digits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            editingCard = null
                            showDialog = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("cards_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Card")
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Whenever a scanned or manual receipt shows a matching 4-digit card number, SnapLedger automatically fills in that person's initials and card label.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (cardProfiles.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(GrocerySageSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.CreditCard,
                                    contentDescription = null,
                                    tint = GrocerySage,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text("No cards registered yet", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Add each household card's last 4 digits along with the owner's name and initials (e.g. •••• 4242 → DS).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    editingCard = null
                                    showDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add First Card")
                            }
                        }
                    }
                }
            } else {
                items(items = cardProfiles, key = { it.id }) { card ->
                    val matchedReceipts = allReceipts.filter {
                        it.cardLast4 == card.cardLast4 ||
                            (it.cardLast4.isBlank() && it.buyerInitials.equals(card.personInitials, ignoreCase = true))
                    }
                    val totalSpend = matchedReceipts.sumOf { it.total }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = card.personInitials.uppercase(Locale.US),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = card.personName,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = buildList {
                                        if (card.cardLabel.isNotBlank()) add(card.cardLabel)
                                        add("•••• ${card.cardLast4}")
                                    }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${matchedReceipts.size} receipts • ${formatCurrency(totalSpend)}",
                                    style = monoAmountStyle(12.5f, FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingCard = card
                                    showDialog = true
                                }
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit card")
                            }
                            IconButton(onClick = { deleteCandidate = card }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete card",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        CardProfileEditorDialog(
            initial = editingCard,
            onDismiss = { showDialog = false },
            onSave = { saved ->
                onSaveCard(saved) { showDialog = false }
            }
        )
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Remove Card?") },
            text = { Text("Stop auto-filling ${target.personName} (${target.personInitials}) for card •••• ${target.cardLast4}?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCard(target.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CardProfileEditorDialog(
    initial: CardProfile?,
    onDismiss: () -> Unit,
    onSave: (CardProfile) -> Unit
) {
    var last4 by remember { mutableStateOf(initial?.cardLast4.orEmpty()) }
    var cardLabel by remember { mutableStateOf(initial?.cardLabel.orEmpty()) }
    var initials by remember { mutableStateOf(initial?.personInitials.orEmpty()) }
    var personName by remember { mutableStateOf(initial?.personName.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Card & Person" else "Edit Card & Person") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = last4,
                    onValueChange = { last4 = it.filter(Char::isDigit).take(4) },
                    label = { Text("Card Last 4 Digits *") },
                    placeholder = { Text("4242") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cardLabel,
                    onValueChange = { cardLabel = it.take(60) },
                    label = { Text("Card / Payment Label") },
                    placeholder = { Text("e.g. RBC Visa, Costco MC") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = initials,
                        onValueChange = { initials = it.uppercase(Locale.US).take(6) },
                        label = { Text("Initials *") },
                        placeholder = { Text("DS") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.42f)
                    )
                    OutlinedTextField(
                        value = personName,
                        onValueChange = { personName = it.take(60) },
                        label = { Text("Person Name *") },
                        placeholder = { Text("Devon Smith") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(0.58f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CardProfile(
                            id = initial?.id.orEmpty(),
                            cardLast4 = last4,
                            cardLabel = cardLabel.trim(),
                            personInitials = initials.trim().uppercase(Locale.US),
                            personName = personName.trim()
                        )
                    )
                },
                enabled = last4.length == 4 && initials.isNotBlank() && personName.isNotBlank()
            ) {
                Text(if (initial == null) "Save Card" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
