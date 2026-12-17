package com.prismstudio.personalization

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.prismstudio.personalization.core.data.UserPreferences
import com.prismstudio.personalization.core.designsystem.StudioColors
import com.prismstudio.personalization.core.designsystem.StudioTheme
import com.prismstudio.personalization.core.designsystem.StudioThemeMode
import com.prismstudio.personalization.feature.creator.CreatorScreen
import com.prismstudio.personalization.feature.discover.DiscoverScreen
import com.prismstudio.personalization.feature.studio.StudioScreen
import com.prismstudio.personalization.feature.wallpapers.WallpapersScreen
import com.prismstudio.personalization.feature.widgets.WidgetsScreen
import com.prismstudio.personalization.ui.ContextualNotificationPromptCard
import com.prismstudio.personalization.ui.VyoraIntroScreen
import kotlinx.coroutines.launch

private enum class TopLevelDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    DISCOVER("discover", "Discover", Icons.Outlined.Explore),
    WALLPAPERS("wallpapers", "Wallpapers", Icons.Outlined.Image),
    WIDGETS("widgets", "Widgets", Icons.Outlined.Widgets),
    CREATE("create", "Create", Icons.Outlined.AutoAwesome),
    STUDIO("studio", "My Studio", Icons.Outlined.Person),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as PrismStudioApplication).container
        setContent {
            val prefs by container.preferencesRepository.preferences
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            var showIntro by remember { mutableStateOf(true) }

            val resolvedMode = runCatching { StudioThemeMode.valueOf(prefs.themeModeName) }
                .getOrDefault(StudioThemeMode.AMOLED)

            StudioTheme(themeMode = resolvedMode) {
                if (showIntro) {
                    VyoraIntroScreen(onFinished = { showIntro = false })
                } else {
                    PrismStudioShell(container = container, preferences = prefs)
                }
            }
        }
    }
}

@Composable
private fun PrismStudioShell(
    container: AppContainer,
    preferences: UserPreferences,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = StudioColors.AmoledBlack,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            NavHost(
                navController = navController,
                startDestination = TopLevelDestination.DISCOVER.route,
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(bottom = 82.dp),
            ) {
                composable(TopLevelDestination.DISCOVER.route) {
                    DiscoverScreen(
                        onOpenWallpapers = { navController.navigate(TopLevelDestination.WALLPAPERS.route) },
                        onOpenWidgets = { navController.navigate(TopLevelDestination.WIDGETS.route) },
                        onOpenCreate = { navController.navigate(TopLevelDestination.CREATE.route) },
                        onOpenStudio = { navController.navigate(TopLevelDestination.STUDIO.route) },
                    )
                }
                composable(TopLevelDestination.WALLPAPERS.route) {
                    WallpapersScreen(studioProjectRepository = container.studioProjectRepository)
                }
                composable(TopLevelDestination.WIDGETS.route) {
                    WidgetsScreen(
                        weatherRepository = container.weatherRepository,
                        publicFeedClient = container.publicFeedClient,
                        widgetRepository = container.widgetInstanceRepository,
                        studioProjectRepository = container.studioProjectRepository,
                    )
                }
                composable(TopLevelDestination.CREATE.route) {
                    CreatorScreen(studioProjectRepository = container.studioProjectRepository)
                }
                composable(TopLevelDestination.STUDIO.route) {
                    StudioScreen(
                        capabilities = container.deviceCapabilities,
                        preferences = preferences,
                        onSelectThemeMode = { modeName ->
                            scope.launch { container.preferencesRepository.setThemeMode(modeName) }
                        },
                        studioProjectRepository = container.studioProjectRepository,
                        onOpenWallpapers = { navController.navigate(TopLevelDestination.WALLPAPERS.route) },
                        onOpenWidgets = { navController.navigate(TopLevelDestination.WIDGETS.route) },
                        onOpenCreate = { navController.navigate(TopLevelDestination.CREATE.route) },
                        notificationsSlot = { ContextualNotificationPromptCard() },
                    )
                }
            }

            // Floating Pill Bottom Bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .background(StudioColors.PillBarBg)
                    .border(1.dp, StudioColors.GlassBorder, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TopLevelDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                            .clickable {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = if (selected) Color.Black else StudioColors.TextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
