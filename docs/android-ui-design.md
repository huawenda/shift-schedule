# Android 原生（Kotlin + Compose）UI 设计方案

> 范围：`android/` 新客户端的 UI 设计基线，参照 **vivo OriginOS 设计规范（HIG）** 与 OriginOS 6「原子设计体系」。
> 本文只定设计规范与组件方案，不包含工程搭建与业务实现细节。
> 第 9 节为 vivo 真机（V2408A，OriginOS 17）实测补充，截图见 `docs/android-ref/screens/`。
> 业务口径（六种班次、结算月、加班/法定/事假、薪资、备份 v5）以 `android/.../domain/` 与 JVM 单测为准，本文不重复定义。
> 页面与组件的**布局规范**（页面骨架、尺寸、间距、断点，v2.0 重新设计）见 `docs/android-layout.md`。

---

## 0. 参考来源

| 来源 | 地址 | 本文用到的部分 |
|---|---|---|
| vivo HIG 官网 | <https://developers.vivo.com/hig> | 设计理念、基础、控件、多设备体验全套条目 |
| 色彩 / 字体 / 形状 / 材质 / 深度 / 原子动效 | `developers.vivo.com/hig/<resourceKey>` | 色彩体系、vivo Sans、圆角四档、材质 L1–L4、Spring 动效 |
| 布局 | <https://developers.vivo.com/hig/7dcd491aabc843edbb4a19b5faf51db0> | 断点 524/920dp、4/8/12 列栅格、页边距 20 / 间距 8 |
| 原子组件规范 | <https://dev.vivo.com.cn/documentCenter/doc/835>、`doc/841`、`doc/845` | 卡片圆角 20dp、安全边距 14dp、组件状态 |
| vivo Sans 字体 | <https://developers.vivo.com/doc/d/314fa33cbaec4a93be351cd44757d9d9/> | 可变字重 100–850、免费商用条款 |
| OriginOS 6 介绍 | vivo 官网社区 / 服务问答 | 动态透彩、渐进模糊、堆叠式设计、光影空间 |

**结论前置**：HIG 是设计指南而非组件库，公开渠道没有可用的官方 Compose 组件包；色阶、字号阶梯的具体数值大多在图里或留在系统内。因此 Android 侧需要**自建一套 Compose Theme 与组件库**，Token 取值 = OriginOS 的规格数字 + 本项目 `ui/theme/` 的语义色（`docs/originos-design-system.md` 提供可复用基线）。

---

## 1. 设计原则

OriginOS 三理念 → 本项目的落地解释：

| 理念 | 在本应用中的含义 |
|---|---|
| **简洁**（精简、轻量） | 一级页面只有三个；格子只显示班次单字，不加「改过 / 有加班」角标；不堆二次入口 |
| **直观**（清晰、易懂） | 六个班次始终「底色 + 单字 + 图例」三重表达；颜色不单独承载语义；操作结果可预期 |
| **优雅**（自然、舒适） | 圆角 / 间距 / 材质按统一梯度；动效走 Spring 物理；浅色与深色各自一套，各自可读 |

补充一条本项目不可让渡的约束：**这是个人记录本，不是小组排班后台**——个人日历锁本人，同事仅用于全员矩阵，不提供切换入口。

---

## 2. Design Tokens

所有 Token 集中在 `ui/theme/`（`Color.kt`、`Type.kt`、`Shape.kt`、`Dimens.kt`、`Motion.kt`、`ShiftColors.kt`、`Theme.kt`）。
**页面与组件禁止硬编码色值 / 字号 / 圆角**，一律从 `ui/theme/` 取。

### 2.1 色彩

OriginOS 色彩体系分三层：**主题色**（12 色 × 10 色阶）、**中性色**（明度阶梯）、**警示色**（成功 / 警告 / 错误）。本项目取「深青」作为唯一主题色（延续 `昼夜` 品牌），其余色相只用于数据语义。

