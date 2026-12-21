# 存储与备份格式

> 代码位置：`android/app/src/main/java/com/huawenda/shift/data/` 与 `domain/backup/BackupCodec.kt`、`domain/roster/RosterNormalizer.kt`。
> 业务口径见 [domain-rules.md](domain-rules.md)。**改动字段必须同步本文、`BackupCodec` 与 `DataLayerTest`。**

## 1. 本地存储

所有数据在本机，不联网、不申请存储权限。使用 DataStore Preferences（两个文件）+ 一个旧版 SharedPreferences（仅用于迁移）。

| DataStore 文件 | 键 | 内容 |
|---|---|---|
| `shift_roster` | `roster_json` | 整份花名册 JSON（单键整存整取，紧凑格式） |
| `shift_roster` | `roster_json_corrupt` | 最近一次解码失败时的原始文本副本（只在损坏时写入，不参与正常读取） |
| `shift_settings` | `theme_mode` | 外观模式：`system` / `light` / `dark` |

- **外观迁移**：`ThemeStore.migrateLegacyIfNeeded()` 在 `shift_settings/theme_mode` 为空时读旧 `SharedPreferences("shift_prefs")` 的 `theme_mode`，迁入 DataStore 后删除旧键。
- **读取**：启动时 `RosterRepository.load()` → `LocalRosterCodec.decodeResult` → `RosterNormalizer.normalizeRoster`（读回必归一化）。
- **写入**：`RosterRepository.update/replaceAll` 经 `Mutex` 串行；`LocalRosterCodec.encode` 后先 `store.write`，成功才更新内存 `StateFlow`。写失败抛 `RosterWriteException`，内存态不变。
- **解码失败（损坏）**：`decodeResult` 返回 `Decoded(roster = Roster(), corrupted = true)`；`load()` 把原文写入 `roster_json_corrupt`，界面弹「本地数据读取失败」提示；`roster_json` 本身不会被误删，后续写入新数据也不会覆盖损坏备份键。空文本视为首次使用（`corrupted = false`）。

### 1.1 `roster_json` 结构（`LocalRosterCodec.encode`）

`BackupCodec.rosterToJson(roster)` 的字段 + 顶层 `updatedAt`（毫秒时间戳，Long）：

```json
{
  "members": [{"id":"m-…","name":"甲","patternId":"4A","position":"班长","groupId":"g-…"}],
  "groups": [{"id":"g-…","name":"甲组"}],
  "overrides": [{"memberId":"m-…","date":"2026-06-14","shift":"白班","overtimeHours":2.0,"isLegal":true,"leaveDuration":"4h"}],
  "patterns": [{"id":"cp-…","name":"甲班","shifts":["白班","夜班", "…24 项"]}],
  "todos": [{"id":"t-…","date":"2026-06-14","text":"交班表","tone":3,"done":false,"createdAt":1765000000000}],
  "profile": {"memberId":"m-…","salary":{"baseSalary":"8000","performanceAllowance":"1000","positionAllowance":"500","socialFund":"1000"}},
  "updatedAt": 1765000000000
}
```

- 可选字段**省略**（`Member.position` / `Member.groupId` 为空时不写键；`DayOverride.overtimeHours` 为 null 不写；`isLegal` 仅 true 时写；`leaveDuration` 仅 `"4h"` 时写）。
- `profile` 始终存在：无本人时为 `null`；有本人时 salary 四个键始终存在（可为空串）。
- 班序 `shifts` 用中文标签（`白班/夜班/休息/白特/夜特/事假`）。

### 1.2 读回归一化（`RosterNormalizer.normalizeRosterDetailed`）

返回 `NormalizeResult(roster, droppedMembers)`；不抛异常，尽量保留有效数据：

| 部分 | 规则 |
|---|---|
| 根 | 非对象（Map）→ 空花名册 |
| 分组 | 最多 20 个；`id`/`name` trim，`name` 截断 12；空值跳过；ID 或名字（忽略大小写）重复取先出现者 |
| 自建班序 | `Patterns.normalizeCustomPatterns`：最多 10 条；ID/名字非空、不与内置冲突、不重复；`shifts` 必须 24 个有效班次标签 |
| 成员 | 需要 `id / name / patternId`，且 `patternId` 必须是内置或已有自建班序；`position` trim；`groupId` 不在已有分组中则置空；ID 或姓名（`memberNameKey`）重复者丢弃并记入 `droppedMembers`（不截断历史超长姓名） |
| 覆盖记录 | `memberId` 必须属于保留成员；`date` 需 `yyyy-MM-dd`；`shift` 必须是六种班次之一；加班/法定/事假时长按规则重新清洗；按 `(memberId,date)` 去重（后者覆盖）；按 key 排序 |
| 本人 | `profile.memberId` 不在成员中 → `profile = null`；否则薪资四项按清洗规则归一化 |
| 待办 | `TodoRules.normalizeTodos`：字段合法、ID 去重、文本截断 60、缺失/非法 `tone` 按 ID 哈希分配、按 `date/createdAt/id` 排序 |
| 排序 | 成员按 `orderMembersByGroup`（分组顺序 → 组内原顺序 → 未分组最后） |

