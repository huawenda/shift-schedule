# 架构说明

> 适用范围：`android/`（单模块 Android 应用，包名 `com.huawenda.shift`）。
> 业务规则见 [domain-rules.md](domain-rules.md)，存储格式见 [data-and-backup.md](data-and-backup.md)，UI 见 [ui-guide.md](ui-guide.md)。

## 1. 总览

- Kotlin + Jetpack Compose 单 Activity 应用；离线、无账号、无网络权限、无第三方后端。
- 数据只存在本机（DataStore Preferences 单键 JSON）；导入导出走系统文件选择器（SAF）。
- 单一 Gradle 模块 `app`，按包分层：`domain`（纯 Kotlin 规则）→ `data`（仓库与 IO）→ `ui`（界面与 ViewModel），入口为 `MainActivity` / `ShiftApplication`。

```
┌──────────────────────────── ui ─────────────────────────────┐
│ MainActivity（三 Tab 壳）                                    │
│ overview/ · matrix/ · settings/ · wizard/ · components/     │
│ ui/theme/（AppTheme、AppColors、AppDimens、AppTypography…）   │
│ AppViewModel（构造注入 RosterRepository + ThemeStore）        │
└───────────────┬─────────────────────────────┬───────────────┘
    读 StateFlow / 调方法               纯函数命令与查询
┌───────────────▼──────────── domain ─────────▼───────────────┐
│ model/ · pattern/ · period/ · rules/ · shift/ · stats/       │
│ roster/（Commands / Queries / Normalizer / Self）            │
│ backup/BackupCodec · importer/MemberImport · calendar/       │
│ （零 android.* / androidx.* 依赖，可 JVM 单测）                │
└────────────────────────────▲────────────────────────────────┘
                         调用/编解码
┌────────────────────────────┴──────────── data ──────────────┐
│ RosterRepository（Mutex 串行，唯一写入点）                     │
│ local/DataStoreRosterStore · LocalRosterCodec · ThemeStore  │
│ io/FileIo（SAF）· importing/（XlsxReader / CsvParser /        │
│ MemberSheetReader）                                          │
└──────────────────────────────────────────────────────────────┘
```

**依赖方向硬规则**：`domain` 不依赖 android / androidx；`data` 依赖 `domain`、不依赖 `ui`；`ui` 依赖 `domain` 与 `data` 的仓库/存储，不直接碰 DataStore 或文件。

## 2. 目录与职责

| 路径（`android/app/src/main/java/com/huawenda/shift/` 下） | 职责 |
|---|---|
| `MainActivity.kt`、`ShiftApplication.kt` | 入口；Application 里创建唯一的 `RosterRepository` 与 `ThemeStore` |
| `domain/model/` | `Roster / Member / MemberGroup / DayOverride / Profile / SalaryInput / Todo / ShiftType` 与 `memberNameKey`、`orderByGroup`、ID 生成 |
| `domain/pattern/` | 20 条内置班序（4A–4X）、24 天循环锚点、自建班序校验与归一化 |
| `domain/period/` | 结算月（上月 20 日～本月 19 日）、翻月、日历网格 |
| `domain/rules/`、`domain/shift/` | 加班/法定/事假规则、当前/下一班时间窗 |
| `domain/stats/` | 月度统计、六格天数、加班分桶、薪资与夜班津贴 |
| `domain/roster/` | `Commands`（纯函数事务）、`Queries`、`RosterNormalizer`（读回归一化）、`SelfCommands`（本人与向导） |
| `domain/backup/BackupCodec.kt` | 备份 v5 编解码与只读校验 |
| `domain/importer/MemberImport.kt` | 成员表格解析规则、重名/上限/班序/分组合并与文案 |
| `domain/calendar/` | 农历/节气/节日（`LunarMeta` + 生成表 `LunarData`） |
| `data/RosterRepository.kt` | 唯一写入点：`load / update / replaceAll`，Mutex 串行，先落盘再推状态 |
| `data/local/` | `RosterStore` 接口 + `DataStoreRosterStore`、`LocalRosterCodec`、`ThemeStore` 接口 + `DataStoreThemeStore` |
| `data/io/FileIo.kt` | SAF 读写文本/字节、取文件名 |
| `data/importing/` | 自写的 xlsx（zip + XML）与 csv 解析，统一转成二维表再交给 `MemberImportRules` |
| `ui/AppViewModel.kt` | 唯一与仓库交互的 ViewModel：状态（roster/loaded/themeMode/startupCorrupt/messages）+ 写操作包装 |
| `ui/theme/` | 颜色/字阶/尺寸/形状/动效/主题/外观枚举 `ThemeMode` |
| `ui/components/` | 通用组件：`AppBars`、`AppControls`、`AppSurfaces`、`BottomBar`、`GroupTabs`、`TextFieldCore` |
| `ui/overview|matrix|settings|wizard/` | 四个页面区域（细节见 [ui-guide.md](ui-guide.md)） |

