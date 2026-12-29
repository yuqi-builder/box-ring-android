# Box Ring — Android 原生实现架构蓝图（Jetpack Compose）

> **目标平台**：Min SDK 26（Android 8.0） / Target SDK 36（Android 16，适配 Live Updates 胶囊通知）  
> **技术栈**：Kotlin 2.x + Jetpack Compose (Material 3) + Coroutines/Flow + Foreground Service + DataStore  
> **配套规范**：先完整阅读 [01-PRD.md](./01-PRD.md)、[02-DESIGN-SYSTEM.md](./02-DESIGN-SYSTEM.md)、[03-MOTION-AND-INTERACTION.md](./03-MOTION-AND-INTERACTION.md) 及 [tokens/design-tokens.json](./tokens/design-tokens.json)。

---

## 1. 建议工程与模块结构

单模块清晰分层（零臃肿第三方库，冷启动 `< 350ms`）：

```text
app/src/main/
├── java/com/boxring/timer/
│   ├── BoxRingApplication.kt             # 通知渠道注册、依赖初始化
│   ├── MainActivity.kt                   # Edge-to-Edge 沉浸透明栏、FLAG_KEEP_SCREEN_ON 绑定
│   ├── domain/
│   │   ├── model/
│   │   │   ├── BoutPhase.kt              # READY / PREP / WORK / FINAL / REST / COMPLETE
│   │   │   ├── RoundConfig.kt            # @Serializable 单回合配置
│   │   │   ├── TrainingPreset.kt         # 内置 5 套与自定义预设
│   │   │   └── AppSettings.kt            # 全部设置项与默认值
│   │   └── engine/
│   │       └── BoutTimerEngine.kt        # SystemClock.elapsedRealtime() 锚点引擎 + StateFlow
│   ├── service/
│   │   ├── BoutForegroundService.kt      # 前台保活服务 + 锁屏常驻实时通知 + 通知栏直控 Action
│   │   └── BoutNotificationBuilder.kt    # Chronometer 倒计时 + Android 16 Live Updates 适配
│   ├── audio/
│   │   ├── AcousticEngine.kt             # SoundPool 低延迟预加载 + 独立音量增益
│   │   └── SmartDuckingManager.kt        # AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK 短窗申请与强制释放
│   ├── haptics/
│   │   └── HapticsEngine.kt              # VibrationEffect.Composition Primitives（兼容 API 26–36）
│   ├── data/
│   │   └── LocalConfigRepository.kt      # Jetpack DataStore + kotlinx.serialization JSON
│   ├── ui/
│   │   ├── theme/
│   │   │   ├── RingTokens.kt             # 与 docs/tokens/design-tokens.json 1:1 映射
│   │   │   └── RingTypography.kt         # Red Hat Mono (tnum, zero) + Instrument Sans
│   │   ├── components/
│   │   │   ├── FrostedSurface.kt         # 磨砂卡片、内高光描边、双层软阴影、漆黑光泽按钮
│   │   │   ├── AmbientMistBackground.kt  # 4 态渐变光球 + animateFloatAsState 560ms Crossfade
│   │   │   ├── ShockwaveOverlay.kt       # Canvas 玻璃冲击波 + 卡片后坐力动画
│   │   │   └── DualActionPauseButton.kt  # 135ms 死区短按暂停 + 800ms 状态色描边/渐变长按结束
│   │   ├── stage/
│   │   │   ├── MainStageScreen.kt        # 一镜到底共享主舞台（Ready ↔ Active 单容器）
│   │   │   ├── TopBar.kt                 # Preset 胶囊 + 唯一设置按钮 ↔ 居中 R01/06 胶囊
│   │   │   ├── HeroTimerCard.kt          # 主计时卡、左上角阶段标签、静态等宽 MM:SS、斜纹进度条
│   │   │   └── ContractingBottomDock.kt  # 单一快入慢出弹簧向下收缩底栏（132dp → 70dp）
│   │   ├── wheel/
│   │   │   └── DecoupledWheelSheet.kt    # LazyColumn + rememberSnapFlingBehavior 解耦滚轮
│   │   ├── settings/
│   │   │   └── SettingsDrawer.kt         # 全屏设置抽屉（5 张卡片）
│   │   └── perround/
│   │       └── PerRoundPlanScreen.kt     # 单回合差异化编排（45ms 交错进场 + 拖拽排序）
├── res/
│   ├── raw/                              # bell.wav, buzzer.wav, clapper.wav, tick.wav
│   ├── font/                             # red_hat_mono_semibold.ttf
│   └── values*/strings.xml               # 8 套语言专业格斗词表（en, zh-rCN, zh-rTW, ja, es, fr, de, pt-rBR）
└── AndroidManifest.xml
```

---

## 2. 关键原生模块实现要点（Implementation Blueprint）

### 2.1 单调时钟引擎 & 抗 Doze 保活（`BoutTimerEngine` + `BoutForegroundService`）
- **绝对禁止**使用 `System.currentTimeMillis()`（易受网络校时跳变）或 `delay(1000)` 累加。
- 统一以 **`SystemClock.elapsedRealtime()`** 为单调基准：
  - 进入阶段时锚定：`phaseEndElapsedMs = SystemClock.elapsedRealtime() + durationMs`。
  - UI 前台渲染用 `withFrameNanos`（自动贴合 60/90/120Hz 刷新率）读取 `remainingMs = max(0L, phaseEndElapsedMs - SystemClock.elapsedRealtime())`。
  - 倒计时文案用 `ceil(remainingMs / 1000.0).toInt()` 格式化为 `MM:SS`，`TextStyle(fontFeatureSettings = "tnum, zero")`，**严禁做数字上下翻滚动画**。
