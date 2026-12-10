package com.example.notify.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.navigation.NavController
import com.example.notify.R
import com.example.notify.composables.DashHead
import com.example.notify.composables.NavigationBar

@Composable
fun SyncCalendarScreen(navController: NavController) {
    Surface(
        color = colorResource(id = R.color.purpleMain),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f)) {
                DashHead(
                    modifier = Modifier.align(Alignment.CenterVertically),
                    value = "Sync Calendar"
                )
            }

            Box(
                modifier = Modifier
                    .weight(12f)
                    .fillMaxWidth()
                    .background(Color(0xFFF8F9FC)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "SyncCalendarScreen")
            }

            NavigationBar(navController = navController)
        }
    }
}