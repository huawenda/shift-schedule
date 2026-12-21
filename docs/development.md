# 开发指南

> 读完 [../AGENTS.md](../AGENTS.md)、[architecture.md](architecture.md)、[domain-rules.md](domain-rules.md) 再动手。

## 1. 环境与启动

- JDK 17、Android SDK（`ANDROID_HOME`，或 `android/local.properties` 里写 `sdk.dir`）、仓库内 Gradle Wrapper 8.13。
- 常用命令（目录 `android/`；Windows 用 `gradlew.bat`）：

```bash
./gradlew testDebugUnitTest      # JVM 单测（64 条）
./gradlew lintDebug              # Lint
./gradlew assembleDebug          # debug APK
./gradlew installDebug           # 装到已连接设备
./gradlew assembleRelease        # release（R8 + 资源压缩）
```

- 完整构建/签名/CI 见 [build-and-release.md](build-and-release.md)。
- 日常开发与真机验证用 `installDebug`（增量、可调试、堆栈有行号）；`assembleRelease` 只在发版或验证包体 / R8 时构建。debug 与当前 release 同为 debug keystore 签名，可直接互相覆盖安装。

## 2. 目录归位

| 新增内容 | 放哪 |
|---|---|
| 纯规则、模型、计算、校验、错误文案 | `domain/<领域>/`（不得 import `android.*` / `androidx.*`） |
| 持久化、文件读写、表格解析 | `data/` |
| 一级页面 | `ui/overview/`、`ui/matrix/`、`ui/settings/`、`ui/wizard/` |
| 可复用 Compose 组件 | `ui/components/`（按用途进 `AppBars` / `AppControls` / `AppSurfaces` / 新文件） |
| 颜色、字阶、尺寸、圆角、动效、主题 | `ui/theme/` |
| 跨页面状态编排 | `ui/AppViewModel.kt`（保持薄，只做状态与写操作包装） |

## 3. 编码约定

1. **业务逻辑不写在 UI / ViewModel**：新规则写成 `domain` 的纯函数（`RosterCommands` / `SelfCommands` / `Rules` / `StatsCalculator` 等）+ 单测；ViewModel 只调它并转发状态；页面只收集输入、展示 domain 返回的错误文案。
2. **样式只从 token 取**：颜色用 `AppTheme.colors`，尺寸用 `AppDimens`，字阶用 `MaterialTheme.typography`（已带 `tnum`），动效 `AppMotion`。不在页面里写 `Color(0x…)`；字面量 `.copy(fontSize = 13.sp)` 仅作局部微调，优先新增/复用字阶。透明用 `Color.Transparent`。`Color.White` 之类一律用语义色（`c.onBrand`、`c.warningSolid`…）。
3. **命名**：组件与主题统一 `App*`（`AppTheme`、`AppDimens`、`AppColors`、`AppTypography`、`AppButton`、`AppCard`…）；不要再用 `Origin*` / `Web*` 前缀。`Composable` 函数大驼峰，状态变量 `xxx` + `onXxx` 回调。
4. **复用阈值**：同一种展示出现 ≥2 次抽公共 Composable / 公共函数。
5. **文案**：界面文案直接写中文；业务错误文案由 domain 返回（不要在各页面重复拼）。
6. **字符串资源**：当前只用中文，未引入 `strings.xml`；新页面同样直接写字面量。
7. **新增文件默认加中文文件头注释**（说明这个文件负责什么），复杂规则在函数上写 KDoc。
8. **提交信息**：`feat|fix|refactor|docs|chore|perf(scope): 中文摘要`，一次提交一件事。

## 4. 常见改动怎么做

### 4.1 新增/修改一条业务规则

1. 在 `docs/domain-rules.md` 找对应章节，明确口径。
2. 改/加 `domain/` 里的纯函数（尽量沿用 `RosterCommands` 返回 `Result` 风格，错误用中文文案列表/对象）。
3. 在 `DomainTest.kt` 加断言（见 §5）。
4. `AppViewModel` 暴露方法（`commit { 命令 }` 或专用方法）；页面只调用它。
5. 需要落盘/导入导出的字段 → 同步 [data-and-backup.md](data-and-backup.md)、`BackupCodec`、`RosterNormalizer`。