- **后台与锁屏保活**：
  - 点击「开始回合」启动 `BoutForegroundService`（声明 `FOREGROUND_SERVICE_MEDIA_PLAYBACK` 或合规的 `SPECIAL_USE` 类型，配合精确短窗协程/闹钟回调触发阶段切换铜铃，不依赖长持有 WakeLock 耗电）。
  - 训练结束后立即 `stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()`。

### 2.2 一镜到底与底栏「单一快入慢出弹簧」收缩（`ContractingBottomDock`）
- 根舞台为单一 `Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(...))`：
  - `TopBar`（`44.dp`）
  - `HeroTimerCard`（`Modifier.weight(1f)`，随底栏下缩自动平滑伸长 `+76.dp`）
  - `ContractingBottomDock`：使用**同一套** `spring<Dp>(dampingRatio = 0.84f, stiffness = 360f)` 同步驱动：
    - `dockHeight`: `132.dp → 70.dp`
    - `stageBottomPadding`: `28.dp → 14.dp`
    - `activeDockOffsetY`: `-28.dp → 0.dp`
  - 视觉上严格为**单一快入慢出弹簧下沉动画**，无割裂二次晃动。
  - 左右按钮固定 `Modifier.size(width = 76.dp, height = 40.dp)`；中央 `DualActionPauseButton` 固定 `Modifier.weight(1f).height(58.dp)`，绝不缩小。

### 2.3 双功能中央暂停键（`DualActionPauseButton`）
- 使用 `Modifier.pointerInput(phase)` + `awaitEachGesture` + `awaitFirstDown()` 精确掌控按下到抬起的每一毫秒：
  - 按下启动协程计时，前 `135ms` 仅微缩 `0.96f`，若在 `135ms` 内松手则直接切换暂停/继续。
  - 超过 `135ms` 后切换内部图标为 Stop 方块，利用 `Canvas` 的 `PathMeasure` 沿全圆角胶囊描边绘制进度环（`0f → 1f`），同时底部填充左向右展开的渐变色；颜色严格读取当前 `BoutPhase` 的状态主题色（绿 `#34D399` / 琥珀 `#FBBF24` / 蓝 `#60A5FA` / 灰 `#CBD5E1`）。
  - 达到 `800ms` 总时长触发 `PRIMITIVE_THUD` 重震并调用 `engine.resetToHome()`。
  - 中途松手或手势取消时，用 `Animatable.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f))` 弹性归零，**绝不误触暂停**。

### 2.4 柔光磨砂兼容策略（API 26–36 流畅 120fps）
- Android 12+（API 31+）：底层氛围光雾层可直接用 `Modifier.blur(64.dp)` 或 `RenderEffect` 渲染，主卡片叠加半透明白底 + 1dp 内高光边框 + `drawBehind` 双层软阴影。
- Android 8–11（API 26–30）：底层光雾改用 `Brush.radialGradient` 预柔和径向渐变圆绘制（零 GPU 模糊开销，旧机型同样稳跑 60/120fps），视觉效果几乎无差异。

### 2.5 无损音乐混音与独立音量（`AcousticEngine` + `SmartDuckingManager`）
- 使用 `SoundPool`（`USAGE_MEDIA` 或按需配置的低延迟 `AudioAttributes`，`maxStreams = 4`）预加载 `res/raw/*.wav`；播放时直接传入 `leftVolume = alertVolume, rightVolume = alertVolume` 实现独立提示音音量。
- **Smart Ducking 铁律**：
  1. 正常倒计时期间 **绝不** 请求 `AudioFocus`。
  2. 触发铃声前（若 `ducking == true`），通过 `AudioManager.requestAudioFocus` 请求 `AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)`。
  3. 音效时长结束（单铃 `1200ms` / 双铃 `1450ms` / 三铃 `1700ms` / 拍板 `700ms`）后**必须**在 `finally`/定时回调中调用 `abandonAudioFocusRequest(focusRequest)`，立即归还 Spotify / YouTube Music / 网易云音乐原音量。

### 2.6 锁屏实时通知与 Android 16 Live Updates
- 使用 `NotificationCompat.Builder`：
  - `setUsesChronometer(true)` + `setChronometerCountDown(true)` + `setWhen(System.currentTimeMillis() + remainingMs)`，让系统锁屏与状态栏零耗电原生倒计时。
  - `setOngoing(true)` + `setVisibility(VISIBILITY_PUBLIC)`（锁屏直接可见当前回合与倒计时）。
  - 挂载 `PendingIntent` 快捷按钮：**暂停 / 继续**、**跳过**。
  - Android 16（API 36）同步开启 `setRequestPromotedOngoing(true)` 适配系统级 **Live Updates** 状态栏胶囊。

---

## 3. Google Play 全球上架前必查清单

- [ ] **权限最小化**：仅声明 `FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS`（Android 13+ 首次开练前温和引导授权，拒绝也不阻塞 App 内正常计时）、`VIBRATE`。
- [ ] **Data Safety 声明**：100% 离线零收集，Google Play Data Safety 填报 **No data collected / No data shared**。
- [ ] **封闭测试要求（个人开发者账号）**：提前组织 ≥ 12 名测试者连续 opt-in 测试满 14 天，再申请 Production 全球发布。
- [ ] **真机回归矩阵**：Pixel / Samsung（One UI 锁屏通知与电池优化豁免引导）/ 小米或一加（验证 120Hz 流畅度与 Spotify Ducking 100% 恢复）。
