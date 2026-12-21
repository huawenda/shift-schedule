# 业务规则与口径

> 本文是业务口径的文字版：**实现以 `domain/` 与 JVM 单测为准**，改规则先改本文与单测，再改实现。
> 代码位置默认在 `android/app/src/main/java/com/huawenda/shift/domain/`；存储格式见 [data-and-backup.md](data-and-backup.md)。

## 1. 定位

- **个人记录本**，不是班组排班后台：个人日历与统计只看本人；同事只用于全员矩阵（看谁今天一起上班），不记他们的加班与薪资。
- 不联网、不登录、无账号；数据只存本机，通过备份文件搬运。

## 2. 结算月（`period/Period.kt`）

| 规则 | 口径 |
|---|---|
| 区间 | 「YYYY 年 M 月」= 上月 20 日 ～ 本月 19 日（如 2026-10 = 2026-09-20 ~ 2026-10-19） |
| 当前月 | 今天 ≥ 20 日算下个月，否则算本月；12 月 20 日之后跨到次年 1 月 |
| 天数 | 按实际日期（30/31，跨 2 月可能 28/29），可无限前后翻月；`MonthKey(year, month)`，年份范围 1970–2200 |
| 月历网格 | 从周期首日所在周（周日开头）补齐前导日期，尾部补齐到整 7 列；非本期日期标记 `inPeriod=false`、不可点 |

## 3. 班序（`pattern/Patterns.kt`）

- 24 天循环（`PATTERN_CYCLE_LENGTH = 24`），锚点 **2026-06-07**（`PATTERN_ANCHOR_DATE`）：某天班次 = `循环[(date - anchor) mod 24]`（正模）。
- 内置 20 条只读：`4A、4C、4D、4E、4F、4G、4H、4I、4J、4K、4M、4O、4Q、4R、4S、4T、4U、4V、4W、4X`（注意没有 4B / 4L / 4N / 4P）。内置ID不可作自定义班序名。
- 自建班序最多 **10** 条：名字非空、不能与内置/其他自建重名、不能与内置 ID 同名；必须 24 格；编辑器只提供 白/夜/休 三选项（`PATTERN_SHIFT_OPTIONS`）。
- 引用与删除：成员必须挂有效班序（内置或自建）；删除自建班序会连带删除挂在其上的成员及其改班记录（返回被删名单与条数）；内置班序与本人所在班序不可删（`blocked = "builtin" | "self"`）。改自建班序的作用范围是全部引用它的成员（按 ID 实时计算，不复制）。

## 4. 班次与覆盖记录（`model/Shift.kt`、`roster/Commands.kt`）

六种班次固定：白班（单字「白」）、夜班（「夜」）、休息（「休」）、白特（「特」）、夜特（「特」）、事假（「假」）。

- `isWork = 非休息 && 非事假`（白/夜/白特/夜特可记加班、标法定；休息可标法定；事假不可）。
- 时段：白 08:00–20:00、夜 20:00–次日 08:00、白特/夜特同白/夜；休息/事假无时段。
- `nativeShiftOf`：夜/夜特→夜，休→休，其余（白/白特/事假以外的）→白（用于 4h 事假折算母班）。

**覆盖层（`DayOverride`）**：只存与班序模板不同的部分，键为 `(memberId, date)`，每个成员每天至多一条。字段：`shift`（必填）、`overtimeHours`、`isLegal`、`leaveDuration`。

