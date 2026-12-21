# 「昼夜 · 个人倒班记录本」Android 原生重构方案

> 目标：用 **Kotlin + Jetpack Compose** 重写现有 Web / 桌面（Tauri）与 uni-app 小程序两套前端，保持业务口径、数据模型与备份格式完全一致，产出可离线运行的原生 Android 应用。
> 关联文档：`README.md`（业务真相）、`docs/originos-design-system.md`（可复用 OriginOS 风格设计系统）、`docs/android-ui-design.md`（本项目界面方案）。
> 本文只做技术方案与实施拆分，不含逐行代码。

---

## 1. 目标与非目标

### 1.1 目标

| 项 | 说明 |
|---|---|
| 功能对齐 | 覆盖 Web 端全部个人记录本功能：月度概览、全员矩阵、设置（人员 / 个人资料）、首开向导、导入导出、待办、Excel 成员导入 |
| 口径一致 | 结算月 20 日–19 日、24 天班序循环、六种班次、加班 0.5h 步长、法定 / 事假 4h·8h、薪资分桶、夜班津贴 15 元/夜 —— 与 `src/data/` 逐条一致 |
| 数据互通 | 备份格式保持 **v5**，Android 导出的 JSON 可被 Web/小程序导入，反之亦然；**只认 v5** |
| 离线优先 | 无账号、无网络、无遥测；不申请网络权限与宽泛存储权限 |
| 视觉原生 | 按 `docs/originos-design-system.md` 落地 OriginOS 风格主题与组件，深浅双主题 |
| 可回归 | 现有 271 条 vitest 规则尽量 1:1 移植为 JVM 单测，关键流程有仪器 / UI 测试 |

### 1.2 非目标（本期明确不做）

- 云同步、多设备、多账套、登录。
- 与 Web/桌面实时互通数据（只通过备份文件搬运）。
- 桌面壳的托盘 / 单实例 / 关闭到托盘 / 原生标题栏主题等 Tauri 专属能力。
- 平板 / 折叠屏深度适配（先保证手机竖屏；`WindowWidthSizeClass` 留好扩展位）。
- 新增业务：年假调休等其它假别、改周期长度、改班次种类、全员加班排名。

---

## 2. 现状盘点

### 2.1 两条产物线

| 产物线 | 位置 | 技术栈 | 重构后的角色 |
|---|---|---|---|
| Web / 桌面 | `src/`、`desktop/`、`public/` | React 19 + Vite 5 + TS + Tailwind v4 + Tauri v2 | 业务规则与测试的**移植来源**；继续保留 |
| 微信小程序 | `miniapp-uni/` | uni-app（Vue 3） | 保留；与 Android 共用口径但代码不共享 |

> 仓库没有 `packages/core` 共享包，Web 与小程序各自维护一份 `data/`，说明规则移植只能以 **Web 端 `src/data/` + 其 271 条测试** 为蓝本，并把关键用例作为验收标准。

### 2.2 可直接移植的纯规则（`src/data/`）