#### (a) 语义 Token（浅 / 深两套，独立调校，不做反相）

| Token | 浅色 | 深色 | 用途 |
|---|---|---|---|
| `primary` | `#1B6C80` | `#58B8CF` | 主按钮、选中态、关键链接 |
| `onPrimary` | `#FFFFFF` | `#07161B` | 主色上的文字 |
| `primaryContainer` | `#D7EEF3` | `#123039` | 次级强调底、选中底色 |
| `onPrimaryContainer` | `#0E3D4A` | `#C9EAF2` | 同上文字 |
| `surface` | `#FFFFFF` | `#161B22` | 卡片 / 面板底 |
| `surfaceDim` | `#F3F5F7` | `#0B0E12` | 画布底 |
| `surfaceContainer` | `#F7F9FA` | `#1E242C` | 分组容器、输入框底 |
| `surfaceInverse` | `#0E2228` | `#E6EDF3` | 数据强调块（值班牌 / 概览条）用 |
| `onSurface` | `#131416` | `#E6EDF3` | 主文字 |
| `onSurfaceVariant` | `#4C5256` | `#9AA6B2` | 次要文字 |
| `onSurfaceFaint` | `#5D6468` | `#7D8894` | 最弱文字（仅 ≥4.5:1 的场合） |
| `outline` | `#D9DEE2` | `#2B333B` | 1dp 结构边线 |
| `outlineVariant` | `#E5E5E5` | `#222A31` | 发丝分隔线 |
| `controlOutline` | `#8F969B` | `#6E7983` | 输入框 / 下拉描边（≥3:1） |
| `warning` | `#B45309` | `#F0C66E` | 加班、待处理提示 |
| `warningContainer` | `#FFF3DC` | `#3D3110` | 加班橙标底 |
| `danger` | `#C42B2B` | `#EF7A70` | 删除 / 清空 / 错误 |
| `dangerContainer` | `#FDECEC` | `#2B1614` | 危险提示底 |
| `success` | `#047857` | `#7FD9A8` | 成功反馈 |
| `scrim` | `#000000` 40% | `#000000` 60% | 模态遮罩 |

#### (b) 班次六色（唯一真相，实现见 `ui/theme/ShiftColors.kt`）

| 班次 | 浅底 | 浅墨 | 深底 | 深墨 |
|---|---|---|---|---|
| 白班 | `#DFF3FF` | `#02689F` | `#10344A` | `#8FD8F5` |
| 夜班（反相块） | `#1E3A5F` | `#EEF4FB` | `#1B3358` | `#A9C8F2` |
| 休息 | `#DCFCE7` | `#047857` | `#10382A` | `#7FD9A8` |
| 白特 | `#FFF0C2` | `#B45309` | `#3D3110` | `#F0C66E` |
| 夜特 | `#FDE7C7` | `#9A3412` | `#3D2113` | `#F0A172` |
| 事假 | `#E5E7EB` | `#475467` | `#262B31` | `#B6BFC9` |

规则：
- 班次色**只**用于班次块、图例、统计色块；强调色不参与数据配色。
- 值班牌 / 矩阵概览条这类深青底上的班次色点，沿用 `ShiftColors.kt` 的 on-dark 一组。
- 加班角标橙、法定「法」、待办便笺六色、加班费胶囊三档，沿用 `Color.kt` / `ShiftColors.kt` 既有值（浅 / 深两套均已调好对比度）。
- 遵循系统浅 / 深模式设置；默认「跟随系统」，不提供独立于系统的强制外观。

### 2.2 字体（vivo Sans）

- 字族：**vivo Sans SC Variable**（`font/` 下内置 woff2/ttf，权重大 100–850），西文与数字同字族。
- 协议要求：在「关于」页注明 *本应用使用 vivo Sans 字体*，不单独分发字体文件。
- 支持系统动态字号（`sp`，所有文字随 `fontScale` 缩放，布局不得截断）。