| 操作 | 规则 |
|---|---|
| 保存（`applyDayRecord`） | 加班/法定/事假先按 §5 清洗；若 `shift == 模板班次` 且 无加班、无法定、非 4h 事假 → **删除该覆盖记录**（回到跟随模板）；否则整条覆盖写入 |
| 恢复默认（`restoreDay`） | 删除该 `(memberId, date)` 覆盖记录，连同加班/法定/事假时长一起清除 |
| 矩阵改班（`applyShiftEdit`） | `null` 视为恢复默认；只改班次时保留仍被新班次支持的字段（工作日保留加班、工作日/休息保留法定、事假保留时长），其余清空；新班次不再支持加班且原来有加班时，UI 先提示「将清除加班」 |
| 加班清洗 | 非法/负数→0；向下取到 0.5 的倍数；上限 24；0 不落库（null） |
| 法定 | 只有 `isLegal == true` 才落库，否则 null |
| 事假时长 | 仅 `shift == 事假` 保留，其余一律 null；事假缺省按一天（8h） |

## 5. 加班 / 法定 / 事假（`rules/Overtime.kt`、`rules/Leave.kt`）

- **加班**：仅白/夜/白特/夜特可记；0.5h 步进（向下取整）；上限 24h。
- 预设档位（`getOvertimePresets`）：普通 2 / 3 / 3.5；特勤（白特/夜特）或标法定时 10 / 11 / 11.5。
- **法定**：可标在工作日与休息日（`canMarkLegal`），仅 `true` 才记录。
- **事假**：半天 4h（`LeaveDuration.HALF`）/ 一天 8h（`FULL`，缺省）；不记加班、不可标法定。
- 展示格式：小时 `2h` / `2.5h`（`formatOvertimeHours`）；事假时长 `4h` / `8h`。

## 6. 当前班 / 下一班（`shift/CurrentShift.kt`）

- `windowOf`：白/白特 08:00–20:00；夜/夜特 20:00–次日 08:00（跨零点仍归开始日）；休息/事假无窗口。
- `currentWindow`：检查昨天与今天两天的有效班次，返回包含 `now` 的窗口（覆盖跨零点夜班前的 00:00–08:00）。
- `nextWindow`：从昨天起向后最多 30 天，返回开始时间严格晚于 `now` 的第一个窗口；找不到返回 null。

## 7. 统计与薪资（`stats/Stats.kt`）

只统计周期内、本人（`memberId`）的日期；有效班次 = 覆盖记录班次 ?: 班序模板（`templateShift`）。某日无有效班次则跳过。

### 7.1 六格天数（`ShiftDayCounts`：day / night / rest / daySpecial / nightSpecial / leave / legal / work）

逐日按以下顺序归入**互斥**的一格：

1. 标了法定且该班次允许标法定（`isLegal && canMarkLegal(shift)`）→ `legal +1`（优先于原班次）。
2. 4h 事假且该日模板班次是工作日（白/夜/白特/夜特）→ 折算母班：`nativeShiftOf(模板)` 的格 +0.5、`leave` +0.5。
3. 其余 → 当天最终班次对应的格 +1。

`work` 天数：`shift.isWork && (!asLegal || 当日加班>0)` 时 +1；4h 事假折算母班时再 +0.5（统计展示用）。

### 7.2 事假与夜班

- 事假汇总（`LeaveSummary`）：`days`（4h 折算日 + 整天）与 `hours`（4h/8h 之和）。
- 夜班天数 `nightDays`：当天最终班次为 夜班 或 夜特 的日期数（**无论是否标法定**，与六格口径不同）。
- 夜班津贴 = `nightDays × 15 元`（`NIGHT_ALLOWANCE_PER_DAY = 15`）。

### 7.3 加班分桶（`OvertimeTotals`：weekday / special / legal）

当天加班小时 > 0 才计；班次必须是工作日（休息/事假上的加班在清洗阶段已被丢弃）。分桶优先级：

1. `isLegal`（且允许法定）→ **法定 3.0 倍**（`OvertimeKind.LEGAL`）
2. 白特/夜特 → **特勤 2.0 倍**（`SPECIAL`）
3. 其余工作日 → **平日 1.5 倍**（`WEEKDAY`）

同时产出：`overtimeByGroup`（按班次分组累计小时，法定统一归入 `法定` 组）、`overtimeDays`（每一条加班记录：日期/班次/小时/类型/是否法定/当日加班费）。