| 源文件 / 目录 | 职责 | 对应 Android 目标 |
|---|---|---|
| `shifts.ts` | 6 种班次：类型、单字、色调、时段、是否计出勤 | `domain/model/Shift.kt` |
| `patterns.ts` | 内置 20 条班序 4A–4X、24 天循环、锚点 2026-06-07、解析器 | `domain/pattern/` |
| `customPatterns`（在 patterns / roster 中）| 自建班序最多 10 条、改名改序列删除 | `domain/pattern/CustomPattern.kt` |
| `period.ts` | 结算月 20–19 日、30/31 天、无限翻月、月历网格补齐 `buildCalendarGrid()` | `domain/period/Period.kt`、`CalendarGrid.kt` |
| `overtime.ts` | 可记加班的 4 种班次、0.5 步长向下取整、上限 24、预设档位（2/3/3.5 与 10/11/11.5） | `domain/overtime/Overtime.kt` |
| `leave.ts` | 事假半天 4h / 一天 8h、只对事假生效、扣款 = 时薪 × 小时 | `domain/leave/Leave.kt` |
| `stats.ts` | 六格天数（互斥）、三类加班分桶 1.5/2/3、夜班津贴 15×夜班天数、薪资应发实发、每日明细 | `domain/stats/Stats.kt` |
| `profile.ts` | 薪资四项（`string` 防浮点）、金额清洗、解析 | `domain/model/Salary.kt` |
| `backup.ts` | 备份 v5 结构、严格版本校验、旧格式明确拒绝 | `data/backup/BackupCodec.kt` |
| `dateUtils.ts` | 日期键 `yyyy-MM-dd`、加减天、模运算 | `domain/date/LocalDateKey.kt`（用 `java.time.LocalDate` 替代手写） |
| `calendarMeta.ts` | 农历与节日角标（现用 `lunar-javascript`） | `domain/calendar/LunarMeta.kt`（平台 `ChineseCalendar` 或纯 Kotlin 历法库，见 §6.4） |
| `todos.ts` | 待办归一化、排序、按日期分组、便笺 6 色分配 | `domain/todo/Todo.kt` |
| `memberImport.ts` | Excel/CSV 成员导入解析与校验 | `domain/import/MemberImport.kt`（解析器在 data 层，见 §6.3） |
| `roster/model.ts` | `Roster / Member / Override / Profile / Group / CustomPattern` | `domain/model/Roster.kt` |
| `roster/normalize.ts` | 校验与归一化（导入、旧数据收敛、未知班序保护） | `domain/roster/RosterNormalizer.kt` |
| `roster/queries.ts` | 有效班次、班序缓存、显示名、统计查询 | `domain/roster/RosterQueries.kt` |
| `roster/commands.ts` | 改班 / 成员 / 班序 / 待办四类命令 | `domain/roster/RosterCommands.kt` |
| `roster/self.ts` | 本人身份与薪资、换人清空本人记录、保留同事记录 | `domain/roster/SelfCommands.kt` |

### 2.3 现有测试（271 例，14 文件）→ Android 测试

| 源测试 | 用例数 | Android 对应 |
|---|---|---|
| `period.test.ts` | 13 | `PeriodTest` |
| `patterns.test.ts` / `customPatterns.test.ts` | 8 / 23 | `PatternTest` / `CustomPatternTest` |
| `overtime.test.ts` | 15 | `OvertimeTest` |
| `roster.test.ts` | 55 | `RosterTest`（拆分命令 / 归一化多个类） |
| `backup.test.ts` | 21 | `BackupCodecTest` |
| `self.test.ts` | 30 | `SelfCommandsTest` |
| `stats.test.ts` | 41 | `StatsTest` |
| `leave.test.ts` | 7 | `LeaveTest` |
| `todos.test.ts` | 18 | `TodoTest` |
| `memberImport.test.ts` | 19 | `MemberImportTest` |
| `backupDir.test.ts` | 8 | **不移植**（Tauri 专属） |
| `useCurrentShift.test.ts` / `useWorkdayKey.test.ts` | 8 / 5 | `CurrentShiftTest` / `WorkdayKeyTest`（逻辑下沉到 domain） |

首批必须写死断言的规则（README 点名）：
「班次与模板相同但记了加班」的记录**不能**被删；休息/事假上的加班必须被拒绝；旧格式备份必须明确拒绝；引用自建班序的成员归一化时不能丢；改本人身份必须清空本人考勤与薪资且不动同事记录；加班费 1.5/2/3 分桶且与每日明细逐项相加一致；事假半天/一天各折 4h/8h 且各扣各的钱。

---

## 3. 整体架构

### 3.1 分层

```
┌──────────────────────────── ui (Compose) ────────────────────────────┐
│ screens/*  +  components/*  +  theme/*                               │
│ ViewModel（StateFlow<UiState>，单向数据流：Intent → State）             │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ 调用命令 / 订阅 Flow
┌───────────────────────────────▼──── domain (纯 Kotlin, 无 Android) ───┐
│ model · pattern · period · overtime · leave · stats · todo · backup   │
│ roster（normalize / queries / commands / self）· import               │
└───────────────────────────────┬──────────────────────────────────────┘
                                │ Repository 接口
┌───────────────────────────────▼──────────── data ─────────────────────┐
│ RosterRepository（实现） · LocalRosterDataSource（DataStore）           │
│ BackupFileDataSource（SAF） · SpreadsheetParser（xlsx/csv）            │
└───────────────────────────────────────────────────────────────────────┘
```

