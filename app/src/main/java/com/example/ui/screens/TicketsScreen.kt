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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.ReportProblem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ActiveSessionRole
import com.example.data.Branch
import com.example.data.ComplaintTicket
import com.example.data.TicketPriority
import com.example.data.TicketStatus
import com.example.data.TicketStep
import com.example.data.decodeTicketStep
import com.example.data.encodeTicketStep
import com.example.data.formatDateTime
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErpCard
import com.example.ui.components.KpiTile
import com.example.ui.components.PhotoCaptureField
import com.example.ui.components.PickerDropdownField
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonSoft
import com.example.ui.theme.EmeraldSoft
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SapphirePrimary
import com.example.ui.theme.SapphireSoft
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SlateNavy900
import com.example.ui.theme.SurfaceTint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val TICKET_CATEGORIES = listOf(
    "Security Service",
    "Attendance / Shortage",
    "Housekeeping",
    "Water / Tanker",
    "Gate Pass Issue",
    "Payroll / Compliance",
    "Behaviour / Misconduct",
    "Equipment / Maintenance"
)

@Composable
fun TicketsScreen(
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    tickets: List<ComplaintTicket>,
    onCreateTicket: (ComplaintTicket) -> Unit,
    onAddReply: (ComplaintTicket, TicketStatus, String, String, String, String) -> Unit,
    onDeleteTicket: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var activeTicket by remember { mutableStateOf<ComplaintTicket?>(null) }

    val openCount = tickets.count { it.status == TicketStatus.OPEN.name || it.status == TicketStatus.ASSIGNED.name }
    val inProgressCount = tickets.count { it.status == TicketStatus.IN_PROGRESS.name }
    val resolvedCount = tickets.count { it.status == TicketStatus.RESOLVED.name || it.status == TicketStatus.CLOSED.name }

    val filtered = remember(tickets, statusFilter) {
        when (statusFilter) {
            "OPEN" -> tickets.filter { it.status == TicketStatus.OPEN.name || it.status == TicketStatus.ASSIGNED.name }
            "IN_PROGRESS" -> tickets.filter { it.status == TicketStatus.IN_PROGRESS.name }
            "RESOLVED" -> tickets.filter { it.status == TicketStatus.RESOLVED.name || it.status == TicketStatus.CLOSED.name }
            else -> tickets
        }
    }

    // Keep open dialog synced with live updates
    val syncedActiveTicket = remember(activeTicket, tickets) {
        val current = activeTicket ?: return@remember null
        tickets.firstOrNull { it.id == current.id } ?: current
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KpiTile("Open", openCount.toString(), Icons.Outlined.ReportProblem, CrimsonAlert, CrimsonSoft, Modifier.weight(1f))
                KpiTile("Active", inProgressCount.toString(), Icons.Outlined.HourglassTop, AmberWarning, AmberSoft, Modifier.weight(1f))
                KpiTile("Resolved", resolvedCount.toString(), Icons.Outlined.CheckCircle, EmeraldSuccess, EmeraldSoft, Modifier.weight(1f))
            }
        }

        item {
            Button(
                onClick = { showCreateDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = SapphirePrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_ticket_button")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Raise Complaint Ticket")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL" to "All", "OPEN" to "Open", "IN_PROGRESS" to "In Progress", "RESOLVED" to "Resolved").forEach { (key, lbl) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(lbl) }
                    )
                }
            }
        }

        item { SectionHeader("Complaint Tickets", "${filtered.size} shown · Step-wise tracking") }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.ConfirmationNumber,
                    title = "No complaint tickets",
                    body = "Raise a ticket to track issues step by step from Open to Closed."
                )
            }
        } else {
            items(filtered, key = { it.id.ifBlank { it.ticketCode } }) { t ->
                val statusEnum = TicketStatus.fromRaw(t.status)
                val prioEnum = TicketPriority.fromRaw(t.priority)
                ErpCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(t.ticketCode, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = SapphirePrimary)
                            StatusPill(
                                text = prioEnum.label,
                                color = priorityColor(prioEnum),
                                background = priorityBg(prioEnum)
                            )
                        }
                        StatusPill(
                            text = statusEnum.label,
                            color = statusColor(statusEnum),
                            background = statusBg(statusEnum)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(t.subject, style = MaterialTheme.typography.titleMedium, color = SlateNavy900)
                    Text(
                        "${t.branchName} · ${t.category} · Raised by ${t.raisedBy}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateMuted
                    )
                    if (t.description.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(t.description, style = MaterialTheme.typography.bodySmall, color = SlateNavy900, maxLines = 2)
                    }
                    Spacer(Modifier.height(10.dp))
                    TicketStepperBar(currentStep = statusEnum.stepIndex)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { activeTicket = t },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("View Timeline / Reply (${t.steps.size})")
                        }
                        if (activeRole.canAddOrEdit && t.id.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { onDeleteTicket(t.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete ticket", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTicketDialog(
            activeRole = activeRole,
            userDisplayName = userDisplayName,
            branches = branches,
            onDismiss = { showCreateDialog = false },
            onSave = { ticket ->
                onCreateTicket(ticket)
                showCreateDialog = false
            },
            onShowMessage = onShowMessage
        )
    }

    if (syncedActiveTicket != null) {
        TicketTimelineDialog(
            ticket = syncedActiveTicket,
            userDisplayName = userDisplayName,
            userRole = activeRole.role.label,
            onDismiss = { activeTicket = null },
            onPostUpdate = { newStatus, replyText, assignedTo ->
                onAddReply(syncedActiveTicket, newStatus, userDisplayName, activeRole.role.label, replyText, assignedTo)
            },
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun TicketStepperBar(currentStep: Int) {
    val labels = listOf("Open", "Assign", "Work", "Resolve", "Close")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { idx, lbl ->
            val reached = idx <= currentStep
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (reached) SapphirePrimary else BorderHairline),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${idx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (reached) Color.White else SlateMuted
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    lbl,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (reached) SlateNavy900 else SlateMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CreateTicketDialog(
    activeRole: ActiveSessionRole,
    userDisplayName: String,
    branches: List<Branch>,
    onDismiss: () -> Unit,
    onSave: (ComplaintTicket) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val defaultBranch = if (activeRole.isBranchRestricted) {
        branches.firstOrNull { it.id == activeRole.assignedBranchId }
            ?: Branch(id = activeRole.assignedBranchId, name = activeRole.assignedBranchName)
    } else branches.firstOrNull()

    var branchId by remember { mutableStateOf(defaultBranch?.id ?: "") }
    var branchName by remember { mutableStateOf(defaultBranch?.name ?: activeRole.assignedBranchName) }
    var category by remember { mutableStateOf(TICKET_CATEGORIES.first()) }
    var priority by remember { mutableStateOf(TicketPriority.MEDIUM) }
    var subject by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var assignedTo by remember { mutableStateOf("") }
    var photoPath by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Raise Complaint Ticket") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!activeRole.isBranchRestricted && branches.isNotEmpty()) {
                    PickerDropdownField(
                        label = "Branch",
                        selectedLabel = branchName.ifBlank { "Select Branch" },
                        items = branches,
                        itemLabel = { it.name },
                        onSelect = {
                            branchId = it.id
                            branchName = it.name
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PickerDropdownField(
                        label = "Category",
                        selectedLabel = category,
                        items = TICKET_CATEGORIES,
                        itemLabel = { it },
                        onSelect = { category = it },
                        modifier = Modifier.weight(1.2f)
                    )
                    PickerDropdownField(
                        label = "Priority",
                        selectedLabel = priority.label,
                        items = TicketPriority.entries,
                        itemLabel = { it.label },
                        onSelect = { priority = it },
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject / Issue Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = assignedTo,
                    onValueChange = { assignedTo = it },
                    label = { Text("Assign To (Supervisor / Officer)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                PhotoCaptureField(
                    label = "Attach Evidence Photo (Optional)",
                    photoPath = photoPath,
                    folder = "tickets",
                    prefix = "tkt",
                    onPhotoChanged = { photoPath = it },
                    onError = onShowMessage
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (subject.isBlank()) {
                        onShowMessage("Please enter a ticket subject.")
                        return@Button
                    }
                    val now = System.currentTimeMillis()
                    val code = "TKT-" + SimpleDateFormat("MMdd-HHmm", Locale.US).format(Date(now))
                    val initStep = encodeTicketStep(
                        TicketStep(
                            timestampMs = now,
                            author = userDisplayName,
                            role = activeRole.role.label,
                            status = TicketStatus.OPEN.name,
                            message = description.trim().ifBlank { "Ticket raised: ${subject.trim()}" }
                        )
                    )
                    onSave(
                        ComplaintTicket(
                            ticketCode = code,
                            branchId = branchId,
                            branchName = branchName.ifBlank { "All Branches" },
                            category = category,
                            priority = priority.name,
                            subject = subject.trim(),
                            description = description.trim(),
                            raisedBy = userDisplayName,
                            raisedByRole = activeRole.role.label,
                            assignedTo = assignedTo.trim(),
                            status = TicketStatus.OPEN.name,
                            photoPath = photoPath,
                            steps = listOf(initStep),
                            createdAtMs = now
                        )
                    )
                },
                modifier = Modifier.testTag("confirm_create_ticket_button")
            ) {
                Text("Raise Ticket")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TicketTimelineDialog(
    ticket: ComplaintTicket,
    userDisplayName: String,
    userRole: String,
    onDismiss: () -> Unit,
    onPostUpdate: (TicketStatus, String, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val currentStatus = TicketStatus.fromRaw(ticket.status)
    var nextStatus by remember(ticket.status) { mutableStateOf(currentStatus) }
    var assignedTo by remember(ticket.assignedTo) { mutableStateOf(ticket.assignedTo) }
    var replyText by remember { mutableStateOf("") }
    val steps = remember(ticket.steps) { ticket.steps.map(::decodeTicketStep) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("${ticket.ticketCode} · ${ticket.subject}", style = MaterialTheme.typography.titleMedium)
                Text("${ticket.branchName} · ${ticket.category}", style = MaterialTheme.typography.bodySmall, color = SlateMuted)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TicketStepperBar(currentStep = currentStatus.stepIndex)
                HorizontalDivider()
                Text("Step-wise Reply Timeline", style = MaterialTheme.typography.labelLarge, color = SlateNavy900)
                steps.forEachIndexed { idx, step ->
                    val sEnum = TicketStatus.fromRaw(step.status)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceTint,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Step ${idx + 1} · ${step.author} (${step.role.ifBlank { "Staff" }})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = SlateNavy900
                                )
                                StatusPill(
                                    text = sEnum.label,
                                    color = statusColor(sEnum),
                                    background = statusBg(sEnum)
                                )
                            }
                            Text(step.message, style = MaterialTheme.typography.bodySmall, color = SlateNavy900)
                            if (step.timestampMs > 0L) {
                                Text(formatDateTime(step.timestampMs), style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Post Next Step / Reply", style = MaterialTheme.typography.labelLarge, color = SlateNavy900)
                PickerDropdownField(
                    label = "Update Status",
                    selectedLabel = nextStatus.label,
                    items = TicketStatus.entries,
                    itemLabel = { it.label },
                    onSelect = { nextStatus = it }
                )
                OutlinedTextField(
                    value = assignedTo,
                    onValueChange = { assignedTo = it },
                    label = { Text("Assigned Officer") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text("Reply / Action Taken *") },
                    placeholder = { Text("Updating as $userDisplayName ($userRole)...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (replyText.isBlank()) {
                        onShowMessage("Please enter a reply or action note.")
                        return@Button
                    }
                    onPostUpdate(nextStatus, replyText.trim(), assignedTo.trim())
                    replyText = ""
                },
                modifier = Modifier.testTag("post_ticket_reply_button")
            ) {
                Text("Post Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun priorityColor(p: TicketPriority): Color = when (p) {
    TicketPriority.LOW -> SlateMuted
    TicketPriority.MEDIUM -> SapphirePrimary
    TicketPriority.HIGH -> AmberWarning
    TicketPriority.CRITICAL -> CrimsonAlert
}

private fun priorityBg(p: TicketPriority): Color = when (p) {
    TicketPriority.LOW -> SurfaceTint
    TicketPriority.MEDIUM -> SapphireSoft
    TicketPriority.HIGH -> AmberSoft
    TicketPriority.CRITICAL -> CrimsonSoft
}

private fun statusColor(s: TicketStatus): Color = when (s) {
    TicketStatus.OPEN -> CrimsonAlert
    TicketStatus.ASSIGNED -> SapphirePrimary
    TicketStatus.IN_PROGRESS -> AmberWarning
    TicketStatus.RESOLVED -> EmeraldSuccess
    TicketStatus.CLOSED -> SlateMuted
}

private fun statusBg(s: TicketStatus): Color = when (s) {
    TicketStatus.OPEN -> CrimsonSoft
    TicketStatus.ASSIGNED -> SapphireSoft
    TicketStatus.IN_PROGRESS -> AmberSoft
    TicketStatus.RESOLVED -> EmeraldSoft
    TicketStatus.CLOSED -> SurfaceTint
}
