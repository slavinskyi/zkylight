package com.example.zkylight.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.zkylight.model.KeepList
import com.example.zkylight.model.SyncStatus
import com.example.zkylight.ui.theme.ZkylightColors

private val KEEP_PASTEL_COLORS = listOf(
    0xFFFFF8E1L, // Warm Yellow
    0xFFE3F2FDL, // Sky Blue
    0xFFE8F5E9L, // Mint Green
    0xFFFCE4ECL, // Soft Pink
    0xFFF3E5F5L, // Lavender
    0xFFFFF3E0L  // Peach
)

@Composable
fun KeepListsScreen(
    keepLists: List<KeepList>,
    isSyncing: Boolean = false,
    syncStatusText: String = "",
    onSyncNow: () -> Unit = {},
    onToggleItem: (listId: String, itemId: String) -> Unit,
    onAddItem: (listId: String, text: String) -> Unit,
    onDeleteItem: (listId: String, itemId: String) -> Unit,
    onCreateList: (title: String, colorHex: Long) -> Unit,
    onTogglePin: (listId: String) -> Unit,
    onDeleteList: (listId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Google Keep Lists",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZkylightColors.TextPrimary
                )
                Text(
                    text = syncStatusText.ifBlank { "Pin any list to display it on the Dashboard • Live bidirectional Google Keep sync" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = !isSyncing
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSyncing) "Syncing..." else "Sync Keep")
                }
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New List")
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(keepLists, key = { it.id }) { list ->
                KeepListCard(
                    list = list,
                    onToggleItem = { itemId -> onToggleItem(list.id, itemId) },
                    onAddItem = { text -> onAddItem(list.id, text) },
                    onDeleteItem = { itemId -> onDeleteItem(list.id, itemId) },
                    onTogglePin = { onTogglePin(list.id) },
                    onDeleteList = { onDeleteList(list.id) }
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateKeepListDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { title, color ->
                onCreateList(title, color)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun KeepListCard(
    list: KeepList,
    onToggleItem: (String) -> Unit,
    onAddItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onTogglePin: () -> Unit,
    onDeleteList: () -> Unit
) {
    var draftItem by remember { mutableStateOf("") }
    val unchecked = list.items.filterNot { it.checked }
    val checked = list.items.filter { it.checked }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(list.colorHex),
        border = BorderStroke(1.dp, ZkylightColors.Border),
        shadowElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = list.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = ZkylightColors.KeepInkPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (list.syncStatus == SyncStatus.SYNCED) {
                                Icons.Default.CloudDone
                            } else {
                                Icons.Default.CloudUpload
                            },
                            contentDescription = null,
                            tint = ZkylightColors.KeepInkSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (list.syncStatus == SyncStatus.SYNCED) "Synced" else "Queued for Keep bridge",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.KeepInkSecondary
                        )
                    }
                }
                Row {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            imageVector = if (list.pinnedToDashboard) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = "Pin to Dashboard",
                            tint = if (list.pinnedToDashboard) ZkylightColors.Primary else ZkylightColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onDeleteList) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete list",
                            tint = ZkylightColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Unchecked items first
            unchecked.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = false,
                        onCheckedChange = { onToggleItem(item.id) }
                    )
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = ZkylightColors.KeepInkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onDeleteItem(item.id) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove item",
                            tint = ZkylightColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (checked.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = ZkylightColors.Border
                )
                checked.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = true,
                            onCheckedChange = { onToggleItem(item.id) }
                        )
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZkylightColors.KeepInkSecondary,
                            textDecoration = TextDecoration.LineThrough,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onDeleteItem(item.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove item",
                                tint = ZkylightColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftItem,
                    onValueChange = { draftItem = it },
                    placeholder = { Text("Add item...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    enabled = draftItem.isNotBlank(),
                    onClick = {
                        onAddItem(draftItem)
                        draftItem = ""
                    }
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Add item")
                }
            }
        }
    }
}

@Composable
private fun CreateKeepListDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, colorHex: Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(KEEP_PASTEL_COLORS.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Google Keep List") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("List Name") },
                    placeholder = { Text("e.g., Costco Run, Vacation Checklist") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Card Color", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KEEP_PASTEL_COLORS.forEach { hex ->
                        val selected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable { selectedColor = hex }
                                .padding(2.dp)
                        ) {
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(Color.Transparent)
                                ) {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        shape = CircleShape,
                                        color = Color.Transparent,
                                        border = BorderStroke(3.dp, ZkylightColors.Primary)
                                    ) {}
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = { onCreate(title, selectedColor) }
            ) {
                Text("Create List")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