- **单向数据流**：`RosterRepository` 暴露 `StateFlow<Roster>`；每个页面一个 `ViewModel`，动作以方法调用命令层，返回新 `Roster` 由仓库落盘并推送；UI 只读 State。
- **状态与事件**：一次操作 = 纯函数 `(Roster, Command) -> CommandResult<Roster>`（与原 `commands.ts` 同构），无副作用 → 单测不需要 Android 环境。
- **模块划分**：先做单 `app` 模块 + 强分包（`ui/`、`domain/`、`data/`）；后续如需拆 `:core:domain`、`:core:data`、`:core:ui`，包边界已天然对应，拆起来无痛。

### 3.2 技术选型

| 领域 | 选型 | 理由 |
|---|---|---|
| 语言 / UI | Kotlin 2.1+，Compose BOM（Material3 仅作基座，视觉全走自有 Token） | 与 OriginOS 风格组件配合 |
| 构建 | AGP 8.x / Gradle KTS + version catalog | 标准 |
| 导航 | Navigation Compose（type-safe routes） | 单 Activity，3 个一级页 + 二级页 |
| 状态 | ViewModel + StateFlow | 官方推荐，易测 |
| DI | Hilt（或手写 `AppContainer` 若想零注解处理） | 仓库只有一个，Hilt 足够；倾向 Hilt |
| 本地持久化 | **DataStore（Preferences）+ 整份 Roster JSON 单键存储** | 与现有 `localStorage 单写入点` 模型 1:1，事务简单、备份直接、避免 Room 迁移负担；上限 200 人量级足够 |
| 序列化 | kotlinx.serialization | 备份 v5 JSON、Roster 持久化共用 |
| 异步 | Coroutines + Flow | 标准 |
| 日期 | `java.time`（minSdk ≥ 26 原生可用） | 不再手写日期工具 |
| 农历 | 优先纯 Kotlin / Java 库或 `android.icu.util.ChineseCalendar` | 见 §6.4 |
| 表格解析 | xlsx：`fastexcel-reader`（轻量）；csv：手写解析；`.xls`（BIFF）默认不支持，见待决项 | 避免 Apache POI 在 Android 上体积与方法数爆炸 |
| 测试 | JUnit4/5 + kotlinx-coroutines-test；Compose UI Test；真机手工验收 | 与现有测试一一对应 |

---

## 4. 数据与持久化

### 4.1 模型（domain，字段名与备份 v5 对齐）

```kotlin
@Serializable data class Roster(
    val members: List<Member> = emptyList(),
    val groups: List<Group> = emptyList(),
    val overrides: List<Override> = emptyList(),
    val patterns: List<CustomPattern> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val profile: Profile? = null,
    val updatedAt: String? = null,
)
@Serializable data class Member(val id: String, val name: String, val patternId: String, val groupId: String? = null, val position: String? = null)
@Serializable data class Group(val id: String, val name: String)
@Serializable data class Override(val memberId: String, val date: String, val shift: Shift?, val overtimeHours: Double? = null, val isLegal: Boolean? = null, val leaveHours: Double? = null)
@Serializable data class CustomPattern(val id: String, val name: String, val shifts: List<Shift>) // 24 项，仅 白/夜/休
@Serializable data class Todo(val id: String, val date: String, val text: String, val tone: Int? = null, val done: Boolean = false, val createdAt: Long? = null)
@Serializable data class Profile(val memberId: String, val salary: Salary)
@Serializable data class Salary(val baseSalary: String, val performanceAllowance: String, val positionAllowance: String, val socialFund: String)
```

要点：
- `Salary` 四项保持 `String`，金额计算用 `BigDecimal`，**禁止 Double**。
- `overtimeHours` 用 Double 存储但入口已按 0.5 归一化；参与金额计算转 `BigDecimal`。
- 可选字段缺省 `null`，序列化时与 Web 端输出兼容（`encodeDefaults = false`、`explicitNulls = false` 需实测比对导出 JSON）。
- 备份外层：`{ app: "shift-schedule-local", version: 5, exportedAt, roster }`；解析时非 5 直接报错；老结构（顶层数组 / `dayRecords`）报「旧版本备份文件」。

### 4.2 本地存储

- Single source of truth：`DataStore<Preferences>` 键 `roster_json` → 整份 `Roster` JSON 字符串，对应 Web 端 `shift-schedule:local:roster:v2` 的单一写入点。
- 启动流：`dataStore.data.map { decode + normalize }`；写入：`repository.update { commands.xxx(...) }`（`Mutex` 串行化，防并发写覆盖）。
- **读回必走归一化**（`RosterNormalizer`）：缺字段补默认、未知班序保护、profile 指向不存在成员时置空而不是崩溃，与 Web 一致。
- 持久化失败（极端磁盘错误）→ 内存态兜底 + Snackbar 提示导出备份（对应 Web localStorage 不可用的降级）。
- 不做数据迁移：这是新应用、无历史 Android 数据；Web 用户通过导出 v5 → Android 导入。

