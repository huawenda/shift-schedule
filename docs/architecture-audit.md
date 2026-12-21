# Android 项目架构审查

- 日期：2026-12-21
- 基线：`4a5bb91`（纯 Android 单模块，工作区干净）
- 方法：代码走查、全仓引用统计（死代码 / 未用依赖）、JVM 单测、`lintDebug`、release APK 解包
- 说明：文中行号是该基线的快照，改动后可能偏移；路径未写全的均相对 `android/app/src/main/java/com/huawenda/shift/`

---

## 1. 结论摘要

| 维度 | 评价 | 说明 |
|---|---|---|
| 分层 | 良好 | `domain` 零 Android / AndroidX 依赖；`data` 只做持久化与文件解析；`ui` 只做展示 |
| 单向数据流 | 基本成立 | `ui → AppViewModel → RosterRepository（Mutex 串行）→ DataStore`，读侧 `StateFlow` 推送 |
| 业务规则内聚 | **需整改** | 成员新增 / 向导 / 成员重排 / 导入合并 / 薪资分档有逻辑回流到 UI 与 ViewModel，且出现两套不一致的规则 |
| 健壮性 | **需整改** | 写盘异常无处理（会崩溃）；本地数据损坏时静默回退为空花名册 |
| 隐私 | **需整改** | `allowBackup="true"` 与「数据只保存在本机」的定位冲突 |
| 代码整洁 | 有较多死代码 | `OriginComponents.kt` 整个文件未用，`OriginPolished.kt` 仅 1 个组件在用；3 个依赖未使用 |
| 包体 / 发布 | 有优化空间 | 29.7 MB，其中 vivo Sans 四个 TTF 压缩后 20.3 MB；release 未开 R8、未配签名 |
| 测试 | 基础可以 | 52 条 JVM 单测全绿；缺 ViewModel / Compose UI 测试，无 CI |
| 文档 | 已清理 | 原 OriginOS 设计文档与截图已于 2026-12-21 删除；`README.md` 金额口径仍待修正（见 C1、B7） |

**规模**：主代码 10,167 行 Kotlin，测试 816 行（52 条：Domain 39、Data 10、Lunar 3）。
**静态检查**：`lintDebug` 0 error / 33 warning / 1 hint（明细见 §4）。

---

## 2. 关键数字

| 指标 | 数值 |
|---|---|
| release APK | 29.7 MB（`app-release-signed.apk`） |
| 其中 4 个字体 TTF（压缩后） | 20.3 MB（约 69%） |
| 其中 dex（压缩后，未 R8） | 8.8 MB（`classes.dex` 4.8 MB + `classes2.dex` 3.7 MB + `classes3.dex` 0.3 MB） |
| 最大文件 | `ui/overview/OverviewScreen.kt` 1780 行（17 个 `@Composable`） |
| 次大文件 | `ui/settings/MemberSection.kt` 1116、`ui/components/WebComponents.kt` 945（24 个 `@Composable`）、`ui/matrix/MatrixScreen.kt` 906 |
| 死代码（UI 组件） | 约 740 行（`OriginComponents.kt` 400 + `OriginPolished.kt` 中未用部分约 340） |
| 未使用依赖 | 3 个（`navigation-compose`、`ui-tooling-preview`、debug `ui-tooling`） |
| 硬编码颜色（theme 之外） | `Color(0x...)` 7 处（全在 `OverviewScreen.kt`），另有 `Color.White` 6 处 |

---

## 3. 发现清单

### A. 高优先级（正确性 / 数据安全）

#### A1 业务规则漏出 domain，且出现分叉

- `AppViewModel.kt`
  - `completeWizard`（L74-104）自己校验同事姓名、判重、建 `Member`、改 `updatedAt`。
  - `addMember`（L110-143）同样自己校验并建成员；与 `completeWizard` **重名判定不一致**：`addMember` 用 `it.name.trim().lowercase()` 忽略大小写，`completeWizard` 用 `taken.add(name)` 区分大小写。
  - 两个函数里大量全限定名（`com.huawenda.shift.domain...`），可读性差。
