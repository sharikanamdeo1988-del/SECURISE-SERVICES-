package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.StarRate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.ChatMessage
import com.example.data.ClientFeedback
import com.example.data.Employee
import com.example.data.formatDateTime
import com.example.data.formatTimeOnly
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceWhite
import com.example.util.ExternalActions
import java.util.Locale

private val FEEDBACK_CATEGORIES = listOf(
    "Service Quality",
    "Guard Turnout",
    "Patrolling",
    "Water / Tanker",
    "Gate Management",
    "Housekeeping",
    "General"
)

@Composable
fun FeedbackChatScreen(
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    employees: List<Employee>,
    feedbackList: List<ClientFeedback>,
    chatMessages: List<ChatMessage>,
    onAddFeedback: (ClientFeedback) -> Unit,
    onDeleteFeedback: (String) -> Unit,
    onSendMessage: (ChatMessage) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab, containerColor = SurfaceWhite) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Live Feedback (${feedbackList.size})") },
                modifier = Modifier.testTag("tab_live_feedback")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Direct Chat (${chatMessages.size})") },
                modifier = Modifier.testTag("tab_direct_chat")
            )
        }

        if (selectedTab == 0) {
            LiveFeedbackTab(
                activeRole = activeRole,
                userDisplayName = userDisplayName,
                branches = branches,
                feedbackList = feedbackList,
                onAddFeedback = onAddFeedback,
                onDeleteFeedback = onDeleteFeedback,
                onShowMessage = onShowMessage
            )
        } else {
            DirectChatTab(
                activeRole = activeRole,
                userDisplayName = userDisplayName,
                branches = branches,
                employees = employees,
                chatMessages = chatMessages,
                onSendMessage = onSendMessage,
                onDeleteMessage = onDeleteMessage,
                onShowMessage = onShowMessage
            )
        }
    }
}

