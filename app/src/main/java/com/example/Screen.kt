package com.example

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object Dashboard : Screen("dashboard")
    object SafeRoute : Screen("safe_route")
    object Assistant : Screen("assistant")
    object History : Screen("history")
    object EmergencyContacts : Screen("emergency_contacts")
    object Settings : Screen("settings")
    object Profile : Screen("profile")
}