| 角色 | 字号 | 字重 | 行高 | 用途 |
|---|---|---|---|---|
| `displaySmall` | 28sp | 700 | 36sp | 值班牌大字 / 月度金额 |
| `headlineSmall` | 22sp | 600 | 30sp | 页面大标题 |
| `titleLarge` | 20sp | 600 | 28sp | 顶栏标题 |
| `titleMedium` | 17sp | 600 | 24sp | 卡片标题、小标题 |
| `titleSmall` | 15sp | 600 | 22sp | 列表项主文字、按钮 |
| `bodyLarge` | 16sp | 400 | 24sp | 正文 |
| `bodyMedium` | 14sp | 400 | 22sp | 辅助正文、表格 |
| `labelLarge` | 14sp | 500 | 20sp | 按钮 / 页签 |
| `labelMedium` | 12sp | 500 | 16sp | 角标、图例、注释 |
| `labelSmall` | 11sp | 500 | 14sp | 最小辅助信息（仅短文本） |

数字规范：金额、小时、倒计时使用**等宽数字**（`tnum`），避免跳动；混排中英文由 vivo Sans 自身排版引擎处理。

### 2.3 形状（圆角）

OriginOS 实测四档 + 硬件 R 角，Compose `Shapes` 一一对应：

| Token | 值 | Compose `RoundedCornerShape` | 用途 |
|---|---|---|---|
| `shapeSmall` | 12dp | `12.dp` | 班次块、标签、角标、输入框 |
| `shapeMedium` | 18dp | `18.dp` | 卡片、列表容器、统计卡 |
| `shapeLarge` | 24dp | `24.dp` | 底部抽屉顶部、大卡片 |
| `shapeXLarge` | 32dp | `32.dp` | 全屏模态面板、对话框 |
| `shapePill` | 50% | `CircleShape` / `50%` | 胶囊页签、开关、FAB |
| `shapeIndicator` | 8dp | `8.dp` | 右下角 / 顶部小标记（比 S 更小一档，仅用于 ≤24dp 装饰） |

真机核对（§9）：系统设置卡片、日历事件卡均实测约 18dp 档（`M`），与上表一致；列表行 / 网格这类连续项用 `shapeSmall` 或不描圆角。

规则：同屏圆角不超过 3 档；嵌套圆角保持同心（外圆角 = 内圆角 + 内边距）；高密度区（矩阵）用 `shapeIndicator` 或直角。

### 2.4 间距与网格

| Token | 值 | 用途 |
|---|---|---|
| `space1` / `space2` / `space3` | 4 / 8 / 12dp | 图标与文字、标签间距、紧凑内边距 |
| `space4` / `space5` / `space6` | 16 / 20 / 24dp | 卡片内边距、页面左右边距（默认 20dp）、区块间距 |
| `space8` | 32dp | 大留白、空状态上下呼吸 |

- 栅格断点（HIG）：`<524dp` 4 列、`524–919dp` 8 列、`≥920dp` 12 列；默认页边距 20dp、列间距 8dp、宽松类型可放大一档（24/12）。
- 页面统一 `WindowInsets.safeDrawing` 内边距，避开状态栏、挖孔、手势条。
- 最小触控热区 **48dp**（HIG 无障碍要求）。

**真机量得的关键尺寸**（411×905dp 窗口，密度 3.5px/dp，详见 §9）：

| 对象 | 实测 | 建议 Token |
|---|---|---|
| 页面左右边距 | 20dp | `pageMargin = 20dp` |
| 卡片宽度 | 371dp（411 − 2×20） | 填满内容宽度 |
| 顶栏高度 | 64dp；返回按钮 38.3dp（≈40dp）圆形底 | `topBarHeight = 64dp` |
| 分组小标题到卡片 | 12dp；小标题左缩进 24dp | `space3` |
| 设置列表行高 | 54dp（带开关 50dp / 54dp） | `listRowMinHeight = 54dp` |
| 行内文字左边距 | 34dp（含 24dp 图标时图标在 34dp） | — |
| 行尾箭头 | 10×24dp，距右边 24dp | — |
| 卡片内左右留白 | 34dp（行）/ 24dp（分组标题） | `space5`+`space3` |