### 4.3 备份导入导出

| 能力 | Android 实现 |
|---|---|
| 导出 | `rememberLauncherForActivityResult(CreateDocument("application/json"))` → 写 `shift-schedule-backup-YYYYMMDD.json`；成功后 Snackbar 给出路径 / 文件名 |
| 导入 | `OpenDocument` 选文件 → 读文本 → `BackupCodec.decode` → 校验版本 → 归一化 → 覆盖仓库 → 结果提示（成员数 / 跳过项 / 错误原因） |
| 导入前保护 | 若当前已有数据，先弹确认框说明「将覆盖现有全部数据」；建议先自动生成一份本地快照（`lastBackupBeforeImport`）可选 |
| 权限 | 仅 SAF 临时 URI 授权，不申请 `READ/WRITE_EXTERNAL_STORAGE` |

### 4.4 Excel / CSV 成员导入

- `OpenDocument` 接受 `.xlsx / .csv`（`.xls` 见待决项），类型过滤 `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`、`text/csv`、`text/comma-separated-values`。
- 解析后交给 `domain/import/MemberImport.parse`（纯 Kotlin，接收 `List<List<String>>` 表格行），完全复用现有规则：表头 `姓名/分组/班序/岗位` 可乱序、无表头按前三列、重名跳过（含本人与文件内）、班序代号或自定义名匹配、分组不区分大小写匹配或新建、分组 tab 下导入时空分组归当前组、认不出的班序回退默认并报数。
- 解析器（data 层）负责把 xlsx/csv 变成 `List<List<String>>`，规则全在 domain → 便于单测。

---

## 5. 业务口径检查清单（移植时逐条对拍）

- 结算月：上月 20 日 ~ 本月 19 日；9/20–10/19 为 30 天；可无限前后翻；`#/YYYY-MM/overview` 非当前月才带月份前缀（Android 用 ViewModel 状态，不用 hash）。
- 班序：20 条内置只读 4A–4X；24 天循环，锚点 2026-06-07；自建最多 10 条，只能含 白/夜/休；改自建班序全量生效；删除自建班序连带删成员与改班记录（需输入名称确认）；本人所在班序不可删。
- 覆盖层：键 `(memberId, date)`；删除条件三元判断 `shift == 模板 && overtime == 0/无 && !isLegal`；恢复默认 = 删整条（含加班/法定/事假）；键用 memberId 不用姓名。
- 加班：仅 白/夜/白特/夜特；0.5 步长向下取整；上限 24；预设档 2/3/3.5（普通）与 10/11/11.5（特勤或法定）；改为休息/事假时清空加班与法定并提前提示。
- 法定 / 事假：法定仅挂在可加班班次；事假 4h/8h，不记加班与法定；事假扣款 = 时薪 × 请假小时。
- 统计：六格互斥（法定优先扣出原班次）；加班分布五根（有法定才出现法定柱）；加班费 1.5/2/3；夜班津贴 15 × 所有夜间出勤（含夜特、法定夜班，与六格口径不同）；每日明细只列有加班的日子；未填基本工资时给入口。
- 本人：`profile.memberId` 指向成员；成员表中本人行只读；改本人姓名或班序 = 换人 → 清空本人考勤与薪资（先确认并报条数），同事记录一条不动；`profile == null` 时日历显示引导而不是可切换。
- 待办：挂 `Roster` 顶层不带 memberId；换本人不清待办；6 色便笺随机避开上一条并持久化；旧备份无 `tone` 时按 id 稳定散列分配。
- 分组：最多 20 个；删组只解绑不删人；成员最多一个组。
- 成员：上限 200；同班序可多人；排序按分组顺序 + 组内顺序。
- 首开向导：仅成员为 0 时出现：本人 → 同事（可跳过）→ 确认。

---

## 6. 平台能力映射（Web / Tauri → Android）

