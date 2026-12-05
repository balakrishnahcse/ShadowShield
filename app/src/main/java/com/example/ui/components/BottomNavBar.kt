package com.example.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.Screen

@Composable
fun BottomNavBar(navController: NavController, currentRoute: String) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        NavigationBarItem(
            icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
            label = { Text("Dashboard") },
            selected = currentRoute == Screen.Dashboard.route,
            onClick = {
                if (currentRoute != Screen.Dashboard.route) {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Dashboard.route) { inclusive = true }
                    }
                }
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            )
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.Map, contentDescription = "Safe Route") },
            label = { Text("Safe Route") },
            selected = currentRoute == Screen.SafeRoute.route,
            onClick = {
                if (currentRoute != Screen.SafeRoute.route) navController.navigate(Screen.SafeRoute.route)
            }
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.SmartToy, contentDescription = "Assistant") },
            label = { Text("Assistant") },
            selected = currentRoute == Screen.Assistant.route,
            onClick = {
                if (currentRoute != Screen.Assistant.route) navController.navigate(Screen.Assistant.route)
            }
        )
        NavigationBarItem(
            icon = { Icon(Icons.Default.History, contentDescription = "History") },
            label = { Text("History") },
            selected = currentRoute == Screen.History.route,
            onClick = {
                if (currentRoute != Screen.History.route) navController.navigate(Screen.History.route)
            }
        )
    }
}