## 3. 启动与生命周期

1. `ShiftApplication.onCreate` 创建 `RosterRepository(DataStoreRosterStore)` 与 `DataStoreThemeStore`。
2. `MainActivity` 用 `viewModel(factory = AppViewModel.factory(application))` 取 `AppViewModel`；`AppViewModel.init` 并发做两件事：
   - 读 `ThemeStore`（含旧 SharedPreferences 迁移）→ `themeMode`；
   - `repository.load()` → 解码 + 归一化 → `roster`、`loaded = true`、`startupCorrupt`，随后订阅仓库 `StateFlow` 同步到 UI 状态。
3. 界面分支（`MainActivity`）：
   - `!loaded` → 居中进度圈；
   - `roster.members.isEmpty()` → `WizardScreen`（单步登录页：姓名 / 班序 / 岗位）；
   - 否则 `AppRoot`：三个 Tab `Matrix / Overview / Settings`，默认 `Overview`；`tab` 与当前月份（`YYYY-MM` 字符串）用 `rememberSaveable` 保存，Activity 重建不丢。
4. 若 `startupCorrupt` 为真，在任意界面之上弹「本地数据读取失败」对话框（见 §4.3）。

## 4. 数据流与写入链路

### 4.1 读取

`RosterRepository.load()` 读 `RosterStore.read()` → `LocalRosterCodec.decodeResult` → `RosterNormalizer.normalizeRoster`。读回必归一化：无效成员/悬空引用/重名会被清理，规则见 [data-and-backup.md](data-and-backup.md) §2。

### 4.2 写入

```
UI 事件 → AppViewModel.commit { RosterCommands.xxx(cur, ...) }
        → RosterRepository.update（Mutex 串行）
        → next = transform(current)；next === current 直接返回不写盘
        → LocalRosterCodec.encode(next) → RosterStore.write（DataStore）
        → 成功后才 _roster.value = next
```

- 所有业务校验在 domain 命令里完成（`RosterCommands` / `SelfCommands`），返回错误文案；UI 只负责收集输入与展示。
- 写盘异常包装为 `RosterWriteException`；`AppViewModel.launchWrite` 捕获后内存态保持不变，并通过 `messages`（`SharedFlow`）发出提示，`MainActivity` 收集后用 Toast 展示。
- 特殊入口：`applySelf`（改本人）、`completeWizard`（首开）、`replaceRoster`（导入备份 / 清空）走 `repository.replaceAll`；`completeWizard` 失败时把写盘失败文案作为表单错误返回。

### 4.3 损坏与容错

- 解码失败（非法 JSON / 根不是对象）→ `LocalRosterCodec.decodeResult` 返回 `corrupted = true`；`load()` 把原文另存到 `roster_json_corrupt`，界面以空花名册启动并弹提示框（原文不会被后续写入覆盖）。
- 主题写入失败（`ThemeStore.write` 抛错）静默忽略（非关键数据）。

### 4.4 导入 / 导出

