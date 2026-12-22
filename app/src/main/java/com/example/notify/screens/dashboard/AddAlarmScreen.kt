package com.example.notify.screens.dashboard

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.SectionLabel
import com.example.notify.data.AlarmGroup
import com.example.notify.data.Alarms
import com.example.notify.data.generateUniqueId
import com.example.notify.domain.TaskStatus
import com.example.notify.ui.theme.fontFamily
import com.example.notify.uiState.GroupsResult
import com.example.notify.viewModels.AddAlarmViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAlarmScreen(
    navController: NavController,
    viewModel: AddAlarmViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val purple = colorResource(id = R.color.purpleMain)

    val nowCal = remember { Calendar.getInstance() }
    val year = nowCal.get(Calendar.YEAR)
    val month = nowCal.get(Calendar.MONTH)
    val dayOfMonth = nowCal.get(Calendar.DAY_OF_MONTH)

    val baseMidnight = remember {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    var isPersonalMode by remember { mutableStateOf(false) }
    var titleText by remember { mutableStateOf("") }
    var descText by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf(AlarmGroup(id = "", groupName = "")) }
    var selectedAssignees by remember { mutableStateOf(setOf<String>()) }
    var isSubmitting by remember { mutableStateOf(false) }

    var selectedDate by remember { mutableStateOf(baseMidnight.clone() as Calendar) }
    var selectedEndDate by remember { mutableStateOf(baseMidnight.clone() as Calendar) }

    var intervalDays by remember { mutableIntStateOf(0) }
    var intervalHours by remember { mutableIntStateOf(1) }
    var intervalMinutes by remember { mutableIntStateOf(0) }
    var intervalInMillis by remember { mutableLongStateOf(3_600_000L) }

    fun calculateIntervalInMillis(days: Int, hours: Int, minutes: Int): Long {
        return (days * 24L * 3_600_000L) + (hours * 3_600_000L) + (minutes * 60_000L)
    }

    LaunchedEffect(Unit) {
        viewModel.fetchGroupsForUser()
    }

    val groupsResult by viewModel.groupsResult.observeAsState()
    val groupMembers by viewModel.groupMembers.observeAsState(emptyList())

    fun formatDate(calendar: Calendar): String {
        return SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(calendar.time)
    }

    val showDate = formatDate(selectedDate)
    val showEndDate = formatDate(selectedEndDate)

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = baseMidnight.timeInMillis,
        yearRange = year..year + 10
    )
    var showDatePicker by remember { mutableStateOf(false) }

    val endDatePickerState = rememberDatePickerState(
        initialSelectedDateMillis = baseMidnight.timeInMillis,
        yearRange = year..year + 10
    )
    var showEndDatePicker by remember { mutableStateOf(false) }

    val timePickerState = rememberTimePickerState(
        initialHour = nowCal.get(Calendar.HOUR_OF_DAY),
        initialMinute = nowCal.get(Calendar.MINUTE)
    )
    val endTimePickerState = rememberTimePickerState(
        initialHour = (nowCal.get(Calendar.HOUR_OF_DAY) + 1) % 24,
        initialMinute = nowCal.get(Calendar.MINUTE)
    )
    var showTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

    val selectedHour = timePickerState.hour
    val selectedMin = timePickerState.minute
    val selectedEndHour = endTimePickerState.hour
    val selectedEndMin = endTimePickerState.minute

    val startDateTimeInMillis = selectedDate.timeInMillis + (selectedHour * 3_600_000L) + (selectedMin * 60_000L)
    val endDateTimeInMillis = selectedEndDate.timeInMillis + (selectedEndHour * 3_600_000L) + (selectedEndMin * 60_000L)

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = selectedMillis
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            selectedDate = cal
                            if (selectedEndDate.before(cal)) {
                                selectedEndDate = cal.clone() as Calendar
                            }
                            showDatePicker = false
                        }
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showEndDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedEndMillis = endDatePickerState.selectedDateMillis
                        if (selectedEndMillis != null) {
                            val cal = Calendar.getInstance().apply {
                                timeInMillis = selectedEndMillis
                                set(Calendar.HOUR_OF_DAY, 0)
                                set(Calendar.MINUTE, 0)
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                            }
                            if (!cal.before(selectedDate)) {
                                selectedEndDate = cal
                                showEndDatePicker = false
                            } else {
                                Toast.makeText(
                                    context,
                                    "End date must be on or after start date.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = endDatePickerState)
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            title = "Select Start Time",
            onDismissRequest = { showTimePicker = false },
            confirmButton = { TextButton(onClick = { showTimePicker = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } }
        ) {
            TimePicker(state = timePickerState)
        }
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            title = "Select Deadline Time",
            onDismissRequest = { showEndTimePicker = false },
            confirmButton = { TextButton(onClick = { showEndTimePicker = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showEndTimePicker = false }) { Text("Cancel") } }
        ) {
            TimePicker(state = endTimePickerState)
        }
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = if (isPersonalMode) "Add Personal Task" else "Add Group Task & Deadline",
                onBack = { navController.popBackStack() }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModeButton(
                        label = "Group Task",
                        selected = !isPersonalMode,
                        purple = purple,
                        modifier = Modifier.weight(1f)
                    ) { isPersonalMode = false }
                    ModeButton(
                        label = "Personal Task",
                        selected = isPersonalMode,
                        purple = purple,
                        modifier = Modifier.weight(1f)
                    ) { isPersonalMode = true }
                }

                DetailCard {
                    SectionLabel("Task Details")
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = { titleText = it },
                        label = { Text("Task / Requirement Title *", fontFamily = fontFamily) },
                        placeholder = { Text("e.g., Phase 3 Design Doc QA", fontFamily = fontFamily) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                    )
                    OutlinedTextField(
                        value = descText,
                        onValueChange = { descText = it },
                        label = { Text("Instructions / Notes (Optional)", fontFamily = fontFamily) },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    )
                }

                DetailCard {
                    SectionLabel("Schedule & Deadline")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8F9FC))
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("START", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6B7280))
                            TextButton(onClick = { showTimePicker = true }) {
                                Text(
                                    text = format12h(selectedHour, selectedMin),
                                    fontSize = 22.sp,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = purple
                                )
                            }
                            TextButton(onClick = { showDatePicker = true }) {
                                Text(showDate, fontSize = 13.sp, fontFamily = fontFamily)
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF8F9FC))
                                .padding(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("DEADLINE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6B7280))
                            TextButton(onClick = { showEndTimePicker = true }) {
                                Text(
                                    text = format12h(selectedEndHour, selectedEndMin),
                                    fontSize = 22.sp,
                                    fontFamily = fontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = purple
                                )
                            }
                            TextButton(onClick = { showEndDatePicker = true }) {
                                Text(showEndDate, fontSize = 13.sp, fontFamily = fontFamily)
                            }
                        }
                    }

                    Text(
                        text = "Repeat Alert Interval (leave 0 for single deadline Alert)",
                        fontSize = 12.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                    TimeIntervalInput(
                        days = intervalDays,
                        hours = intervalHours,
                        minutes = intervalMinutes,
                        onTimeIntervalChanged = { newDays, newHours, newMinutes ->
                            intervalDays = newDays
                            intervalHours = newHours
                            intervalMinutes = newMinutes
                            intervalInMillis = calculateIntervalInMillis(newDays, newHours, newMinutes)
                        }
                    )
                }

                if (!isPersonalMode) {
                    DetailCard {
                        SectionLabel("Target Academic Group (Creator / Admin)")
                        GroupSelectionSection(
                            groupsResult = groupsResult,
                            selectedGroup = selectedGroup,
                            onGroupSelected = { group ->
                                selectedGroup = group
                                selectedAssignees = emptySet()
                                viewModel.loadMembersForGroup(group.id)
                            }
                        )

                        if (selectedGroup.id.isNotBlank() && groupMembers.isNotEmpty()) {
                            SectionLabel("Assign Task To", modifier = Modifier.padding(top = 12.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AssigneeChip(
                                    label = "All Members",
                                    selected = selectedAssignees.isEmpty(),
                                    purple = purple
                                ) {
                                    selectedAssignees = emptySet()
                                }
                                groupMembers.forEach { memberEmail ->
                                    val isChosen = memberEmail in selectedAssignees
                                    AssigneeChip(
                                        label = memberEmail,
                                        selected = isChosen,
                                        purple = purple
                                    ) {
                                        selectedAssignees = if (isChosen) {
                                            selectedAssignees - memberEmail
                                        } else {
                                            selectedAssignees + memberEmail
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { navController.popBackStack() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                    ) {
                        Text("Cancel", fontFamily = fontFamily)
                    }
                    Button(
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = purple),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        onClick = {
                            if (endDateTimeInMillis <= startDateTimeInMillis) {
                                Toast.makeText(
                                    context,
                                    "Deadline must be after the start date and time.",
                                    Toast.LENGTH_LONG
                                ).show()
                                return@Button
                            }
                            if (!isPersonalMode && selectedGroup.id.isBlank()) {
                                Toast.makeText(context, "Please select a group.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSubmitting = true
                            val draft = Alarms(
                                alarmId = generateUniqueId(),
                                title = titleText,
                                description = descText,
                                hour = selectedHour,
                                minute = selectedMin,
                                endHour = selectedEndHour,
                                endMinute = selectedEndMin,
                                dateDisplay = showDate,
                                endDateDisplay = showEndDate,
                                dInMillis = selectedDate.timeInMillis,
                                endDInMillis = selectedEndDate.timeInMillis,
                                groupDisp = if (isPersonalMode) "Personal" else selectedGroup.groupName,
                                currentGroupId = if (isPersonalMode) "personal" else selectedGroup.id,
                                intervalDays = intervalDays,
                                intervalHours = intervalHours,
                                intervalMinutes = intervalMinutes,
                                intervalInMillis = intervalInMillis,
                                startTimeInMillis = startDateTimeInMillis,
                                endTimeInMillis = endDateTimeInMillis,
                                status = TaskStatus.IN_PROGRESS.name,
                                assignees = if (isPersonalMode) emptyList() else selectedAssignees.toList(),
                                isPersonal = isPersonalMode
                            )
                            viewModel.saveAlarm(
                                alarms = draft,
                                selectedGroup = if (isPersonalMode) null else selectedGroup,
                                onSuccess = {
                                    isSubmitting = false
                                    Toast.makeText(context, "Task & Alert scheduled!", Toast.LENGTH_SHORT).show()
                                    navController.popBackStack()
                                },
                                onError = { err ->
                                    isSubmitting = false
                                    Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                    ) {
                        Text("Create", fontFamily = fontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun format12h(hour: Int, minute: Int): String {
    val h = when {
        hour > 12 -> hour - 12
        hour == 0 -> 12
        else -> hour
    }
    val amPm = if (hour >= 12) "PM" else "AM"
    return "$h:${minute.toString().padStart(2, '0')} $amPm"
}

@Composable
private fun ModeButton(
    label: String,
    selected: Boolean,
    purple: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) purple else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFF6B7280)
        )
    }
}

@Composable
private fun AssigneeChip(
    label: String,
    selected: Boolean,
    purple: Color,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 12.sp,
        fontFamily = fontFamily,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) Color.White else Color(0xFF374151),
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) purple else Color(0xFFF3F4F6))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    )
}

@Composable
private fun GroupSelectionSection(
    groupsResult: GroupsResult?,
    selectedGroup: AlarmGroup?,
    onGroupSelected: (AlarmGroup) -> Unit
) {
    when (groupsResult) {
        is GroupsResult.Success -> {
            val groups = groupsResult.groups
            if (groups.isEmpty()) {
                Text(
                    text = "You must be a group Creator or Admin to post group tasks. Switch to 'Personal Task' above or create a group first.",
                    fontSize = 13.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    groups.forEach { group ->
                        GroupCheckListItem(
                            group = group,
                            isSelected = group == selectedGroup,
                            onGroupSelected = onGroupSelected
                        )
                    }
                }
            }
        }
        is GroupsResult.Failure -> {
            Text(
                text = "Failed to load groups: ${groupsResult.error.message}",
                fontSize = 13.sp,
                color = Color(0xFFDC2626),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        else -> {
            Text(
                text = "Loading your groups...",
                fontSize = 13.sp,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun GroupCheckListItem(
    group: AlarmGroup,
    isSelected: Boolean,
    onGroupSelected: (AlarmGroup) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onGroupSelected(group) }
            .padding(vertical = 2.dp)
    ) {
        RadioButton(
            selected = isSelected,
            onClick = { onGroupSelected(group) }
        )
        Text(
            text = group.groupName,
            modifier = Modifier.padding(start = 4.dp),
            fontFamily = fontFamily,
            fontSize = 14.sp
        )
    }
}

@Composable
fun TimeIntervalInput(
    days: Int,
    hours: Int,
    minutes: Int,
    onTimeIntervalChanged: (Int, Int, Int) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = if (days == 0) "" else days.toString(),
            onValueChange = { newValue ->
                val newDays = newValue.filter(Char::isDigit).take(2).toIntOrNull() ?: 0
                onTimeIntervalChanged(newDays, hours, minutes)
            },
            label = { Text("Days", fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = if (hours == 0) "" else hours.toString(),
            onValueChange = { newValue ->
                val newHours = newValue.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(0, 23) ?: 0
                onTimeIntervalChanged(days, newHours, minutes)
            },
            label = { Text("Hours", fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = if (minutes == 0) "" else minutes.toString(),
            onValueChange = { newValue ->
                val newMinutes = newValue.filter(Char::isDigit).take(2).toIntOrNull()?.coerceIn(0, 59) ?: 0
                onTimeIntervalChanged(days, hours, newMinutes)
            },
            label = { Text("Mins", fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun TimePickerDialog(
    title: String = "Select Time",
    onDismissRequest: () -> Unit,
    confirmButton: @Composable (() -> Unit),
    dismissButton: @Composable (() -> Unit)? = null,
    containerColor: Color = Color.White,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier
                .width(IntrinsicSize.Min)
                .height(IntrinsicSize.Min)
                .background(shape = MaterialTheme.shapes.extraLarge, color = containerColor),
            color = containerColor
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    text = title,
                    fontFamily = fontFamily,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                content()
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.weight(1f))
                    dismissButton?.invoke()
                    confirmButton()
                }
            }
        }
    }
}
