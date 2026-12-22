package com.example.notify.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.AlarmCard
import com.example.notify.composables.DashHead
import com.example.notify.composables.FilterChipRow
import com.example.notify.composables.FloatingActionSphere
import com.example.notify.composables.NavigationBar
import com.example.notify.composables.NotificationPermissionBanner
import com.example.notify.domain.TaskStatus
import com.example.notify.ui.theme.fontFamily
import com.example.notify.viewModels.DashboardViewModel

@Composable
fun Dashboard(
    navController: NavController,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val groupAlarms by viewModel.alarms.observeAsState(initial = emptyList())
    val personalAlarms by viewModel.personalAlarms.observeAsState(initial = emptyList())
    val purple = colorResource(id = R.color.purpleMain)

    var showPersonalTab by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf<TaskStatus?>(null) }

    val sourceList = if (showPersonalTab) personalAlarms else groupAlarms
    val trimmedQuery = searchQuery.trim()
    val visibleAlarms = sourceList.filter { item ->
        val matchesStatus = filter == null || item.taskStatus == filter
        val matchesQuery = trimmedQuery.isEmpty() ||
            item.title.contains(trimmedQuery, ignoreCase = true) ||
            item.groupDisp.contains(trimmedQuery, ignoreCase = true) ||
            item.description.contains(trimmedQuery, ignoreCase = true) ||
            item.assigneeSummary().contains(trimmedQuery, ignoreCase = true)
        matchesStatus && matchesQuery
    }

    Surface(
        color = purple,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f)) {
                DashHead(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    value = "GroupSync"
                )
            }

            Box(
                modifier = Modifier
                    .weight(12f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    NotificationPermissionBanner()

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White)
                            .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ScopeTabButton(
                            label = "Group Tasks (${groupAlarms.size})",
                            selected = !showPersonalTab,
                            purple = purple,
                            modifier = Modifier.weight(1f)
                        ) { showPersonalTab = false }
                        ScopeTabButton(
                            label = "Personal (${personalAlarms.size})",
                            selected = showPersonalTab,
                            purple = purple,
                            modifier = Modifier.weight(1f)
                        ) { showPersonalTab = true }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (showPersonalTab) "Search personal tasks..." else "Search group tasks, courses, or assignees...",
                                fontFamily = fontFamily,
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = Color(0xFF6B7280))
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White,
                            unfocusedContainerColor = Color.White,
                            focusedBorderColor = purple,
                            unfocusedBorderColor = Color(0xFFE5E7EB)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    )

                    FilterChipRow(selected = filter, onSelect = { filter = it })

                    if (visibleAlarms.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (sourceList.isEmpty()) {
                                    if (showPersonalTab) {
                                        "No personal tasks yet.\nTap + to add a private task separate from your academic groups."
                                    } else {
                                        "No group reminders yet.\nJoin an academic group or post a deadline with the + button."
                                    }
                                } else {
                                    "No tasks match your current search or status filter."
                                },
                                fontFamily = fontFamily,
                                fontSize = 14.sp,
                                color = Color(0xFF6B7280),
                                textAlign = TextAlign.Center
                            )
                            if (sourceList.isNotEmpty() && (filter != null || trimmedQuery.isNotEmpty())) {
                                TextButton(
                                    onClick = {
                                        filter = null
                                        searchQuery = ""
                                    }
                                ) {
                                    Text("Clear filters", color = purple, fontFamily = fontFamily)
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 96.dp)
                        ) {
                            items(visibleAlarms, key = { "${it.currentGroupId}_${it.alarmId}" }) { alarm ->
                                AlarmCard(alarms = alarm, navController = navController)
                            }
                        }
                    }
                }
                FloatingActionSphere(navController = navController)
            }

            NavigationBar(navController = navController)
        }
    }
}

@Composable
private fun ScopeTabButton(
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
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = fontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color(0xFF6B7280)
        )
    }
}
