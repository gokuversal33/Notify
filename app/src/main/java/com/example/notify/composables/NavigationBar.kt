package com.example.notify.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.notify.R
import com.example.notify.navigation.Screens
import com.example.notify.ui.theme.fontFamily

@Composable
fun NavigationBar(navController: NavController, modifier: Modifier = Modifier) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colorResource(id = R.color.purpleMain))
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavBarItem(
            label = "Groups",
            icon = Icons.Default.Person,
            selected = currentRoute == Screens.ScreenGroupRoute.route,
            onClick = { navController.navigateSingleTop(Screens.ScreenGroupRoute.route) }
        )
        NavBarItem(
            label = "Home",
            icon = Icons.Default.Home,
            selected = currentRoute == Screens.ScreenDashRoute.route,
            onClick = { navController.navigateSingleTop(Screens.ScreenDashRoute.route) }
        )
        NavBarItem(
            label = "Settings",
            icon = Icons.Default.Settings,
            selected = currentRoute == Screens.ScreenSettingsRoute.route,
            onClick = { navController.navigateSingleTop(Screens.ScreenSettingsRoute.route) }
        )
    }
}

@Composable
private fun NavBarItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val contentColor = if (selected) Color.White else Color.White.copy(alpha = 0.7f)

    Column(
        modifier = Modifier
            .widthIn(min = 84.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color.White.copy(alpha = 0.2f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(24.dp)
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 12.sp,
            fontFamily = fontFamily,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.W300
        )
    }
}

private fun NavController.navigateSingleTop(route: String) {
    navigate(route) { launchSingleTop = true }
}