### 2.5 深度与材质（L1–L4）

| 层级 | 效果 | 使用对象 |
|---|---|---|
| L0 画布 | 无阴影 | 页面背景 `surfaceDim` |
| L1 | 卡片 1dp 结构边线，无阴影 | 统计卡、待办卡、设置卡 |
| L2 | 轻微投影（elevation 2dp）+ 1dp 边线 | 吸底操作栏、悬浮条 |
| L3 | 投影 6dp + 背景调光 / 模糊 | 底部半模态抽屉（`ModalBottomSheet`）、菜单 |
| L4 | 投影 12dp + 背景模糊 | 全屏模态、确认对话框 |

- 阴影保持「轻柔干净」，禁止多层堆叠重阴影。
- Android 侧模糊用 `Modifier.blur` / 系统 RenderEffect 时须提供**性能降级**：低端机与「减少动态效果」开启时改回纯色表面 + 边线。
- L3/L4 覆盖层统一「遮罩 + 圆角」（顶部 24dp / 四周 32dp），与 HIG 面板规范一致。

### 2.6 动效（原子动效 → Compose）

| Token | 规格 | 场景 |
|---|---|---|
| `springFast` | `Spring(dampingRatio = 0.85f, stiffness = 900f)` | 点击反馈、开关、chip 选中 |
| `springDefault` | `Spring(dampingRatio = 0.8f, stiffness = 420f)` | 抽屉开合、页签指示条、卡片展开 |
| `springSlow` | `Spring(dampingRatio = 0.85f, stiffness = 220f)` | 页面间共享元素、翻月滑动归位 |
| 淡入淡出 | `tween(180ms, FastOutSlowIn)` | 内容切换兜底、列表项变化 |

- 一切可打断：手势驱动的抽屉 / 滑动用 `AnchoredDraggable` 或 `draggable` + Spring 归位，继承手势速度。
- 遵循 `Settings.Global.ANIMATOR_DURATION_SCALE = 0` / 无障碍「减弱动态效果」时切换为微淡入淡出。
- 夜间班次跨零点等「状态切换」不做夸张动效，只做数值淡入替换。

---

## 3. 信息架构与导航

### 3.1 一级结构（三个 Tab）

```
┌──────────────────────────────┐
│  TopAppBar：月份 ‹ 2026-12 › 回到本期  [导出][导入] │
├──────────────────────────────┤
│                              │
│          页面内容区           │
│                              │
├──────────────────────────────┤
│  [全员矩阵]   [月度概览]   [设置]  │
└──────────────────────────────┘
```

| 一级入口 | 内容 | 默认落地 |
|---|---|---|
| 月度概览 | 值班牌 + 个人月历 + 待办 + 四块统计 | ✅ 首屏 |
| 全员矩阵 | 今日三格概览条 + 矩阵（横向滚动） | |
| 设置 | 人员配置 / 个人资料 两个分段页签 | |

- 导航栏形态：`<600dp` 用 **NavigationBar**（图标 + 短文字，轮廓→填充表示选中）；`≥600dp` 改用 **NavigationRail / NavigationDrawer**，沿用同一套导航语义。
- 顶栏职责：月份切换、导出 / 导入两个辅助入口；不放低频设置。
- 班序 / 成员 / 分组等属于「设置」内部层级，用 `NavHost` 二级页面（带返回的 TopAppBar），不挤进底部栏。

### 3.2 窗口适配

