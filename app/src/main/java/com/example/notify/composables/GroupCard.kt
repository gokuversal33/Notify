package com.example.notify.composables

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import com.example.notify.data.Groups
import com.example.notify.domain.GroupMemberRole
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily
import com.google.firebase.auth.FirebaseAuth

@Composable
fun GroupCard(
    groups: Groups,
    navController: NavController,
    currentUserEmail: String? = FirebaseAuth.getInstance().currentUser?.email
) {
    val purple = colorResource(id = R.color.purpleMain)
    val role = groups.roleFor(currentUserEmail)
    val reminderCount = groups.activeReminderCount
    val reminderLabel = if (reminderCount == 1) "1 Active Reminder" else "$reminderCount Active Reminders"

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(20.dp))
            .clickable { navController.navigate(Screens.groupInfoRoute(groups.groupId)) },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = groups.groupName,
                        fontSize = 20.sp,
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF111827)
                    )
                    if (role != GroupMemberRole.MEMBER) {
                        Chip(role.label, purple.copy(alpha = 0.12f), purple)
                    } else {
                        Chip(role.label, Color(0xFFF1F2F4), Color(0xFF6B7280))
                    }
                }
                Text(
                    text = "${groups.memberCount} Members  •  $reminderLabel",
                    fontSize = 14.sp,
                    fontFamily = fontFamily,
                    color = Color(0xFF6B7280),
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            Icon(
                modifier = Modifier.size(28.dp),
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open group",
                tint = Color(0xFF6B7280)
            )
        }
    }
}
