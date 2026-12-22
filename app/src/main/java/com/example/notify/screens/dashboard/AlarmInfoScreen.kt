package com.example.notify.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import com.example.notify.data.Alarms
import com.example.notify.domain.TaskStatus
import com.example.notify.ui.theme.fontFamily
import com.example.notify.viewModels.AlarmInfoViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AlarmInfoScreen(navController: NavController,
                    modifier: Modifier = Modifier,
                    viewModel: AlarmInfoViewModel = hiltViewModel(),
                    currentGroupId: String,
                    alarmId: String){

    val alarm by viewModel.alarm.observeAsState()
    val isAdmin by viewModel.isAdmin.observeAsState(false)

    LaunchedEffect(Unit) {
        viewModel.getAlarmById(currentGroupId, alarmId)
    }

    Surface(
        color = colorResource(id = R.color.purpleMain),
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Reminder Details",
                onBack = { navController.popBackStack() }
            ) {
                if (isAdmin) {
                    HeaderIconButton(
                        icon = Icons.Default.Delete,
                        description = "Delete reminder",
                        onClick = {
                            viewModel.deleteAlarm(alarmId, currentGroupId)
                            viewModel.fetchAlarms()
                            navController.popBackStack()
                        },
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
                    AlarmDetails(current)
                }
            }
        }
    }
}

@Composable
fun AlarmDetails(alarm: Alarms) {
    val purple = colorResource(id = R.color.purpleMain)

    var status by remember(alarm.alarmId, alarm.status) { mutableStateOf(alarm.taskStatus) }
    var intervalOn by remember(alarm.alarmId) { mutableStateOf(alarm.intervalInMillis > 0L) }
    var days by remember(alarm.alarmId) { mutableStateOf(alarm.intervalDays.toString()) }
    var hours by remember(alarm.alarmId) { mutableStateOf(alarm.intervalHours.toString()) }
    var minutes by remember(alarm.alarmId) { mutableStateOf(alarm.intervalMinutes.toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title and metadata
        DetailCard {
            Chip(
                text = alarm.groupDisp,
                background = purple.copy(alpha = 0.12f),
                textColor = purple
            )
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
                    .size(width = 1.dp, height = 1.dp)
                    .background(Color(0xFFF3F4F6))
            )
            MetaRow(Icons.Default.DateRange, "Starts: ${alarm.dateDisplay} at ${formatTime(alarm.hour, alarm.minute)}")
            MetaRow(Icons.Default.DateRange, "Ends: ${alarm.endDateDisplay} at ${formatTime(alarm.endHour, alarm.endMinute)}")
            MetaRow(Icons.Default.Person, "Assigned to: ${alarm.assigneeSummary()}")
        }

        // Interval mode
        DetailCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Interval Mode",
                        fontSize = 16.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF1F2937)
                    )
                    Text(
                        text = "Repeat alerts at a set interval",
                        fontSize = 13.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280)
                    )
                }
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
            if (intervalOn) {
                Row(
                    modifier = Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IntervalBox("Days", days, { days = it }, Modifier.weight(1f))
                    IntervalBox("Hours", hours, { hours = it }, Modifier.weight(1f))
                    IntervalBox("Minutes", minutes, { minutes = it }, Modifier.weight(1f))
                }
                Text(
                    text = "Reminders will repeat every set interval until marked Completed.",
                    fontSize = 12.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }

        // Task status
        DetailCard {
            SectionLabel("Task Status")
            Row(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusOption(
                    label = TaskStatus.IN_PROGRESS.label,
                    selected = status == TaskStatus.IN_PROGRESS,
                    selectedBackground = Color(0xFFFEF3C7),
                    selectedText = Color(0xFFB45309),
                    modifier = Modifier.weight(1f)
                ) { status = TaskStatus.IN_PROGRESS }
                StatusOption(
                    label = TaskStatus.TO_REVIEW.label,
                    selected = status == TaskStatus.TO_REVIEW,
                    selectedBackground = Color(0xFFDBEAFE),
                    selectedText = Color(0xFF1D4ED8),
                    modifier = Modifier.weight(1f)
                ) { status = TaskStatus.TO_REVIEW }
                StatusOption(
                    label = TaskStatus.COMPLETED.label,
                    selected = status == TaskStatus.COMPLETED,
                    selectedBackground = Color(0xFFDCFCE7),
                    selectedText = Color(0xFF15803D),
                    modifier = Modifier.weight(1f)
                ) { status = TaskStatus.COMPLETED }
            }
        }

        // Description
        DetailCard {
            SectionLabel("Description")
            Text(
                text = alarm.description.ifBlank { "No description." },
                fontSize = 14.sp,
                fontFamily = fontFamily,
                color = Color(0xFF1F2937),
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // Creator / Admin remarks
        DetailCard {
            SectionLabel("Creator / Admin Remarks")
            if (alarm.latestRemark.isBlank()) {
                Text(
                    text = "No remarks recorded yet.",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                val formattedTime = remember(alarm.latestRemarkTimeMillis) {
                    if (alarm.latestRemarkTimeMillis > 0L) {
                        SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
                            .format(Date(alarm.latestRemarkTimeMillis))
                    } else {
                        ""
                    }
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
    }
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
            onValueChange = { onChange(it.filter(Char::isDigit).take(3)) },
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
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) selectedText else Color(0xFF6B7280)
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