| 宽度 | 布局 |
|---|---|
| 紧凑 `<600dp` | 单列；概览页垂直滚动；矩阵横向滚动、姓名列 sticky |
| 展开 `600–919dp` | 概览页双列（日历 + 待办并排，统计 2×2）；导航改 rail |
| 沉浸 `≥920dp` | 复用展开布局并限宽居中（约 840dp），导航为常驻抽屉 |

---

## 4. 页面设计

### 4.1 月度概览（默认页）

自上而下：

1. **值班牌**（`surfaceInverse` 深青块，`shapeLarge` 24dp）：
   - 第一列：现在 / 下一班 + 倒计时（等宽数字），班次名可点开当天改班表。
   - 第二列：本月六班天数（白 / 夜 / 休 / 白特 / 夜特 / 法定），0 天也显示，格位不跳。
   - 第三列：今天日期 + 农历 + 待办条数。
   - 底部：整期节奏条（六色色点）。
2. **个人月历**（`shapeMedium` 卡片）：
   - 7 列 × 5–6 行，格内：日期 + 农历角标 + 班次块；右上角加班橙标 / 「法」标并排；左下角待办小圆点；非本期日期压暗且不可点。
   - 点格子 → 半模态底部抽屉（班次 → 加班 chips + 数字 → 法定 → 仅事假时显示半天/一天）。
3. **待办卡片**（宽屏时右侧并排，窄屏时在日历下方）：
   - 本月待办按日期分组，每条前 `Checkbox` 可直接勾选；便笺底色六选一、完成后保留底色 + 文字划线；新增入口为卡片右上角「+」或底部输入条。
4. **四块统计**（`shapeMedium` 卡片，2×2；窄屏 1 列）：
   - 本月概览（六格天数，和 = 本期天数，右侧加班合计 / 事假小时）
   - 加班分布（横向柱状图或紧凑纵柱，色与班次一致）
   - 薪资计算（基本项 / 加班工资含夜班津贴 / 扣款项 → 应发 / 实发）
   - 每日明细（仅有加班的日子；内部滚动，表头吸顶，合计行固定在底部）

### 4.2 全员矩阵

1. **今日概览条**：白班（含白特）/ 夜班（含夜特）/ 休息 三格；每格人数 + 最多三人姓名摘要；点开 `ModalBottomSheet` 看完整名单（窄屏不做贴格浮层）。
2. **工具行**：视图切换（分段控制：按班次 / 按姓名）+ 分组筛选（胶囊页签：全部 / 各分组 / 未分组）。
3. **矩阵网格**：
   - 表头吸顶；姓名列（约 88dp）横向滚动时 sticky；今天列用加深底色。
   - 格子只显示班次单字，无任何额外标记；行 / 列点击聚焦（加深底色，只聚焦一个）。
   - 虚线 / 实线细边分隔；格宽 ≥28dp 时单字 12sp 可读。
   - 点格子 → 半模态底部抽屉（仅 6 个班次色块 + 「恢复默认 / 取消 / 保存」；若已有加班且新班次不支持加班，显示黄色提示将清除）。
4. **图例**：六色图例紧随矩阵下方，随内容滚动。

### 4.3 设置

- 顶部分段控制页签：**人员配置 / 个人资料**（状态保存在 `SavedStateHandle`，切页不丢草稿）。
- 人员配置：班序（20 条内置折叠只读 + 自建列表，24 格编辑器）、成员（分组 tab + 列表 + 排序模式 + 从 Excel/CSV 导入）、分组管理。
- 个人资料：本人姓名 / 班序 / 岗位、薪资四项、外观（跟随系统 / 浅色 / 深色）、备份（导出 / 导入 JSON v5）、清空数据。
- 危险操作统一用 L4 对话框：写明影响条数，删除自建班序要求输入名称确认。

### 4.4 首开向导

仅成员为 0 时出现：填本人 → 加同事（可跳过）→ 确认进入。全屏模态面板（L4），底部固定「上一步 / 下一步」，不提供关闭按钮但允许系统返回。

---

## 5. 组件清单与 Compose 映射

