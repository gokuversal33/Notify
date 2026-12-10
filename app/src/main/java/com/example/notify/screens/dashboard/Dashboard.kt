package com.example.notify.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.AlarmCard
import com.example.notify.composables.DashHead
import com.example.notify.composables.FilterChipRow
import com.example.notify.composables.FloatingActionSphere
import com.example.notify.composables.NavigationBar
import com.example.notify.data.AlarmStatus
import com.example.notify.data.mockStatusFor
import com.example.notify.navigation.Screens
import com.example.notify.viewModels.DashboardViewModel

@Composable
fun Dashboard(navController: NavController,
              viewModel : DashboardViewModel = hiltViewModel(),
) {
    val alarms by viewModel.alarms.observeAsState(initial = emptyList())
    var filter by remember { mutableStateOf<AlarmStatus?>(null) }
    val visibleAlarms = alarms.filter { filter == null || mockStatusFor(it) == filter }

    LaunchedEffect(Unit) {
        viewModel.fetchAlarms()
    }

    Surface(
        color = colorResource(id = R.color.purpleMain),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(modifier = Modifier.weight(1f)) {
                DashHead(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    value = "Notify"   // use "Groups" in GroupScreen.kt
                )
            }

            Box(
                modifier = Modifier
                    .weight(12f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC))
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    FilterChipRow(selected = filter, onSelect = { filter = it })
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(visibleAlarms) { alarm ->
                            AlarmCard(alarms = alarm, navController = navController)
                        }
                    }
                }
                FloatingActionSphere(navController = navController)
            }

            NavigationBar(navController = navController)
        }
    }
}