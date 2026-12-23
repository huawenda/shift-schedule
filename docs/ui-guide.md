# Android UI 现状说明（Web 移动端复刻）

- 日期：2026-12-21
- 适用范围：`android/`（Kotlin + Jetpack Compose）
- 定位：项目已放弃 OriginOS 方向，界面按原 Web 移动端版式复刻（410px 窄屏口径）。本文按当前代码整理，是新增 / 修改界面的现行依据；数值若有出入，以 `ui/theme/` 代码为准。

---

## 1. 总规则

1. 颜色、字号、间距、圆角、动效只从 `ui/theme/` 的 token 取，页面与组件里不写 hex / 字号字面量。
2. 浅色（`LightColors`）与深色（`DarkColors`）各自取值，不做机械反相；外观模式支持 跟随系统 / 浅色 / 深色。
3. 所有字阶默认带 `tnum`（等宽数字），避免金额、小时、日期、倒计时跳动。
4. 手机竖屏单列（411dp 基准）；页面左右边距 `pageMargin = 12dp`。
5. 层级靠底色差 + 1dp 细线，不靠重阴影；卡片无投影。
6. 全面屏：`enableEdgeToEdge()`；状态栏背景由页面顶栏延伸（`AppTopBar` 内部自带 `statusBarsPadding`），页面本体不再额外加状态栏内边距。
7. 概览页与设置页的内容穿过悬浮底栏直达屏幕最底部；悬浮胶囊保持不透明，`BottomBarBottomFade` 自胶囊顶部略上方（中线往上多 28dp）到屏幕下沿线性渐隐到画布色。矩阵页裁剪在底栏之上，不穿透。
8. 点击空白统一由 `MainActivity` 的 `Surface.pointerInput` 清焦；弹层内输入框另由弹层自己处理（`TextFieldCore` 捕获外部点击）。
9. 冷启动开屏：系统 SplashScreen（`Theme.ShiftSchedule.Splash` + `core-splashscreen`）用深青品牌底 `ic_launcher_background` + `splash_mark` 图形；系统开屏退出后由 Compose `SplashBrand`（同底色 + 图形 + 「昼夜 / 个人倒班记录本」，图形轻微放大淡入）无缝接上，`vm.loaded` 且至少展示 450ms 后 `Crossfade(260ms)` 淡入应用；仅进程冷启动展示，Activity 重建/旋转直接进页面，不再有转圈加载线。

---

## 2. 颜色 Token（`ui/theme/Color.kt`）

`AppTheme.colors` 提供 `AppColors`。常用语义：

| Token | 浅色 | 深色 | 用途 |
|---|---|---|---|
| `canvas` | `#F2F4F6` | `#0B0E12` | 页面画布 |
| `surface` | `#FFFFFF` | `#161B22` | 卡片 / 顶栏 / 面板 |
| `surfaceTint` | `#FBFCFD` | `#1B2129` | 卡片内浅层 |
| `surfaceVariant` | `#F4F6F8` | `#1E242C` | 悬浮底栏、输入底 |
| `tabSelected` | `#FFFFFF` | `#2C3642` | 分组页签选中胶囊（轨道复用成员瓦片底色 `surfaceSelected`） |
| `surfaceContainer` | `#F6F8F9` | `#11161C` | 输入框、tile 底 |
| `surfaceSelected` | `#EBEDEE` | `#262E37` | 选中底、底栏指示块 |
| `divider` / `dividerStrong` / `rule` / `gridLine` | `#E1E5E8` / `#C2C9CE` / `#EDF0F2` / `#E1E5E8` | `#272F37` / `#3D4750` / `#1E252C` / `#272F37` | 分隔线 / 矩阵线 |
| `controlOutline` | `#A0A7AC` | `#606B75` | 控件描边（≥3:1） |
| `textPrimary` / `textSecondary` / `textTertiary` / `textDisabled` | `#131416` / `#4C5256` / `#5D6468` / `#9AA0A6` | `#E6EDF3` / `#9AA6B2` / `#7D8894` / `#56616C` | 文字层级 |
| `brand` / `onBrand` | `#1B6C80` / `#FFFFFF` | `#58B8CF` / `#0B0E12` | 主操作、选中、链接 |
| `brandContainer` / `brandSoft` / `brandDisabled` | `#EAF2F4` / `#D4E0E4` / `#8DB2BD` | `#123039` / `#1D3F4A` / `#2F5A66` | 次级强调 / 禁用 |
| `danger` / `dangerContainer` | `#B42318` / `#FDECEA` | `#EF7A70` / `#2B1614` | 删除、清空、错误 |
| `success` / `warning` | `#047857` / `#92400E` | `#7FD9A8` / `#F0C674` | 成功 / 警示 |
| `warningContainer` / `onWarningContainer` / `warningSolid` | `#FFFBEB` / `#92400E` / `#FDE68A` | `#241D0F` / `#F0C674` / `#C9A13C` | 法定角标、加班提示 |
| `otBg` / `otInk` | `#FFC98F` / `#7A3F0A` | `#FFC98F` / `#6B3808` | 加班小时胶囊 |
| `tierLowBg/Ink`、`tierMidBg/Ink`、`tierHighBg/Ink` | `#E9EFF2/#4E6470`、`#DDF3E4/#2C6A41`、`#FFE0A8/#7A4400` | `#232B33/#9AA6B2`、`#143829/#7FD9A8`、`#45320F/#F0C66E` | 每日明细行尾的加班费分档胶囊（`payTierTone(tier)`，阈值见 `StatsCalculator.payTier`） |
| `scrim` | `#66000000` | `#99000000` | 弹层遮罩 |

