# 动效规范（Motion）

> 适用范围：`android/` 全部界面与交互。动效 token 在 `ui/theme/Motion.kt`（`AppMotion`），具体组件在 `ui/components/` 与各页面。
> 本文描述**目标规范**与**现状差距**两部分：第 2 节的 token 与第 4 节的分组件规格是标准；第 5 节记录当前实现与目标的偏差及整改优先级。

---

## 1. 动效原则

1. **轻、快**：动效只用来解释「从哪来、到哪去、什么被选中」，不做装饰。常规交互 120–240ms，弹簧在 300ms 内视觉收敛，单次不超过 400ms。
2. **位置变化用弹簧，显隐用缓动**：
   - 元素位置 / 宽度 / 缩放这类空间变化 → 弹簧（`spring*`），有物理惯性、可打断；
   - 透明度 / 颜色 / 淡入淡出 → tween + `FastOutSlowInEasing`（`fade*`）。
3. **同一手势下只有一个主角**：切换 Tab 时只让选中指示块滑动，内容不跟着横滑；弹层展开时内容动、遮罩只做淡入淡出。同一屏同时运动的元素不超过 2 组。
4. **克制**：不做循环装饰动画（无 shimmer / 呼吸灯 / 自动轮播）；不做大位移横滑；缩放范围限定 0.96–1（弹层）与 0.86–1（开屏图形）；不做回弹超过 8% 的弹簧（`dampingRatio ≥ 0.62`，仅开屏图形例外允许 0.62）。
5. **可打断、可跳过**：使用 `animate*AsState` / `Animatable` 声明式动画，不手写 `onDraw` 帧循环；遵循系统「动画时长缩放」设置（系统关闭动画时动效应退化为瞬时完成）。
6. **保持布局稳定**：动效只改 `offset / graphicsLayer / alpha`，不通过改变占位高度做动效；弹层内容切换保持固定高度（如改班弹层的「班次 / 待办」）。

---

## 2. Token 体系（`ui/theme/Motion.kt` → `AppMotion`）

### 2.1 现状 token 与目标清单

| Token | 参数 | 用途 | 现状 |
|---|---|---|---|
| `fadeFast` | `tween(160ms, FastOutSlowInEasing)` | 颜色 / 小面积透明度 / 内容 Crossfade | 已定义，**未使用** |
| `fadeMedium` | `tween(240ms, FastOutSlowInEasing)` | 较大内容区淡入淡出、开屏图形淡入 | 已定义，**未使用** |
| `fadeSlow` | `tween(320ms, FastOutSlowInEasing)` | 大范围遮罩 / 整页切换（规划新增） | 未定义 |
| `springFast` | `spring(dampingRatio = 0.82, stiffness = 900)` | 小元件状态：勾选、图标切换、按压回弹 | 已定义，**未使用** |
| `springDefault` / `springDefaultDp` / `springSize` / `springOffset` | `spring(dampingRatio = 0.80, stiffness = 420)`（Float / Dp / IntSize / IntOffset） | 选中指示块滑动、列表移动、展开收起高度、弹层内容缩放、一级页切换位移 | `springDefaultDp` 已用于底栏 / 分组页签 / Segmented；`springSize` 用于待办增删的展开收起；`springOffset` 用于一级页切换位移（与指示块联动）；`springDefault` 未用 |
| `springSlow` | `spring(dampingRatio = 0.85, stiffness = 220)` | 大容器展开 / 收起（Sheet、可展开区域） | 已定义，**未使用** |
| `springBouncy` | `spring(dampingRatio = 0.62, stiffness = StiffnessMediumLow)` | 仅开屏图形入场（规划新增，替换 `MainActivity` 内联参数） | 未定义，开屏写了内联 |
| `SPRING_STIFFNESS_DEFAULT` | `Spring.StiffnessMediumLow` | 历史常量，已被 `spring*` 覆盖 | **0 引用**，建议删除 |
| `splashHoldMs = 450` | `Long` | 品牌开屏最短展示时间（规划新增） | 硬编码在 `MainActivity` |
| `splashCrossfade` | `tween(260ms)` | 开屏 → 应用淡入（规划新增） | 硬编码在 `MainActivity` |

