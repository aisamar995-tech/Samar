package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.ProjectEntity
import com.example.data.ProjectType
import com.example.data.ReelTemplate
import com.example.data.TemplateCatalog
import com.example.ui.SamarStudioViewModel
import com.example.ui.components.SamarLogoMark
import com.example.ui.navigation.SamarRoutes
import com.example.ui.navigation.samarBottomNavItems
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MyProjectsScreen
import com.example.ui.screens.PhotoEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplateStudioScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.screens.TrendingScreen
import com.example.ui.screens.VideoEditorScreen
import com.example.ui.theme.SamarEditzTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: SamarStudioViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            SamarEditzTheme(darkTheme = settings.darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    SamarEditzApp(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun SamarEditzApp(viewModel: SamarStudioViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: SamarRoutes.HOME

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteTemplateIds.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedTemplateCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.templateSearchQuery.collectAsStateWithLifecycle()
    val trendIdeasState by viewModel.trendIdeasState.collectAsStateWithLifecycle()

    var pendingPhotoProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var openPhotoAiTab by remember { mutableStateOf(false) }
    var pendingVideoProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var pendingTemplate by remember { mutableStateOf<ReelTemplate?>(null) }

    val showChrome = currentRoute in samarBottomNavItems.map { it.route }

    fun navigateTopTab(route: String) {
        if (currentRoute == route) return
        navController.navigate(route) {
            popUpTo(SamarRoutes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openProjectInEditor(project: ProjectEntity) {
        val type = runCatching { ProjectType.valueOf(project.type) }.getOrDefault(ProjectType.PHOTO)
        when (type) {
            ProjectType.PHOTO -> {
                pendingPhotoProject = project
                openPhotoAiTab = false
                navController.navigate(SamarRoutes.PHOTO_EDITOR)
            }
            ProjectType.VIDEO -> {
                pendingVideoProject = project
                pendingTemplate = TemplateCatalog.byId(project.templateId)
                navController.navigate(SamarRoutes.VIDEO_EDITOR)
            }
            ProjectType.TEMPLATE -> {
                val tpl = TemplateCatalog.byId(project.templateId)
                if (tpl != null) {
                    pendingTemplate = tpl
                    pendingVideoProject = project
                    navController.navigate(SamarRoutes.TEMPLATE_STUDIO)
                } else {
                    pendingVideoProject = project
                    navController.navigate(SamarRoutes.VIDEO_EDITOR)
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp && showChrome

        val navHostContent: @Composable (Modifier) -> Unit = { mod ->
            NavHost(
                navController = navController,
                startDestination = SamarRoutes.HOME,
                modifier = mod
            ) {
                composable(SamarRoutes.HOME) {
                    HomeScreen(
                        projects = projects,
                        favoriteIds = favoriteIds,
                        darkMode = settings.darkMode,
                        onToggleDarkMode = { viewModel.setDarkMode(!settings.darkMode) },
                        onOpenPhotoEditor = { aiTab ->
                            pendingPhotoProject = null
                            openPhotoAiTab = aiTab
                            navController.navigate(SamarRoutes.PHOTO_EDITOR)
                        },
                        onOpenVideoEditor = {
                            pendingVideoProject = null
                            pendingTemplate = null
                            navController.navigate(SamarRoutes.VIDEO_EDITOR)
                        },
                        onOpenTemplates = {
                            navigateTopTab(SamarRoutes.TEMPLATES)
                        },
                        onOpenTrending = { navigateTopTab(SamarRoutes.TRENDING) },
                        onOpenProjects = { navigateTopTab(SamarRoutes.PROJECTS) },
                        onOpenSettings = { navigateTopTab(SamarRoutes.SETTINGS) },
                        onSelectTemplate = { tpl ->
                            pendingTemplate = tpl
                            navController.navigate(SamarRoutes.TEMPLATE_STUDIO)
                        },
                        onToggleFavorite = { viewModel.toggleFavoriteTemplate(it) },
                        onOpenProject = { openProjectInEditor(it) }
                    )
                }

                composable(SamarRoutes.TEMPLATES) {
                    TemplatesScreen(
                        selectedCategory = selectedCategory,
                        searchQuery = searchQuery,
                        favoriteIds = favoriteIds,
                        onCategoryChange = { viewModel.setTemplateCategory(it) },
                        onSearchChange = { viewModel.setTemplateSearchQuery(it) },
                        onToggleFavorite = { viewModel.toggleFavoriteTemplate(it) },
                        onSelectTemplate = { tpl ->
                            pendingTemplate = tpl
                            navController.navigate(SamarRoutes.TEMPLATE_STUDIO)
                        }
                    )
                }

                composable(SamarRoutes.TRENDING) {
                    TrendingScreen(
                        favoriteIds = favoriteIds,
                        trendIdeasState = trendIdeasState,
                        onSelectTemplate = { tpl ->
                            pendingTemplate = tpl
                            navController.navigate(SamarRoutes.TEMPLATE_STUDIO)
                        },
                        onToggleFavorite = { viewModel.toggleFavoriteTemplate(it) },
                        onGenerateAiIdeas = { viewModel.loadAiTrendIdeas() }
                    )
                }

                composable(SamarRoutes.PROJECTS) {
                    MyProjectsScreen(
                        projects = projects,
                        onOpenProject = { openProjectInEditor(it) },
                        onRenameProject = { p, title -> viewModel.renameProject(p, title) },
                        onDuplicateProject = { viewModel.duplicateProject(it) },
                        onDeleteProject = { viewModel.deleteProject(it) },
                        onStartPhotoEdit = {
                            pendingPhotoProject = null
                            openPhotoAiTab = false
                            navController.navigate(SamarRoutes.PHOTO_EDITOR)
                        }
                    )
                }

                composable(SamarRoutes.SETTINGS) {
                    SettingsScreen(
                        settings = settings,
                        onDarkModeChange = { viewModel.setDarkMode(it) },
                        onResolutionChange = { viewModel.setDefaultResolution(it) },
                        onAutoSaveChange = { viewModel.setAutoSaveDrafts(it) },
                        onWatermarkChange = { viewModel.setShowWatermark(it) },
                        onHapticsChange = { viewModel.setHapticsEnabled(it) }
                    )
                }

                composable(SamarRoutes.PHOTO_EDITOR) {
                    PhotoEditorScreen(
                        viewModel = viewModel,
                        initialProject = pendingPhotoProject,
                        openAiTabInitially = openPhotoAiTab,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(SamarRoutes.VIDEO_EDITOR) {
                    VideoEditorScreen(
                        viewModel = viewModel,
                        initialProject = pendingVideoProject,
                        initialTemplate = pendingTemplate,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(SamarRoutes.TEMPLATE_STUDIO) {
                    val tpl = pendingTemplate ?: TemplateCatalog.allTemplates.first()
                    TemplateStudioScreen(
                        template = tpl,
                        viewModel = viewModel,
                        isFavorite = favoriteIds.contains(tpl.id),
                        onToggleFavorite = { viewModel.toggleFavoriteTemplate(tpl.id) },
                        onOpenInFullEditor = { project ->
                            pendingVideoProject = project
                            pendingTemplate = tpl
                            navController.navigate(SamarRoutes.VIDEO_EDITOR)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        if (useNavRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    header = {
                        Box(modifier = Modifier.padding(top = 12.dp, bottom = 16.dp)) {
                            SamarLogoMark(size = 38.dp)
                        }
                    }
                ) {
                    samarBottomNavItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopTab(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->
                    navHostContent(Modifier.padding(innerPadding))
                }
            }
        } else {
            Scaffold(
                contentWindowInsets = if (showChrome) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (showChrome) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            samarBottomNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopTab(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = item.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            item.label,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_${item.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                navHostContent(Modifier.padding(innerPadding))
            }
        }
    }
}