**深青值班牌 / 概览条**（浅深都保持深底亮字）：`plaqueBg`、`plaqueLine`、`plaqueText`、`plaqueMuted`、`plaqueAccent`。

**班次六色**（`ui/theme/ShiftColors.kt`，`shiftTone(shift)` 返回 `bg` / `ink`）：

| 班次 | 浅底 / 浅墨 | 深底 / 深墨 |
|---|---|---|
| 白班 | `#DFF3FF` / `#02689F` | `#10344A` / `#8FD8F5` |
| 夜班 | `#1E3A5F` / `#EEF4FB` | `#1B3358` / `#A9C8F2` |
| 休息 | `#DCFCE7` / `#047857` | `#10382A` / `#7FD9A8` |
| 白特 | `#FFF0C2` / `#B45309` | `#3D3110` / `#F0C66E` |
| 夜特 | `#FDE7C7` / `#9A3412` | `#3D2113` / `#F0A172` |
| 事假 | `#E5E7EB` / `#475467` | `#262B31` / `#B6BFC9` |

同文件还提供：`plaqueShiftDot(shift)`（深青底上的班次色点）、`todoToneBg/Ink(tone)`（待办便笺六色）、`overtimeBadgeTone()`、`legalBadgeTone()`。

---

## 3. 字体与字阶（`ui/theme/Type.kt`）

- 字族：跟随系统默认字体（不内置字体文件；vivo 设备上即系统自带中文字体，其他机型显示各自系统字体）。所有字阶仍带 `tnum`（等宽数字）特性。
- 关于页只保留应用名与版本号。

| 字阶 | 字号 / 行高 | 字重 |
|---|---|---|
| displayLarge / Medium / Small | 44/52、34/40、28/34 | Bold |
| headlineLarge / Medium / Small | 28/36、26/34、26/34 | SemiBold |
| titleLarge / Medium / Small | 17/24、16/24、14/22 | SemiBold |
| bodyLarge / Medium / Small | 16/24、14/22、12/18 | Normal |
| labelLarge / Medium / Small | 14/20、12/16、11/14 | Medium |

---

## 4. 尺寸与圆角（`ui/theme/Dimens.kt` → `AppDimens`）

| 类别 | 值 |
|---|---|
| 页面 | 左右 `pageMargin = 12`；块间距 `blockGap = 12`；底部 `24` |
| 顶栏 `AppTopBar` | 高 56；月份胶囊高 32、箭头热区 32；图标按钮 36 |
| 悬浮底栏 | 高 54、距上 6、距底 8、指示块内缩 2、单项左右内边距 24；胶囊宽度与选中块宽度随各项「图标 + 文本」自适应，整体水平居中、不等分定宽 |
| 控件 | 控件高 36、按钮高 34、最小触控 48、图标按钮 36（热区 44） |
| 圆角 | 卡片 10、面板 12、对话框 12、控件 6、小标记 3、子元素 4 |
| 列表 | 行高 40、行左右 10、卡片内边距 12 |
| 分段页签 | 高 34、内缩 1 |
| 矩阵 | 姓名列 88、日期列 34、表头 44、行高 38、色块间距 4 |

动效（`ui/theme/Motion.kt`）：`springFast`(0.82/900)、`springDefault`(0.80/420)、`springSlow`(0.85/220)、`fadeFast`(160ms)、`fadeMedium`(240ms)。使用规则、分组件规格与整改顺序见 [motion-guide.md](motion-guide.md)；底栏要求「只保留选中块滑动，不要水波纹 / 光晕」。

