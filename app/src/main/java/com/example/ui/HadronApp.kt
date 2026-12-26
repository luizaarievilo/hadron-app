package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.ai.HadronAiService
import com.example.astro.AstroEvent
import com.example.astro.AstroMath
import com.example.astro.CelestialBodySnapshot
import com.example.astro.LocationHelper
import com.example.data.HadronRepository
import com.example.data.ObservationInstrument
import com.example.data.ObservationRecord
import com.example.data.SkyCondition
import com.example.notifications.AstroNotificationHelper
import com.example.ui.camera.AstroCameraScreen
import com.example.ui.catalog.CatalogScreen
import com.example.ui.components.AiStudioSheet
import com.example.ui.components.CelestialDetailSheet
import com.example.ui.components.ObservationDialog
import com.example.ui.components.ProfileSettingsDialog
import com.example.ui.events.EventsScreen
import com.example.ui.history.HistoryScreen
import com.example.ui.sky.SkyMapScreen
import com.example.ui.theme.HadronThemeMode
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.viewmodel.HadronViewModel
import kotlinx.coroutines.launch

private enum class HadronTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    SKY(R.string.nav_sky, Icons.Filled.Public, Icons.Outlined.Public, "nav_sky"),
    EXPLORE(R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    CAMERA(R.string.nav_camera, Icons.Filled.CameraAlt, Icons.Outlined.CameraAlt, "nav_camera"),
    HISTORY(R.string.nav_history, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_history"),
    EVENTS(R.string.nav_events, Icons.Filled.Notifications, Icons.Outlined.Notifications, "nav_events")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HadronApp(
    themeMode: HadronThemeMode,
    onSelectTheme: (HadronThemeMode) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()

    val viewModel: HadronViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                HadronViewModel(
                    repository = HadronRepository(app.applicationContext),
                    aiService = HadronAiService()
                )
            }
        }
    )

    val observer by viewModel.observerLocation.collectAsStateWithLifecycle()
    val epochMillis by viewModel.epochMillis.collectAsStateWithLifecycle()
    val bodies by viewModel.liveBodies.collectAsStateWithLifecycle()
    val selectedBody by viewModel.selectedBody.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val focusRequest by viewModel.focusRequest.collectAsStateWithLifecycle()
    val insightState by viewModel.insightState.collectAsStateWithLifecycle()
    val briefingState by viewModel.briefingState.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val bodyRenderState by viewModel.bodyRenderState.collectAsStateWithLifecycle()
    val observationsState by viewModel.observationsState.collectAsStateWithLifecycle()
    val eventAlertsState by viewModel.eventAlertsState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(HadronTab.SKY) }
    var isSkyFullscreen by remember { mutableStateOf(false) }
    var showAstroCamera by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showAiStudio by remember { mutableStateOf(false) }
    var dialogBodyForCreate by remember { mutableStateOf<CelestialBodySnapshot?>(null) }
    var showEmptyObservationDialog by remember { mutableStateOf(false) }
    var recordToEdit by remember { mutableStateOf<ObservationRecord?>(null) }
    var pendingNotificationEvent by remember { mutableStateOf<AstroEvent?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val isSkyTab = currentTab == HadronTab.SKY
    val isLightSurface = MaterialTheme.colorScheme.background.luminance() > 0.5f

    // Ensure status/nav bar icons contrast cleanly with full-screen obsidian sky/camera vs light tabs
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            val useDarkIcons = !isSkyTab && !showAstroCamera && isLightSurface
            controller.isAppearanceLightStatusBars = useDarkIcons
            controller.isAppearanceLightNavigationBars = useDarkIcons
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val fetchLocationAction: () -> Unit = {
        scope.launch {
            val loc = LocationHelper.fetchCurrentLocation(context)
            if (loc != null) {
                viewModel.updateObserverLocation(loc)
                snackbarHostState.showSnackbar("Localização atualizada: ${loc.label}")
            } else {
                snackbarHostState.showSnackbar("Mantendo referência padrão (${observer.label}).")
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLocationAction()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permissão de localização negada. Usando referência padrão.")
            }
        }
    }

    val requestLocationWithPermission: () -> Unit = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchLocationAction()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationEvent
        pendingNotificationEvent = null
        if (granted) {
            if (pending != null) {
                viewModel.toggleEventAlert(pending, true) { saved ->
                    if (saved) AstroNotificationHelper.scheduleEventReminder(context, pending, 60)
                }
            } else {
                AstroNotificationHelper.showNotificationNow(
                    context,
                    context.getString(R.string.notification_test_title),
                    context.getString(R.string.notification_test_body),
                    9001
                )
            }
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Ative as notificações nas configurações para receber alertas.")
            }
        }
    }

    LaunchedEffect(Unit) {
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasCoarse || hasFine) {
            LocationHelper.fetchCurrentLocation(context)?.let { viewModel.updateObserverLocation(it) }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val navBarContainer = if (isSkyTab) ObsidianVoid.copy(alpha = 0.72f) else MaterialTheme.colorScheme.background
        val navBarDivider = if (isSkyTab) PureWhite.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant
        val navSelectedIcon = if (isSkyTab) ObsidianVoid else MaterialTheme.colorScheme.onPrimary
        val navSelectedText = if (isSkyTab) PureWhite else MaterialTheme.colorScheme.onBackground
        val navIndicator = if (isSkyTab) PureWhite else MaterialTheme.colorScheme.primary
        val navUnselected = if (isSkyTab) PureWhite.copy(alpha = 0.62f) else MaterialTheme.colorScheme.onSurfaceVariant

        Scaffold(
            containerColor = if (isSkyTab) ObsidianVoid else MaterialTheme.colorScheme.background,
            contentWindowInsets = if (isSkyTab) WindowInsets(0, 0, 0, 0) else ScaffoldDefaultsInsets,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (!isSkyTab) {
                    Column {
                        CenterAlignedTopAppBar(
                            title = {
                                val previewPainter = if (LocalInspectionMode.current) {
                                    painterResource(R.drawable.img_hadron_logo)
                                } else {
                                    null
                                }
                                AsyncImage(
                                    model = R.drawable.img_hadron_logo,
                                    contentDescription = stringResource(R.string.app_name),
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Fit,
                                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onBackground),
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 24.dp)
                                        .testTag("hadron_top_logo")
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = { showSettingsDialog = true },
                                    modifier = Modifier.testTag("settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = stringResource(R.string.cd_app_profile)
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                                actionIconContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            floatingActionButton = {
                if (currentTab == HadronTab.HISTORY) {
                    FloatingActionButton(
                        onClick = { showEmptyObservationDialog = true },
                        shape = CircleShape,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_observation")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_add_observation)
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    AnimatedVisibility(
                        visible = !isSkyTab || !isSkyFullscreen,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column {
                            HorizontalDivider(color = navBarDivider)
                            NavigationBar(
                                containerColor = navBarContainer,
                                tonalElevation = 0.dp
                            ) {
                                HadronTab.entries.forEach { tab ->
                                    val selected = currentTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (tab == HadronTab.CAMERA) {
                                                showAstroCamera = true
                                            } else {
                                                currentTab = tab
                                                if (tab != HadronTab.SKY) isSkyFullscreen = false
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(tab.labelRes),
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = navSelectedIcon,
                                            selectedTextColor = navSelectedText,
                                            indicatorColor = navIndicator,
                                            unselectedIconColor = navUnselected,
                                            unselectedTextColor = navUnselected
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isSkyTab) Modifier else Modifier.padding(innerPadding))
            ) {
                if (useRail && (!isSkyTab || !isSkyFullscreen)) {
                    NavigationRail(
                        containerColor = if (isSkyTab) ObsidianVoid else MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        HadronTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (tab == HadronTab.CAMERA) {
                                        showAstroCamera = true
                                    } else {
                                        currentTab = tab
                                        if (tab != HadronTab.SKY) isSkyFullscreen = false
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = navSelectedIcon,
                                    selectedTextColor = navSelectedText,
                                    indicatorColor = navIndicator,
                                    unselectedIconColor = navUnselected,
                                    unselectedTextColor = navUnselected
                                )
                            )
                        }
                    }
                    VerticalDivider(color = navBarDivider)
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentTab) {
                        HadronTab.SKY -> SkyMapScreen(
                            observer = observer,
                            epochMillis = epochMillis,
                            bodies = bodies,
                            selectedBody = selectedBody,
                            filters = filters,
                            isFullscreen = isSkyFullscreen,
                            onToggleFullscreen = { isSkyFullscreen = it },
                            focusRequest = focusRequest,
                            onFocusConsumed = { viewModel.consumeFocusRequest() },
                            onSelectBody = { viewModel.selectBody(it) },
                            onUpdateFilters = { viewModel.updateFilters(it) },
                            onRequestLocation = requestLocationWithPermission,
                            onOpenCamera = { showAstroCamera = true },
                            onOpenSettings = { showSettingsDialog = true },
                            bottomOverlayInsetDp = if (useRail) 12 else 82
                        )
                        HadronTab.EXPLORE, HadronTab.CAMERA -> CatalogScreen(
                            bodies = bodies,
                            onSelectBody = { viewModel.selectBody(it) },
                            onOpenAiStudio = { showAiStudio = true }
                        )
                        HadronTab.HISTORY -> HistoryScreen(
                            state = observationsState,
                            onEdit = { recordToEdit = it },
                            onDelete = { viewModel.deleteObservation(it) }
                        )
                        HadronTab.EVENTS -> EventsScreen(
                            alertsState = eventAlertsState,
                            briefingState = briefingState,
                            onToggleAlert = { event, enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingNotificationEvent = event
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.toggleEventAlert(event, enabled) { saved ->
                                        if (saved) {
                                            AstroNotificationHelper.scheduleEventReminder(context, event, 60)
                                        } else {
                                            AstroNotificationHelper.cancelEventReminder(context, event.id)
                                        }
                                    }
                                }
                            },
                            onRefreshBriefing = { viewModel.refreshSkyBriefing() },
                            onSendTestNotification = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    pendingNotificationEvent = null
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    AstroNotificationHelper.showNotificationNow(
                                        context,
                                        context.getString(R.string.notification_test_title),
                                        context.getString(R.string.notification_test_body),
                                        9001
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Notificação de teste enviada.")
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    selectedBody?.let { body ->
        CelestialDetailSheet(
            body = body,
            renderState = bodyRenderState,
            insightState = insightState,
            onDismiss = { viewModel.selectBody(null) },
            onEnsurePhotoRender = { viewModel.ensureBodyPhotoRender(body) },
            onRegenerate3D = { viewModel.requestBody3DRender(body, forceRefresh = true) },
            onRequestInsight = { viewModel.requestAiInsight(body) },
            onLogObservation = {
                dialogBodyForCreate = body
                viewModel.selectBody(null)
            },
            onCenterOnSky = {
                viewModel.requestFocusOnBody(body)
                currentTab = HadronTab.SKY
            }
        )
    }

    dialogBodyForCreate?.let { body ->
        ObservationDialog(
            dialogTitle = "Registrar observação",
            initialTargetName = body.name,
            onDismiss = { dialogBodyForCreate = null },
            onSave = { name, instrument, condition, notes ->
                viewModel.addObservation(
                    targetId = body.id,
                    targetName = name,
                    targetType = body.kind.firestoreValue,
                    ra = AstroMath.formatRa(body.equatorial.raHours),
                    dec = AstroMath.formatDec(body.equatorial.decDeg),
                    altitudeDeg = body.horizontal.altitudeDeg,
                    azimuthDeg = body.horizontal.azimuthDeg,
                    instrument = instrument,
                    skyCondition = condition,
                    notes = notes
                )
                dialogBodyForCreate = null
            }
        )
    }

    if (showEmptyObservationDialog) {
        ObservationDialog(
            dialogTitle = "Nova observação",
            initialTargetName = "",
            onDismiss = { showEmptyObservationDialog = false },
            onSave = { name, instrument, condition, notes ->
                viewModel.addObservation(
                    targetId = "custom",
                    targetName = name,
                    targetType = "STAR",
                    ra = "00h 00m 00s",
                    dec = "+00° 00′ 00″",
                    altitudeDeg = 45.0,
                    azimuthDeg = 180.0,
                    instrument = instrument,
                    skyCondition = condition,
                    notes = notes
                )
                showEmptyObservationDialog = false
            }
        )
    }

    recordToEdit?.let { record ->
        ObservationDialog(
            dialogTitle = "Editar observação",
            initialTargetName = record.targetName,
            initialInstrument = ObservationInstrument.fromStorage(record.instrument),
            initialSkyCondition = SkyCondition.fromStorage(record.skyCondition),
            initialNotes = record.notes.orEmpty(),
            onDismiss = { recordToEdit = null },
            onSave = { name, instrument, condition, notes ->
                viewModel.updateObservation(record.id, name, instrument, condition, notes)
                recordToEdit = null
            }
        )
    }

    if (showAiStudio) {
        AiStudioSheet(
            state = imageGenState,
            onDismiss = { showAiStudio = false },
            onGenerate = { prompt, aspect, size ->
                viewModel.generateCosmicImage(prompt, aspect, size)
            }
        )
    }

    if (showSettingsDialog) {
        ProfileSettingsDialog(
            themeMode = themeMode,
            onSelectTheme = onSelectTheme,
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showAstroCamera) {
        AstroCameraScreen(
            onClose = { showAstroCamera = false },
            onLogCaptureObservation = { photo ->
                viewModel.addObservation(
                    targetId = "astrofoto_${photo.filter.name.lowercase()}",
                    targetName = "Astrofoto · ${photo.filter.label}",
                    targetType = "EVENT",
                    ra = "00h 00m 00s",
                    dec = "+00° 00′ 00″",
                    altitudeDeg = 45.0,
                    azimuthDeg = 180.0,
                    instrument = ObservationInstrument.CAMERA,
                    skyCondition = SkyCondition.CLEAR,
                    notes = "Filtro: ${photo.filter.label} | Zoom: ${"%.1f".format(photo.zoomRatio)}× | ISO: ${photo.isoLabel} | Obt.: ${photo.shutterLabel} | Foco: ${photo.focusLabel}"
                )
            }
        )
    }
}

private val ScaffoldDefaultsInsets: WindowInsets
    @Composable get() = androidx.compose.material3.ScaffoldDefaults.contentWindowInsets

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
