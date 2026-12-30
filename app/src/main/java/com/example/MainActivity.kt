package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.model.AppLanguage
import com.example.domain.model.ReviewStatus
import com.example.security.configureAppCheck
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.navigation.Routes
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CloudArchiveScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExportScreen
import com.example.ui.screens.LectureDetailScreen
import com.example.ui.screens.LectureOrganizationScreen
import com.example.ui.screens.LecturesListScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProvidersScreen
import com.example.ui.screens.RecordLectureScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeakersScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StorageScreen
import com.example.ui.screens.TranscriptReviewScreen
import com.example.ui.screens.TranscriptionScreen
import com.example.ui.theme.LectureMindTheme
import com.example.ui.viewmodel.CloudSyncViewModel
import com.example.ui.viewmodel.LectureMindViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // REQUIRED: Configure Firebase App Check with launch intent before setContent / ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val vm: LectureMindViewModel = viewModel()
            val prefs by vm.preferences.collectAsStateWithLifecycle()

            LectureMindTheme(
                darkTheme = prefs.darkTheme,
                isRtl = prefs.language.isRtl
            ) {
                AuthGatedApp(vm = vm)
            }
        }
    }
}

@Composable
private fun AuthGatedApp(vm: LectureMindViewModel) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
    val prefs by vm.preferences.collectAsStateWithLifecycle()

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            isArabic = prefs.language.isRtl,
            onToggleLanguage = {
                val next = if (prefs.language == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
                vm.setLanguage(next)
            }
        )
    } else {
        key(user.uid) {
            val cloudVm: CloudSyncViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        CloudSyncViewModel(
                            cloudRepository = vm.container.cloudLectureRepository,
                            localRepository = vm.container.lectureRepository
                        )
                    }
                }
            )
            LectureMindRootApp(vm = vm, cloudVm = cloudVm, currentUser = user)
        }
    }
}

