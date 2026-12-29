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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.Chore
import com.example.zkylight.model.ChoreStatus
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.RedemptionRecord
import com.example.zkylight.model.RewardType
import com.example.zkylight.model.TelegramAlert
import com.example.zkylight.ui.components.MemberAvatar
import com.example.zkylight.ui.components.ParentPinDialog
import com.example.zkylight.ui.components.formatTimestampShort
import com.example.zkylight.ui.theme.ZkylightColors
import java.util.Locale

private enum class ChoreBoardFilter { ALL, AVAILABLE, CLAIMED, COMPLETED }
private enum class SideLogTab { HISTORY, TELEGRAM }

@Composable
fun ChoresRewardsScreen(
    members: List<FamilyMember>,
    chores: List<Chore>,
    redemptions: List<RedemptionRecord>,
    telegramAlerts: List<TelegramAlert>,
    settings: AppSettings,
    onGrabChore: (choreId: String, kidId: String) -> Unit,
    onReleaseChore: (choreId: String) -> Unit,
    onCompleteChore: (choreId: String, kidId: String?) -> Unit,
    onAddChore: (title: String, desc: String, stars: Int, category: String) -> Unit,
    onDeleteChore: (choreId: String) -> Unit,
    onResetCompletedChores: () -> Unit,
    onAdjustStars: (kidId: String, delta: Int) -> Unit,
    onRedeemStars: (kidId: String, stars: Int, rewardType: RewardType) -> Unit,
    modifier: Modifier = Modifier
) {
    val kids = remember(members) { members.filter { it.role == MemberRole.KID } }
    val memberById = remember(members) { members.associateBy { it.id } }

    var parentUnlocked by remember { mutableStateOf(false) }
    var pendingPinAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    var choreFilter by remember { mutableStateOf(ChoreBoardFilter.ALL) }
    var sideTab by remember { mutableStateOf(SideLogTab.HISTORY) }
    var historyKidFilter by remember { mutableStateOf<String?>(null) }

    var choreToGrab by remember { mutableStateOf<Chore?>(null) }
    var kidToRedeem by remember { mutableStateOf<FamilyMember?>(null) }
    var showAddChoreDialog by remember { mutableStateOf(false) }

    fun requireParentPin(title: String, action: () -> Unit) {
        if (parentUnlocked) {
            action()
        } else {
            pendingPinAction = title to action
        }
    }

    val filteredChores = remember(chores, choreFilter) {
        when (choreFilter) {
            ChoreBoardFilter.ALL -> chores.sortedBy { it.status.ordinal }
            ChoreBoardFilter.AVAILABLE -> chores.filter { it.status == ChoreStatus.AVAILABLE }
            ChoreBoardFilter.CLAIMED -> chores.filter { it.status == ChoreStatus.CLAIMED }
            ChoreBoardFilter.COMPLETED -> chores.filter { it.status == ChoreStatus.COMPLETED }
        }
    }

    val filteredHistory = remember(redemptions, historyKidFilter) {
        if (historyKidFilter == null) redemptions else redemptions.filter { it.kidId == historyKidFilter }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Chores & Star Rewards",
                    style = MaterialTheme.typography.headlineMedium,
                    color = ZkylightColors.TextPrimary
                )
                Text(
                    text = "Conversion Rate: ${settings.starsPer30Min} ⭐ = 30 min Tablet Time  •  ${settings.starsPer3Cad} ⭐ = $3.00 USD",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (parentUnlocked) {
                    OutlinedButton(onClick = onResetCompletedChores) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Done")
                    }
                    Button(onClick = { showAddChoreDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Chore")
                    }
                    OutlinedButton(
                        onClick = { parentUnlocked = false },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZkylightColors.Primary)
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock Parent Mode")
                    }
                } else {
                    OutlinedButton(
                        onClick = {
                            requireParentPin("Unlock Parent Controls") {
                                parentUnlocked = true
                            }
                        }
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Parent Mode (PIN)")
                    }
                }
            }
        }

        // Kids Star Cards
        if (kids.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = ZkylightColors.Surface,
                border = BorderStroke(1.dp, ZkylightColors.Border)
            ) {
                Text(
                    text = "No kid profiles configured yet — add your family members in Settings → Profiles (default PIN: 1234).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZkylightColors.TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                kids.forEach { kid ->
                    KidRewardCard(
                        kid = kid,
                        settings = settings,
                        parentUnlocked = parentUnlocked,
                        onRedeemClick = { kidToRedeem = kid },
                        onAdjustStars = { delta -> onAdjustStars(kid.id, delta) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Main Split Area: Chores for Grabs + Redemption History / Telegram Alerts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Left: Shared Chores for Grabs
            Surface(
                modifier = Modifier
                    .weight(1.45f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Shared Chores for Grabs",
                            style = MaterialTheme.typography.titleLarge,
                            color = ZkylightColors.TextPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val counts = mapOf(
                                ChoreBoardFilter.ALL to "All (${chores.size})",
                                ChoreBoardFilter.AVAILABLE to "Open (${chores.count { it.status == ChoreStatus.AVAILABLE }})",
                                ChoreBoardFilter.CLAIMED to "Grabbed (${chores.count { it.status == ChoreStatus.CLAIMED }})",
                                ChoreBoardFilter.COMPLETED to "Done (${chores.count { it.status == ChoreStatus.COMPLETED }})"
                            )
                            ChoreBoardFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = choreFilter == f,
                                    onClick = { choreFilter = f },
                                    label = { Text(counts[f].orEmpty()) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (filteredChores.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (chores.isEmpty()) {
                                    "No chores yet. Tap 'Parent Mode (PIN)' above to add chores for grabs."
                                } else {
                                    "No chores match this filter."
                                },
                                color = ZkylightColors.TextSecondary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredChores, key = { it.id }) { chore ->
                                val claimedBy = chore.claimedById?.let { memberById[it] }
                                ChoreCardItem(
                                    chore = chore,
                                    claimedBy = claimedBy,
                                    parentUnlocked = parentUnlocked,
                                    onGrabClick = { choreToGrab = chore },
                                    onReleaseClick = { onReleaseChore(chore.id) },
                                    onCompleteClick = { onCompleteChore(chore.id, chore.claimedById) },
                                    onDeleteClick = { onDeleteChore(chore.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Right: Redemption History & Telegram Notification Log
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = RoundedCornerShape(18.dp),
                color = ZkylightColors.Surface,
                shadowElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = sideTab == SideLogTab.HISTORY,
                            onClick = { sideTab = SideLogTab.HISTORY },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            icon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        ) {
                            Text("Redemptions (${redemptions.size})")
                        }
                        SegmentedButton(
                            selected = sideTab == SideLogTab.TELEGRAM,
                            onClick = { sideTab = SideLogTab.TELEGRAM },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        ) {
                            Text("Telegram (${telegramAlerts.size})")
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (sideTab == SideLogTab.HISTORY) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            FilterChip(
                                selected = historyKidFilter == null,
                                onClick = { historyKidFilter = null },
                                label = { Text("All") }
                            )
                            kids.forEach { kid ->
                                FilterChip(
                                    selected = historyKidFilter == kid.id,
                                    onClick = { historyKidFilter = if (historyKidFilter == kid.id) null else kid.id },
                                    label = { Text(kid.name) }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        if (filteredHistory.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No redemptions recorded yet.",
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(filteredHistory, key = { it.id }) { rec ->
                                    val kidColor = Color(memberById[rec.kidId]?.colorHex ?: 0xFF0F766E)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = ZkylightColors.SurfaceMuted,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = if (rec.rewardType == RewardType.TABLET_TIME) {
                                                        Icons.Default.TabletAndroid
                                                    } else {
                                                        Icons.Default.AttachMoney
                                                    },
                                                    contentDescription = null,
                                                    tint = kidColor
                                                )
                                                Column {
                                                    Text(
                                                        text = "${rec.kidName} • ${rec.rewardSummary}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = ZkylightColors.TextPrimary
                                                    )
                                                    Text(
                                                        text = formatTimestampShort(rec.timestampMillis),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = ZkylightColors.TextSecondary
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "-${rec.starsSpent} ⭐",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = ZkylightColors.AccentGold,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // Telegram notification feed
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(telegramAlerts, key = { it.id }) { alert ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF0EA5E9).copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(
                                            text = alert.message,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = ZkylightColors.TextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${formatTimestampShort(alert.timestampMillis)} • ${alert.deliveryStatus}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ZkylightColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Kid Picker Dialog for Grabbing a Chore
    choreToGrab?.let { chore ->
        AlertDialog(
            onDismissRequest = { choreToGrab = null },
            title = { Text("Who is grabbing this chore?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${chore.title} (+${chore.stars} ⭐)",
                        style = MaterialTheme.typography.titleMedium,
                        color = ZkylightColors.Primary
                    )
                    kids.forEach { kid ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onGrabChore(chore.id, kid.id)
                                    choreToGrab = null
                                },
                            color = Color(kid.colorHex).copy(alpha = 0.14f),
                            border = BorderStroke(1.5.dp, Color(kid.colorHex)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MemberAvatar(kid, size = 38.dp)
                                    Text(
                                        text = kid.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = ZkylightColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "${kid.stars} ⭐",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ZkylightColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { choreToGrab = null }) { Text("Cancel") }
            }
        )
    }

    // Redeem Stars Dialog
    kidToRedeem?.let { kid ->
        RedeemStarsDialog(
            kid = kid,
            settings = settings,
            onDismiss = { kidToRedeem = null },
            onConfirmRedeem = { starsSpent, rewardType ->
                kidToRedeem = null
                requireParentPin("Approve ${kid.name}'s Redemption") {
                    onRedeemStars(kid.id, starsSpent, rewardType)
                }
            }
        )
    }

    // Add New Chore Dialog (Parent Mode)
    if (showAddChoreDialog) {
        AddChoreDialog(
            onDismiss = { showAddChoreDialog = false },
            onAdd = { title, desc, stars, category ->
                onAddChore(title, desc, stars, category)
                showAddChoreDialog = false
            }
        )
    }

    // Parent PIN Dialog
    pendingPinAction?.let { (title, action) ->
        ParentPinDialog(
            expectedPin = settings.parentPin,
            title = title,
            onDismiss = { pendingPinAction = null },
            onSuccess = {
                pendingPinAction = null
                action()
            }
        )
    }
}

@Composable
private fun KidRewardCard(
    kid: FamilyMember,
    settings: AppSettings,
    parentUnlocked: Boolean,
    onRedeemClick: () -> Unit,
    onAdjustStars: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(kid.colorHex)
    val equivMin = settings.starsToMinutes(kid.stars)
    val equivCad = String.format(Locale.CANADA, "$%.2f", settings.starsToCad(kid.stars))

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = ZkylightColors.Surface,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MemberAvatar(kid, size = 40.dp)
                    Column {
                        Text(
                            text = kid.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = ZkylightColors.TextPrimary
                        )
                        Text(
                            text = "$equivMin min  •  $equivCad USD",
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ZkylightColors.AccentGoldSoft
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = ZkylightColors.AccentGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "${kid.stars}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZkylightColors.AccentGold
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRedeemClick,
                    enabled = kid.stars >= 50,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text("Redeem ⭐", fontSize = 13.sp)
                }
                if (parentUnlocked) {
                    OutlinedButton(
                        onClick = { onAdjustStars(-50) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("-50") }
                    OutlinedButton(
                        onClick = { onAdjustStars(50) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("+50") }
                }
            }
        }
    }
}

@Composable
private fun ChoreCardItem(
    chore: Chore,
    claimedBy: FamilyMember?,
    parentUnlocked: Boolean,
    onGrabClick: () -> Unit,
    onReleaseClick: () -> Unit,
    onCompleteClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val bgColor = when (chore.status) {
        ChoreStatus.AVAILABLE -> ZkylightColors.SurfaceMuted.copy(alpha = 0.65f)
        ChoreStatus.CLAIMED -> Color(claimedBy?.colorHex ?: 0xFF0F766E).copy(alpha = 0.12f)
        ChoreStatus.COMPLETED -> Color(0xFF10B981).copy(alpha = 0.14f)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(
            1.dp,
            when (chore.status) {
                ChoreStatus.CLAIMED -> Color(claimedBy?.colorHex ?: 0xFF0F766E)
                ChoreStatus.COMPLETED -> Color(0xFF10B981)
                else -> ZkylightColors.Border
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = chore.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = ZkylightColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ZkylightColors.AccentGoldSoft
                    ) {
                        Text(
                            text = "+${chore.stars} ⭐",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ZkylightColors.Surface
                    ) {
                        Text(
                            text = chore.category,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = ZkylightColors.TextSecondary
                        )
                    }
                }
                if (chore.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = chore.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZkylightColors.TextSecondary,
                        maxLines = 2
                    )
                }
                if (claimedBy != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val statusLine = if (chore.status == ChoreStatus.COMPLETED) {
                        "Completed by ${claimedBy.emoji} ${claimedBy.name}" +
                            (chore.completedAtMillis?.let { " • ${formatTimestampShort(it)}" } ?: "")
                    } else {
                        "Grabbed by ${claimedBy.emoji} ${claimedBy.name}"
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(claimedBy.colorHex)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (chore.status) {
                    ChoreStatus.AVAILABLE -> {
                        Button(onClick = onGrabClick) {
                            Text("Grab Chore")
                        }
                    }

                    ChoreStatus.CLAIMED -> {
                        OutlinedButton(onClick = onReleaseClick) {
                            Text("Release")
                        }
                        Button(
                            onClick = onCompleteClick,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Complete")
                        }
                    }

                    ChoreStatus.COMPLETED -> {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF059669)
                        ) {
                            Text(
                                text = "✓ Done",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                if (parentUnlocked) {
                    IconButton(onClick = onDeleteClick) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete chore", tint = ZkylightColors.Danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun RedeemStarsDialog(
    kid: FamilyMember,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onConfirmRedeem: (starsSpent: Int, rewardType: RewardType) -> Unit
) {
    var rewardType by remember { mutableStateOf(RewardType.TABLET_TIME) }
    val maxStars = (kid.stars / 50) * 50
    var starsToSpend by remember { mutableIntStateOf(300.coerceAtMost(maxStars).coerceAtLeast(50)) }

    val minutesValue = settings.starsToMinutes(starsToSpend)
    val cadValue = String.format(Locale.US, "$%.2f USD", settings.starsToCad(starsToSpend))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Redeem ${kid.name}'s Stars") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Available balance: ${kid.stars} ⭐",
                    style = MaterialTheme.typography.titleMedium,
                    color = ZkylightColors.Primary
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = rewardType == RewardType.TABLET_TIME,
                        onClick = { rewardType = RewardType.TABLET_TIME },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) {
                        Text("Tablet Time")
                    }
                    SegmentedButton(
                        selected = rewardType == RewardType.CASH_CAD,
                        onClick = { rewardType = RewardType.CASH_CAD },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) {
                        Text("Cash (USD)")
                    }
                }

                // Quick presets
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(150, 300, 600).forEach { preset ->
                        FilterChip(
                            selected = starsToSpend == preset,
                            enabled = preset <= kid.stars,
                            onClick = { starsToSpend = preset },
                            label = {
                                val label = if (rewardType == RewardType.TABLET_TIME) {
                                    "${settings.starsToMinutes(preset)}m ($preset⭐)"
                                } else {
                                    String.format(Locale.CANADA, "$%.2f ($preset⭐)", settings.starsToCad(preset))
                                }
                                Text(label)
                            }
                        )
                    }
                }

                // Stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { starsToSpend = (starsToSpend - 50).coerceAtLeast(50) },
                        enabled = starsToSpend > 50
                    ) { Text("-50 ⭐") }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$starsToSpend ⭐",
                            style = MaterialTheme.typography.headlineSmall,
                            color = ZkylightColors.AccentGold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (rewardType == RewardType.TABLET_TIME) {
                                "= $minutesValue min Tablet Time"
                            } else {
                                "= $cadValue"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = ZkylightColors.TextPrimary
                        )
                    }

                    OutlinedButton(
                        onClick = { starsToSpend = (starsToSpend + 50).coerceAtMost(maxStars) },
                        enabled = starsToSpend + 50 <= kid.stars
                    ) { Text("+50 ⭐") }
                }

                HorizontalDivider(color = ZkylightColors.Border)
                Text(
                    text = "Parent PIN required to confirm redemption.",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZkylightColors.TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                enabled = starsToSpend in 50..kid.stars,
                onClick = { onConfirmRedeem(starsToSpend, rewardType) }
            ) {
                Text("Confirm Redemption")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddChoreDialog(
    onDismiss: () -> Unit,
    onAdd: (title: String, desc: String, stars: Int, category: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Household") }
    var stars by remember { mutableIntStateOf(75) }

    val parsedTitles = remember(title) {
        title.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Chore(s) to Grabs Board") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Chore Title(s) — separate multiple with commas") },
                    placeholder = { Text("e.g. Unload dishwasher, Vacuum rug, Walk dog") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (parsedTitles.size > 1) {
                    Text(
                        text = "Will add ${parsedTitles.size} chores (+$stars ⭐ each): ${parsedTitles.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ZkylightColors.Primary
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Instructions (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reward:", style = MaterialTheme.typography.labelLarge)
                    listOf(50, 75, 100, 150, 200).forEach { amt ->
                        FilterChip(
                            selected = stars == amt,
                            onClick = { stars = amt },
                            label = { Text("$amt⭐") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = parsedTitles.isNotEmpty(),
                onClick = { onAdd(title, description, stars, category) }
            ) {
                Text(if (parsedTitles.size > 1) "Add ${parsedTitles.size} Chores" else "Add Chore")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