- `ui/settings/MemberSection.kt`
  - `updateMember`（L168）自己拼 `members` + `orderMembersByGroup` + `updatedAt`。
  - 拖拽排序完成回调（L368）自己按 id 置换成员顺序。
  - 导入合并（L193-206）在 UI 里拼 Roster / 合并新分组。
- `ui/overview/OverviewScreen.kt` L1304-1318
  - 手写了一遍 `StatsCalculator.payTier` 的三档阈值判断（domain 的同名函数目前只有单测在调），并把三档颜色硬编码为 `Color(0xFF...)`（L1310-1317）。
  - 这就是 §3.B5 的硬编码颜色来源，违反 AGENTS 硬规则 2「样式只从 token 取」。

**建议**：新增 / 迁移领域命令：`RosterCommands.addMember`、`completeWizard`（或 `RosterCommands.addMembers`）、`updateMember`、`reorderMembers`；导入合并收进 `MemberImportRules`；UI 只负责收集输入与展示错误。`payTier` 直接复用并把三档色收进 `Color.kt` / `ShiftColors.kt` 的语义 token（加班费胶囊）。

#### A2 写盘异常无处理，会直接崩溃

`DataStoreRosterStore.write`（`data/local/DataStoreRosterStore.kt`）未捕获异常 → `RosterRepository.update/replaceAll` 未捕获 → `AppViewModel.commit/applySelf/completeWizard` 在 `viewModelScope.launch` 中未捕获。DataStore 写入失败（磁盘满、文件损坏、并发冲突）会变成未捕获异常导致进程崩溃。

**建议**：`RosterRepository` 内捕获写入异常并返回结果类型（成功 / 失败）；`AppViewModel` 暴露一次性错误事件（Snackbar）；内存态可保留但必须提示「保存失败，请尽快导出备份」。原设计文档与重构方案里提过「内存兜底 + Snackbar」，目前未落地。

#### A3 本地数据损坏被静默当成空数据

`LocalRosterCodec.decode`（`data/local/LocalRosterCodec.kt`）在解析异常时 `return Roster()`。启动后会表现为「没有任何成员」→ 进入首开向导；用户若继续填写，会以新数据覆盖掉本可恢复的损坏 JSON，且没有任何提示或留存。

**建议**：解码失败时保留原始 JSON 字符串（例如写到 `roster_json_corrupt_backup` 或单独文件）并暴露「数据读取失败」状态，引导导出 / 联系恢复；至少不要在无提示的情况下让向导直接覆盖。

#### A4 `allowBackup="true"` 与「数据只保存在本机」冲突

`AndroidManifest.xml` 中 `android:allowBackup="true"`、且 `targetSdk = 36`。系统云备份 / 设备迁移可能把 DataStore 中的花名册（含薪资）带出设备，与 README 与产品定位「离线、数据只存在本机」不一致。

**建议**：改 `android:allowBackup="false"`，或配置 `dataExtractionRules` / `fullBackupContent` 明确排除 `shift_roster` 与 `shift_prefs`。

---

### B. 中优先级（工程质量 / 性能 / 体积）

#### B1 死代码与未使用依赖

- `ui/components/OriginComponents.kt`（400 行，13 个 Composable）：全仓 0 引用（页面只 import `Web*`、`GroupTabs`、`AppBottomBar`、`AppNavItem`、`TextFieldCore`）。
- `ui/components/OriginPolished.kt`（489 行，12 个 Composable）：只有 `AppBottomBar` 被 `MainActivity` 使用；`OriginLargeHeader` / `OriginPeriodHeader` / `MonthPager` / `AppTextField` / `OriginInlineField` / `OriginDialog` / `OriginDangerButton` 均无外部调用（`MonthPager` 只被同样死掉的 `OriginPeriodHeader` 调用）。可删约 340 行。
- `ui/theme/Dimens.kt` 末尾 4 个「兼容旧组件（Web 布局重写后不再使用）」token 随死代码一起删。
- 未使用依赖（`gradle/libs.versions.toml` + `app/build.gradle.kts`）：
  - `androidx-navigation-compose`（导航是 `MainActivity` 手写 Tab，没有任何 `androidx.navigation` import）
  - `androidx-compose-ui-tooling-preview` 与 debug `androidx-compose-ui-tooling`（全仓没有 `@Preview`）