> 约定：**禁止**在页面/组件里直接写 `tween(…)`、`spring(dampingRatio = …)`、`Animatable(0.86f)` 这类魔法数；一律引用 `AppMotion` 中的命名 token。

### 2.2 时长阶梯

| 级别 | 时长 | 典型场景 |
|---|---|---|
| 按压反馈 | 80–120ms | ripple 扩散、按钮按下态 |
| 微交互 | 160ms（`fadeFast`） | 颜色变化、图标切换、Segmented 选中、小范围淡入淡出 |
| 常规 | 240ms（`fadeMedium`） | 内容区切换（Tab、月份）、开屏图形淡入 |
| 较大 | 320ms（`fadeSlow` / `springSlow`） | 底部 Sheet 滑入、整页切换 |
| 开屏专用 | 260ms 淡出 + 最短停留 450ms | 开屏 → 应用主体 |

**退出比进入快**：主动关闭（对话框取消、提示条消失）使用进入时长的约 0.75 倍（如进入 240ms → 退出 160ms）。

---

## 3. 通用编排规则

1. **方向语义**：
   - 选中 / 就位类（Tab 指示块、列表重排）→ 位置用弹簧，**宽度、位移共用同一 `SpringSpec`**，保证同步收敛。
   - 层级出现（Dialog / Sheet）→ 遮罩先淡入（`fadeFast`），内容随后（可延迟 20–40ms，或同帧用弹簧缩放）。
   - 内容替换（Tab 内容、翻月）→ 仅淡入淡出（`fadeFast`），不做横/纵大位移。
2. **距离上限**：内容淡入附带位移 ≤ 8dp；Sheet 从底部滑入，位移等于自身高度；Dialog 缩放 0.96 → 1；开屏图形 0.86 → 1。
3. **首次进入不播动画**：依赖测量结果的滑动指示器（底栏、分组页签）必须「量出宽度后才挂载指示块」，保证首次进入直接落在目标位置；只有用户切换时才做滑动。
4. **状态保持优先**：切页再切回不重播入场动效，依赖 `rememberSaveableStateHolder` 保留滚动与筛选状态（见 `MainActivity`）。
5. **按压反馈**：
   - 普通按钮 / 可点行保留 Material 水波纹（裁剪到组件圆角），不做额外缩放；
   - **带滑动选中块的控件**（`AppBottomBar`、`GroupTabs`）关闭 ripple（`indication = null`），滑块本身即反馈；
   - 纯聚焦型点击（如点击输入框、点击空白清焦）不加水波纹。
6. **主题切换**：瞬时生效，不做颜色过渡（避免大面积重绘掉帧）。
7. **加载态**：静态骨架占位，不做脉冲 / 闪烁。
8. **无障碍**：Compose 动画会跟随系统「动画时长缩放 / 移除动画」；验收时需在开发者选项关闭动画确认界面仍可用（内容瞬时到位，不依赖动画完成状态）。

---

## 4. 分组件 / 分场景规格