@Composable
private fun LectureMindRootApp(
    vm: LectureMindViewModel,
    cloudVm: CloudSyncViewModel,
    currentUser: FirebaseUser
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val isArabic = prefs.language.isRtl
    val stats by vm.dashboardStats.collectAsStateWithLifecycle()
    val lectures by vm.lectures.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val recordingStatus by vm.recordingStatus.collectAsStateWithLifecycle()
    val playbackState by vm.playbackState.collectAsStateWithLifecycle()
    val storageSummary by vm.storageSummary.collectAsStateWithLifecycle()
    val exportState by vm.exportState.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val cloudState by cloudVm.cloudState.collectAsStateWithLifecycle()
    val isCloudSyncing by cloudVm.isSyncing.collectAsStateWithLifecycle()
    val cloudSyncMessage by cloudVm.syncMessage.collectAsStateWithLifecycle()

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(
        Routes.DASHBOARD,
        Routes.LECTURES,
        Routes.SETTINGS
    )

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) {
                    NavigationBarItem(
                        selected = currentRoute == Routes.DASHBOARD,
                        onClick = {
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text(if (isArabic) "الرئيسية" else "Home") },
                        modifier = Modifier.testTag("nav_dashboard")
                    )
                    NavigationBarItem(
                        selected = false,
                        onClick = { navController.navigate(Routes.RECORD) },
                        icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                        label = { Text(if (isArabic) "تسجيل" else "Record") },
                        modifier = Modifier.testTag("nav_record")
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.LECTURES,
                        onClick = {
                            navController.navigate(Routes.LECTURES) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.LibraryBooks, contentDescription = null) },
                        label = { Text(if (isArabic) "المحاضرات" else "Lectures") },
                        modifier = Modifier.testTag("nav_lectures")
                    )
                    NavigationBarItem(
                        selected = currentRoute == Routes.SETTINGS,
                        onClick = {
                            navController.navigate(Routes.SETTINGS) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        label = { Text(if (isArabic) "الإعدادات" else "Settings") },
                        modifier = Modifier.testTag("nav_settings")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH
            ) {
                composable(Routes.SPLASH) {
                    SplashScreen(
                        isArabic = isArabic,
                        onTimeout = {
                            val dest = if (prefs.onboardingCompleted) Routes.DASHBOARD else Routes.ONBOARDING
                            navController.navigate(dest) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.ONBOARDING) {
                    OnboardingScreen(
                        isArabic = isArabic,
                        onFinish = {
                            vm.completeOnboarding()
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.ONBOARDING) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.DASHBOARD) {
                    DashboardScreen(
                        stats = stats,
                        lectures = lectures,
                        recordingStatus = recordingStatus,
                        bannerMessage = bannerMessage,
                        isArabic = isArabic,
                        onDismissBanner = { vm.clearBannerMessage() },
                        onOpenRecord = { navController.navigate(Routes.RECORD) },
                        onOpenLectures = { navController.navigate(Routes.LECTURES) },
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                        onOpenLectureDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenTranscription = { id -> navController.navigate(Routes.transcription(id)) },
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                    )
                }

                composable(Routes.RECORD) {
                    RecordLectureScreen(
                        status = recordingStatus,
                        isArabic = isArabic,
                        onStart = { t, c, l -> vm.startRecording(t, c, l) },
                        onPause = { vm.pauseRecording() },
                        onResume = { vm.resumeRecording() },
                        onStopAndSave = { vm.stopAndSaveRecording() },
                        onDiscard = { vm.discardRecording() },
                        onSavedLecture = { savedId ->
                            vm.acknowledgeSavedRecording()
                            navController.navigate(Routes.detail(savedId)) {
                                popUpTo(Routes.RECORD) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.LECTURES) {
                    LecturesListScreen(
                        lectures = lectures,
                        searchQuery = searchQuery,
                        isArabic = isArabic,
                        onSearchChange = { vm.setSearchQuery(it) },
                        onOpenDetail = { id -> navController.navigate(Routes.detail(id)) },
                        onOpenRecord = { navController.navigate(Routes.RECORD) }
                    )
                }

                composable(
                    route = Routes.LECTURE_DETAIL,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    LectureDetailScreen(
                        details = details,
                        isArabic = isArabic,
                        onBack = { navController.popBackStack() },
                        onRename = { t, c, l -> vm.renameLecture(lectureId, t, c, l) },
                        onDelete = {
                            vm.deleteLecture(lectureId)
                            navController.popBackStack()
                        },
                        onOpenPlayer = { navController.navigate(Routes.player(lectureId)) },
                        onOpenTranscription = { navController.navigate(Routes.transcription(lectureId)) },
                        onOpenSpeakers = { navController.navigate(Routes.speakers(lectureId)) },
                        onOpenReview = { navController.navigate(Routes.review(lectureId)) },
                        onOpenOrganization = { navController.navigate(Routes.organization(lectureId)) },
                        onOpenExport = {
                            vm.resetExportState()
                            navController.navigate(Routes.export(lectureId))
                        },
                        isSyncing = isCloudSyncing,
                        syncMessage = cloudSyncMessage,
                        onDismissSyncMessage = { cloudVm.clearSyncMessage() },
                        onSyncToCloud = { cloudVm.syncLectureById(lectureId, isArabic) }
                    )
                }

                composable(
                    route = Routes.AUDIO_PLAYER,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    AudioPlayerScreen(
                        details = details,
                        playbackState = playbackState,
                        isArabic = isArabic,
                        onLoadAudio = { path -> vm.loadAudio(path) },
                        onTogglePlayPause = { vm.togglePlayPause() },
                        onSeekTo = { vm.seekTo(it) },
                        onSeekBy = { vm.seekBy(it) },
                        onSetSpeed = { vm.setPlaybackSpeed(it) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.TRANSCRIPTION,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    val provider = vm.container.activeProvider()
                    TranscriptionScreen(
                        details = details,
                        providerLabel = if (isArabic) provider.displayNameAr else provider.displayNameEn,
                        isArabic = isArabic,
                        onStartWithConsent = { vm.startTranscriptionWithExplicitConsent(lectureId) },
                        onCancel = { vm.cancelTranscription(lectureId) },
                        onOpenSpeakers = { navController.navigate(Routes.speakers(lectureId)) },
                        onOpenReview = { navController.navigate(Routes.review(lectureId)) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.SPEAKERS,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    SpeakersScreen(
                        details = details,
                        isArabic = isArabic,
                        onAssignLecturer = { speakerId -> vm.assignLecturer(lectureId, speakerId) },
                        onRenameSpeaker = { speakerId, name -> vm.renameSpeaker(lectureId, speakerId, name) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.REVIEW,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    TranscriptReviewScreen(
                        details = details,
                        isArabic = isArabic,
                        onUpdateSegment = { seg, cat, text, excluded ->
                            vm.updateSegment(seg, cat, text, excluded)
                        },
                        onApproveReview = { vm.updateReviewStatus(lectureId, ReviewStatus.APPROVED) },
                        onOpenExport = {
                            vm.resetExportState()
                            navController.navigate(Routes.export(lectureId))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.ORGANIZATION,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    LectureOrganizationScreen(
                        details = details,
                        isArabic = isArabic,
                        onOpenExport = {
                            vm.resetExportState()
                            navController.navigate(Routes.export(lectureId))
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(
                    route = Routes.EXPORT,
                    arguments = listOf(navArgument("lectureId") { type = NavType.StringType })
                ) { entry ->
                    val lectureId = entry.arguments?.getString("lectureId").orEmpty()
                    val details by vm.observeLectureWithDetails(lectureId)
                        .collectAsStateWithLifecycle(initialValue = null)
                    ExportScreen(
                        details = details,
                        exportState = exportState,
                        isArabic = isArabic,
                        onExport = { opts -> vm.exportLecture(lectureId, opts) },
                        onShareFile = { file, opts ->
                            val shareIntent = vm.shareExportedFile(file, opts)
                            val chooser = Intent.createChooser(
                                shareIntent,
                                if (isArabic) "مشاركة ملف المحاضرة" else "Share Lecture File"
                            )
                            context.startActivity(chooser)
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        prefs = prefs,
                        userEmail = currentUser.email,
                        userDisplayName = currentUser.displayName,
                        onSetLanguage = { vm.setLanguage(it) },
                        onSetDarkTheme = { vm.setDarkTheme(it) },
                        onSetChunkMaxMb = { vm.setChunkMaxMb(it) },
                        onSetDialectHint = { vm.setDialectHint(it) },
                        onOpenStorage = { navController.navigate(Routes.STORAGE) },
                        onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                        onOpenCloudArchive = {
                            cloudVm.clearSyncMessage()
                            navController.navigate(Routes.CLOUD_ARCHIVE)
                        },
                        onSignOut = {
                            scope.launch {
                                signOutWithCleanup(context)
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.CLOUD_ARCHIVE) {
                    CloudArchiveScreen(
                        userEmail = currentUser.email,
                        cloudState = cloudState,
                        isSyncing = isCloudSyncing,
                        syncMessage = cloudSyncMessage,
                        isArabic = isArabic,
                        onDismissMessage = { cloudVm.clearSyncMessage() },
                        onSyncAll = { cloudVm.syncAllLectures(lectures, isArabic) },
                        onDeleteCloudLecture = { id -> cloudVm.deleteCloudLecture(id, isArabic) },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.STORAGE) {
                    StorageScreen(
                        summary = storageSummary,
                        isArabic = isArabic,
                        onRefresh = { vm.refreshStorageSummary() },
                        onClearChunks = { vm.clearChunkCache() },
                        onClearExports = { vm.clearExportFiles() },
                        onDeleteAll = { vm.deleteAllData() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PROVIDERS) {
                    ProvidersScreen(
                        prefs = prefs,
                        isOnline = vm.isNetworkAvailable(),
                        onSetProviderType = { vm.setProviderType(it) },
                        onSetCustomUrl = { vm.setCustomEndpointUrl(it) },
                        onSetSessionToken = { vm.setTransientBearerToken(it) },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
