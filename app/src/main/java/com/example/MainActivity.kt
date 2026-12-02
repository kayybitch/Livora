package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.components.AddToPlaylistDialog
import com.example.components.CreateEditPlaylistDialog
import com.example.components.GlassNavBarItem
import com.example.components.LiquidGlassScrollableBottomBar
import com.example.components.LivoraAmbientCanvas
import com.example.components.MiniPlayerBar
import com.example.components.OfficialYouTubePlayerSheet
import com.example.domain.model.DiscoveryItem
import com.example.domain.model.Track
import com.example.navigation.LivoraRoute
import com.example.presentation.developer.DeveloperProfileScreen
import com.example.presentation.home.HomeScreen
import com.example.presentation.home.HomeViewModel
import com.example.presentation.library.LibraryProfileScreen
import com.example.presentation.library.LibraryViewModel
import com.example.presentation.library.PlaylistDetailScreen
import com.example.presentation.player.EqualizerSheet
import com.example.presentation.player.FullPlayerScreen
import com.example.presentation.player.LyricsScreen
import com.example.presentation.player.PlayerViewModel
import com.example.presentation.player.QueueSheet
import com.example.presentation.profile.ProfileViewModel
import com.example.presentation.search.SearchScreen
import com.example.presentation.search.SearchViewModel
import com.example.ui.theme.LivoraTheme
import com.example.ui.theme.LocalLivoraColors

class MainActivity : ComponentActivity() {

    private lateinit var livoraApp: LivoraApp

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        livoraApp = application as LivoraApp

        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val isWideScreen = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

            val factory = remember { LivoraViewModelFactory(livoraApp) }
            val playerViewModel: PlayerViewModel = viewModel(factory = factory)
            val homeViewModel: HomeViewModel = viewModel(factory = factory)
            val searchViewModel: SearchViewModel = viewModel(factory = factory)
            val libraryViewModel: LibraryViewModel = viewModel(factory = factory)
            val profileViewModel: ProfileViewModel = viewModel(factory = factory)

            val settings by playerViewModel.settings.collectAsStateWithLifecycle()
            val dynamicGlow by playerViewModel.dynamicAccentColor.collectAsStateWithLifecycle()