- domain 内未被调用的公开函数（全仓 grep 排除定义处后为 0，建议人工确认是否预留 API）：
  `DateUtils.addDays`、`DateUtils.formatChineseDate`、`SalaryRules.parseDecimal`、`Roster.isRosterEmpty`、`ShiftType.isValid`、`Patterns.getPatternPreview`、`RosterCommands.groupUsage`、`RosterQueries.patternNameOf`、`RosterQueries.membersOfGroup`、`LeaveRules.formatLeaveDuration`；`RosterRepository.current()` 仅测试调用（可保留为测试辅助）。

#### B2 巨型文件，职责过多

| 文件 | 行数 | `@Composable` 数 | 问题 |
|---|---|---|---|
| `ui/overview/OverviewScreen.kt` | 1780 | 17 | 值班牌 / 月历 / 待办 / 统计（含加班分布、薪资、每日明细）/ 改班弹层 / 导入确认全在一个文件 |
| `ui/settings/MemberSection.kt` | 1116 | 9 | 成员列表、成员编辑、分组管理、批量导入、排序弹层、删除确认全在一个文件 |
| `ui/components/WebComponents.kt` | 945 | 24 | 顶栏、页头、按钮、输入框、选择弹层、对话框、卡片、分隔线、底栏渐隐混在一起 |
| `ui/matrix/MatrixScreen.kt` | 906 | 3 | 网格、概览条、图例、改班弹层集中在一个 Composable 链里 |

**建议**：按区块拆文件（Kotlin 顶层函数，不需要改调用方）；`WebComponents.kt` 按类别拆为 TopBar / Button / TextField / Dialog / Sheet / Card 等，并在拆分时统一命名（见 C2）。

#### B3 包体与 release 配置

- `app/build.gradle.kts`：`isMinifyEnabled = false`，无 `isShrinkResources`，`proguard-rules.pro` 是空模板 → dex 8.8 MB 未压缩。
- 4 个完整 vivo Sans TTF（Regular / Medium / SemiBold / Bold）各约 7.8 MB，压缩后合计 20.3 MB，占 APK 69%。四个字重都实际用到（`Type.kt`），但可以：
  - 做字体子集化（保留常用汉字 + ASCII + 标点），或
  - 评估可变字体单文件，或减少内置字重（用合成粗体替代最轻量的档位）。
- 无 release `signingConfigs`，当前签名靠外部 `zipalign` + `apksigner` 手工步骤；建议改为从本机未入库的 properties / 环境变量读 keystore 配置，`assembleRelease` 直接出可安装包。

#### B4 图标资源冗余（Lint 15 条警告）

minSdk = 26，已具备自适应图标（`mipmap-anydpi-v26/ic_launcher*.xml`），但各密度仍保留 16 个 `ic_launcher*.png`：
- `IconLauncherShape` ×5：`ic_launcher_round.png` 不是圆形（与方形同图）。
- `IconDuplicates` ×5：`ic_launcher.png` 与 `ic_launcher_round.png` 内容完全相同。
- `MonochromeLauncherIcon` ×2：自适应图标缺 `<monochrome>` 层（Android 13+ 主题图标）。
- `ObsoleteSdkInt` ×1：`mipmap-anydpi-v26` 可直接改为 `mipmap-anydpi`。

**建议**：删除整套 PNG 旧图标（minSdk 26 用不到），补 `<monochrome>`，`anydpi-v26 → anydpi`。

#### B5 偏好存储分裂与状态保存