### 7.4 薪资（`SalaryBreakdown`）

- 时薪：`时薪 = 基本工资 ÷ 21.75 ÷ 8`（`MONTHLY_WORK_DAYS = 21.75`、`HOURS_PER_DAY = 8`；中间值不四舍五入）。
- `固定合计 = 基本工资 + 绩效津贴 + 岗位津贴`；`应发 = 固定合计 + 加班费 + 夜班津贴`；`实发 = 应发 − 社保公积金 − 事假扣款`。
- 加班费各项 = `时薪 × 倍率 × 对应桶小时`（1.5 / 2.0 / 3.0）；加班费合计 = 三项相加。
- 事假扣款 = `时薪 × 事假小时`。
- `基本工资 ≤ 0` 时 `hasBase = false`：不计算加班费（显示「—」/仅显示夜班津贴、事假扣款与应发实发），界面给出补填入口。
- 金额统一 `Double` + `roundMoney`（`Math.round(v × 100) / 100`，分位舍入）；输入侧四项薪资保持字符串（`SalaryInput`），清洗规则：只留数字与小数点、去前导零、最多 7 位整数 + 2 位小数。
- 分档胶囊（`payTier(pay, maxPay, minPay)`，用于每日明细行尾）：`pay ≤ 0` → 1；`maxPay ≤ minPay` → 2；否则按 `(pay − minPay) / (maxPay − minPay)`：≥ 2/3 → 3，≥ 1/3 → 2，否则 1。

## 8. 待办（`model/Todo.kt`）

- 字段：`id`（`t-…`）、`date`（`yyyy-MM-dd`）、`text`（trim，最长 60 字）、`tone`（1..6）、`done`、`createdAt`。
- 挂在花名册顶层（不绑成员）：换本人不清待办。
- 排序：`date` → `createdAt` → `id`；勾选/删除为纯函数更新。
- 颜色：新增时从上一条以外的 5 色中随机；旧数据缺少/非法 `tone` 时按 `id` 哈希稳定分配 1..6。
- 归一化：去非法项、按 `id` 去重。

## 9. 成员、分组与排序（`roster/Commands.kt`、`roster/RosterNormalizer.kt`）

- 上限：成员 **200**、分组 **20**、组名 ≤ **12** 字（`MAX_MEMBERS` / `MAX_MEMBER_GROUPS` / `MAX_GROUP_NAME_LENGTH`）；姓名、岗位 ≤ 12 字。
- 重名判定统一 `memberNameKey(name) = trim + lowercase`（新增、编辑校验、导入、本人校验、归一化共用；显示保留原大小写）。
- `addMember`（返回 `AddMemberResult(roster, errors)`）：校验姓名非空/≤12、不与本人或同事重名、人数上限、班序存在、岗位 ≤12、`groupId` 必须存在；成功后把新成员排到所属分组块末尾（同组连续）。
- 排序：`orderMembersByGroup` = 分组顺序 → 组内原顺序 → 未分组/悬空分组最后。
  - `canMoveMember / moveMember`：只允许在同一分组块内与相邻成员交换一位；跨组、越界一律拒绝并原样返回。
  - `reorderMembers(roster, orderedIds)`：按给定 id 顺序替换这些成员的位置（其余成员位置不动；未知/重复 id 忽略；顺序无变化时返回原对象，不写盘）。
- 编辑成员：`updateMember(roster, memberId, transform)`，字段无变化时返回原对象；改了 `groupId` 后按分组块重排。
- 删除成员：连同该成员的所有覆盖记录一并删除（`RemoveMemberResult.removedOverrides`）。
- 分组：`upsertGroup` 新建/改名；`validateGroupName`（非空、≤12、重名忽略大小写、上限 20）；`removeGroup` 会删除组内**除本人外**的成员及其覆盖记录，本人保留并转为未分组（见 `RemoveGroupResult`）。

