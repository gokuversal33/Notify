package com.example.notify.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DetailCard
import com.example.notify.composables.DetailHeader
import com.example.notify.composables.NavigationBar
import com.example.notify.composables.SectionLabel
import com.example.notify.domain.ReminderLifecycleRulesEngine
import com.example.notify.ui.theme.fontFamily
import com.example.notify.viewModels.DashboardViewModel

@Composable
fun MoreInfoScreen(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val groupAlarms by viewModel.alarms.observeAsState(initial = emptyList())
    val purple = colorResource(id = R.color.purpleMain)

    val groupNames = remember(groupAlarms) {
        groupAlarms.mapNotNull { it.groupDisp.takeIf(String::isNotBlank) }.distinct().sorted()
    }
    var selectedGroupName by remember { mutableStateOf<String?>(null) }

    val scopedAlarms = remember(groupAlarms, selectedGroupName) {
        if (selectedGroupName == null) groupAlarms
        else groupAlarms.filter { it.groupDisp == selectedGroupName }
    }
    val summary = remember(scopedAlarms, selectedGroupName) {
        ReminderLifecycleRulesEngine.computeGroupInsights(
            scopeLabel = selectedGroupName ?: "All Joined Academic Groups",
            reminders = scopedAlarms,
            nowMillis = System.currentTimeMillis()
        )
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DetailHeader(
                title = "Completion & Workload Insights",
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
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GroupScopeChip("All Groups", selectedGroupName == null, purple) {
                        selectedGroupName = null
                    }
                    groupNames.forEach { name ->
                        GroupScopeChip(name, selectedGroupName == name, purple) {
                            selectedGroupName = name
                        }
                    }
                }

                DetailCard {
                    SectionLabel("Overall Completion Rate (${summary.scopeLabel})")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${summary.completionRatePercent}%",
                            fontSize = 34.sp,
                            fontFamily = fontFamily,
                            fontWeight = FontWeight.Bold,
                            color = purple
                        )
                        Text(
                            text = "${summary.completedCount} of ${summary.totalCount} group tasks completed",
                            fontSize = 13.sp,
                            fontFamily = fontFamily,
                            color = Color(0xFF6B7280)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { summary.completionRatePercent / 100f },
                        color = purple,
                        trackColor = Color(0xFFE5E7EB),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiStatCard(
                        title = "In Progress",
                        count = summary.inProgressCount,
                        badgeBg = Color(0xFFFEF3C7),
                        badgeText = Color(0xFFB45309),
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "To Review",
                        count = summary.toReviewCount,
                        badgeBg = Color(0xFFDBEAFE),
                        badgeText = Color(0xFF1D4ED8),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiStatCard(
                        title = "Completed",
                        count = summary.completedCount,
                        badgeBg = Color(0xFFDCFCE7),
                        badgeText = Color(0xFF15803D),
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "Overdue Open",
                        count = summary.overdueOpenCount,
                        badgeBg = Color(0xFFFEE2E2),
                        badgeText = Color(0xFFDC2626),
                        modifier = Modifier.weight(1f)
                    )
                }

                DetailCard {
                    SectionLabel("Weekly Deadline Workload")
                    if (summary.weeklyLoadBuckets.isEmpty()) {
                        Text(
                            text = "No group tasks posted yet. Personal Tasks remain private and are excluded from group metrics.",
                            fontSize = 13.sp,
                            fontFamily = fontFamily,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    } else {
                        val maxTasksInWeek = summary.weeklyLoadBuckets.maxOf { it.totalTasks }.coerceAtLeast(1)
                        Column(
                            modifier = Modifier.padding(top = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            summary.weeklyLoadBuckets.forEach { bucket ->
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bucket.weekLabel,
                                            fontSize = 13.sp,
                                            fontFamily = fontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF1F2937)
                                        )
                                        Text(
                                            text = "${bucket.completedTasks}/${bucket.totalTasks} done",
                                            fontSize = 12.sp,
                                            fontFamily = fontFamily,
                                            color = Color(0xFF6B7280)
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { bucket.totalTasks.toFloat() / maxTasksInWeek.toFloat() },
                                        color = if (bucket.totalTasks >= 4) Color(0xFFD97706) else purple,
                                        trackColor = Color(0xFFF3F4F6),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            NavigationBar(navController = navController)
        }
    }
}

@Composable
private fun GroupScopeChip(
    label: String,
    selected: Boolean,
    purple: Color,
    onClick: () -> Unit
) {
    Text(
        text = label,
        fontSize = 13.sp,
        fontFamily = fontFamily,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = if (selected) Color.White else Color(0xFF4B5563),
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) purple else Color.White)
            .border(1.dp, if (selected) purple else Color(0xFFE5E7EB), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

@Composable
private fun KpiStatCard(
    title: String,
    count: Int,
    badgeBg: Color,
    badgeText: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Text(
            text = title.uppercase(),
            fontSize = 11.sp,
            fontFamily = fontFamily,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF6B7280)
        )
        Box(
            modifier = Modifier
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(badgeBg)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(
                text = count.toString(),
                fontSize = 20.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.Bold,
                color = badgeText
            )
        }
    }
}