| 设计组件 | OriginOS 对应 | Compose 基座 | 说明 |
|---|---|---|---|
| 顶栏 `AppTopBar` | 标题栏 | `TopAppBar` + `IconButton` | 头部返回 / 中部月份切换 / 尾部导出导入 |
| 底部导航 `BottomBar` | 导航栏 | `NavigationBar` / `NavigationBarItem` | 轮廓图标→填充图标 |
| 分段页签 `SegmentedTabs` | 分段控制页签 | 自绘 `Row` + `spring` 指示器（或 `SingleChoiceSegmentedButtonRow`） | 设置分页、矩阵视图切换 |
| 胶囊筛选 `FilterChips` | 胶囊型页签 | `FilterChip`（改形状 token） | 分组筛选 |
| 下划线页签（可选） | 下划线型页签 | `TabRow` + `Tab` | 如需二级内容切换 |
| 卡片 `SectionCard` | 圆角矩形容器 | `Surface(shape = shapeMedium, border = 1dp outline)` | 统计 / 待办 / 设置分组 |
| 列表项 `ListRow` | 列表 | `ListItem` 或自绘 `Row` | 主文字 + 辅助文字 + 尾部操作 |
| 半模态抽屉 `HalfSheet` | 半模态面板 | `ModalBottomSheet`（`shapeLarge` 顶部圆角） | 改班、加班、待办编辑 |
| 全页模态 `FullModal` | 全页 / 全屏模态面板 | 全屏 `Dialog` 或 `NavHost` 页面 | 向导、24 格编辑器 |
| 对话框 `AppDialog` | 弹出框 | `AlertDialog`（`shapeXLarge`） | 确认、危险操作、换人 |
| 按钮 `AppButton` | 通用按钮 | `Button` / `FilledTonalButton` / `OutlinedButton` / `TextButton` | 每区一个主操作 |
| 图标按钮 `IconAction` | 图标按钮 | `IconButton` | 仅含义明确时使用 |
| 开关 `AppSwitch` | 开关 | `Switch` | 外观、窗口偏好 |
| 输入框 `AppTextField` | 输入框 | `OutlinedTextField` | 薪资、姓名、加班小时 |
| 单选 / 复选 | 单选与多选 | `RadioButton` / `Checkbox` | 法定是/否、待办完成 |
| 滑动条 `AppSlider` | 滑动条 | `Slider` | 加班小时微调（0.5 步长） |
| 数字步进器（项目自有） | — | 自绘 `Row`（− / 数值 / +） | 加班 0.5h 步长，触控 48dp |
| 提示条 `AppSnackbar` | 即时反馈 | `Snackbar` / `SnackbarHost` | 窗口底部居中，2.6–8s，可手动关 |
| 空状态 `EmptyState` | 空状态 | 图标 + 标题 + 说明 + 可选主按钮 | 无成员 / 无待办 / 无加班明细 |
| 班次色块 `ShiftChip` | — | `Surface(shapeSmall, toneBg)` + 单字 | 矩阵、图例、统计共用 |
| 六色图例 `ShiftLegend` | — | 自绘流式 `Row` | 始终与矩阵同时出现 |

图标：优先使用 **Material Symbols（Outlined 常规 / Filled 选中）**，尺寸遵循 24dp 基准网格；因 vivo Symbols 为系统私有字体，第三方 App 不直接引用。所有纯图标入口必须带 `contentDescription`。

---

## 6. 关键交互约定