@Composable
private fun LiveFeedbackTab(
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    feedbackList: List<ClientFeedback>,
    onAddFeedback: (ClientFeedback) -> Unit,
    onDeleteFeedback: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val defaultBranch = remember(branches, activeRole) {
        if (activeRole.isBranchRestricted) {
            branches.firstOrNull { it.id == activeRole.assignedBranchId } ?: Branch(
                id = activeRole.assignedBranchId,
                name = activeRole.assignedBranchName
            )
        } else branches.firstOrNull()
    }
    var selectedBranchId by remember(defaultBranch) { mutableStateOf(defaultBranch?.id ?: "") }
    var selectedBranchName by remember(defaultBranch) { mutableStateOf(defaultBranch?.name ?: activeRole.assignedBranchName) }
    var category by remember { mutableStateOf(FEEDBACK_CATEGORIES.first()) }
    var rating by remember { mutableIntStateOf(5) }
    var clientName by remember(userDisplayName) { mutableStateOf(userDisplayName) }
    var message by remember { mutableStateOf("") }

    val avgRating = remember(feedbackList) {
        if (feedbackList.isEmpty()) 0.0 else feedbackList.map { it.rating }.average()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    label = "Total Feedback",
                    value = feedbackList.size.toString(),
                    icon = Icons.Outlined.RateReview,
                    accent = SapphirePrimary,
                    accentBg = SapphireSoft,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = "Avg Rating",
                    value = if (feedbackList.isEmpty()) "—" else String.format(Locale.US, "%.1f / 5", avgRating),
                    icon = Icons.Outlined.StarRate,
                    accent = AmberWarning,
                    accentBg = AmberSoft,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            ErpCard {
                Text("Submit Live Client Feedback", style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!activeRole.isBranchRestricted && branches.isNotEmpty()) {
                        PickerDropdownField(
                            label = "Branch",
                            selectedLabel = selectedBranchName.ifBlank { "Select Branch" },
                            items = branches,
                            itemLabel = { it.name },
                            onSelect = {
                                selectedBranchId = it.id
                                selectedBranchName = it.name
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    PickerDropdownField(
                        label = "Category",
                        selectedLabel = category,
                        items = FEEDBACK_CATEGORIES,
                        itemLabel = { it },
                        onSelect = { category = it },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = clientName,
                    onValueChange = { clientName = it },
                    label = { Text("Client / Sender Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Text("Service Rating", style = MaterialTheme.typography.labelLarge, color = SlateNavy900)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (star in 1..5) {
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Rate $star star",
                                tint = if (star <= rating) AmberWarning else SlateMuted,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    StatusPill(
                        text = "$rating / 5",
                        color = if (rating >= 4) EmeraldSuccess else if (rating == 3) AmberWarning else CrimsonAlert,
                        background = if (rating >= 4) EmeraldSoft else AmberSoft
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Feedback Comments") },
                    placeholder = { Text("Share live observation, appreciation, or concern...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (message.isBlank()) {
                            onShowMessage("Please enter feedback comments.")
                            return@Button
                        }
                        onAddFeedback(
                            ClientFeedback(
                                branchId = selectedBranchId,
                                branchName = selectedBranchName.ifBlank { "All Branches" },
                                clientName = clientName.trim().ifBlank { userDisplayName },
                                clientRole = activeRole.role.label,
                                category = category,
                                rating = rating.toLong(),
                                message = message.trim(),
                                createdAtMs = System.currentTimeMillis()
                            )
                        )
                        message = ""
                        rating = 5
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_feedback_button")
                ) {
                    Icon(Icons.Outlined.RateReview, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Submit Live Feedback")
                }
            }
        }

        item { SectionHeader("Recent Client Feedback", "${feedbackList.size} entries") }

        if (feedbackList.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.RateReview,
                    title = "No feedback yet",
                    body = "Client ratings and branch comments appear live here."
                )
            }
        } else {
            items(feedbackList, key = { it.id.ifBlank { "${it.createdAtMs}_${it.clientName}" } }) { fb ->
                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fb.clientName, style = MaterialTheme.typography.titleSmall, color = SlateNavy900)
                            Text(
                                "${fb.branchName} · ${fb.category} · ${formatDateTime(fb.createdAtMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateMuted
                            )
                        }
                        StatusPill(
                            text = "${fb.rating} ★",
                            color = if (fb.rating >= 4) EmeraldSuccess else if (fb.rating == 3L) AmberWarning else CrimsonAlert,
                            background = if (fb.rating >= 4) EmeraldSoft else AmberSoft
                        )
                        if (activeRole.canAddOrEdit && fb.id.isNotBlank()) {
                            IconButton(onClick = { onDeleteFeedback(fb.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete feedback", tint = CrimsonAlert)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(fb.message, style = MaterialTheme.typography.bodyMedium, color = SlateNavy900)
                }
            }
        }
    }
}

@Composable
private fun DirectChatTab(
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    employees: List<Employee>,
    chatMessages: List<ChatMessage>,
    onSendMessage: (ChatMessage) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var chatBranchId by remember(activeRole) {
        mutableStateOf(if (activeRole.isBranchRestricted) activeRole.assignedBranchId else "")
    }
    var draft by remember { mutableStateOf("") }

    val availableBranches = remember(branches, activeRole) {
        if (activeRole.isBranchRestricted) branches.filter { it.id == activeRole.assignedBranchId }
        else branches
    }
    val selectedBranchName = remember(chatBranchId, branches, activeRole) {
        if (chatBranchId.isBlank()) "All Branches"
        else branches.firstOrNull { it.id == chatBranchId }?.name ?: activeRole.assignedBranchName.ifBlank { "Branch" }
    }
    val branchSupervisor = remember(employees, chatBranchId) {
        employees.firstOrNull {
            (chatBranchId.isBlank() || it.branchId == chatBranchId) && it.phone.isNotBlank()
        }
    }
    val filteredMessages = remember(chatMessages, chatBranchId) {
        chatMessages
            .filter { chatBranchId.isBlank() || it.branchId == chatBranchId || it.branchId.isBlank() }
            .sortedBy { it.sentAtMs }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(filteredMessages.size) {
        if (filteredMessages.isNotEmpty()) {
            listState.animateScrollToItem(filteredMessages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Branch Scope + Quick Call Bar
        Surface(
            color = SurfaceWhite,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PickerDropdownField(
                    label = "Chat Thread",
                    selectedLabel = selectedBranchName,
                    items = if (activeRole.isBranchRestricted) availableBranches else listOf(Branch(id = "", name = "All Branches")) + availableBranches,
                    itemLabel = { it.name },
                    onSelect = { chatBranchId = it.id },
                    modifier = Modifier.weight(1f)
                )
                if (branchSupervisor != null) {
                    IconButton(
                        onClick = {
                            if (!ExternalActions.dialPhone(context, branchSupervisor.phone)) {
                                onShowMessage("Unable to open dialer for ${branchSupervisor.phone}")
                            }
                        }
                    ) {
                        Icon(Icons.Outlined.Call, contentDescription = "Call Authorised Person", tint = EmeraldSuccess)
                    }
                }
            }
        }

        // Messages Area
        if (filteredMessages.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStatePanel(
                    icon = Icons.Outlined.Forum,
                    title = "No messages in this thread",
                    body = "Start a direct conversation between Client and Authorised Person."
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredMessages, key = { it.id.ifBlank { "${it.sentAtMs}_${it.senderName}" } }) { msg ->
                    val isMine = msg.senderName.equals(userDisplayName, ignoreCase = true) &&
                        msg.senderRole.equals(activeRole.role.label, ignoreCase = true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            shape = RoundedCornerShape(
                                topStart = 14.dp,
                                topEnd = 14.dp,
                                bottomStart = if (isMine) 14.dp else 4.dp,
                                bottomEnd = if (isMine) 4.dp else 14.dp
                            ),
                            color = if (isMine) SapphirePrimary else SurfaceWhite,
                            border = if (isMine) null else BorderStroke(1.dp, BorderHairline),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        msg.senderName,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isMine) Color.White else SlateNavy900
                                    )
                                    Text(
                                        msg.senderRole,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White.copy(alpha = 0.8f) else SapphirePrimary
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isMine) Color.White else SlateNavy900
                                )
                                Spacer(Modifier.height(3.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${msg.branchName} · ${formatTimeOnly(msg.sentAtMs)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isMine) Color.White.copy(alpha = 0.75f) else SlateMuted
                                    )
                                    if (activeRole.canAddOrEdit && msg.id.isNotBlank() && isMine) {
                                        IconButton(onClick = { onDeleteMessage(msg.id) }) {
                                            Icon(
                                                Icons.Outlined.DeleteOutline,
                                                contentDescription = "Delete message",
                                                tint = Color.White.copy(alpha = 0.85f),
                                                modifier = Modifier.size(16.dp)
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

        // Composer Bar
        Surface(
            color = SurfaceWhite,
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Message Authorised Person / Client...") },
                    maxLines = 3,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (draft.isNotBlank()) SapphirePrimary else BorderHairline
                ) {
                    IconButton(
                        onClick = {
                            val clean = draft.trim()
                            if (clean.isEmpty()) return@IconButton
                            onSendMessage(
                                ChatMessage(
                                    branchId = chatBranchId,
                                    branchName = selectedBranchName,
                                    senderName = userDisplayName,
                                    senderRole = activeRole.role.label,
                                    text = clean,
                                    sentAtMs = System.currentTimeMillis()
                                )
                            )
                            draft = ""
                        },
                        enabled = draft.isNotBlank(),
                        modifier = Modifier.size(48.dp).testTag("send_chat_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Send,
                            contentDescription = "Send Message",
                            tint = if (draft.isNotBlank()) Color.White else SlateMuted
                        )
                    }
                }
            }
        }
    }
}