| 场景 / 组件 | 当前实现 | 目标规格 | Token | 优先级 |
|---|---|---|---|---|
| 冷启动开屏（系统 Splash → `SplashBrand` → 应用） | 系统 Splash 深青底；Compose 品牌开屏图形 0.86→1 弹簧放大淡入；最短 450ms；`Crossfade(260ms)` 进入应用；仅冷启动展示 | 保留，魔法数收进 token | `springBouncy`、`fadeMedium`、`splashHoldMs`、`splashCrossfade` | P0（token 化） |
| 底部导航选中块 `AppBottomBar` | 位置/宽度弹簧滑动，无 ripple，首次挂载不动画 | 保持现状 | `springDefaultDp` | — |
| 分组页签 `GroupTabs` | 选中胶囊位置/宽度弹簧滑动，无 ripple；首次进入不播 | 保持现状 | `springDefaultDp` | — |
| 分段控件 `AppSegmented`（视图切换、人员配置、是/否等） | 选中墨色块**瞬时切换**，选中有默认 ripple | 选中块像页签一样在轨道内滑动（位置+宽度弹簧），文字颜色 `animateColorAsState` 160ms；关闭 ripple（滑块即反馈） | `springDefaultDp`、`fadeFast` | P1 |
| 顶部/概览/矩阵切月（`AppTopBar` 月份胶囊 + 页面内容） | 内容瞬时替换 | 月份文字淡入淡出 160ms（不横滑）；页面数据区 `Crossfade(160ms)`，矩阵「今日概览条」占位切换一并淡入 | `fadeFast` | P1 |
| 底部 Tab 切换（矩阵 / 概览 / 设置） | 内容**硬切**；仅 `SaveableStateHolder` 保住状态 | `AnimatedContent`：内容沿底栏指示块滑动方向轻移 20dp（新页自对应侧滑入、旧页反向让出），位移弹簧与指示块同参数（0.80 / 420）同帧起止；淡入 `fadeMedium`、淡出 `fadeFast`；状态保持不回放动画 | `springOffset`、`springDefaultDp`、`fadeMedium`、`fadeFast` | P1 |
| 开屏兜底加载态 | 已移除转圈，仅品牌开屏 | 不再出现旋转进度圈 | — | — |
| 弹窗 `AppDialog` 及各类自定义 `Dialog` | 平台默认动画（各机型不一致） | 统一：遮罩 `fadeFast`；内容缩放 0.96→1 + 淡入（`springFast`，可叠加 alpha 160ms）；退出 120ms 淡出 + 缩到 0.98 | `fadeFast`、`springFast` | P1 |
| 底部选择弹层 `SelectOptionSheet` | `Dialog` 平台默认 | 与 M3 `ModalBottomSheet` 统一从底部滑入：内容 `springSlow`（或 300ms `FastOutSlowInEasing`），遮罩 `fadeFast` | `springSlow`、`fadeFast` | P1 |
| 今日名单 `ModalBottomSheet`（矩阵页） | M3 默认时长/曲线 | 与上统一：内容 300ms 滑入、遮罩 160ms；拖拽关闭保留默认弹簧 | `springSlow`、`fadeFast` | P2 |
| 改班弹层内页签（班次 / 待办） | 内容**硬切**（高度已固定等高） | 内容 `Crossfade(fadeFast)`，弹层外框尺寸不变 | `fadeFast` | P1 |
| 日历日期点击 / 矩阵行列聚焦 | 背景色瞬时切换 | 背景色 `animateColorAsState(fadeFast)`，不动布局 | `fadeFast` | P2 |
| 待办增删 / 勾选 | 瞬时出现、消失、打勾 | 新增：淡入 + 纵向展开（`fadeFast` + `springDefault`）；删除：淡出 + 收起（`fadeFast`，退出更快 120ms）；勾选：对勾图标 0.8→1 弹簧 | `fadeFast`、`springDefault`、`springFast` | P2 |
| 成员排序弹层 `MemberSortDialog` | reorderable 库默认位移 | 拖动项抬起：`scale 1.02` + 阴影加深（160ms）；其余项让位 `springDefault`；松手归位 `springDefault` | `springDefault`、`fadeFast` | P2 |
| 提示条（`notice` Surface） | 瞬时出现/消失 | 淡入 + 上移 8dp（`fadeFast`）；消失淡出 160ms | `fadeFast` | P2 |
| 矩阵概览条占位（非当月） | 静态骨架块 | 保持静态，不做闪烁 / 呼吸 | — | — |
| 页面切换（无 Navigation 库，单 Activity） | 直接替换 Composable | 与「底部 Tab 切换」同一条；不做平台 Activity 转场 | `fadeFast` | P1 |

> 颜色/背景类的 `animateColorAsState` 属于 tween 类（`fadeFast`），不要用弹簧。

---

## 5. 全盘审计：现状与差距

审查范围：`MainActivity.kt`、`ui/components/`、`ui/overview|matrix|settings|wizard/`、`ui/theme/Motion.kt`。结论：**目前只有「滑动选中块」与「开屏」两类自定义动效，其余全部依赖平台/M3 默认或瞬时切换，尚未成体系。**

