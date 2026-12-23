package com.example.notify.screens.dashboard

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.Chip
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.HeaderIconButton
import com.example.notify.composables.SectionLabel
import com.example.notify.composables.StatusChip
import com.example.notify.data.Alarms
import com.example.notify.domain.GroupMemberRole
import com.example.notify.domain.HistoryAction
import com.example.notify.domain.TaskHistoryEntry
import com.example.notify.domain.TaskStatus
import com.example.notify.ui.theme.fontFamily
import com.example.notify.viewModels.AlarmInfoViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmInfoScreen(
    navController: NavController,
    modifier: Modifier = Modifier,
    viewModel: AlarmInfoViewModel = hiltViewModel(),
    currentGroupId: String,
    alarmId: String
) {
    val alarm by viewModel.alarm.observeAsState()
    val isAdmin by viewModel.isAdmin.observeAsState(false)
    val userRole by viewModel.userRole.observeAsState(GroupMemberRole.MEMBER)
    val history by viewModel.history.observeAsState(emptyList())
    val feedback by viewModel.feedback.observeAsState()
    val context = LocalContext.current

    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(currentGroupId, alarmId) {
        viewModel.getAlarmById(currentGroupId, alarmId)
    }

    LaunchedEffect(feedback) {
        val msg = feedback
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearFeedback()
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Task / Reminder", fontFamily = fontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("Delete '${alarm?.title.orEmpty()}' and cancel its scheduled local Alerts?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteAlarm(alarmId, currentGroupId) {
                            Toast.makeText(context, "Reminder deleted.", Toast.LENGTH_SHORT).show()
                            navController.popBackStack()
                        }
                    }
                ) {
                    Text("Delete", color = Color(0xFFDC2626))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Surface(
        color = colorResource(id = R.color.purpleMain),
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Task & Reminder Details",
                onBack = { navController.popBackStack() }
            ) {
                if (isAdmin || alarm?.isPersonal == true) {
                    HeaderIconButton(
                        icon = Icons.Default.Delete,
                        description = "Delete reminder",
                        onClick = { showDeleteConfirm = true },
                        background = Color(0x40EF4444),
                        tint = Color(0xFFFECACA)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
            ) {
                val current = alarm
                if (current == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = colorResource(id = R.color.purpleMain)
                    )
                } else {
                    AlarmDetails(
                        alarm = current,
                        userRole = userRole,
                        history = history,
                        onSaveStatusAndRemark = { targetStatus, remark ->
                            viewModel.updateStatusAndRemark(currentGroupId, alarmId, targetStatus, remark)
                        },
                        onSaveInterval = { d, h, m ->
                            viewModel.saveInterval(currentGroupId, alarmId, d, h, m)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AlarmDetails(
    alarm: Alarms,
    userRole: GroupMemberRole = GroupMemberRole.MEMBER,
    history: List<TaskHistoryEntry> = emptyList(),
    onSaveStatusAndRemark: (TaskStatus, String) -> Unit = { _, _ -> },
    onSaveInterval: (Int, Int, Int) -> Unit = { _, _, _ -> }
) {
    val purple = colorResource(id = R.color.purpleMain)
    val canManage = alarm.isPersonal || userRole.canManageReminders

    var selectedStatus by remember(alarm.alarmId, alarm.status) { mutableStateOf(alarm.taskStatus) }
    var remarkDraft by remember(alarm.alarmId) { mutableStateOf("") }

    var intervalOn by remember(alarm.alarmId, alarm.intervalInMillis) {
        mutableStateOf(alarm.intervalInMillis > 0L)
    }
    var days by remember(alarm.alarmId, alarm.intervalDays) {
        mutableStateOf(alarm.intervalDays.toString())
    }
    var hours by remember(alarm.alarmId, alarm.intervalHours) {
        mutableStateOf(if (alarm.intervalInMillis > 0L) alarm.intervalHours.toString() else "1")
    }
    var minutes by remember(alarm.alarmId, alarm.intervalMinutes) {
        mutableStateOf(alarm.intervalMinutes.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        DetailCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Chip(
                    text = if (alarm.isPersonal) "Personal" else alarm.groupDisp,
                    background = purple.copy(alpha = 0.12f),
                    textColor = purple
                )
                StatusChip(alarm.taskStatus)
            }
            Text(
                text = alarm.title,
                fontSize = 22.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937),
                modifier = Modifier.padding(top = 10.dp, bottom = 12.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFF3F4F6))
            )
            MetaRow(Icons.Default.DateRange, "Starts: ${alarm.dateDisplay} at ${formatTime(alarm.hour, alarm.minute)}")
            MetaRow(Icons.Default.DateRange, "Deadline: ${alarm.endDateDisplay} at ${formatTime(alarm.endHour, alarm.endMinute)}")
            MetaRow(Icons.Default.Person, "Assigned to: ${alarm.assigneeSummary()}")
        }

        DetailCard {
            SectionLabel("Description & Instructions")
            Text(
                text = alarm.description.ifBlank { "No description provided." },
                fontSize = 14.sp,
                fontFamily = fontFamily,
                color = Color(0xFF1F2937),
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        DetailCard {
            SectionLabel("Task Status & Remarks")
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusOption(
                    label = TaskStatus.IN_PROGRESS.label,
                    selected = selectedStatus == TaskStatus.IN_PROGRESS,
                    selectedBackground = Color(0xFFFEF3C7),
                    selectedText = Color(0xFFB45309),
                    modifier = Modifier.weight(1f)
                ) { selectedStatus = TaskStatus.IN_PROGRESS }

                StatusOption(
                    label = TaskStatus.TO_REVIEW.label,
                    selected = selectedStatus == TaskStatus.TO_REVIEW,
                    selectedBackground = Color(0xFFDBEAFE),
                    selectedText = Color(0xFF1D4ED8),
                    modifier = Modifier.weight(1f)
                ) { selectedStatus = TaskStatus.TO_REVIEW }

                if (canManage) {
                    StatusOption(
                        label = TaskStatus.COMPLETED.label,
                        selected = selectedStatus == TaskStatus.COMPLETED,
                        selectedBackground = Color(0xFFDCFCE7),
                        selectedText = Color(0xFF15803D),
                        modifier = Modifier.weight(1f)
                    ) { selectedStatus = TaskStatus.COMPLETED }
                }
            }

            if (!canManage) {
                Text(
                    text = "Tip: Submit 'To review' when your part is ready. A Creator or Admin reviews and marks 'Completed' with remarks.",
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            OutlinedTextField(
                value = remarkDraft,
                onValueChange = { remarkDraft = it },
                label = {
                    Text(
                        if (canManage) "Creator / Admin Remark (Optional)" else "Submission Note (Optional)",
                        fontFamily = fontFamily
                    )
                },
                placeholder = {
                    Text(
                        if (canManage) "Add review feedback or status remark..." else "Add note for review...",
                        fontFamily = fontFamily
                    )
                },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            )

            Button(
                onClick = {
                    onSaveStatusAndRemark(selectedStatus, remarkDraft)
                    remarkDraft = ""
                },
                enabled = selectedStatus != alarm.taskStatus || remarkDraft.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = purple),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Text(
                    text = if (canManage) "Update Status / Post Remark" else "Submit Status Update",
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        DetailCard {
            SectionLabel("Latest Creator / Admin Remark")
            if (alarm.latestRemark.isBlank()) {
                Text(
                    text = "No Creator/Admin remarks posted yet.",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                val formattedTime = remember(alarm.latestRemarkTimeMillis) {
                    formatTimestamp(alarm.latestRemarkTimeMillis)
                }
                Column(
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFAF5FF))
                        .padding(12.dp)
                ) {
                    Row {
                        Text(
                            text = alarm.latestRemarkAuthor.ifBlank { "Creator" },
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = purple,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formattedTime,
                            fontSize = 12.sp,
                            fontFamily = fontFamily,
                            color = Color(0xFF6B7280)
                        )
                    }
                    Text(
                        text = alarm.latestRemark,
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF1F2937),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        DetailCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Interval Alert Mode",
                        fontSize = 16.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1F2937)
                    )
                    Text(
                        text = if (alarm.intervalInMillis > 0L) {
                            "Current: every ${alarm.intervalDays}d ${alarm.intervalHours}h ${alarm.intervalMinutes}m"
                        } else {
                            "Single deadline Alert at due time"
                        },
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280)
                    )
                }
                if (canManage) {
                    Switch(
                        checked = intervalOn,
                        onCheckedChange = { intervalOn = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = purple,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = Color(0xFFD1D5DB),
                            uncheckedBorderColor = Color.Transparent,
                            checkedBorderColor = Color.Transparent
                        )
                    )
                }
            }
            if (canManage && intervalOn) {
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IntervalBox("Days", days, { days = it }, Modifier.weight(1f))
                    IntervalBox("Hours", hours, { hours = it }, Modifier.weight(1f))
                    IntervalBox("Minutes", minutes, { minutes = it }, Modifier.weight(1f))
                }
            }
            if (canManage) {
                Button(
                    onClick = {
                        if (!intervalOn) {
                            onSaveInterval(0, 0, 0)
                        } else {
                            onSaveInterval(
                                days.toIntOrNull() ?: 0,
                                (hours.toIntOrNull() ?: 0).coerceIn(0, 23),
                                (minutes.toIntOrNull() ?: 0).coerceIn(0, 59)
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = purple),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Text("Save Alert Schedule", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        DetailCard {
            SectionLabel("Task History & Remarks Log (${history.size})")
            if (history.isEmpty()) {
                Text(
                    text = "No history entries logged yet.",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    history.forEach { entry ->
                        HistoryLogRow(entry = entry, purple = purple)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryLogRow(entry: TaskHistoryEntry, purple: Color) {
    val actionLabel = runCatching { HistoryAction.valueOf(entry.action).label }
        .getOrDefault(entry.action)
    val statusDetail = if (entry.previousStatus.isNotBlank() && entry.previousStatus != entry.newStatus) {
        "${TaskStatus.fromWire(entry.previousStatus).label} → ${TaskStatus.fromWire(entry.newStatus).label}"
    } else if (entry.newStatus.isNotBlank()) {
        TaskStatus.fromWire(entry.newStatus).label
    } else {
        ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFFF8F9FC))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = entry.actorEmail.ifBlank { "Member" },
                fontSize = 12.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F2937),
                modifier = Modifier.weight(1f)
            )
            Chip(
                text = entry.actorRole,
                background = purple.copy(alpha = 0.12f),
                textColor = purple
            )
        }
        Text(
            text = buildString {
                append(actionLabel)
                if (statusDetail.isNotBlank()) append(" • $statusDetail")
            },
            fontSize = 12.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            color = purple,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (entry.remark.isNotBlank()) {
            Text(
                text = entry.remark,
                fontSize = 13.sp,
                fontFamily = fontFamily,
                color = Color(0xFF374151),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Text(
            text = formatTimestamp(entry.timestampMillis),
            fontSize = 11.sp,
            fontFamily = fontFamily,
            color = Color(0xFF9CA3AF),
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

private fun formatTimestamp(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(epochMillis))
}

@Composable
private fun MetaRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(
        modifier = Modifier.padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color(0xFF6B7280), modifier = Modifier.size(18.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun IntervalBox(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(),
            fontSize = 11.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF6B7280)
        )
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.filter(Char::isDigit).take(2)) },
            singleLine = true,
            textStyle = TextStyle(
                textAlign = TextAlign.Center,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = fontFamily
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colorResource(id = R.color.purpleMain),
                unfocusedBorderColor = Color(0xFFE5E7EB),
                unfocusedContainerColor = Color(0xFFF8F9FC),
                focusedContainerColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        )
    }
}

@Composable
private fun StatusOption(
    label: String,
    selected: Boolean,
    selectedBackground: Color,
    selectedText: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) selectedBackground else Color(0xFFF8F9FC))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) selectedText else Color(0xFF6B7280),
            textAlign = TextAlign.Center
        )
    }
}

private fun formatTime(hour: Int, minute: Int): String {
    val hour12 = when {
        hour > 12 -> hour - 12
        hour == 0 -> 12
        else -> hour
    }
    return "$hour12:${minute.toString().padStart(2, '0')} ${if (hour >= 12) "PM" else "AM"}"
}