            LivoraTheme(
                themeMode = settings.themeMode,
                dynamicGlowColor = dynamicGlow
            ) {
                LivoraRootShell(
                    activity = this,
                    livoraApp = livoraApp,
                    isWideScreen = isWideScreen,
                    playerViewModel = playerViewModel,
                    homeViewModel = homeViewModel,
                    searchViewModel = searchViewModel,
                    libraryViewModel = libraryViewModel,
                    profileViewModel = profileViewModel
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        livoraApp.playerManager.connect()
    }

    override fun onStop() {
        super.onStop()
        if (isFinishing) {
            livoraApp.playerManager.disconnect()
        }
    }
}

private data class TopDestination(
    val route: LivoraRoute,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun LivoraRootShell(
    activity: ComponentActivity,
    livoraApp: LivoraApp,
    isWideScreen: Boolean,
    playerViewModel: PlayerViewModel,
    homeViewModel: HomeViewModel,
    searchViewModel: SearchViewModel,
    libraryViewModel: LibraryViewModel,
    profileViewModel: ProfileViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val playerState by playerViewModel.playerState.collectAsStateWithLifecycle()
    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val glass = LocalLivoraColors.current

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var activeYouTubeItem by remember { mutableStateOf<DiscoveryItem?>(null) }

    val openYouTubeInApp: (DiscoveryItem) -> Unit = { item ->
        if (playerState.isPlaying) {
            playerViewModel.togglePlayPause()
        }
        activeYouTubeItem = item
    }

    val destinations = remember {
        listOf(
            TopDestination(LivoraRoute.Home, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            TopDestination(LivoraRoute.Search, R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
            TopDestination(LivoraRoute.Library, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
            TopDestination(LivoraRoute.DeveloperProfile, R.string.nav_developer, Icons.Rounded.Code, Icons.Outlined.Code, "nav_developer")
        )
    }

    val isFullPlayerOrLyrics = currentDest?.hasRoute(LivoraRoute.FullPlayer::class) == true ||
        currentDest?.hasRoute(LivoraRoute.Lyrics::class) == true

    val navigateTopLevel: (LivoraRoute) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LivoraAmbientCanvas {
        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen && !isFullPlayerOrLyrics) {
                NavigationRail(
                    containerColor = glass.glassFillElevated,
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    destinations.forEach { dest ->
                        val selected = currentDest?.hasRoute(dest.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(dest.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = stringResource(dest.labelRes)
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            modifier = Modifier.testTag(dest.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    if (!isFullPlayerOrLyrics) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Mini Player cleanly stacked ABOVE Bottom Navigation (never overlapping)
                            AnimatedVisibility(
                                visible = playerState.currentTrack != null,
                                enter = fadeIn() + slideInVertically { it / 2 },
                                exit = fadeOut() + slideOutVertically { it / 2 }
                            ) {
                                MiniPlayerBar(
                                    playerState = playerState,
                                    onExpandPlayer = { navController.navigate(LivoraRoute.FullPlayer) },
                                    onTogglePlayPause = { playerViewModel.togglePlayPause() },
                                    onSkipNext = { playerViewModel.skipNext() }
                                )
                            }

                            if (!isWideScreen) {
                                val navItems = destinations.map { dest ->
                                    val label = stringResource(dest.labelRes)
                                    val selected = currentDest?.hasRoute(dest.route::class) == true
                                    GlassNavBarItem(
                                        id = dest.testTag,
                                        label = label,
                                        selectedIcon = dest.selectedIcon,
                                        unselectedIcon = dest.unselectedIcon,
                                        selected = selected,
                                        testTag = dest.testTag,
                                        onClick = { navigateTopLevel(dest.route) }
                                    )
                                }
                                LiquidGlassScrollableBottomBar(items = navItems)
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (isFullPlayerOrLyrics) 0.dp else innerPadding.calculateTopPadding(),
                            start = innerPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                            end = innerPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr)
                        )
                ) {
                    val contentBottomPadding = if (isFullPlayerOrLyrics) 0.dp else innerPadding.calculateBottomPadding()

                    NavHost(
                        navController = navController,
                        startDestination = LivoraRoute.Home,
                        enterTransition = { fadeIn(tween(220)) },
                        exitTransition = { fadeOut(tween(180)) },
                        popEnterTransition = { fadeIn(tween(220)) },
                        popExitTransition = { fadeOut(tween(180)) }
                    ) {
                        composable<LivoraRoute.Home> {
                            HomeScreen(
                                viewModel = homeViewModel,
                                playerState = playerState,
                                onNavigateToSearch = { navigateTopLevel(LivoraRoute.Search) },
                                onPlayTrack = { track, queue ->
                                    val idx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    playerViewModel.playQueue(queue, idx)
                                },
                                onOpenYouTubePlayer = openYouTubeInApp,
                                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                                onAddToPlaylist = { trackForPlaylistDialog = it },
                                onOpenPlaylist = { playlistId ->
                                    navController.navigate(LivoraRoute.PlaylistDetail(playlistId))
                                },
                                onCreatePlaylist = { showCreatePlaylistDialog = true },
                                onOpenLibraryTab = { navigateTopLevel(LivoraRoute.Library) },
                                contentBottomPadding = contentBottomPadding
                            )
                        }

                        composable<LivoraRoute.Search> {
                            SearchScreen(
                                viewModel = searchViewModel,
                                playerState = playerState,
                                onPlayTrack = { track, queue ->
                                    val idx = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                    playerViewModel.playQueue(queue, idx)
                                },
                                onOpenYouTubePlayer = openYouTubeInApp,
                                onToggleFavorite = { libraryViewModel.toggleFavorite(it) },
                                onAddToPlaylist = { trackForPlaylistDialog = it },
                                contentBottomPadding = contentBottomPadding
                            )
                        }

                        composable<LivoraRoute.Library> {
                            LibraryProfileScreen(
                                libraryViewModel = libraryViewModel,
                                profileViewModel = profileViewModel,
                                playerState = playerState,
                                onPlayQueue = { queue, idx -> playerViewModel.playQueue(queue, idx) },
                                onPlayNext = { playerViewModel.playNext(it) },
                                onAddToQueue = { playerViewModel.addToQueue(it) },
                                onAddToPlaylist = { trackForPlaylistDialog = it },
                                onOpenPlaylist = { playlistId ->
                                    navController.navigate(LivoraRoute.PlaylistDetail(playlistId))
                                },
                                onCreatePlaylist = { showCreatePlaylistDialog = true },
                                onOpenEqualizer = { showEqualizerSheet = true },
                                contentBottomPadding = contentBottomPadding
                            )
                        }

                        composable<LivoraRoute.DeveloperProfile> {
                            DeveloperProfileScreen(
                                contentBottomPadding = contentBottomPadding
                            )
                        }

                        composable<LivoraRoute.PlaylistDetail> { entry ->
                            val route = entry.toRoute<LivoraRoute.PlaylistDetail>()
                            PlaylistDetailScreen(
                                playlistId = route.playlistId,
                                viewModel = libraryViewModel,
                                playerState = playerState,
                                onBack = { navController.popBackStack() },
                                onPlayQueue = { queue, idx -> playerViewModel.playQueue(queue, idx) },
                                contentBottomPadding = contentBottomPadding
                            )
                        }

                        composable<LivoraRoute.FullPlayer>(
                            enterTransition = { slideInVertically(tween(280)) { it / 2 } + fadeIn(tween(240)) },
                            exitTransition = { slideOutVertically(tween(240)) { it / 2 } + fadeOut(tween(200)) }
                        ) {
                            FullPlayerScreen(
                                viewModel = playerViewModel,
                                onCollapse = { navController.popBackStack() },
                                onOpenLyrics = { navController.navigate(LivoraRoute.Lyrics) },
                                onOpenQueue = { showQueueSheet = true },
                                onOpenEqualizer = { showEqualizerSheet = true }
                            )
                        }

                        composable<LivoraRoute.Lyrics> {
                            LyricsScreen(
                                viewModel = playerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        CreateEditPlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onSave = { name, desc, cover ->
                libraryViewModel.createPlaylist(name, desc, cover) { createdId ->
                    val pendingTrack = trackForPlaylistDialog
                    if (pendingTrack != null) {
                        libraryViewModel.addTrackToPlaylist(createdId, pendingTrack)
                        trackForPlaylistDialog = null
                    }
                }
                showCreatePlaylistDialog = false
            }
        )
    }

    val pendingAddTrack = trackForPlaylistDialog
    if (pendingAddTrack != null && !showCreatePlaylistDialog) {
        AddToPlaylistDialog(
            playlists = libraryState.playlists,
            onDismiss = { trackForPlaylistDialog = null },
            onSelectPlaylist = { playlist ->
                libraryViewModel.addTrackToPlaylist(playlist.id, pendingAddTrack)
                Toast.makeText(activity, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
                trackForPlaylistDialog = null
            },
            onCreateNewPlaylist = { showCreatePlaylistDialog = true }
        )
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            viewModel = playerViewModel,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            viewModel = playerViewModel,
            onDismiss = { showQueueSheet = false }
        )
    }

    activeYouTubeItem?.let { ytItem ->
        OfficialYouTubePlayerSheet(
            initialItem = ytItem,
            innerTubeRepository = livoraApp.innerTubeRepository,
            onDismiss = { activeYouTubeItem = null }
        )
    }
}

class LivoraViewModelFactory(private val app: LivoraApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(PlayerViewModel::class.java) -> PlayerViewModel(
                application = app,
                playerManager = app.playerManager,
                audioEngine = app.audioEngine,
                musicRepository = app.musicRepository,
                lyricsRepository = app.lyricsRepository,
                settingsRepository = app.settingsRepository
            ) as T
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(
                musicRepository = app.musicRepository,
                audiusRepository = app.audiusRepository,
                playlistRepository = app.playlistRepository,
                innerTubeRepository = app.innerTubeRepository,
                settingsRepository = app.settingsRepository
            ) as T
            modelClass.isAssignableFrom(SearchViewModel::class.java) -> SearchViewModel(
                innerTubeRepository = app.innerTubeRepository,
                audiusRepository = app.audiusRepository,
                musicRepository = app.musicRepository
            ) as T
            modelClass.isAssignableFrom(LibraryViewModel::class.java) -> LibraryViewModel(
                musicRepository = app.musicRepository,
                playlistRepository = app.playlistRepository
            ) as T
            modelClass.isAssignableFrom(ProfileViewModel::class.java) -> ProfileViewModel(
                settingsRepository = app.settingsRepository,
                musicRepository = app.musicRepository,
                playlistRepository = app.playlistRepository,
                innerTubeRepository = app.innerTubeRepository,
                mediaCache = app.mediaCache
            ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
