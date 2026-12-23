package com.example.notify.screens.dashboard

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.NavigationBar
import com.example.notify.composables.SectionLabel
import com.example.notify.composables.StatusChip
import com.example.notify.domain.CalendarMonthGridBuilder
import com.example.notify.domain.PhoneCalendarExporter
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily
import com.example.notify.viewModels.DashboardViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun SyncCalendarScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val purple = colorResource(id = R.color.purpleMain)
    val groupAlarms by viewModel.alarms.observeAsState(initial = emptyList())
    val personalAlarms by viewModel.personalAlarms.observeAsState(initial = emptyList())
    val allReminders = remember(groupAlarms, personalAlarms) {
        (groupAlarms + personalAlarms).sortedBy { it.endTimeInMillis }
    }

    val today = remember { Calendar.getInstance() }
    var visibleYear by remember { mutableIntStateOf(today.get(Calendar.YEAR)) }
    var visibleMonth by remember { mutableIntStateOf(today.get(Calendar.MONTH)) }
    var selectedDay by remember { mutableIntStateOf(today.get(Calendar.DAY_OF_MONTH)) }

    val (leadingBlanks, monthCells) = remember(visibleYear, visibleMonth, allReminders) {
        CalendarMonthGridBuilder.buildMonthCells(visibleYear, visibleMonth, allReminders)
    }

    val monthTitle = remember(visibleYear, visibleMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, visibleYear)
            set(Calendar.MONTH, visibleMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val selectedCell = monthCells.firstOrNull { it.dayOfMonth == selectedDay }
        ?: monthCells.firstOrNull()

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val allowed = grants[Manifest.permission.READ_CALENDAR] == true &&
            grants[Manifest.permission.WRITE_CALENDAR] == true
        if (allowed) {
            PhoneCalendarExporter.syncRemindersToDeviceCalendar(context, allReminders)
                .onSuccess { count ->
                    Toast.makeText(
                        context,
                        "Synced $count deadline(s) to your phone's local Calendar!",
                        Toast.LENGTH_LONG
                    ).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.message ?: "Calendar sync failed.", Toast.LENGTH_LONG).show()
                }
        } else {
            Toast.makeText(
                context,
                "Calendar permission denied. You can still export individual tasks below.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Calendar View & Phone Sync",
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
                DetailCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                if (visibleMonth == 0) {
                                    visibleMonth = 11
                                    visibleYear -= 1
                                } else {
                                    visibleMonth -= 1
                                }
                                selectedDay = 1
                            }
                        ) { Text("‹ Prev", color = purple, fontFamily = fontFamily) }

                        Text(
                            text = monthTitle,
                            fontSize = 17.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1F2937)
                        )

                        TextButton(
                            onClick = {
                                if (visibleMonth == 11) {
                                    visibleMonth = 0
                                    visibleYear += 1
                                } else {
                                    visibleMonth += 1
                                }
                                selectedDay = 1
                            }
                        ) { Text("Next ›", color = purple, fontFamily = fontFamily) }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                    ) {
                        listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat").forEach { dow ->
                            Text(
                                text = dow,
                                fontSize = 11.sp,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF6B7280),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    val totalSlots = leadingBlanks + monthCells.size
                    val rowCount = (totalSlots + 6) / 7
                    for (r in 0 until rowCount) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                        ) {
                            for (c in 0 until 7) {
                                val slotIdx = r * 7 + c
                                val cellIndex = slotIdx - leadingBlanks
                                if (cellIndex !in monthCells.indices) {
                                    Spacer(modifier = Modifier.weight(1f))
                                } else {
                                    val cell = monthCells[cellIndex]
                                    val isSelected = cell.dayOfMonth == selectedCell?.dayOfMonth
                                    val hasTasks = cell.reminders.isNotEmpty()
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (isSelected) purple else Color.Transparent)
                                            .clickable { selectedDay = cell.dayOfMonth }
                                            .padding(vertical = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = cell.dayOfMonth.toString(),
                                            fontSize = 13.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = if (hasTasks || isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) Color.White else Color(0xFF1F2937)
                                        )
                                        if (hasTasks) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) Color.White else purple)
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(8.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                DetailCard {
                    SectionLabel("Deadlines on ${monthTitle.substringBefore(" ")} ${selectedCell?.dayOfMonth ?: 1}")
                    val dayTasks = selectedCell?.reminders.orEmpty()
                    if (dayTasks.isEmpty()) {
                        Text(
                            text = "No group or personal deadlines fall on this date.",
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
                            dayTasks.forEach { alarm ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF8F9FC))
                                        .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(12.dp))
                                        .clickable {
                                            val groupArg = if (alarm.isPersonal) "personal" else alarm.currentGroupId
                                            navController.navigate(Screens.alarmInfoRoute(groupArg, alarm.alarmId))
                                        }
                                        .padding(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = alarm.title,
                                            fontSize = 15.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF111827),
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusChip(alarm.taskStatus)
                                    }
                                    Text(
                                        text = "${if (alarm.isPersonal) "Personal" else alarm.groupDisp} • ${alarm.assigneeSummary()}",
                                        fontSize = 12.sp,
                                        fontFamily = fontFamily,
                                        color = Color(0xFF6B7280),
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                    OutlinedButton(
                                        onClick = { PhoneCalendarExporter.launchSingleEventInsertIntent(context, alarm) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.padding(top = 8.dp)
                                    ) {
                                        Text("Export to Phone Calendar", fontSize = 12.sp, fontFamily = fontFamily)
                                    }
                                }
                            }
                        }
                    }
                }

                DetailCard {
                    SectionLabel("Sync All Deadlines to Phone Calendar")
                    Text(
                        text = "Writes your ${allReminders.size} active Group & Personal deadlines directly into your phone's local Android Calendar Provider (excludes Google Calendar cloud sync).",
                        fontSize = 12.sp,
                        fontFamily = fontFamily,
                        color = Color(0xFF6B7280),
                        modifier = Modifier.padding(top = 6.dp, bottom = 12.dp)
                    )
                    Button(
                        enabled = allReminders.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = purple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        onClick = {
                            val hasRead = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.READ_CALENDAR
                            ) == PackageManager.PERMISSION_GRANTED
                            val hasWrite = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.WRITE_CALENDAR
                            ) == PackageManager.PERMISSION_GRANTED

                            if (hasRead && hasWrite) {
                                PhoneCalendarExporter.syncRemindersToDeviceCalendar(context, allReminders)
                                    .onSuccess { count ->
                                        Toast.makeText(
                                            context,
                                            "Synced $count deadline(s) to your phone's local Calendar!",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    .onFailure { err ->
                                        Toast.makeText(
                                            context,
                                            err.message ?: "Could not write to local calendar.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                            } else {
                                calendarPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_CALENDAR,
                                        Manifest.permission.WRITE_CALENDAR
                                    )
                                )
                            }
                        }
                    ) {
                        Text(
                            text = "Sync All to Local Phone Calendar",
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            NavigationBar(navController = navController)
        }
    }
}