- 外观模式存在 `SharedPreferences("shift_prefs")`（`AppViewModel`），取值是 `String`（`"system" | "light" | "dark"`），而花名册用 DataStore + DataStore Preferences。建议统一用 DataStore、类型换成 enum，或在 `ThemeMode` 上约束。
- `MainActivity.AppRoot` 的 `monthKey` 用 `remember`（不是 `rememberSaveable`），Activity 重建 / 旋转会回到当前月（`tab` 已是 `rememberSaveable`）。
- 点击空白清焦的 `LocalFocusManager` 在 `MainActivity` 的 `Surface.pointerInput` 中处理，弹层内输入框不在此树内（各弹层内部自行处理）——目前弹层里已有对应实现，仅记录该边界，避免新弹层遗漏。

#### B6 测试与质量门禁

- 52 条单测集中在 `domain` 与 `data`（`DomainTest` 39、`DataLayerTest` 10、`LunarMetaTest` 3），核心规则覆盖不错（结算月、归一化、加班 / 事假 / 法定、薪资、备份 v5、导入、排序、农历对拍）。
- 缺口：`AppViewModel` 无测试（其中正有 A1 的业务逻辑）；Compose UI 无 `androidTest`；无 CI 配置。
- Lint 剩余非版本提示类：`ModifierParameter`（`MemberSection.kt:963`，参数应命名 `modifier`）、`UseOfNonLambdaOffsetOverload` ×2（都在 B1 的死代码中）。

#### B7 金额精度口径不一致

`domain/stats/Stats.kt` 的金额计算全程用 `Double` + `roundMoney`（`Math.round(x * 100) / 100`），`SalaryRules.parseDecimal`（BigDecimal）未被使用。`README.md` 里写的「薪资四项以字符串保存、`BigDecimal` 计算」与实现不符。

**建议**：二选一并写进文档——要么统计链改 `BigDecimal`（与「精确到分」的说法一致），要么修正 README 并注明 Double + 分位舍入的口径与边界用例。

---

### C. 低优先级 / 文档与命名

#### C1 文档清理与剩余脱节

项目已放弃 OriginOS 方向、全面转向复刻 Web 移动端。2026-12-21 已删除全部 OriginOS 相关文档与截图（`docs/` 现只保留本审查报告）：

| 已删除文件 | 删除前记录的差异（供追溯） |
|---|---|
| `docs/android-layout.md` v2.0 | 写页面边距 20dp、卡片圆角 18、行高 54、顶栏 64；实际 `Dimens.kt` 为 12 / 10 / 40 / 56（Web 移动端复刻） |
| `docs/android-ui-design.md` | 组件名 `AppTopBar` / `SectionCard` / `HalfSheet` / 数字步进器 / 顶栏放导出导入；实际为 `AppTopBar` / `AppCard` / `AppDialog` / `SelectOptionSheet` / 行内可调输入框，导出导入在设置页 |
| `docs/originos-design-system.md`、`docs/originos-ref/`、`docs/android-ref/` | OriginOS 设计系统与 vivo 真机参考截图 |

仍未修正：`README.md` 写「金额用 `BigDecimal` 计算」，实际为 `Double` + `roundMoney`（见 B7）。已补 `docs/ui-guide.md` 作为现行 UI 说明（按 Web 移动端复刻现状整理）。

#### C2 命名两套并存

`ui/components` 里同时存在 `Web*`（WebComponents.kt：AppTopBar / AppCard / AppDialog / AppTextField…）和 `Origin*`（AppTheme / AppDimens / AppBottomBar / AppShapes、`Theme.kt` 中的 `appColorScheme`）。建议借拆文件之机统一前缀（如 `App*` + `AppTheme`），或至少约定新代码不再引入第三种前缀。

---

## 4. Lint 明细（`lintDebug`：0 error / 33 warning / 1 hint）

