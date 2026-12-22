package com.example.notify.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.data.Alarms
import com.example.notify.domain.TaskStatus
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily

@Composable
fun AlarmCard(
    alarms: Alarms,
    navController: NavController,
    status: TaskStatus = alarms.taskStatus
) {
    val purple = colorResource(id = R.color.purpleMain)
    val hour12 = when {
        alarms.endHour > 12 -> alarms.endHour - 12
        alarms.endHour == 0 -> 12
        else -> alarms.endHour
    }
    val minute = alarms.endMinute.toString().padStart(2, '0')
    val amPm = if (alarms.endHour >= 12) "PM" else "AM"
    val dateTime = "${alarms.endDateDisplay} • $hour12:$minute $amPm"
    val groupTag = if (alarms.isPersonal) "Personal" else alarms.groupDisp.ifBlank { "Group" }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(20.dp))
            .clickable {
                val groupArg = if (alarms.isPersonal) "personal" else alarms.currentGroupId
                navController.navigate(Screens.alarmInfoRoute(groupArg, alarms.alarmId))
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Chip(
                    text = groupTag,
                    background = purple.copy(alpha = 0.12f),
                    textColor = purple
                )
                StatusChip(status)
            }
            Text(
                text = alarms.title,
                fontSize = 20.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF111827),
                modifier = Modifier.padding(top = 12.dp, bottom = 12.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(0xFFF1F2F4))
            )
            Text(
                text = "$dateTime  •  ${alarms.assigneeSummary()}",
                fontSize = 13.sp,
                fontFamily = fontFamily,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}
