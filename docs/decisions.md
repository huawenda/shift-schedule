# 关键决策记录（ADR）

> 追加式记录：新决策加在表尾并写一小节；旧决策不删改，被推翻时在条目末尾注明「已由 Dx 取代」。
> 业务口径见 [domain-rules.md](domain-rules.md)；架构见 [architecture.md](architecture.md)。

## 索引

| 编号 | 决策 | 状态 |
|---|---|---|
| D1 | 仓库收敛为纯 Android 单模块，删除 Web / Tauri / 小程序 | 生效 |
| D2 | 放弃 OriginOS 设计方向，界面按 Web 移动端版式复刻 | 生效 |
| D3 | 使用系统默认字体，不内置 vivo Sans | 生效 |
| D4 | 金额用 `Double` + 分位舍入，不用 `BigDecimal` | 生效 |
| D5 | 本地存储用 DataStore 单键整份 JSON，不用 Room | 生效 |
| D6 | 备份只认 v5；JSON 手动构建，不用 `@Serializable` 反射 | 生效 |
| D7 | 单 Activity + 手写三 Tab，不引入 Navigation | 生效 |
| D8 | 业务规则全部放 `domain`，ViewModel 只做构造注入的编排层 | 生效 |
| D9 | 容错：写盘失败不改内存态并提示；损坏数据另存原文并提示 | 生效 |
| D10 | 发布：R8 + 资源压缩；minSdk 26 下仅保留自适应图标 + 单色层 | 生效 |
| D11 | 文档系统按「读者任务」组织，`docs/README.md` 为地图 | 生效 |

---

## D1 仓库收敛为纯 Android 单模块

- 背景：同一套业务规则曾有三套实现（React Web/桌面、uni-app 小程序、Kotlin Android），维护成本高；Android 原生已对齐业务口径并有独立单测。
- 决策：删除 `src/`、`desktop/`（Tauri）、`miniapp-uni/`、Web 构建脚本与配置、相关根文件与 Node 依赖，只保留 `android/` 单模块与 `docs/`。
- 影响：仅 `android/tools/gen-lunar-data.mjs` 为可选 Node 脚本（不参与构建）；历史实现从 git 历史取。

## D2 放弃 OriginOS 方向，按 Web 移动端复刻

- 背景：早期按 vivo OriginOS HIG 写了设计规范与实测截图，但界面最终逐像素复刻了原 Web 移动端（410px 窄屏口径），两套规范冲突且 OriginOS 文档与实现脱节。
- 决策：放弃 OriginOS 方向；删除 `docs/originos-design-system.md`、`docs/originos-ref/`、`docs/android-ref/`、`docs/android-ui-design.md`、`docs/android-layout.md`；视觉以 `ui/theme/` 与 `ui/components/` 为准，并整理现况文档 [ui-guide.md](ui-guide.md)。
- 影响：组件/主题命名从 `Origin*` / `Web*` 统一为 `App*`（D2 落地时一并完成）。

## D3 使用系统默认字体（不内置 vivo Sans）

- 背景：内置 4 个字重的 vivo Sans 完整 TTF 约 31 MB 原件、压缩后约 20 MB，使 APK 达 21.9 MB（占总包体九成以上）。曾评估子集化，但需维护字符清单且用户输入的生僻字无法覆盖。
- 决策：`ui/theme/Type.kt` 不指定 `fontFamily`，由各机型系统字体渲染；字阶保留 `.sp` 字号/行高/字重与 `tnum` 等宽数字特性；删除 `res/font/*.ttf`、`assets/licenses/vivo_sans_license.txt`，关于页去掉字体声明。
- 影响：release APK 21.9 MB → **1.7 MB**；vivo 设备上系统中文字体本身即 vivo Sans，观感基本一致；其他机型随系统字体（Noto Sans CJK / MiSans / HarmonyOS Sans 等），数字等宽特性由系统字体是否支持决定（主流均支持）。
- 备注：若未来要跨机型统一字形，需重新引入内置字体并做子集化（优先常用字集 + 界面文案）。

## D4 金额口径：`Double` + 分位舍入

- 背景：统计链要与旧 Web 行为保持一致（原 Web 用 JS 双精度）；历史方案曾写「`BigDecimal` 精确计算」，但实现始终是 `Double` + `roundMoney`，`parseDecimal` 从未被使用。
- 决策：统一 `Double`，每一步结果用 `Math.round(v * 100) / 100` 归到分；薪资四项输入仍以字符串保存（`SalaryInput`），避免输入层精度问题；时薪等中间值不提前舍入。删除未使用的 `SalaryRules.parseDecimal`。
- 影响：口径文档（README / [domain-rules.md](domain-rules.md) §7）统一改为 `Double` + 分位舍入；若将来有对账差一分的反馈，优先排查舍入时机而非换类型。