### 4.2 新增一个模型字段（重要）

JSON 是**手动构建**的（未用 `@Serializable`），加字段要同步 5 处，否则备份会丢数据：

1. `domain/model/*` 数据类；
2. `BackupCodec.rosterToJson`（写出）与 `RosterNormalizer`（读入校验/归一化）；
3. `LocalRosterCodec` 复用 `BackupCodec.rosterToJson`，一般不用改；
4. `DomainTest` / `DataLayerTest` 的往返断言（`LocalRosterCodecTest` 里「本地编码与读回保持数据一致」）；
5. `docs/data-and-backup.md` 字段表。

### 4.3 新增一个页面 / 区块

1. 统计/查询走 `RosterQueries`、`StatsCalculator`，不要直接在页面里遍历算规则。
2. 在 `ui/<区域>/` 新建文件或加 Composable；复用 `ui/components/` 现有组件；先在 `docs/ui-guide.md` 查页面结构、token 与尺寸。
3. 跨页面共享的状态放 `AppViewModel`（`StateFlow`），一次性提示走 `messages`（Toast）。
4. 弹层内输入框：`TextFieldCore` 已处理外部点击清焦与聚焦态；Dialog 的 `LocalFocusManager` 必须在 `Dialog` 内容里取。

### 4.4 修改持久化/备份格式

- 备份只认 v5；若字段变化影响旧备份兼容，需要先定迁移方案（目前策略：不做旧格式兼容，改版本或归一化兜底），并在 [decisions.md](decisions.md) 记录。
- 本地 `roster_json` 读取一律经 `RosterNormalizer`，缺字段/非法值要能降级不崩溃。

### 4.5 修改应用图标

- 自适应图标：`res/mipmap-anydpi/ic_launcher.xml`、`ic_launcher_round.xml`（背景 `@color/ic_launcher_background`，前景 `@mipmap/ic_launcher_foreground`，单色层 `@drawable/ic_launcher_monochrome`）。
- 前景 PNG：`res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_foreground.png`（84dp / 108dp 层居中）。
- 单色层：`res/drawable/ic_launcher_monochrome.xml`（108 视口；用 `<group>` 缩放平移复用 192 网格的图形）。
- minSdk 26，不再放旧版 `ic_launcher.png` / `ic_launcher_round.png`。

## 5. 测试

### 5.1 现有 64 条单测

| 文件 | 数量 | 覆盖 |
|---|---|---|
| `domain/DomainTest.kt` | 43 | 结算月、班序（内置/自建/归一化）、加班/法定/事假、新增/编辑/排序/删除成员分组、本人换人、待办、统计与薪资、当前班、备份往返与拒绝、导入规则、归一化 |
| `data/DataLayerTest.kt` | 12 | 本地编解码、损坏标记、仓库加载/落盘/不写盘、写盘失败、损坏原文保留、CSV、xlsx 样例、`.xls` 拒绝 |
| `domain/LunarMetaTest.kt` | 3 | 2025–2036 逐日对拍（4383 天）、典型日期文案、越界与非法输入 |
| `ui/AppViewModelTest.kt` | 5 | 启动加载与主题写入、事务提交、写盘失败提示、向导与重名、损坏数据标记 |
| `ui/ThemeModeTest.kt` | 1 | 外观枚举与存储值互转 |

夹具在 `android/app/src/test/resources/fixtures/`：`班组13人.json`、`展示样例6人.json`、`excel-import/成员导入-10人-{生产部,研发部,质量部}.xlsx`、`lunar-meta-2025-2036.txt`。

### 5.2 写法要点