| 现有实现 | Android 对应 | 备注 |
|---|---|---|
| `localStorage` / `rosterStore` | DataStore 单键 JSON | §4.2 |
| `download.ts` 浏览器下载 | SAF `CreateDocument` | 无存储权限 |
| `backupDir.ts` / 桌面备份目录 | SAF `OpenDocument` / `CreateDocument` + 可选记住上次目录（`takePersistableUriPermission`） | 首版可不记住，简化 |
| `theme.ts` 三态（跟随系统 / 浅色 / 深色） | `AppCompatDelegate.setDefaultNightMode` + DataStore 偏好；Compose 主题读 `isSystemInDarkTheme()` / 本地开关 | 与 OriginOS 规范一致：默认跟随系统 |
| Tauri 窗口偏好 / 标题栏主题 / 托盘 / 单实例 | **不移植** | Android 无对应概念；应用退后台由系统管理 |
| `useRoster` 自动落盘 | Repository `update` 内落盘 | 写入即持久化，无需防抖（也可合并 200ms） |
| `useMonthNavigation` | `PeriodViewModel` / 共享 `MonthState` | 状态可放 `SavedStateHandle` |
| `useToasts` → sonner | 自建 SnackbarHost | 2.6–8s，可手动关 |
| `lunar-javascript` | `java.time` + 农历算法：优先评估「纯 Kotlin 农历库 / `android.icu.util.ChineseCalendar`（API 24+）+ 节日表」 | 需输出与 Web 相同的农历月份（如「十月廿八」）与节日角标；建立对拍测试（抽样日期表） |
| Hash 路由 | Navigation Compose 路由（`overview` / `matrix` / `settings/roster` / `settings/profile` + 二级页） | 默认落 overview；返回键回 overview 再退出 |
| 键盘 Esc / 点遮罩关闭弹层 | 返回键 / 返回手势 / 点遮罩 | `BackHandler` 统一处理 |

### 6.1 权限

- 不需要 `INTERNET`、不需要存储读写、不需要通知（无后台提醒需求；不移植提醒类功能）。
- `AndroidManifest.xml` 保持极简：单 Activity、`android:exported="true"`，无自定义权限。

### 6.2 状态栏 / 系统栏

- `enableEdgeToEdge()`；状态栏 / 导航栏图标深浅随主题（`WindowInsetsControllerCompat`）。
- 内容用 `Scaffold` + `WindowInsets`（`statusBars`、`navigationBars`、`ime`）统一处理。

### 6.3 文件与编码

- 导入 JSON / CSV 统一按 UTF-8 读；CSV 需处理 BOM、引号转义、`\r\n`；xlsx 解析器自行处理共享字符串与日期单元格 —— 与 Web 端 `memberImport.ts` 规则对拍。

### 6.4 农历实现决策

三条路线：

| 方案 | 优点 | 风险 |
|---|---|---|
| A. `android.icu.util.ChineseCalendar` | 系统自带、无依赖 | 只能算日期与干支，农历**月/日中文名、闰月、节日**需自己映射；不同厂商 ICU 版本需验证 |
| B. 纯 Kotlin 移植现有 `lunar-javascript` 算法 / 开源 Kotlin 农历库 | 结果可与 Web 完全一致 | 需选库 / 自写并补测试 |
| C. 预计算表 | 简单快 | 年份范围受限，不推荐 |

**建议先 B 后 A 兜底**：以 Web 端结果为准做**对拍表**（未来 10 年每天农历 + 节日），单元测试逐日比对，保证「十月廿八」「腊月初一」等文案一致。

---

## 7. 界面与交互落地

视觉、组件、Token 全部遵循 `docs/originos-design-system.md`；本项目页面结构见 `docs/android-ui-design.md`。重写时具体映射：

| 现有界面 | Android 实现 |
|---|---|
| AppShell / Sidebar / 底部标签栏（<1024） | 单 Activity + `NavigationBar` 三 Tab（月度概览 / 全员矩阵 / 设置），默认概览 |
| TopBar（月份切换 + 导出导入） | 每页自带 `OriginTopBar`：概览页顶栏放月份 `‹ 2026-12 ›` + 回到本期 + 导出/导入入口；矩阵与设置页按需 |
| OverviewScreen：值班牌 / 月历 / 待办 / 四块统计 | 垂直滚动单列；日历 7 列，格内班次单字 + 右上加班/法角标 + 左下待办点；点格子 → `HalfSheet` 日历改班（班次 / 加班 chips + 数字步进 / 法定 / 事假时长） |
| MatrixScreen：概览条 / 矩阵 / 图例 | 三格概览条（点开 `ModalBottomSheet` 看名单）；视图分段页签 + 分组筛选 chips；矩阵横向滚动、姓名列 sticky、表头吸顶；点格子 → `HalfSheet` 只改班次（含加班将清除提示）；图例常驻矩阵下方 |
| SettingsScreen：人员配置 / 个人资料 | 顶部分段页签 + 各自滚动内容；成员分组 tab、排序模式（上下移动按钮或拖拽，见待决项）、24 格班序编辑器、分组管理、备份、清空、外观、关于（含 vivo Sans 声明与开源许可） |
| Wizard | 仅成员为 0 时作为首屏 / 全页模态：三步（本人 → 同事 → 确认） |
| 两个改班弹层 | 半模态 `ModalBottomSheet`；桌面式的居中弹层不沿用 |
| 各类确认弹窗 | `AlertDialog`；危险操作写清条数与后果；删班序输入名称确认 |