| 类别 | 数量 | 说明 |
|---|---|---|
| `GradleDependency` / `NewerVersionAvailable` / `AndroidGradlePluginVersion` | 15 | 依赖与构建插件有更新版本（含 Gradle 8.14.9、AGP 9.5.3、Kotlin 2.5.0 等） |
| `IconLauncherShape` / `IconDuplicates` / `MonochromeLauncherIcon` | 12 | 见 B4 |
| `UseOfNonLambdaOffsetOverload` | 2 | 均在 `OriginComponents.kt` / `OriginPolished.kt` 死代码中 |
| `ModifierParameter` | 1 | `MemberSection.kt:963` |
| `ObsoleteSdkInt` | 1 | `mipmap-anydpi-v26`，见 B4 |
| `OldTargetApi` | 1 | targetSdk 36 非当前最新 |
| `UseKtx` | 1 | 可用 KTX 扩展替代 |

---

## 5. 建议处理顺序

| 批次 | 内容 | 风险 |
|---|---|---|
| 1 | 删除死代码（`OriginComponents.kt`、`OriginPolished.kt` 未用部分、Dimens 兼容 token）与 3 个未使用依赖；清理 domain 未用函数 | 低（编译 + 单测即可验证） |
| 2 | 修正 `README.md` 金额口径；新增 `docs/ui-guide.md`（按 Web 复刻现状整理的 UI / 布局说明） | 低 |
| 3 | A1：业务逻辑下沉 domain，消除重名 / 分档的分叉重复；硬编码颜色改 token | 中，需要补 domain 单测 |
| 4 | A2 / A3 / A4：写盘异常兜底与提示、损坏数据保留 + 提示、`allowBackup=false` | 中，涉及启动流程与错误态 |
| 5 | B3 包体优化（R8 + 资源压缩 + 字体子集化 / 字重取舍）、图标资源清理 + monochrome、release 签名配置 | 中，需真机回归 + 校验 release 包 |
| 6 | B2 巨型文件拆分、C2 命名统一、B5 偏好统一、B6 补 ViewModel 单测与 CI | 低到中，纯重构 |

---

## 6. 整改进展（2026-12-21 第一轮）