- **纯 JVM**：domain 单测不依赖 Android；`org.junit.Test` + `assertEquals/assertTrue/assertSame`。
- **仓储测试**：自己写 `RosterStore` 内存实现（见 `DataLayerTest.kt` 的 `FakeStore` / `FailingStore`），用 `kotlinx.coroutines.test.runTest`。
- **ViewModel 测试**：`AppViewModel` 构造注入 `RosterRepository(FakeStore)` 与 `FakeThemeStore`；先 `Dispatchers.setMain(UnconfinedTestDispatcher())`，`@After` 里 `resetMain()`；断言 `roster/themeMode/loaded/startupCorrupt/messages`。
- **新增/改规则必须补断言**：至少覆盖正常路径 + 一个边界（重名忽略大小写、上限、空值、写盘失败等）。
- **不依赖系统时间/随机**：规则函数尽量接受注入参数（`LocalDate`、`Random`）；统计断言用明确日期。

### 5.3 真机手工验收清单（发版前）

1. 首开向导：空数据 → 填本人 → 进入概览；数据落盘，杀进程重进不丢。
2. 概览：翻月、回到本月、点日期改班/加班/法定/事假、待办增删勾选、统计与薪资联动。
3. 矩阵：今日概览名单、按班次/按姓名切换、分组筛选、改班（含加班清除提示）。
4. 设置：人员配置（新增/编辑/删除成员、分组管理、拖拽排序、导入 xlsx/csv）；个人资料（改本人会二次确认并清空本人记录、薪资保存、外观三态、导出/导入备份 v5、清空数据）。
5. 备份往返：导出 → 清空 → 导入，成员/记录/待办一致；改坏 JSON 导入给出对应中文错误。

> 截图与自动化验证按 AGENTS 规则 6：非必要不做；需要时说明原因。

## 6. 常见坑（踩过的）

- **状态栏/顶栏**：`AppTopBar` 自己 `statusBarsPadding` + 背景延伸；页面外层不要重复加 `statusBarsPadding`（否则顶部多出空白）。
- **底栏**：概览/设置内容穿过悬浮底栏（胶囊不透明，自胶囊顶部略上方到屏幕下沿用 `BottomBarBottomFade` 线性渐隐），用 `floatingBottomBarInset()` 计算底部留白；矩阵页仍裁剪在底栏之上。
- **弹层焦点**：清焦的 `LocalFocusManager` 要在 `Dialog` 内容内部取；`TextFieldCore` 处理外部点击清焦。
- **等宽数字**：字阶默认带 `tnum`；手写 `Text` 若覆盖全部 style 要保留 `fontFeatureSettings = "tnum"`（用 `.copy(fontSize = …)` 不会丢）。
- **remember 计算**：`roster` 相关的 map/统计用 `remember(roster, …)`，避免每次重组重算；人员配置页整页用 `LazyColumn`（排序与滚动性能需要）。
- **Compose 回弹**：矩阵横向滚动区域用 `LocalOverscrollFactory provides null` 关闭边界回弹。
- **资源合并缓存**：移动/删除 `res/` 下目录后若 AAPT 报旧资源找不到，执行 `./gradlew :app:mergeDebugResources --rerun-tasks`（或 `clean`）。
- **农历**：不要手改 `LunarData.kt`；改 `android/tools/gen-lunar-data.mjs` 后重新生成并过 `LunarMetaTest`。
- **Windows Git Bash**：调用 `adb` 前 `export MSYS_NO_PATHCONV=1`；Java 工具（`apksigner.bat`）的 keystore 路径用 `C:/…` 形式。
- **范围控制**：不引入新依赖前先确认是否真需要（现有依赖见 `gradle/libs.versions.toml`）；不提交 `local.properties`、`keystore.properties`、`build/`。

## 7. 工具脚本

| 脚本 | 用途 | 依赖 |
|---|---|---|
| `android/tools/gen-lunar-data.mjs` | 生成 `LunarData.kt` 与农历对拍夹具（1900–2100） | Node 18+，临时 `npm install --no-save lunar-javascript` |

详见 [build-and-release.md](build-and-release.md) §6。