页面与 ViewModel 划分建议：

| 页面 | ViewModel | 主要状态 |
|---|---|---|
| Overview | `OverviewViewModel` | `period, roster, selectedDate/EditorState, statsUi, todosUi` |
| Matrix | `MatrixViewModel` | `viewMode, groupFilter, focusedMemberId/Date, editorState` |
| Settings/Roster | `RosterSettingsViewModel` | 草稿：patterns、members、groups（切换页签不丢） |
| Settings/Profile | `ProfileViewModel` | 本人姓名/班序/岗位、薪资四项、外观、备份状态 |
| Wizard | `WizardViewModel` | step、本人输入、同事列表 |

---

## 8. 工程配置建议

| 项 | 建议 |
|---|---|
| 包名 / applicationId | 如 `com.huawenda.shift`（待定） |
| minSdk | **26**（`java.time` 原生、Compose 流畅）；若需覆盖更老机型可 24 + desugaring |
| targetSdk / compileSdk | 当前最新稳定（设备为 Android 17，需尽早以新 SDK 编译验证） |
| 应用名 | 「昼夜」或「昼夜 · 倒班记录本」 |
| 架构 | 单 Activity + Compose，`gradle/libs.versions.toml` 管理版本 |
| 主题 | 无 Material You 动态取色；使用 `docs/originos-design-system.md` 的 `OriginTheme` |
| 字体 | vivo Sans（仅内置所需字重），关于页注明授权 |
| 图标 | 自适应图标（前景 + 背景两层，参考 OriginOS 应用图标规范） |
| 混淆 | domain 模型加 `@Serializable` 即可，R8 通常自动保留；备份 JSON 字段名通过 `@SerialName` 固定 |
| 构建变体 | debug / release；release 开启 R8 + 资源压缩 |
| 基准资料 | `fixtures/班组13人.json`、`fixtures/展示样例6人.json` 拷入 `app/src/test/resources/fixtures/`（或 androidTest assets）做回归 |

---

## 9. 实施阶段（按依赖排序）

| 阶段 | 交付物 | 完成标准 |
|---|---|---|
| **M0 领域层** | `domain/` 全部模型、规则、命令、归一化、统计；`RosterNormalizer`、`BackupCodec` | 移植 250+ 条单测全绿；对拍 v5 备份读写逐字段一致；农历对拍表通过 |
| **M1 数据层** | DataStore 仓库、单键持久化、启动归一化、导入导出 SAF、Excel/CSV 解析 | 单测 + 仪器测试：写入→重启读回一致；12 人 fixture 导入后成员 / 覆盖 / 待办齐全；损坏数据不崩溃 |
| **M2 应用骨架 + 首开** | 工程、主题 Token、`MainActivity`、三 Tab 导航、EmptyState、Wizard | 冷启动无成员进入向导，三步可完成；有数据直接进概览 |
| **M3 月度概览** | 顶栏月份切换、值班牌、月历、待办卡、四块统计、日历改班半模态 | 与 Web 端同一份 fixture 的六格天数 / 加班小时 / 薪资数字逐项一致；待办增删勾选持久化 |
| **M4 全员矩阵** | 概览条 + 名单、视图 / 筛选、矩阵网格、改班半模态、图例 | 与 Web 同 fixture 矩阵逐格一致；改班 / 恢复默认 / 清加班提示正确；分组筛选与聚焦可用 |
| **M5 设置** | 班序列表 + 24 格编辑器、成员 / 分组 / 排序 / 批量导入、个人资料（薪资 / 外观 / 备份 / 清空）、关于 | 换本人校验（清本人、留同事、报条数）；删自建班序需输名并连带清理；导出可被 Web 导入、Web 导出可被导入 |
| **M6 打磨与验收** | 无障碍、动态字号、减弱动效、深色、空 / 错 / 加载态、性能、符号检查 | 检查清单全过；真机走完「向导→统计→改班→加班→事假→换人→建班序→导出→导入 13 人→排序」回归；R8 release 包可用 |