| 条目 | 状态 | 说明 |
|---|---|---|
| A1 业务规则外溢 | ✅ 已修复 | `RosterCommands.addMember / updateMember / reorderMembers`、`SelfCommands.completeWizard`、`MemberImportRules.applyImport` 下沉到 domain；重名统一用 `memberNameKey`（去空白、忽略大小写，覆盖新增 / 编辑 / 导入 / 本人校验 / 归一化）；UI 与 ViewModel 只调用领域命令；`OverviewScreen` 改为调用 `StatsCalculator.payTier` 复用分档逻辑 |
| A1 硬编码颜色 | ✅ 已修复 | 7 处 `Color(0x...)`（含加班费三档）改为 `tierLow/Mid/High` token + `payTierTone()`；`Color.White` 4 处改为 `c.onBrand` / `c.warningSolid`；`ShiftColors` 深色补了分档取值 |
| A2 写盘异常 | ✅ 已修复 | `RosterRepository` 捕获写入异常抛 `RosterWriteException` 且不改内存态；`AppViewModel` 统一捕获并通过 `messages` → `MainActivity` Toast 提示；`completeWizard` 把失败文案写回向导；新增单测 `写盘失败保留旧内存态并抛出写盘异常` |
| A3 损坏数据 | ✅ 已修复 | `LocalRosterCodec.decodeResult()` 区分损坏；损坏时 `RosterRepository.load()` 把原文另存到 `roster_json_corrupt` 键；启动弹 `AppDialog` 提示；新增单测 `损坏数据保留原文并标记` |
| A4 隐私 | ✅ 已修复 | `AndroidManifest`：`allowBackup="false"`、`fullBackupContent="false"`、`dataExtractionRules`（云备份与设备迁移全部排除） |
| B1 死代码 / 未用依赖 | ✅ 已修复 | 删除 `OriginComponents.kt`（400 行）；`OriginPolished.kt` 精简为仅底栏并改名 `BottomBar.kt`（约 130 行）；删除 Dimens 5 个兼容 token、3 个未用依赖（navigation-compose、ui-tooling-preview、ui-tooling）、domain 10 个未用公开函数（`SalaryRules.parseDecimal` 等） |
| B2 巨型文件 | ✅ 已修复 | `WebComponents.kt` 拆为 `AppBars.kt / AppControls.kt / AppSurfaces.kt`；`OverviewScreen.kt` 拆为 `OverviewScreen.kt`（根）+ `OverviewPlaque / OverviewCalendar / OverviewTodos / OverviewStats / OverviewDayEditor`；`MemberSection.kt` 拆出 `MemberDialogs.kt`；`MatrixScreen.kt` 拆出 `MatrixSummaryBar.kt`、`MatrixShiftDialog.kt`；最大文件 1780 → 823 行 |
| B3 包体 / 发布 | ✅ 已修复 | 改用系统默认字体并删除 4 个 vivo Sans TTF（约 20 MB 压缩体积）与 `vivo_sans_license.txt`；release 开启 R8 + `shrinkResources`：APK **29.7 MB → 1.7 MB**（dex 约 1 MB）；新增可选 `android/keystore.properties` 签名配置（不入库），已用 debug keystore 签名并真机验证可安装启动 |
| B4 图标 | ✅ 已修复 | 删除 10 个旧版 `ic_launcher(.png/_round.png)`，`mipmap-anydpi-v26 → mipmap-anydpi`；新增 `drawable/ic_launcher_monochrome.xml`（圆环 + 上半白昼 + 星）并在两个自适应图标里加 `<monochrome>` |
| B5 偏好 / 状态 | ✅ 已修复 | 新增 `ui/theme/ThemeMode.kt` 枚举与 `data/local/ThemeStore.kt`（DataStore 键 `theme_mode`，自动迁移旧 `shift_prefs`）；`monthKey` 改为 `rememberSaveable` 存 `YYYY-MM` 字符串 |
| B6 测试 / 门禁 | ✅ 已修复 | 单测 64 条：新增成员命令、向导、重排、导入合并、写盘失败、损坏数据、外观枚举与 `AppViewModelTest`（`AppViewModel` 改为构造注入 `RosterRepository` / `ThemeStore`，5 条纯 JVM 用例覆盖启动加载、主题写入、事务提交、写盘失败提示、向导与重名、损坏标记）；新增 `.github/workflows/android.yml`（testDebugUnitTest + lintDebug + assembleDebug）；未加仪器化 `androidTest`（仍以真机手工验收为主） |
| B7 金额口径 | ✅ 已修复（文档） | README 改为「`Double` + 分位舍入（`roundMoney`）」；删除未使用的 `parseDecimal` |
| C1 文档 | ✅ 已修复 | 新增 `docs/ui-guide.md`（按 Web 复刻现状）；README、AGENTS 同步 |
| C2 命名 | ✅ 已修复 | 全局统一为 `App*`：`AppTheme / AppDimens / AppColors / AppTypography / AppShapes / AppMotion / AppNavItem / AppBottomBar` 与 `AppTopBar / AppCard / AppButton / AppDialog / AppTextField…`；`WebComponents.kt` 拆分后随旧名移除，`Theme.kt` 的 `webColorScheme → appColorScheme` |
| 文档系统 | ✅ 已建立 | `docs/README.md` 文档地图 + `architecture` / `domain-rules` / `data-and-backup` / `development` / `build-and-release` / `decisions` 六份新文档；「改什么同步哪份」见地图 §2 |

**本轮后 Lint**：在 `app/build.gradle.kts` 的 `lint { }` 关闭联网/升级提醒类检查（`GradleDependency`、`NewerVersionAvailable`、`AndroidGradlePluginVersion`、`OldTargetApi`）后为 **0 issue**；日常跑 `testDebugUnitTest`，lint 放在收尾或 CI（建议加 `--offline`，本机实测约 20 秒）。

**仍待处理**：仪器化 Compose UI 测试（`androidTest`）可按需补充；长文件 `MemberSection.kt`（823 行）如继续增长可再拆。