1. **改班一律走半模态抽屉**（不再用桌面式居中弹层）；抽屉内提供「保存 / 取消」，点遮罩与系统返回等价于取消。
2. **底部操作栏吸底**，始终给主要操作留出 48dp 热区并避开手势条；键盘弹出时（输入加班小时、待办文字）内容随 `imePadding()` 上移。
3. **危险操作**：删除成员 / 自建班序 / 清空数据 → 对话框写明条数与后果，确认按钮用 `danger`，取消为默认焦点。
4. **导入 / 导出**：Android 用系统文件选择器（SAF `OpenDocument` / `CreateDocument`），不申请宽泛存储权限；导入结果用 Snackbar 报告成功条数 / 跳过原因。
5. **反馈**：所有写操作即时落盘 + Snackbar；不弹阻塞式成功提示。
6. **手势**：左右滑动翻月（与日历方向一致），滑动中显示相邻月份预览，松手按 Spring 归位；不实现与系统边缘手势冲突的自定义返回手势。

---

## 7. 无障碍与适配

- 所有文字 ≥ WCAG AA：正文 4.5:1，大字 / 图形 3:1；深浅两套分别验证。
- 最小触控热区 48dp；相邻可点目标间距 ≥8dp。
- 颜色不单独表意：班次 = 颜色 + 单字 + 图例；警示色必配图标或文字；加班 / 法定 / 待办各有文字性角标。
- `contentDescription` 覆盖所有图标按钮与矩阵格子（如「12月3日 周四 白班」）。
- 支持动态字号 200% 不截断：关键数值用自动换行 / 最大行数 + 省略前先换行。
- 遵循系统「移除动画」与「高对比度」偏好。

---

## 8. Android 工程落地结构

```
app/src/main/java/com/huawenda/shift/
├── ui/
│   ├── theme/          Color.kt Type.kt Shape.kt Dimens.kt Motion.kt ShiftColors.kt Theme.kt
│   ├── components/     第 5 节各组件与弹层（WebComponents / OriginComponents / OriginPolished / GroupTabs …）
│   ├── overview/       OverviewScreen（值班牌 / 月历 / 待办 / 四块统计）
│   ├── matrix/         MatrixScreen 及矩阵网格
│   ├── settings/       SettingsScreen / PatternSection / MemberSection
│   ├── wizard/         WizardScreen
│   └── AppViewModel.kt
├── domain/             纯 Kotlin 规则（shift / pattern / period / rules / stats / backup / calendar / importer / roster）
├── data/               RosterRepository + DataStore 单键 JSON + SAF 备份 + CSV/XLSX 解析
└── MainActivity.kt
```

- 业务规则全部放 `domain/`（纯 Kotlin、可 JVM 单测），Compose 层只做展示。
- 备份格式固定 **v5**（`domain/backup/BackupCodec.kt`），由单测覆盖字段级读写往返。
- 组件 `@Preview` 覆盖浅 / 深 / 大字号三态。

---

## 9. 真机实测补充（vivo V2408A · OriginOS 17）

采集方式：`adb exec-out screencap` + `uiautomator dump`，系统分辨率 1440×3168、密度 560dpi（3.5px/dp），换算逻辑窗口约 **411×905dp**。截图存于 `docs/android-ref/screens/`（缩至 540 宽，仅作规范参照）。

| 截图 | 覆盖的组件 / 规范点 |
|---|---|
| `01-settings-display.png` | 设置分组卡、单选卡片、SeekBar、Switch、禁用行、小标题层级 |
| `02-settings-sound.png` | 图标 segmented control、多行滑块、带副标题的列表行、开关行 |
| `03-calendar-list.png` | 分段页签（年/月/周/日/日程）、筛选胶囊、空态卡、事件卡、悬浮胶囊底栏 + FAB |
| `04-control-center.png` | 控制中心：动态透彩大磁贴、圆角方形开关、滑块磁贴、实时模糊背景 |
| `05-control-center-edit.png` | 编辑态：删除角标、虚线分组容器、底部「添加」 |
| `06-recents.png` | 最近任务堆叠卡片、背景虚化、圆角、关闭按钮 |
| `07-volume-panel.png` | 音量胶囊、静音独立胶囊、侧边贴边布局 |

### 9.1 实测尺寸（px ÷ 3.5 = dp）