---

## 5. 组件速查

| 文件 | 导出组件 | 说明 |
|---|---|---|
| `ui/components/AppBars.kt` | `AppTopBar`、`AppPageHead`、`AppSectionHeader` | 顶栏（月份胶囊 + 主题切换）、页面标题块、分区标题 |
| `ui/components/AppControls.kt` | `AppSegmented`、`AppButton`（`AppButtonKind`：Default / Primary / Danger / Quiet）、`AppTextField`、`AppSelectField`、`SelectOptionSheet` | 分段控件、按钮、输入框与下拉选择弹层 |
| `ui/components/AppSurfaces.kt` | `AppCard`、`AppDivider`、`AppShiftPill`、`AppEmptyBox`、`AppDialog`、`AppDialogNotice`、`BottomBarBottomFade`、`floatingBottomBarInset()` | 卡片、分隔线、班次药丸、空态、对话框与底栏高度/渐隐 |
| `ui/components/TextFieldCore.kt` | `TextFieldCore` | 统一输入内核（`AppTextField` 等复用它；弹层内输入框用外部点击清焦） |
| `ui/components/GroupTabs.kt` | `GroupTabs` | 分组胶囊页签（成员区与矩阵筛选共用） |
| `ui/components/BottomBar.kt` | `AppBottomBar`、`AppNavItem` | 底部悬浮胶囊导航（三项：矩阵 / 概览 / 设置） |
| `ui/theme/` | `AppTheme`、`AppColors`、`AppTypography`、`AppShapes`、`AppDimens`、`AppMotion`、`shiftTone` 等 | 主题与 token |

> `ui/components` 与主题里同时留有 `Web*` / `Origin*` 两种前缀（历史命名），新增代码不必再引入第三种前缀。

**外观模式**：`ui/theme/ThemeMode.kt` 的 `ThemeMode`（SYSTEM / LIGHT / DARK，带中文 label），由 `AppViewModel.themeMode` 提供；持久化走 DataStore（`data/local/ThemeStore.kt`，键 `theme_mode`），首次启动会把旧 SharedPreferences 里的值迁移过来。

---

## 6. 页面结构

- **入口**：`MainActivity` 单 Activity + 自管 Tab 状态（未用 Navigation）；`ShiftApplication` 持有唯一的 `RosterRepository`；`ui/AppViewModel` 是唯一与仓库交互的入口。
- **启动分支**：加载中 → 居中进度圈；`roster.members.isEmpty()` → `WizardScreen`（单步登录页：姓名 / 班序 / 岗位 + 「开始使用」，底部注明无需登录、数据只在本机）；否则进入三 Tab。
- **月度概览**（默认页）：页头（标题 + 月份胶囊）→ 值班牌（深青块：当前 / 下一班与倒计时，标题行右侧显示今天日期 + 星期 + 农历 / 节日 → 节奏条）→ 个人月历（农历 / 节日角标、班次小色块、加班 / 法定 / 待办标记，点日期开改班弹层）→ 本月待办 → 四块统计（本月概览、加班分布条形图、薪资计算、每日明细）。
- **全员矩阵**：页头 + 月份胶囊 → 今日概览条（白班 / 夜班 / 休息三格，点开看名单；翻到非当月时卡片保留，三格的数值 / 名单 / 操作行换成等高空占位且不可点）→ 视图切换（按班次 / 按姓名）+ 分组页签 → 矩阵白板（姓名列 sticky、横向滚动、关闭回弹）→ 图例。点格子开改班弹层。
- **设置**：页头 + 「人员配置 / 个人资料」分段页签。人员配置 = 班序（内置 20 条常驻展开 + 自建班序）+ 成员（分组页签、成员卡、拖拽排序弹层、表格导入、分组管理）；个人资料 = 本人信息与薪资、外观（跟随系统 / 浅色 / 深色）、备份（导出 / 导入 v5）、清空数据（输入「清空」确认）、关于。
- **底部导航**：`AppBottomBar` 三项胶囊，选中块滑动指示；概览与设置的内容可穿过底栏。

---

## 7. 与新需求相关的约束

- 业务规则只放 `domain/`；UI / ViewModel 不写校验与计算（见 `docs/architecture-audit.md` A1）。
- 金额按 `Double` + `roundMoney`（分位舍入）计算，不用 `BigDecimal`。
- 数据只存在本机（DataStore 单键 JSON），不申请网络与存储权限；备份走 SAF。
- 体积基线：不内置字体文件；release 包约 1.7 MB（R8 + 资源压缩，debug 约 33 MB 仅因未混淆）。