## 10. 本人、薪资与首开向导（`roster/Self.kt`、`model/Profile.kt`）

- `profile.memberId` 指向本人；个人日历/统计永远取本人。
- `validateSelf`：姓名必填、≤12 字、不能与同事重名（忽略大小写）；班序必须有效；岗位 ≤12 字。
- `applySelf`：
  - 尚无本人 → 创建成员并建 `profile`（薪资空）；
  - 姓名与班序都未变 → 只更新岗位（有变化才写）；
  - 姓名或班序变化 = **换人**：清空本人全部覆盖记录与原有薪资（`EMPTY_SALARY`），保留 ID 与同事的所有记录；返回 `created / clearedOverrides`。
- `selfImpact`：换人前预估（受影响记录数、其中加班/法定条数、已填薪资项数），用于二次确认。
- `saveSalary`：清洗四项薪资后写回 `profile`。
- `completeWizard`（首开）：校验本人 → 建本人 → 逐个同事复用 `addMember` 校验；**任一错误则整体不生效**并返回全部错误文案。首开向导目前只保留第一步（填本人）。

## 11. 成员表格导入（`importer/MemberImport.kt`、`data/importing/`）

- 支持 `.xlsx` / `.xlsm`（首个工作表，自写解析）与 `.csv` / `.txt`（UTF-8，支持 BOM、引号与换行）；`.xls` 明确提示「另存为 xlsx 或 csv」；无扩展名时按 ZIP 头 `PK` 嗅探。
- 列识别（表头在前 3 行内，忽略大小写、空白与冒号）：
  - 姓名：`姓名 / 名字 / 成员 / 人员 / name`
  - 班序：`班序 / 班序编号 / 排班 / pattern`
  - 岗位：`岗位 / 职位 / position`
  - 分组：`分组 / 部门 / 组别 / group`（**必须有表头**才识别）
  - 找不到姓名表头：按无表头处理，依次取前三列 姓名 / 班序 / 岗位。
- `mergeImportedMembers`：
  - 姓名与岗位先 trim，再**截断到 12 字**；重名判断用 `memberNameKey`（与已有成员和文件内已导入者比较），重复计入 `duplicates` 并跳过；
  - 人数超过 200 计入 `overLimit` 丢弃；
  - 班序按 ID 或自定义班序名（忽略大小写）匹配；匹配不到计入 `unknownPatterns`，回退到调用方给的默认班序（界面默认 `4F`）；
  - 分组按名字（忽略大小写）匹配已有分组，否则新建（受 20 个上限限制，超出计入 `overGroups` 不归组）；若在某个分组页签下导入，则导入成员默认归入当前分组；无分组列的成员归调用方指定的默认组；
  - 返回 `MemberImportPreview`（成员、新分组与各项计数），`describeImport` 生成汇总文案。
- 应用导入：`applyImport(roster, preview)` 把成员与新分组并入并重排；UI 在确认后调用（若触发 `overLimit` 等现象按提示处理）。

## 12. 备份校验

只接受 **v5**（顶层 `app/version/exportedAt/roster`），拒绝旧格式并给出中文错误——字段表与校验顺序见 [data-and-backup.md](data-and-backup.md)。

## 13. 农历与节日（`calendar/LunarMeta.kt`）

- 范围：1900-01-31 ～ 2100-12-31（`LunarData` 预计算表 + `JieQi` 字节）；超出或非法日期返回空标签，不抛异常。
- 优先级：**节日 > 节气 > 农历日**；短标签 ≤ 3 字（超长截断）；「初一」在格子里显示为月份名（正…腊），完整 `lunarLabel` 形如「冬月十三」「闰六月初一」。
- 数据生成：`android/tools/gen-lunar-data.mjs`（从 `lunar-javascript` 导出），对拍夹具 `test/resources/fixtures/lunar-meta-2025-2036.txt` 共 4383 天，见 [build-and-release.md](build-and-release.md)。
