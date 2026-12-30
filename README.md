# Box Ring (Android)

> 极简、免费、无广告、100% 原生 **Android (Jetpack Compose)** 专业拳击与格斗回合计时器。  
> Minimalist, free, ad-free, 100% native Android (Jetpack Compose) Boxing & Combat Sports Round Timer.

![Ready Home](./docs/design-reference/screens/01-ready-home.png)

## 产品定位与核心原则
- **0 门槛开练**：零登录、零广告、零订阅墙、100% 本地离线运行（Google Play Data Safety `No data collected`）。
- **审美观与 UE 降维打击**：柔光磨砂（Tactile Frosted Soft-UI）× 漆黑光泽主按钮 × 120Hz 物理弹簧动效 × `VibrationEffect.Composition` 线性马达触感编排。
- **拳馆级声学引擎**：预加载本地无损拳台铜铃 / 电子蜂鸣 / 10 秒木棒拍板 + **独立提示音音量** + **Smart Ducking 智能压低并强制恢复**（绝不暂停或卡死用户的 Spotify / YouTube Music / 网易云音乐）。
- **系统级锁屏保活**：`SystemClock.elapsedRealtime()` 单调时钟零漂移计时 + **Foreground Service** + 锁屏常驻原生 Chronometer 实时通知（含 **Android 16 Live Updates** 适配）。
- **全球 8 语言原生格斗词表**：English, 简体中文, 繁體中文, 日本語, Español, Français, Deutsch, Português (BR)。

## 构建、测试与安装（Build, Test & Install）

### 环境要求
- **JDK**: 17 或 21（推荐 OpenJDK 21）
- **Android SDK**: `compileSdk 36` / `targetSdk 36` / `minSdk 26` / `build-tools 35.0.0`
- **Gradle Wrapper**: 已内置 Gradle `8.11.1`（`./gradlew`）

### 常用命令

```bash
# 1. 运行全部 JVM 单元测试（覆盖 6 态状态机与所有边界条件）
./gradlew testDebugUnitTest

# 2. 编译 Debug APK
./gradlew assembleDebug
# 产物路径：app/build/outputs/apk/debug/app-debug.apk

# 3. 通过 ADB 安装到已连接的真机或模拟器
./gradlew installDebug
# 或直接安装产物：
adb install -r app/build/outputs/apk/debug/app-debug.apk

# 4. 编译混淆压缩后的 Release APK（需配置签名）
./gradlew assembleRelease
```

## 工程结构（Architecture Overview）

```text
app/src/main/java/com/boxring/timer/
├── BoxRingApplication.kt             # 全局引擎、声学、触感、DataStore 与事件总线接线
├── MainActivity.kt                   # Edge-to-Edge 沉浸栏 + FLAG_KEEP_SCREEN_ON 生命周期管理
├── domain/
│   ├── model/                        # BoutPhase, RoundConfig, TrainingPreset (5套预设), AppSettings
│   └── engine/                       # MonotonicClock, BoutTimerEngine (StateFlow 零漂移状态机)
├── service/                          # BoutForegroundService (mediaPlayback), BoutNotificationBuilder (Android 16 Live Updates)
├── audio/                            # AcousticEngine (SoundPool), SmartDuckingManager (短窗焦点申请与强制释放)
├── haptics/                          # HapticsEngine (API 30+ Primitives + API 26–29 降级波形)
├── data/                             # LocalConfigRepository (DataStore + kotlinx.serialization)
└── ui/
    ├── theme/                        # RingTokens (design-tokens.json 1:1), RingTypography (Red Hat Mono tnum/zero)
    ├── components/                   # FrostedSurface, AmbientMistBackground, ShockwaveOverlay, DualActionPauseButton
    ├── stage/                        # MainStageScreen, TopBar, HeroTimerCard, ContractingBottomDock
    ├── wheel/                        # DecoupledWheelSheet (单维解耦吸附滚轮)
    ├── settings/                     # SettingsDrawer (5 卡设置抽屉)
    └── perround/                     # PerRoundPlanScreen (45ms 交错进场单回合编排)
```

## 完整研发文档导航（Build-Ready Specs）

| 文档 | 内容说明 |
| :--- | :--- |
| [docs/01-PRD.md](./docs/01-PRD.md) | **v1.0 产品需求文档**：产品红线、7 屏信息架构、6 态回合状态机、边界条件、5 套默认预设、单回合编排、8 语言格斗术语表与 QA 验收清单 |
| [docs/02-DESIGN-SYSTEM.md](./docs/02-DESIGN-SYSTEM.md) | **视觉设计规范**：1:1 Stitch 柔光磨砂色板、五态情绪光雾、漆黑光泽按钮参数、字体/圆角/阴影规范及 7 屏布局终版校准 |
| [docs/03-MOTION-AND-INTERACTION.md](./docs/03-MOTION-AND-INTERACTION.md) | **UE 动效、手势与声学触感规范**：7 大核心动效参数、底栏单一快入慢出弹簧收缩、双功能暂停键（135ms 死区 + 800ms 状态色充能）、Smart Ducking 状态机与 Haptics 映射 |
| [docs/04-ARCHITECTURE-ANDROID.md](./docs/04-ARCHITECTURE-ANDROID.md) | **Android 原生实现架构蓝图**：Jetpack Compose 模块目录、单调时钟防 Doze 保活、`SoundPool` + `AudioFocus` 混音、锁屏实时通知与 Google Play 上架检查清单 |
| [docs/tokens/design-tokens.json](./docs/tokens/design-tokens.json) | **共享设计 & 动效 Tokens（JSON）**：双端统一颜色、尺寸、弹簧物理参数、选项刻度与内置预设数据 |
| [docs/design-reference/motion-lab.html](./docs/design-reference/motion-lab.html) | **1:1 交互动效实验室**：在本地浏览器直接打开，支持 `0.5× / 0.25×` 慢放逐帧对照全部动效与手感 |
| [docs/design-reference/screens/](./docs/design-reference/screens/) | **Stitch 7 屏视觉基准图**：7 个核心画面的高清参考截图 |

## 关联仓库
- **iOS 原生版（SwiftUI）**：https://github.com/yuqi-builder/box-ring-ios

## 当前进度
- [x] 全球竞品调研与核心痛点梳理
- [x] 7 屏柔光磨砂视觉定稿与可交互 UE 动效实验室定版
- [x] 产品、设计、动效与 Android 原生架构规范归档
- [x] Android Jetpack Compose v1.0 原生工程落地（完整 7 屏 + 单调时钟引擎 + 声学 Smart Ducking + Haptics + 前台锁屏通知 + 8 语言 + 单元测试 & CI）
- [ ] 真机 120Hz 回归验收与 Google Play 封闭测试发布
