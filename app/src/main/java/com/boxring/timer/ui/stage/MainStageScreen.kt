package com.boxring.timer.ui.stage

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.boxring.timer.R
import com.boxring.timer.domain.engine.TimeFormatting
import com.boxring.timer.domain.model.BuiltInPresets
import com.boxring.timer.domain.model.TimerOptions
import com.boxring.timer.ui.BoxRingViewModel
import com.boxring.timer.ui.WheelTarget
import com.boxring.timer.ui.components.AmbientMistBackground
import com.boxring.timer.ui.components.ShockwaveOverlay
import com.boxring.timer.ui.components.rememberCardRecoilScale
import com.boxring.timer.ui.perround.PerRoundPlanScreen
import com.boxring.timer.ui.settings.SettingsDrawer
import com.boxring.timer.ui.theme.RingTokens
import com.boxring.timer.ui.wheel.DecoupledWheelSheet
import com.boxring.timer.ui.wheel.WheelOption
import kotlinx.coroutines.isActive

/**
 * Single shared stage uniting Ready Home and Active Bout with zero route transitions,
 * depth-of-field background dim/scale/blur for DecoupledWheelSheet, plus Settings & Per-Round overlays.
 */
@Composable
fun MainStageScreen(
    viewModel: BoxRingViewModel,
    modifier: Modifier = Modifier,
) {
    val timerState by viewModel.timerState.collectAsStateWithLifecycle()
    val appConfig by viewModel.appConfig.collectAsStateWithLifecycle()
    val overlay by viewModel.overlay.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Gentle one-time POST_NOTIFICATIONS request on Android 13+ when starting first bout (never blocks timer!)
    var askedNotificationOnce by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.startBout()
    }

    val startBoutWithNotificationCheck = {
        val needsPrompt = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationOnce &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED

        if (needsPrompt) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.startBout()
        }
    }

    // 60/120Hz monotonic display sync while active & unpaused
    LaunchedEffect(timerState.phase, timerState.isPaused) {
        if (timerState.phase.isActive && !timerState.isPaused) {
            while (isActive) {
                withFrameNanos {
                    viewModel.onFrameTick()
                }
            }
        }
    }

    // Clean back-navigation handling across overlays
    BackHandler(
        enabled = overlay.activeWheel != null ||
            overlay.perRoundPlanOpen ||
            overlay.settingsOpen ||
            overlay.presetMenuOpen
    ) {
        when {
            overlay.activeWheel != null -> viewModel.closeWheel()
            overlay.perRoundPlanOpen -> viewModel.closePerRoundPlanWithoutSaving()
            overlay.settingsOpen -> viewModel.closeSettings()
            overlay.presetMenuOpen -> viewModel.setPresetMenuOpen(false)
        }
    }

    val motionPreset = appConfig.settings.motionPreset
    val isExpanded = timerState.phase.isStageExpanded
    val dockSpringDp = RingTokens.Motion.dockSpring<Dp>(motionPreset)

    val stageBottomPadding by animateDpAsState(
        targetValue = if (isExpanded) {
            RingTokens.Layout.StageBottomPaddingActive
        } else {
            RingTokens.Layout.StageBottomPaddingReady
        },
        animationSpec = dockSpringDp,
        label = "stageBottomPadding",
    )

    // Depth-of-field background recession when decoupled wheel sheet is active
    val wheelOpen = overlay.activeWheel != null
    val dofScale by animateFloatAsState(
        targetValue = if (wheelOpen) RingTokens.Motion.WHEEL_BACKGROUND_SCALE else 1f,
        animationSpec = tween(360),
        label = "dofScale",
    )
    val dofAlpha by animateFloatAsState(
        targetValue = if (wheelOpen) RingTokens.Motion.WHEEL_BACKGROUND_OPACITY else 1f,
        animationSpec = tween(360),
        label = "dofAlpha",
    )
    val dofBlur by animateDpAsState(
        targetValue = if (wheelOpen) RingTokens.Motion.WheelBackgroundBlur else 0.dp,
        animationSpec = tween(360),
        label = "dofBlur",
    )

    val cardRecoilScale = rememberCardRecoilScale(overlay.shockwavePulse)

    val stageDofModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = dofScale
            scaleY = dofScale
            alpha = dofAlpha
            transformOrigin = TransformOrigin(0.5f, 0f)
        }
        .then(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dofBlur > 0.1.dp) {
                Modifier.blur(dofBlur)
            } else {
                Modifier
            }
        )

    Box(modifier = modifier.fillMaxSize()) {
        // ---- BACKGROUND + MAIN STAGE + SETTINGS + PER-ROUND (Subject to Wheel DOF) ----
        Box(modifier = stageDofModifier) {
            AmbientMistBackground(phase = timerState.phase)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = RingTokens.Layout.ScreenHorizontalPadding)
                    .padding(
                        top = RingTokens.Layout.TopBarTopSpacing,
                        bottom = stageBottomPadding,
                    ),
            ) {
                TopBar(
                    timerState = timerState,
                    activePreset = appConfig.resolveActivePreset(),
                    presetMenuOpen = overlay.presetMenuOpen,
                    motionPreset = motionPreset,
                    onTogglePresetMenu = { viewModel.setPresetMenuOpen(!overlay.presetMenuOpen) },
                    onOpenSettings = viewModel::openSettings,
                )

                Spacer(Modifier.height(16.dp))

                HeroTimerCard(
                    timerState = timerState,
                    customPlanEnabled = appConfig.customPlanEnabled,
                    gloveMode = appConfig.settings.gloveMode,
                    recoilScale = cardRecoilScale,
                    motionPreset = motionPreset,
                    onCardTapPause = viewModel::togglePause,
                    onBackHome = viewModel::resetToHome,
                    onGoAgain = viewModel::goAgainFromComplete,
                    modifier = Modifier.weight(1f),
                )

                Spacer(Modifier.height(18.dp))

                ContractingBottomDock(
                    phase = timerState.phase,
                    isPaused = timerState.isPaused,
                    displayRoundsCount = appConfig.displayRoundsCount(),
                    isInfinite = appConfig.isInfinite,
                    displayWorkSeconds = appConfig.displayFirstWorkSeconds(),
                    displayRestSeconds = appConfig.displayFirstRestSeconds(),
                    motionPreset = motionPreset,
                    onOpenRoundsWheel = { viewModel.openWheel(WheelTarget.HomeRounds) },
                    onOpenWorkWheel = { viewModel.openWheel(WheelTarget.HomeWork) },
                    onOpenRestWheel = { viewModel.openWheel(WheelTarget.HomeRest) },
                    onStartBout = startBoutWithNotificationCheck,
                    onRedo = viewModel::redoCurrentPhase,
                    onTogglePause = viewModel::togglePause,
                    onHoldResetToHome = viewModel::resetToHome,
                    onChargePulse = viewModel::playHoldChargeFeedback,
                    onSkip = viewModel::skipCurrentPhase,
                )
            }

            // Floating Frosted Preset Dropdown Overlay
            PresetDropdownOverlay(
                visible = overlay.presetMenuOpen && !isExpanded,
                presets = BuiltInPresets.all + appConfig.userPresets,
                activePresetId = appConfig.activePresetId,
                onSelectPreset = viewModel::selectPreset,
                onDismiss = { viewModel.setPresetMenuOpen(false) },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            )

            // Non-interactive Acoustic Shockwave Glass Ring
            ShockwaveOverlay(pulse = overlay.shockwavePulse)

            // Screen 6: Settings Drawer
            SettingsDrawer(
                visible = overlay.settingsOpen,
                settings = appConfig.settings,
                customPlanEnabled = appConfig.customPlanEnabled,
                customRoundCount = appConfig.displayRoundsCount(),
                onClose = viewModel::closeSettings,
                onOpenPerRoundPlan = viewModel::openPerRoundPlan,
                onPrepBufferSelected = viewModel::setPrepBufferSeconds,
                onAlertVolumeChanged = viewModel::setAlertVolume,
                onTestBell = viewModel::previewAlertSound,
                onSoundStyleSelected = viewModel::setSoundStyle,
                onSmartDuckingChanged = viewModel::setSmartDucking,
                onBypassSilentChanged = viewModel::setBypassSilentMode,
                onCycleFinalWarning = viewModel::cycleFinalWarning,
                onGloveModeChanged = viewModel::setGloveMode,
            )

            // Screen 7: Per-Round Orchestration
            PerRoundPlanScreen(
                visible = overlay.perRoundPlanOpen,
                draftPlan = overlay.draftPlan,
                onBack = viewModel::closePerRoundPlanWithoutSaving,
                onSave = viewModel::savePerRoundPlan,
                onCycleTag = viewModel::cycleDraftRoundTag,
                onEditTag = viewModel::setDraftRoundTag,
                onOpenWorkWheel = { idx -> viewModel.openWheel(WheelTarget.PerRoundWork(idx)) },
                onOpenRestWheel = { idx -> viewModel.openWheel(WheelTarget.PerRoundRest(idx)) },
                onDeleteRound = viewModel::deleteDraftRound,
                onMoveRound = viewModel::moveDraftRound,
                onAddRound = viewModel::addDraftRound,
            )
        }

        // ---- SCREEN 2: DECOUPLED SINGLE-DIMENSION WHEEL SHEET ----
        ActiveWheelHost(
            target = overlay.activeWheel,
            appConfig = appConfig,
            draftPlan = overlay.draftPlan,
            viewModel = viewModel,
        )
    }
}