| 流程 | 路径 |
|---|---|
| 导出备份 | 设置 → 个人资料 → `BackupCodec.backupText(roster)` → SAF `CreateDocument` → `FileIo.writeText` |
| 导入备份 | SAF `OpenDocument` → `FileIo.readText` → `BackupCodec.parseBackup`（只认 v5）→ 预览成员/记录数 → 确认 → `vm.replaceRoster` |
| 导入成员（Excel/CSV） | SAF `OpenDocument` → `MemberSheetReader.read`（xlsx/csv → 二维表 → `MemberImportRules.parseSheetRows`）→ `MemberImportRules.mergeImportedMembers`（预览）→ 确认 → `vm.commit { MemberImportRules.applyImport(it, preview) }` |

### 4.5 主题

- 外观模式为 `ui/theme/ThemeMode`（SYSTEM / LIGHT / DARK）；存 DataStore `shift_settings` 的 `theme_mode` 键；首次启动若该键为空会从旧 `SharedPreferences("shift_prefs")` 迁移并删除旧键。
- `MainActivity` 按 `ThemeMode` 计算 `darkTheme` 交给 `AppTheme(darkTheme)`；主题切换按钮在顶栏，设置页「外观」有三态分段控件。

## 5. 界面壳

- 单 Activity，无 Navigation 库：`MainActivity` 自管三 Tab 状态与共享的 `monthKey`（所有一级页同步翻月）。
- 顶栏统一由 `AppTopBar`（概览 / 矩阵 / 设置）提供月份胶囊与主题切换；页面内容组件见 [ui-guide.md](ui-guide.md)。
- 底部导航 `AppBottomBar`（悬浮胶囊，三项，选中块滑动指示）；概览与设置内容穿过悬浮底栏直达屏幕底部（胶囊不透明，自胶囊顶部略上方到屏幕下沿用 `BottomBarBottomFade` 线性渐隐）；矩阵页裁剪在底栏之上。
- 设置页两个分段页签：人员配置（`PersonnelTab`）与个人资料（ProfileTab）。

## 6. 依赖与版本（`android/gradle/libs.versions.toml`）

| 依赖 | 版本 | 用途 |
|---|---|---|
| AGP / Kotlin | 8.13.2 / 2.2.21 | 构建与 Kotlin 2.2 |
| Compose BOM | 2025.12.01 | Compose UI + Material3（仅作基座） |
| lifecycle（runtime-compose、viewmodel-compose） | 2.9.4 | ViewModel 与状态收集 |
| activity-compose | 1.11.0 | `ComponentActivity` / `setContent` |
| datastore-preferences | 1.1.7 | 本地持久化（唯一存储） |
| kotlinx-serialization-json | 1.9.0 | 手动构建/解析 `JsonObject`（未用 `@Serializable`） |
| kotlinx-coroutines | 1.10.2 | 协程与测试 |
| sh.calvin.reorderable | 3.1.0 | 成员排序弹层的拖拽 |
| junit 4 / coroutines-test | 4.13.2 / 1.10.2 | JVM 单测 |

SDK：`minSdk 26`、`compileSdk / targetSdk 36`、Java 17。完整构建/签名/CI 见 [build-and-release.md](build-and-release.md)。

## 7. 平台与权限

- `AndroidManifest` 不申请任何权限（无 `INTERNET`、无存储读写、无通知）。
- 备份与导入仅用 SAF 临时 URI 授权。
- 隐私：`allowBackup="false"`、`fullBackupContent="@xml/backup_rules"`、`dataExtractionRules="@xml/data_extraction_rules"`——云备份与设备迁移均排除全部应用数据。
- `enableEdgeToEdge()`；状态栏由 `AppTopBar` 延伸背景；底部用 `navigationBarsPadding` / `floatingBottomBarInset` 避让。

## 8. 设计取舍

重要决策及原因记录在 [decisions.md](decisions.md)；2026-12-21 之前的架构问题与整改见 [architecture-audit.md](architecture-audit.md)。