| # | 发现 | 证据 | 影响 |
|---|---|---|---|
| A1 | `AppMotion` 6 个 token 中 5 个 0 引用；`SPRING_STIFFNESS_DEFAULT` 也是 0 引用 | `Motion.kt`；全局 grep 只命中 `springDefaultDp`（`BottomBar.kt`、`GroupTabs.kt`） | token 形同虚设，无法约束实现 |
| A2 | 开屏动效硬编码绕过 token | `MainActivity.kt`：`tween(260)`、`spring(dampingRatio=0.62, StiffnessMediumLow)`、`Animatable(0.86f)`、`450L` | 改一处参数要改代码；与其他动效节奏不统一 |
| A3 | 一级页切换无过渡 | `MainActivity.kt` 的 `when (tab)` 直接替换；`Crossfade` 只用于开屏 | 页面切换生硬 |
| A4 | 同属「选项卡」的 `AppSegmented` 与 `GroupTabs`/`AppBottomBar` 体验分裂：前者瞬时切换 + 默认 ripple，后者弹簧滑动 + 无 ripple | `AppControls.kt` `AppSegmented` 直接改背景；`BottomBar.kt`/`GroupTabs.kt` 用 `animateDpAsState` | 同类型控件动效语言不一致 |
| A5 | 弹层动效两套来源：`AppDialog` / 自定义 `Dialog`（平台默认）与 `ModalBottomSheet`（M3 默认），曲线/时长不一致 | `AppSurfaces.kt`、`OverviewDayEditor.kt`、`MatrixShiftDialog.kt`、`MemberDialogs.kt`、`PatternSection.kt` 直接 `Dialog(...)`；`MatrixScreen.kt` 用 `ModalBottomSheet` | 不同机型观感不同，无法统一调优 |
| A6 | 内容级状态变化全部瞬时：翻月、待办增删/勾选、弹层内页签（班次/待办）、日历/矩阵聚焦底色、提示条 | 对应文件无任何 `animate*` / `AnimatedVisibility` | 状态变化缺少因果感 |
| A7 | 列表重排无抬升反馈，仅库默认位移 | `MemberDialogs.kt` 的 `ReorderableItem` / `draggableHandle` | 拖动目标不明确 |
| A8 | 无动效文档、无验收清单；`ui-guide.md` 只列了 5 个 token 名，没有使用规则 | 本文档为首次建立 | 新人容易继续硬编码 |
| A9 | 无明显性能问题：没有循环动画、没有整页 `graphicsLayer` 动画；底栏/页签仅位移与宽度变化 | grep `rememberInfiniteTransition` 0 命中；列表项刻意避免多余 `graphicsLayer`（见 `AppControls.kt`/`MemberSection.kt` 注释） | 保持 |

### 5.1 整改顺序（建议）

| 批次 | 内容 | 说明 |
|---|---|---|
| 1（低风险） | 补齐 `AppMotion`：新增 `fadeSlow`、`springBouncy`、`splashHoldMs`、`splashCrossfade`；删除 0 引用的 `SPRING_STIFFNESS_DEFAULT`；把 `MainActivity` 硬编码改为引用 token | 纯整理，不改观感 |
| 2（体验一致性） | `AppSegmented` 选中块改为滑动 + 颜色淡变 + 去 ripple；底部 Tab 切换与月份切换用 `Crossfade(fadeFast)`；改班弹层页签 Crossfade | 一次性统一「选中 / 切换」语言 |
| 3（弹层） | 抽一个 `DialogMotion`/统一入场规格，覆盖 `AppDialog` 与所有自定义 `Dialog`；`SelectOptionSheet` 与 `ModalBottomSheet` 动效参数统一 | 改动集中、可一次验证 |
| 4（内容微交互） | 待办增删/勾选、日历与矩阵聚焦底色、成员排序抬起、提示条 | 逐项小改，注意列表项性能 |
| 5（验收） | 在真机开发者选项里把动画时长缩放设为 0.5× / 关闭各走一遍，确认无卡死、无依赖动画结束的逻辑；核对无新增无限动画 | 写入验收清单 |

### 5.2 落地进展