## 2. 备份 v5（`domain/backup/BackupCodec.kt`）

**只认 v5**；旧版本（顶层数组、含 `dayRecords` 或 `version != 5`）一律拒绝并提示重新导出。

### 2.1 结构

```json
{
  "app": "shift-schedule-local",
  "version": 5,
  "exportedAt": "2026-12-21T15:30:00.123Z",
  "roster": {
    "members": [], "groups": [], "overrides": [], "patterns": [], "todos": [],
    "profile": null
  }
}
```

- `roster` 与 §1.1 的字段相同，但**不含 `updatedAt`**；序列化缩进 2 空格。
- 导出文件名：`昼夜-备份-yyyyMMdd-HHmm.json`（`BuildBackupFileName(LocalDateTime)`）；写入 MIME `application/json`，经 SAF `CreateDocument`。
- 字段备注：`members[].position/groupId` 可省；`overrides[].shift` 用中文标签；`overrides[].leaveDuration` 只写 `"4h"`（整天不写）；`patterns[].shifts` 为 24 个中文班次标签；`todos[].tone` 1..6。

### 2.2 导入校验（`parseBackup` 抛 `BackupParseException`，`message` 直接展示）

按顺序：

| 情况 | 提示 |
|---|---|
| 不是合法 JSON | 备份文件不是合法的 JSON |
| 顶层是数组 | 这是旧版本的备份文件，当前版本不再支持导入，请用当前版本重新导出 |
| 顶层不是对象 | 备份文件格式无法识别 |
| `app` 为字符串且不是 `shift-schedule-local` | 这个备份文件不是「昼夜」导出的 |
| 含 `dayRecords` | 旧版本备份，不再支持导入 |
| `version` 不是数字 5 | 备份文件是 vN/（没有版本号），当前版本只认 v5，请用当前版本重新导出 |
| 缺 `roster` 或为 null | 备份文件里没有可恢复的数据 |
| 归一化后 `members` 为空 | 备份文件里没有成员 |

成功返回 `ImportResult(roster, memberCount, overrideCount, todoCount, droppedMembers)`。界面在覆盖前弹出确认（说明将覆盖现有成员 / 记录 / 待办数）；确认后 `replaceAll(roster)` 整体替换（旧数据不保留）。导入不合并、不迁移旧格式。

## 3. 成员表格导入（Excel / CSV）

- 入口：设置 → 人员配置 → 「从 Excel 导入」；SAF `OpenDocument`，MIME 接受 xlsx / csv / text / 任意。
- `MemberSheetReader.read(fileName, bytes)` 选择解析器：
  - `.xlsx` / `.xlsm` → `XlsxReader.readFirstSheet`：自写 zip + DOM，解析 `sharedStrings.xml` 与首张工作表（`inlineStr` 与数值单元格），不依赖 Apache POI；首表路径按 `workbook.xml` + `workbook.xml.rels` 解析。
  - `.csv` / `.txt` → `CsvParser`：RFC 4180 风格（引号、引号内逗号/换行、`""` 转义、UTF-8 BOM、CRLF/LF）。
  - `.xls` → 抛 `MemberSheetException("暂不支持旧版 .xls，请在 Excel 里另存为 .xlsx 或 .csv 后再导入")`。
  - 其他/无扩展名 → 以 `PK` 字节头嗅探：是 xlsx 就按 xlsx 解析，否则按 CSV 解析。
- 解析出的二维表交给 `domain/importer/MemberImport.kt`（`parseSheetRows` → `mergeImportedMembers` → `applyImport`），表头与合并规则见 [domain-rules.md](domain-rules.md) §11。
- 限制：单文件只读首个工作表；xlsx 公式只取缓存值（`<v>`），不计算公式；日期按显示文本处理（成员表只需要文本）。

## 4. 隐私与备份排除

- `AndroidManifest`：`android:allowBackup="false"`、`android:fullBackupContent="@xml/backup_rules"`、`android:dataExtractionRules="@xml/data_extraction_rules"`。
- `res/xml/backup_rules.xml`（Android 11 及以下）与 `res/xml/data_extraction_rules.xml`（Android 12+ 云备份/设备迁移）都排除 `root / file / database / sharedpref / external` 全部域。
- 不申请 `INTERNET` 与任何存储权限；SAF 仅临时 URI 授权。