## D5 本地存储：DataStore 单键整份 JSON

- 背景：整份花名册是一个聚合根，读多写少、规模上限 200 人；引入 Room 会带来迁移与多表一致性成本。
- 决策：`DataStore Preferences` 单键 `shift_roster/roster_json` 存整份 JSON；`RosterRepository` 以 `Mutex` 串行写入，先落盘再推 UI 状态；读回一律 `RosterNormalizer` 归一化。
- 影响：导入/备份/清空都是整体替换；新增字段需手动维护编解码（见 D6）。

## D6 备份只认 v5，JSON 手动构建

- 背景：用户分布于单一应用版本，无需向后兼容旧 Web/小程序备份；自动序列化（`@Serializable`）会引入反射/ keep 规则与字段顺序不可控问题。
- 决策：只接受 `version = 5`、顶层对象、`roster` 为对象且至少一名成员；旧格式给中文错误提示；JSON 用 `JsonObject`/`buildJsonObject` 手动写出（字段名显式、可选字段省略、2 空格缩进备份）。
- 影响：模型改动必须同步 `BackupCodec.rosterToJson`、`RosterNormalizer`、单测与 [data-and-backup.md](data-and-backup.md)；R8 不需额外 keep。

## D7 单 Activity + 手写三 Tab

- 背景：应用只有三个一级页（全员矩阵 / 月度概览 / 设置）与弹层，无深层导航树。
- 决策：`MainActivity` 用 `rememberSaveable` 自管 `MainTab` 与 `monthText`（`YYYY-MM`），不引入 Navigation Compose（已从依赖移除）。
- 影响：翻月状态跨一级页共享；二级内容（导入确认、弹层、向导）用 Compose 状态与 `Dialog`/`ModalBottomSheet` 完成；若将来引入深链或二级页，再评估 Navigation。

## D8 业务规则全部在 `domain`；ViewModel 构造注入

- 背景：审计发现成员新增/向导/重排/导入合并/加班费分档曾散落在 ViewModel 与 UI 中，且出现两套不一致的重名校验。
- 决策：规则以纯函数形式集中在 `domain`（`RosterCommands`、`SelfCommands`、`MemberImportRules`、`StatsCalculator`…）；错误文案由 domain 返回；`AppViewModel` 构造注入 `RosterRepository` / `ThemeStore`，只负责状态编排与写盘包装；UI 只收集输入、展示错误。
- 影响：ViewModel 可在 JVM 单测中用内存 store 验证（`AppViewModelTest`）；新增功能按 [development.md](development.md) §4 流程走。

## D9 数据容错策略

- 背景：审计发现写盘异常会直接崩溃；本地 JSON 损坏时被静默当空数据，用户继续操作可能覆盖可恢复数据。
- 决策：
  - 写入：`RosterRepository` 捕获写盘异常抛 `RosterWriteException`，内存态保持旧值；`AppViewModel` 汇总为全局提示（`messages` → Toast），向导内作为表单错误返回。
  - 损坏：`LocalRosterCodec.decodeResult` 标记 `corrupted`；`load()` 把原文另存 `roster_json_corrupt`；启动弹「本地数据读取失败」对话框，提示可用旧备份恢复。
- 影响：不会因存储异常崩溃或静默丢数据；损坏原文长期保留在本地 DataStore，不随正常写入覆盖。

## D10 发布与资源

- 决策：release 开启 R8 + `shrinkResources`；`proguard-rules.pro` 仅保留说明；可选 `android/keystore.properties` 注入 release 签名（不入库）；图标只保留自适应 XML（`mipmap-anydpi`）+ 前景 PNG + `ic_launcher_monochrome.xml` 单色层（`minSdk 26`）；`allowBackup=false` + 备份规则排除全部数据。
- 影响：未签名 release 约 1.67 MB、签名约 1.69 MB；Lint 剩余告警仅为依赖/插件版本更新与 `OldTargetApi`（均为版本提示类）。

## D11 文档系统

- 背景：项目经历多轮方向调整，文档曾大量滞后、重复或指向已删文件。
- 决策：以 `docs/README.md` 为文档地图；按读者任务拆分职责（架构 / 业务规则 / 数据格式 / UI / 开发 / 构建发布 / 决策 / 审计快照）；规定「改什么同步哪份」；`architecture-audit.md` 作为历史快照保留不回改，只追加整改进展。
- 影响：新增/修改文档按下表同步；事实有冲突时以代码与单测为准。