| 日期 | 已完成 | 剩余 |
|---|---|---|
| 2026-12-23 | 批次 1 完成；批次 2 已做：`AppSegmented` 选中墨块滑动 + 文字颜色淡变 + 去 ripple、底栏 Tab 切换 `Crossfade(fadeFast)`、顶栏月份文字 `Crossfade(fadeFast)`、改班弹层「班次/待办」页签 `Crossfade(fadeFast)`；批次 3 入场：`DialogMotion.kt`（弹窗 alpha `fadeFast` + 0.96→1 `springFast`；底部弹层 alpha + 自底滑入 `springSlow`），已接入 `AppDialog`、`SelectOptionSheet`、改班弹层、矩阵改班弹层、成员排序弹层；**批次 4 已完成**：待办勾选（底色/描边 `fadeColorFast`、对勾 0.55→1 `springFast` + 淡入）、待办列表增删（`AnimatedTodoItems`：新增 `fadeFast` + 纵向展开 `springSize`；删除保留旧项至退场淡出收起完再移除，概览待办卡与改班弹层共用）、概览提示条 `AnimatedVisibility` 淡入淡出、成员排序拖动项抬起（1.02 倍 + 投影 `springFast`、底色淡变）、矩阵表头日期与成员行聚焦底色 `animateColorAsState(fadeColorFast)` | 暂缓（技术/取舍原因）：①弹窗**退场**仍随 `Dialog` 关闭瞬时消失——各调用方直接在 `onClick` 里清状态，需统一改造关闭回调才能做退场动画；②翻月内容区与矩阵概览条占位的整块 Crossfade 会与横向滚动/固定槽位布局冲突，先保持瞬时；③矩阵「今日名单」的 `ModalBottomSheet` 沿用 M3 默认滑入（节奏与 `springSlow` 接近），暂不覆写 |
| 2026-12-23（续） | 一级页切换动效与底栏联动：`MainActivity` 的切页内容由 `Crossfade` 改为 `AnimatedContent`，按底栏指示块的滑动方向做 20dp 横向轻移（`AppDimens.tabSwitchShift`）+ `fadeMedium` 淡入 / `fadeFast` 淡出；位移弹簧 `AppMotion.springOffset` 与指示块的 `springDefaultDp` 同为 0.80 / 420，同一帧启动、同节奏收敛 | 切页状态保持（`rememberSaveableStateHolder`）不变 |

---

## 6. 编码约定与自查清单

- **只用 `AppMotion`**：新增动效前先看第 2 节是否有合适 token；确实需要新节奏时先加 token 再使用，不在调用点写数字。
- **声明式优先**：`animateDpAsState` / `animateColorAsState` / `animateFloatAsState` / `Crossfade` / `AnimatedVisibility`；需要多属性同步时用同一个 `SpringSpec`（Dp/Offset 各自 `SpringSpec` 参数保持一致）。
- **测量后挂载**：依赖内容宽度的滑动指示块（底栏、页签、未来的 Segmented）必须等宽度 > 0 再挂载，避免首次进入自动滑动；首帧不播放动画。
- **列表动效**：优先 `Modifier.animateItem()`（LazyColumn 项增删/移动），避免对整个列表做 `graphicsLayer` 变换。
- **不动的场景**：主题切换、加载骨架、长列表滚动惯性、弹层高度变化（改班弹层等高固定）。
- **自查**：
  1. 动效是否只解释层级/位置/选中关系，没有装饰性循环？
  2. 是否引用了 `AppMotion` token，没有硬编码毫秒/刚度/阻尼？
  3. 首次进入页面是否不自动播放滑动动效？
  4. 切页回来是否保留了状态且不重播入场？
  5. 是否只变 `offset/graphicsLayer/alpha`，没有引发布局抖动？
  6. 退出是否比进入快？同屏运动对象是否 ≤ 2 组？
  7. 系统关闭动画时功能是否仍完整可用？

---

## 7. 变更记录

| 日期 | 变更 |
|---|---|
| 2026-12-23 | 首次建立：全盘动效审计（A1–A9）、token 体系、通用编排规则、分组件规格与 5 批整改顺序 |