@Composable
private fun ActiveWheelHost(
    target: WheelTarget?,
    appConfig: com.boxring.timer.domain.model.PersistedAppState,
    draftPlan: List<com.boxring.timer.domain.model.RoundConfig>,
    viewModel: BoxRingViewModel,
) {
    val roundsTitle = stringResource(R.string.wheel_select_rounds)
    val workTitle = stringResource(R.string.wheel_select_work)
    val restTitle = stringResource(R.string.wheel_select_rest)
    val singularRoundLabel = stringResource(R.string.rounds_unit_singular)
    val infiniteLabel = stringResource(R.string.rounds_infinite)

    val roundsOptions = remember(singularRoundLabel, infiniteLabel) {
        TimerOptions.roundsOptions.map { count ->
            WheelOption(
                id = "r_$count",
                label = if (count == 1) singularRoundLabel else "$count",
            )
        } + WheelOption(id = "r_inf", label = infiniteLabel)
    }
    // Better localized plural formatting for rounds > 1
    val localizedRoundsOptions = TimerOptions.roundsOptions.map { count ->
        WheelOption(
            id = "r_$count",
            label = if (count == 1) {
                singularRoundLabel
            } else {
                stringResource(R.string.rounds_unit, count)
            },
        )
    } + WheelOption(id = "r_inf", label = infiniteLabel)

    val workOptions = remember {
        TimerOptions.workDurationSecondsOptions.map { sec ->
            WheelOption(id = "w_$sec", label = TimeFormatting.formatPadded(sec))
        }
    }

    val restOptions = remember {
        TimerOptions.restDurationSecondsOptions.map { sec ->
            WheelOption(id = "rest_$sec", label = TimeFormatting.formatPadded(sec))
        }
    }

    // Keep last non-null target so exit slide animation stays populated smoothly
    var lastTarget by remember { mutableStateOf<WheelTarget?>(null) }
    if (target != null) {
        lastTarget = target
    }
    val renderTarget = target ?: lastTarget

    val title: String
    val options: List<WheelOption>
    val selectedIndex: Int
    val onSelectIndex: (Int) -> Unit

    when (renderTarget) {
        WheelTarget.HomeRounds -> {
            title = roundsTitle
            options = localizedRoundsOptions
            selectedIndex = if (appConfig.isInfinite) {
                localizedRoundsOptions.lastIndex
            } else {
                TimerOptions.roundsOptions.indexOf(appConfig.displayRoundsCount()).coerceAtLeast(0)
            }
            onSelectIndex = { idx ->
                if (idx == localizedRoundsOptions.lastIndex) {
                    viewModel.updateHomeRounds(rounds = null, isInfinite = true)
                } else {
                    val count = TimerOptions.roundsOptions.getOrNull(idx) ?: 6
                    viewModel.updateHomeRounds(rounds = count, isInfinite = false)
                }
            }
        }

        WheelTarget.HomeWork -> {
            title = workTitle
            options = workOptions
            val current = appConfig.displayFirstWorkSeconds()
            selectedIndex = nearestOptionIndex(TimerOptions.workDurationSecondsOptions, current)
            onSelectIndex = { idx ->
                val sec = TimerOptions.workDurationSecondsOptions.getOrNull(idx) ?: 180
                viewModel.updateHomeWorkSeconds(sec)
            }
        }

        WheelTarget.HomeRest -> {
            title = restTitle
            options = restOptions
            val current = appConfig.displayFirstRestSeconds()
            selectedIndex = nearestOptionIndex(TimerOptions.restDurationSecondsOptions, current)
            onSelectIndex = { idx ->
                val sec = TimerOptions.restDurationSecondsOptions.getOrNull(idx) ?: 60
                viewModel.updateHomeRestSeconds(sec)
            }
        }

        is WheelTarget.PerRoundWork -> {
            title = workTitle
            options = workOptions
            val current = draftPlan.getOrNull(renderTarget.index)?.workSeconds ?: 180
            selectedIndex = nearestOptionIndex(TimerOptions.workDurationSecondsOptions, current)
            onSelectIndex = { idx ->
                val sec = TimerOptions.workDurationSecondsOptions.getOrNull(idx) ?: 180
                viewModel.updateDraftRoundWork(renderTarget.index, sec)
            }
        }

        is WheelTarget.PerRoundRest -> {
            title = restTitle
            options = restOptions
            val current = draftPlan.getOrNull(renderTarget.index)?.restSeconds ?: 60
            selectedIndex = nearestOptionIndex(TimerOptions.restDurationSecondsOptions, current)
            onSelectIndex = { idx ->
                val sec = TimerOptions.restDurationSecondsOptions.getOrNull(idx) ?: 60
                viewModel.updateDraftRoundRest(renderTarget.index, sec)
            }
        }

        null -> {
            title = ""
            options = roundsOptions
            selectedIndex = 0
            onSelectIndex = {}
        }
    }

    DecoupledWheelSheet(
        visible = target != null,
        title = title,
        options = options,
        selectedIndex = selectedIndex,
        onSelectIndex = onSelectIndex,
        onDetentCrossed = viewModel::playWheelDetentFeedback,
        onDismiss = viewModel::closeWheel,
    )
}

private fun nearestOptionIndex(values: List<Int>, target: Int): Int {
    if (values.isEmpty()) return 0
    return values.indices.minByOrNull { kotlin.math.abs(values[it] - target) } ?: 0
}
