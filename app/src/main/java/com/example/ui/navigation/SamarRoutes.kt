package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.ui.graphics.vector.ImageVector

object SamarRoutes {
    const val HOME = "home"
    const val TEMPLATES = "templates"
    const val TRENDING = "trending"
    const val PROJECTS = "projects"
    const val SETTINGS = "settings"
    const val PHOTO_EDITOR = "photo_editor"
    const val VIDEO_EDITOR = "video_editor"
    const val TEMPLATE_STUDIO = "template_studio"
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

val samarBottomNavItems = listOf(
    BottomNavItem(SamarRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomNavItem(SamarRoutes.TEMPLATES, "Templates", Icons.Rounded.AutoAwesomeMosaic, Icons.Outlined.AutoAwesomeMosaic),
    BottomNavItem(SamarRoutes.TRENDING, "Trending", Icons.Rounded.TrendingUp, Icons.Outlined.TrendingUp),
    BottomNavItem(SamarRoutes.PROJECTS, "Projects", Icons.Rounded.Folder, Icons.Outlined.Folder),
    BottomNavItem(SamarRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
)