| 对象 | 实测 dp |
|---|---|
| 顶栏 | 高 64；返回圆按钮 38.3（≈40）；标题左起 68.3 |
| 页面边距 | 20 |
| 卡片宽度 | 371.4 |
| 设置行高 | 54；行文字起点 34；行尾箭头 10×24，距右 24 |
| Switch | 46.3×46.3（热区整行 371.4×50） |
| SeekBar | 轨道区 18 高；滑块拇指标注区约 24；两侧端点图标 24×24；轨道左右距内容 38 |
| 日历分段页签 | 每段 66×30，共 5 段；文字约 15sp |
| 日历事件卡 | 高 82.3（单行事件）/ 64（空态）；宽 371.4；圆点 10×10，距左 16.9 |
| 列表项文字 | 主文字约 15sp；小字约 12sp（分组标题 h≈17.4） |
| 状态栏 | 约 38dp（内容从 y=38 起） |

### 9.2 对第 2、5、6 节的修订 / 佐证

1. **页面节奏以 20dp 为边距、8dp 为栅格**——真机完全一致，卡片直接铺到 411−40=371dp，没有额外嵌套边距。
2. **列表行高 54dp、开关整行可点**：`ListRow` 不用 48dp 默认最小高度，统一 `minHeight(54.dp)`，`toggleable` 包整行。
3. **卡片、事件卡是 18dp 圆角**（`shapeMedium`），卡片底为纯白，背景为浅灰 `#F3F5F7` 档，靠底色差 + 极轻边线分层，**没有投影**（与 §2.5 L1 一致）。
4. **分段页签是「灰底胶囊槽 + 白色选中块」**：槽高 30dp、选中块为胶囊，和各段等宽（66dp）。项目里「设置页两个 tab」「矩阵视图切换」可直接照此实现，比 Material 默认 `SegmentedButton` 更贴近 OriginOS。
5. **底部导航在 vivo 自家应用里可以是「悬浮胶囊」**（日历：左侧胶囊双项 + 右侧独立圆形 FAB）；但 HIG 导航栏条目要求一级导航用 NavigationBar。本项目取折中：一级三 Tab 用标准底部导航栏；FAB / 主操作独立成圆形按钮放右下，不与导航混排。
6. **悬浮层材质是「实时模糊 + 透彩 + 高光边」**：控制中心磁贴、桌面 Dock、最近任务卡都是半透明磨砂，背景色透出并提亮。Compose 对应 `Surface` + `Modifier.blur`（API 31+）或 `graphicsLayer` + 半透明底；低端 / 关闭高级材质时退化为不透明 `surface`。
7. **圆角方形图块（QS 开关）与胶囊图块的圆角约 18–22dp**，图标 24dp 居中；我们的班次选择块、快捷选项可沿用「圆角方形 + 24dp 图标 + 下方 12sp 标签」的结构。
8. **大数字排版**：天气、日历的年份用 28–34sp 粗体，数字等宽；对应 `displaySmall` 档可上调到 30sp 用于值班牌倒计时。
9. **底部操作使用悬浮胶囊 / 圆形按钮并避开手势条**（距底约 16dp + 手势区），比通栏按钮更轻；确认类主操作仍建议通栏或大胶囊，保证热区 ≥48dp。
10. **动画基调为弹簧 + 模糊过渡**：最近任务堆叠与退出、控制中心展开均带背景渐进模糊与卡片位移，印证 §2.6 采用 Spring + 可打断方案。

### 9.3 采集脚本（可复现）

```bash
adb exec-out screencap -p > out.png                       # 原图 1440×3168
adb shell uiautomator dump /sdcard/ui.xml                 # 需 MSYS_NO_PATHCONV=1
adb exec-out cat /sdcard/ui.xml > ui.xml                   # 解析 bounds 换算 dp
```

> 说明：真机截图中含系统状态栏与个人设备信息，仅用于内部设计参照；如不希望入库，可直接删除 `docs/android-ref/` 目录，不影响本文其余内容。