> 顺序约束：M0/M1 不依赖 UI，应先完成并稳定；M2 主题先于页面；每个 M 结束后真机实际走一遍。

---

## 10. 测试策略

1. **JVM 单测**（主体，秒级）：domain 全部规则 1:1 移植现有 271 例；备份 / 导入导出的样例文件用 `fixtures/`；农历对拍表；统计金额用 `BigDecimal` 精确断言到分。
2. **ViewModel 单测**：用 `MainDispatcherRule` + 假仓库，验证状态流转（翻月、切视图、弹层开关、换人确认前条数）。
3. **仪器 / UI 测试（少量关键路径）**：向导完成、日历改班 + 加班 + 统计联动、换本人清空确认、导入 13 人、备份往返。其余交真机手工验收（对应 `AGENTS.md`「非必要不截图、不跑全量」原则，不追求端到端全自动）。
4. **对拍测试（推荐）**：Node 侧脚本把 Web `src/data` 对一组输入（fixture 月份）的统计结果导出成 JSON，Android 单测读取同一期望文件——防止两端口径漂移。
5. **真机**：vivo 设备可作主要验收机（OriginOS 17）；至少再补一台非 vivo Android 验证通用性。

---

## 11. 风险与对策

| 风险 | 影响 | 对策 |
|---|---|---|
| 移植规则走样（尤其三元删除条件、夜班跨零点、法定夜班津贴口径、事假扣款） | 静默算错钱 | 逐条移植原测试；对拍表；关键规则在代码注释里引用 README 条款 |
| 金额浮点误差 | 对账差 1 分 | Salary 保持 String；`BigDecimal` + 明确舍入规则（对拍 Web 现有 `stats.ts` 舍入方式） |
| 农历结果与 Web 不一致 | 角标 / 待办文案错 | 对拍表锁定未来 10 年；不一致时以 Web 为准调算法 |
| `.xls` 旧格式 | 用户无法导入老表格 | 明确提示「请另存为 xlsx/csv」；或二期引入轻量 BIFF 解析 |
| 备份 JSON 字段不兼容 | 跨端导入失败 | 用 fixture 做双向 round-trip 测试；`explicitNulls=false` 等序列化配置实测比对文本结构（不要求字节级） |
| 数据量增长 / DataStore 整块写 | 写延迟 | 200 人 + 数年覆盖记录仍 < 1MB；实测 > 200ms 再考虑 Room 迁移，接口不变 |
| 实时模糊 / 透彩在低端机卡顿 | 掉帧 | 按设计文档降级为不透明表面；API < 31 直接走降级 |
| 范围蔓延（提前做平板 / 云同步 / 新假别） | 拖慢主线 | 以 §1.2 非目标为界；新需求单列 |

---

## 12. 待决项

1. **包名 / 应用名 / 图标**：`applicationId` 用什么；是否保留「昼夜」品牌与现有图标风格。
2. **minSdk**：26 还是 24（24 需 core library desugaring）。
3. **农历路线**：B（纯 Kotlin / 移植算法，与 Web 一致）还是 A（系统 ICU）——影响 M0 工作量。
4. **`.xls` 是否支持**：不支持（提示转 xlsx/csv）还是引入重解析库。
5. **排序交互**：成员排序在手机上用拖拽手柄（`Reorderable` 第三方或自写）还是先用「上移 / 下移」按钮。
6. **成员 / 班序二级页形态**：设置内全部用同页分段 + 半模态 / 全页模态（推荐，贴近 OriginOS），还是拆独立 Nav 页面。
7. **是否需要「长按快捷改班」等移动端增强**：本期建议不做，保持 1:1 对齐。
8. **签名与发布**：是否仅自用 sideload（debug / 自签 release），还是要上架应用商店（需要备案 / 隐私政策）。
9. **与设计文档的待决项合并确认**：品牌主色、图标来源、矩阵竖屏策略、是否关闭动态取色、首屏是否概览（见 `docs/android-ui-design.md` §9）。
