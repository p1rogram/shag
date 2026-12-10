package app.shag

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.shag.tracker.StepTrackerService
import app.shag.data.Workout
import app.shag.ui.ConfirmDialog
import app.shag.ui.DayStepsDialog
import app.shag.ui.GoalDialog
import app.shag.ui.ProfileScreen
import app.shag.ui.RunEditorDialog
import app.shag.ui.HistoryScreen
import app.shag.ui.MainViewModel
import app.shag.ui.TodayScreen
import app.shag.ui.WorkoutScreen
import app.shag.ui.components.BottomNav
import app.shag.ui.theme.Shag
import app.shag.ui.theme.ShagTheme

class MainActivity : ComponentActivity() {

    /** Растёт, когда нужно открыть вкладку «Тренировка» (тап по уведомлению). */
    private var openWorkoutSignal by mutableIntStateOf(0)
    private var seedDemoSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            ShagTheme {
                ShagRoot(openWorkoutSignal, seedDemoSignal)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        StepTrackerService.start(this)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(StepTrackerService.EXTRA_OPEN_WORKOUT, false) == true) openWorkoutSignal++
        // adb shell am start -n app.shag/.MainActivity --ez seed_demo true
        if (BuildConfig.DEBUG && intent?.getBooleanExtra("seed_demo", false) == true) seedDemoSignal++
    }
}

private fun permissionsToAsk(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Manifest.permission.ACTIVITY_RECOGNITION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

private const val TAB_TODAY = 0
private const val TAB_HISTORY = 1
private const val TAB_WORKOUT = 2
private const val TAB_PROFILE = 3

@Composable
private fun ShagRoot(openWorkoutSignal: Int, seedDemoSignal: Int, vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableIntStateOf(TAB_TODAY) }
    var showGoal by remember { mutableStateOf(false) }

    val todayUi by vm.todayUi.collectAsStateWithLifecycle()
    val historyUi by vm.historyUi.collectAsStateWithLifecycle()
    val active by vm.activeWorkout.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val recent by vm.recentWorkouts.collectAsStateWithLifecycle()
    val workoutCount by vm.workoutCount.collectAsStateWithLifecycle()
    val sensorAvailable by vm.sensorAvailable.collectAsStateWithLifecycle()
    val goal by vm.goal.collectAsStateWithLifecycle()
    val stride by vm.strideCm.collectAsStateWithLifecycle()
    val profileUi by vm.profileUi.collectAsStateWithLifecycle()
    val devMode by vm.devMode.collectAsStateWithLifecycle()

    // Диалоги ручного ввода и тестовых данных
    var runEditor by remember { mutableStateOf<RunEditorTarget?>(null) }
    var showDaySteps by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Workout?>(null) }

    // ---- разрешения ----
    var hasPermission by remember { mutableStateOf(StepTrackerService.hasPermission(context)) }
    var startAfterGrant by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = StepTrackerService.hasPermission(context)
        if (hasPermission) {
            if (startAfterGrant) vm.startWorkout() else StepTrackerService.start(context)
        }
        startAfterGrant = false
    }
    fun askPermissions(thenStartWorkout: Boolean) {
        startAfterGrant = thenStartWorkout
        launcher.launch(permissionsToAsk())
    }
    LaunchedEffect(Unit) {
        if (!hasPermission) askPermissions(false)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasPermission = StepTrackerService.hasPermission(context)
    }

    val startWorkout = {
        if (hasPermission) vm.startWorkout() else askPermissions(true)
        tab = TAB_WORKOUT
    }

    LaunchedEffect(openWorkoutSignal) { if (openWorkoutSignal > 0) tab = TAB_WORKOUT }
    LaunchedEffect(seedDemoSignal) { if (seedDemoSignal > 0) vm.seedDemo() }
    LaunchedEffect(summary?.workout?.id) { if (summary != null) tab = TAB_WORKOUT }

    Scaffold(
        containerColor = Shag.colors.bg,
        contentColor = Shag.colors.text,
        bottomBar = { BottomNav(tab) { tab = it } },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            TAB_TODAY -> TodayScreen(
                ui = todayUi,
                workout = active,
                hasPermission = hasPermission,
                sensorAvailable = sensorAvailable,
                onGrant = { askPermissions(false) },
                onGoal = { showGoal = true },
                onStartWorkout = startWorkout,
                onOpenWorkout = { tab = TAB_WORKOUT },
                modifier = modifier,
            )
            TAB_HISTORY -> HistoryScreen(
                ui = historyUi,
                onPeriod = vm::setPeriod,
                onShift = vm::shiftPeriod,
                onOpenWorkout = { vm.openWorkout(it.id) },
                modifier = modifier,
            )
            TAB_WORKOUT -> WorkoutScreen(
                active = active,
                summary = summary,
                recent = recent,
                totalCount = workoutCount,
                strideCm = stride,
                onStart = startWorkout,
                onStop = vm::stopWorkout,
                onOpen = { vm.openWorkout(it.id) },
                onCloseSummary = vm::closeSummary,
                modifier = modifier,
                devMode = devMode,
                onEdit = { runEditor = RunEditorTarget(it) },
                onDelete = { confirmDelete = it },
            )
            else -> ProfileScreen(
                ui = profileUi,
                devMode = devMode,
                onEditSettings = { showGoal = true },
                onDevMode = vm::setDevMode,
                onAddRun = { runEditor = RunEditorTarget(null) },
                onDaySteps = { showDaySteps = true },
                onSeedDemo = vm::seedDemo,
                onWipe = { confirmWipe = true },
                modifier = modifier,
            )
        }
    }

    if (showGoal) {
        GoalDialog(
            goal = goal,
            strideCm = stride,
            onDismiss = { showGoal = false },
            onSave = { g, s ->
                vm.saveSettings(g, s)
                showGoal = false
            },
        )
    }

    runEditor?.let { target ->
        RunEditorDialog(
            existing = target.workout,
            strideCm = stride,
            onDismiss = { runEditor = null },
            onSave = { w ->
                vm.saveManualWorkout(target.workout, w)
                runEditor = null
            },
        )
    }
    if (showDaySteps) {
        DayStepsDialog(
            onDismiss = { showDaySteps = false },
            onSave = { date, steps ->
                vm.setDaySteps(date, steps)
                showDaySteps = false
            },
        )
    }
    if (confirmWipe) {
        ConfirmDialog(
            "Удалить все данные?", "Все шаги и тренировки будут стёрты без возможности восстановления.", "Удалить",
            onDismiss = { confirmWipe = false }, onConfirm = vm::wipeAll,
        )
    }
    confirmDelete?.let { w ->
        ConfirmDialog(
            "Удалить забег?", "Тренировка исчезнет из списка и истории.", "Удалить",
            onDismiss = { confirmDelete = null }, onConfirm = { vm.deleteWorkout(w) },
        )
    }
}

/** Что открыто в редакторе забега: null — новый забег. */
private data class RunEditorTarget(val workout: Workout?)
