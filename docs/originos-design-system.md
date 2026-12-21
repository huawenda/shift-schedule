# OriginOS 风格 Android Compose 设计系统

> **定位**：可跨项目复用的 UI 设计规范与 Compose 实现基线，按 vivo OriginOS（HIG + OriginOS 6/7 视觉语言）整理。
> **不绑定业务**：你的应用做什么、有哪些页面，由各项目自己的设计文档决定；本文只提供「怎么看起来、动起来像 OriginOS」的规则、Token 与组件。
> **版本**：v1.0（2026-12-21）· 实测设备 vivo V2408A（OriginOS 17.0 / Android 17），参考截图见 `docs/originos-ref/`。

---

## 0. 怎么用这份文档

1. **搭主题**：抄第 2–7 章的 Token 与 Kotlin 代码，落成 `ui/theme/`（Color / Type / Shape / Dimens / Motion / Theme）。
2. **选组件**：第 9 章每个组件给出「结构 → 尺寸 → 配色 → Compose 基座」，直接照着写或封装。
3. **拼页面**：第 10 章是四类页面模板（设置页 / 列表页 / 编辑页 / 数据页）。
4. **验收**：第 12 章检查清单 + Preview 三态（浅色 / 深色 / 200% 字号）。
5. **标注可信度**：文中每条数值都带来源标记——
   - `【实测】`：从真机截图 + `uiautomator dump` 量出，或截图取色得到；
   - `【HIG】`：来自 vivo 官方设计规范文本；
   - `【推导】`：由前两者换算 / 按比例推导，换机型或新版本时需复核。
   长按 / 不同机型下数值可能有 ±1–2dp 误差。

**实测方法**（可复现）：

```bash
export MSYS_NO_PATHCONV=1
adb exec-out screencap -p > screen.png          # 分辨率 1440×3168
adb shell uiautomator dump /sdcard/ui.xml       # 节点 bounds 为物理 px
adb exec-out cat /sdcard/ui.xml > ui.xml
# dp = px ÷ (densityDpi / 160) = px ÷ 3.5
# 取色：ffmpeg -i screen.png -vf "crop=w:h:x:y" -f rawvideo -pix_fmt rgb24 - | 统计众数
```

---

## 1. 设计理念

OriginOS HIG 的三条理念【HIG】：

| 理念 | 关键词 | 落到界面 |
|---|---|---|
| **简洁** | 精简、轻量 | 一级页面收敛；一个区域只做一件事；信息分层靠留白与卡片，不靠装饰 |
| **直观** | 清晰、易懂 | 状态、操作、结果一眼可辨；颜色不单独表意；反馈即时 |
| **优雅** | 自然、舒适 | 统一圆角 / 间距梯度；柔和阴影与通透材质；Spring 动效 |

OriginOS 6 的「原子设计体系」方向【HIG/官方】：**光影空间**（边缘光、增强光、弥散光、环境光）、**渐进模糊**、**堆叠式设计**、**动态透彩材质**、**实时模糊**。可在卡片、浮层、控制中心类界面中少量借用，**以可读性优先**。

---

## 2. 色彩系统

### 2.1 色彩模型【HIG】

```
色彩
├── 主题色（Brand / Primary）  12 种系统主题色，每种 10 个色阶
├── 中性色（Neutral）          明度梯度：文本 / 背景 / 容器 / 分割线 / 状态
└── 警示色（Functional）       成功 / 警告 / 错误 / 信息
```

- 优先使用**语义 Token**，不写死色值；每个 Token 有固定用途。
- 浅色与深色是**两套独立配色**，不是简单反相；默认跟随系统，也可提供手动三态（跟随系统 / 浅色 / 深色）。
- 对比度：普通文本 ≥ **4.5:1**，大字与关键图形 ≥ **3:1**（WCAG AA）。
- 色彩空间：系统默认 **Display P3**；Compose 里用 `Color(0xFF…)` sRGB 值即可，需要广色域时再处理。

### 2.2 浅色 Token（实测值）

以下色值均从系统设置 / 日历截图直接采样得到【实测】。

| Token | 值 | 来源 | 用途 |
|---|---|---|---|
| `color.canvas` | `#F2F2F5` | 实测 | 页面画布（浅灰微冷） |
| `color.surface` | `#FFFFFF` | 实测 | 卡片 / 面板 / 输入行底 |
| `color.surfaceVariant` | `#F8F8F9` | 实测 | 圆形图标按钮底、悬浮条底 |
| `color.surfaceContainer` | `#F0F0F0` | 实测 | 分段控件槽底、滑块未激活轨道 |
| `color.surfaceSelected` | `#E6E7E7` | 实测 | 导航选中胶囊、按压态 |
| `color.divider` | `#D9D9D9` | 实测 | 列表行 1px（≈0.5–1dp）分隔线 |
| `color.textPrimary` | `#191919` | 实测 | 主文字、标题 |
| `color.textSecondary` | `#7E7E80` | 实测 | 分组小标题、次要说明 |
| `color.textTertiary` | `#B2B2B2` | 实测 | 行尾摘要（"已关闭"）、箭头 |
| `color.textDisabled` | `#BABABA` | 实测 | 禁用行文字 |
| `color.brand` | `#0079FF` | 实测 | 系统主题蓝：选中控件、滑块、链接、主按钮 |
| `color.brandDisabled` | `#5BAFFF` | 实测 | 主按钮禁用态（如"完成"未填标题时） |
| `color.danger` | `#FF4C4D` | 实测 | FAB / 警示强调（日历红、时钟红） |
| `color.success` | `#00AA5E` | 实测 | 成功 / 开启 / 正向状态（日历绿点） |
| `color.warning` | `#F4BA00` | 实测 | 提醒类强调（便签 FAB 黄） |
| `color.switchTrackOff` | `#CCCCCC` | 实测 | 开关关闭轨道（滑块白色） |
| `color.scrim` | `#000000` 40–50% | 推导 | 模态遮罩 |

实测截图：`01-settings.png`、`02-segmented-slider.png`、`03-list-tabs-fab.png`。

> 说明：采样自截图会有 ±1–2/255 的压缩 / 抗锯齿误差；`#191919`、`#7E7E80`、`#B2B2B2` 也可能源自 `#1A1A1A / #808080 / #B3B3B3`，取整即可。

### 2.3 深色 Token（建议值，未实测）

深色未在真机切换取证（避免改动测试机系统设置），下表按 HIG 原则推导【推导】：中性色改为**深灰抬升**、强调色**提高明度**、班次类语义色**降明度提饱和**，且每对前景/背景满足对比度。**接入真实深色截图后应复核。**

| Token | 值 | 用途 |
|---|---|---|
| `color.canvas` | `#0E0F12` | 页面画布 |
| `color.surface` | `#1A1C20` | 卡片 / 面板 |
| `color.surfaceVariant` | `#24262B` | 悬浮条、图标底 |
| `color.surfaceContainer` | `#2A2D33` | 分段槽、未激活轨道 |
| `color.surfaceSelected` | `#34373E` | 选中胶囊 |
| `color.divider` | `#2E3137` | 分隔线 |
| `color.textPrimary` | `#F2F2F4` | 主文字 |
| `color.textSecondary` | `#A0A3A8` | 次要文字 |
| `color.textTertiary` | `#7A7D83` | 辅助文字 |
| `color.textDisabled` | `#5A5D63` | 禁用文字 |
| `color.brand` | `#4D9BFF` | 主题蓝提亮 |
| `color.brandContainer` | `#16365F` | 品牌浅底 |
| `color.danger` | `#FF6B6C` | 危险 / 强调红 |
| `color.success` | `#3AC57D` | 成功 |
| `color.warning` | `#FFC83D` | 警告 |
| `color.switchTrackOff` | `#4A4D53` | 开关轨道 |

深色规则：
- 卡片与画布靠**明度差**（约 2 档）区分，不靠阴影；描边比画布亮一档。
- 半透明 / 模糊浮层在深色下降低不透明度，避免发灰。
- 纯黑 `#000000` 只用于 OLED 全屏媒体类场景，常规页面不用。

### 2.4 数据语义色（可选，各业务自定）

OriginOS 系统只规定「主题 / 中性 / 函数」三组；业务里需要多色分类（如日程、标签、班次）时遵循：

1. 每种语义提供 **`bg` + `ink` 一对**，浅底深墨，正文对比度 ≥4.5:1；深色模式另给一套「深底亮墨」。
2. 颜色不单独表意：永远伴随文字 / 图标 / 圆点 / 图例。
3. 低饱和、低彩度优先，避免与主色争夺注意力。
4. 一组语义色的**色相数量控制在 6–8 个**；超过时合并。

参考可行色相（浅底 / 深墨）【推导】：

| 语义 | 浅底 | 深墨 | 深色底 | 深色墨 |
|---|---|---|---|---|
| 蓝 | `#DFF3FF` | `#02689F` | `#10344A` | `#8FD8F5` |
| 深蓝（反相块） | `#1E3A5F` | `#EEF4FB` | `#1B3358` | `#A9C8F2` |
| 绿 | `#DCFCE7` | `#047857` | `#10382A` | `#7FD9A8` |
| 琥珀 | `#FFF0C2` | `#B45309` | `#3D3110` | `#F0C66E` |
| 橙 | `#FDE7C7` | `#9A3412` | `#3D2113` | `#F0A172` |
| 中性 | `#E5E7EB` | `#475467` | `#262B31` | `#B6BFC9` |

### 2.5 色彩使用规则

- 一屏只允许**一个**主色系；主色只给主操作、选中态、关键链接。
- 大面积背景只用中性色；数据色只做小色块 / 圆点 / 标签底。
- 禁止：主色大面积铺底、多个高饱和色并排竞争、用颜色单独区分状态。
- 浅 / 深切换通过「语义 Token 层」完成，组件内不写 `isDark` 分支。

### 2.6 Compose：Color Token

```kotlin
// ui/theme/Color.kt
@Immutable
data class OriginColors(
    val canvas: Color, val surface: Color, val surfaceVariant: Color,
    val surfaceContainer: Color, val surfaceSelected: Color, val divider: Color,
    val textPrimary: Color, val textSecondary: Color, val textTertiary: Color, val textDisabled: Color,
    val brand: Color, val brandDisabled: Color, val brandContainer: Color,
    val danger: Color, val success: Color, val warning: Color,
    val switchTrackOff: Color, val scrim: Color,
)

val LightColors = OriginColors(
    canvas = Color(0xFFF2F2F5), surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF8F8F9), surfaceContainer = Color(0xFFF0F0F0),
    surfaceSelected = Color(0xFFE6E7E7), divider = Color(0xFFD9D9D9),
    textPrimary = Color(0xFF191919), textSecondary = Color(0xFF7E7E80),
    textTertiary = Color(0xFFB2B2B2), textDisabled = Color(0xFFBABABA),
    brand = Color(0xFF0079FF), brandDisabled = Color(0xFF5BAFFF),
    brandContainer = Color(0xFFE3F1FF),
    danger = Color(0xFFFF4C4D), success = Color(0xFF00AA5E), warning = Color(0xFFF4BA00),
    switchTrackOff = Color(0xFFCCCCCC), scrim = Color(0x66000000),
)

val DarkColors = OriginColors(
    canvas = Color(0xFF0E0F12), surface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFF24262B), surfaceContainer = Color(0xFF2A2D33),
    surfaceSelected = Color(0xFF34373E), divider = Color(0xFF2E3137),
    textPrimary = Color(0xFFF2F2F4), textSecondary = Color(0xFFA0A3A8),
    textTertiary = Color(0xFF7A7D83), textDisabled = Color(0xFF5A5D63),
    brand = Color(0xFF4D9BFF), brandDisabled = Color(0xFF3A5E8F),
    brandContainer = Color(0xFF16365F),
    danger = Color(0xFFFF6B6C), success = Color(0xFF3AC57D), warning = Color(0xFFFFC83D),
    switchTrackOff = Color(0xFF4A4D53), scrim = Color(0x99000000),
)

val LocalOriginColors = staticCompositionLocalOf { LightColors }
```

> 若不需要完全自建配色，也可把这套值映射到 `MaterialTheme.colorScheme`（`primary=brand`、`background=canvas`、`surface=surface`、`error=danger`…），让 Material 组件默认样式跟着走。

---

## 3. 字体与排版

### 3.1 字体【HIG】

- **vivo Sans**（可变无衬线，字重 100–850，九档预设；中文 + 西文 + 多语种；中宫可变、笔画避让、交叉减细）。
- 正文 / 长文用 Regular / Medium；标题用 SemiBold / Bold；**不要伪粗体、伪斜体**。
- 支持动态字号（sp）与粗细调节；混排自动处理中英文间距。
- 开源与授权：vivo Sans **免费商用**，但需在产品内注明使用了 vivo Sans、不得改编字体、不得单独分发字体文件。
- 系统之外的兜底字体栈：`vivo Sans` → 系统默认（`FontFamily.Default`）。

### 3.2 字阶（建议，按实测尺寸校准）

真机实测参照【实测】：分组标题 ≈12sp；列表主文字 ≈15sp；行尾摘要 ≈12sp；顶栏标题 ≈20sp；日历年份 ≈30sp 粗体；天气大数字 ≈56sp 细体。

| Token | 字号 / 行高 | 字重 | 用途 |
|---|---|---|---|
| `displayLarge` | 44 / 52sp | 300–400 | 超大数据（天气温度、倒计时） |
| `displayMedium` | 32 / 40sp | 600 | 页面大数字（年份、金额） |
| `headlineSmall` | 24 / 32sp | 600 | 空状态标题 / 大标题页 |
| `titleLarge` | 20 / 28sp | 600 | 顶栏标题 |
| `titleMedium` | 17 / 24sp | 600 | 卡片标题、分组主标题 |
| `titleSmall` | 15 / 22sp | 600 | 列表项标题、按钮 |
| `bodyLarge` | 16 / 24sp | 400 | 正文 |
| `bodyMedium` | 14 / 22sp | 400 | 辅助正文、输入内容 |
| `labelLarge` | 14 / 20sp | 500 | 页签、胶囊按钮 |
| `labelMedium` | 12 / 16sp | 500 | 分组小标题、行尾摘要、角标 |
| `labelSmall` | 11 / 14sp | 500 | 最小标签（仅短文本） |

排版规则：
- 数字类（金额、时间、倒计时、表格）使用**等宽数字** `fontFeatureSettings = "tnum"`。
- 单行标题最多 1 行、正文最多 2 行，超出省略；不要靠缩小字号塞文字。
- 分组小标题左缩进 24dp【实测】，与卡片内文字（34dp）不同轴。

### 3.3 Compose：Typography

```kotlin
// 字体放入 res/font/vivo_sans_*.ttf（或下载可变字体）
val VivoSans = FontFamily(
    Font(R.font.vivo_sans_regular, FontWeight.Normal),
    Font(R.font.vivo_sans_medium, FontWeight.Medium),
    Font(R.font.vivo_sans_semibold, FontWeight.SemiBold),
    Font(R.font.vivo_sans_bold, FontWeight.Bold),
)
private val tnum = TextStyle(fontFeatureSettings = "tnum")

val OriginTypography = Typography(
    displayLarge = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Light, fontSize = 44.sp, lineHeight = 52.sp) + tnum,
    displayMedium = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp) + tnum,
    headlineSmall = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = VivoSans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)
```

> 只加载需要的几个字重（Regular / Medium / SemiBold / Bold）即可控制包体；若追求最小体积，可只内置可变字体单文件。

---

## 4. 形状与圆角

### 4.1 圆角阶梯

HIG 规范图给出的四档（按 96/132/180/222 比例）【HIG】 + 实测核对【实测】：

| Token | 值 | 对应 HIG | 典型用途 |
|---|---|---|---|
| `radius.xs` | 8dp | 装饰档 | 角标、色点底座、小标签 |
| `radius.s` | 12dp | S（96） | 班次块 / 标签 / 小输入框 / 小色块 |
| `radius.m` | 18dp | M（132） | **卡片**（设置卡片、事件卡、统计卡） |
| `radius.l` | 24dp | L（180） | 大卡片、底部抽屉顶部 |
| `radius.xl` | 32dp | XL（222） | 全屏模态顶部、对话框、面板 |
| `radius.pill` | 50% | 胶囊 | 分段选中块、筛选 chip、FAB、开关 |
| `radius.circle` | 50% | 圆形 | 头像、圆形图标按钮 |

实测：设置卡片、日历事件卡约 **18dp**；全屏编辑页顶部圆角目测 **28–32dp**；底部悬浮导航条为全胶囊（高 54dp，圆角 27dp）【实测/推导】。

### 4.2 圆角规则【HIG】

- 越靠前景（弹窗、面板、底部操作栏）圆角越大；信息密度越高（列表、网格）圆角越小或直角。
- 同一界面最多使用 **2–3 档**圆角。
- **嵌套同心**：外圆角 = 内圆角 + 内边距。卡片 18dp 内放 12dp 色块时，内边距 6dp。
- 不使用异形轮廓；胶囊、圆形、圆角矩形三种标准形。

### 4.3 Compose：Shapes

```kotlin
val OriginShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)
// 胶囊：RoundedCornerShape(percent = 50)
```

---

## 5. 间距、栅格与尺寸

### 5.1 间距阶梯（4dp 基准）

| Token | 值 | 用途 |
|---|---|---|
| `space.xxs` | 2dp | 角标内边距、图文微调 |
| `space.xs` | 4dp | 图标与标签、同组文字 |
| `space.s` | 8dp | 相邻控件、chip 间距、列间距 |
| `space.m` | 12dp | 卡片内行间、分组标题与卡片 |
| `space.l` | 16dp | 卡片内边距（紧凑）、悬浮条距边 |
| `space.xl` | 20dp | **页面左右边距**（实测 20dp）【实测】 |
| `space.xxl` | 24dp | 区块间距、小标题缩进、行尾距边 |
| `space.3xl` | 32dp | 大留白、空状态上下、模态顶部留白 |

### 5.2 实测基准尺寸（vivo V2408A，411×905dp，3.5px/dp）

| 对象 | 实测值 | Token 建议 |
|---|---|---|
| 页面左右边距 | 20dp | `pageMargin = 20.dp` |
| 卡片宽度 | 371dp（411 − 2×20） | 填满内容宽，不内嵌 | 
| 顶栏高度 | 64dp | `topBarHeight = 64.dp` |
| 顶栏返回 / 完成圆形按钮 | 38dp（建议 40dp 热区，视觉 38dp） | `iconButtonSize = 40.dp` |
| 顶栏标题左起 | 68dp（20 + 40 + 8） | — |
| 列表行高（普通 / 带开关） | 54dp / 50–54dp | `rowHeight = 54.dp` |
| 行内文字起点 | 34dp | `rowHorizontalPadding = 34.dp` |
| 行尾箭头 / 摘要距右 | 24dp；箭头 10×24dp | — |
| 卡片内文字左右缩进 | 34dp | — |
| 分组小标题缩进 | 24dp | — |
| 开关 Switch | 46×46dp，热区整行 371×50dp | 轨道 52×32dp（Material 默认）也可 | 
| SeekBar 区域 | 18dp 高；两侧图标 24dp；左右端 34dp | `sliderHeight = 48.dp` 热区 |
| 分段页签 | 每段 66×30dp，槽高 30dp | `segmentHeight = 32.dp`（建议略放大热区） |
| 列表卡片（单行内容 / 事件） | 64dp / 82dp | — |
| 悬浮底部导航条 / FAB | 高 54dp / 直径 54dp | `floatingBarHeight = 54.dp`, `fabSize = 54.dp` |
| 状态栏内容起点 | ≈38dp（按 `WindowInsets.statusBars` 自适应） | — |
| 最小触控热区 | 48dp【HIG】 | `minTouchTarget = 48.dp` |

### 5.3 栅格与断点【HIG】

| 宽度区间 | 栏数 | 默认边距 / 列间距 | 意图 |
|---|---|---|---|
| `< 524dp` | 4 列 | 20dp / 8dp | 紧凑：手机竖屏、小窗 |
| `524–919dp` | 8 列 | 24dp / 12dp（宽松档） | 扩展：横屏、折叠屏内屏、平板竖屏 |
| `≥ 920dp` | 12 列 | 32dp / 16dp（推导上限，需复核） | 沉浸：平板横屏、大窗口 |

> 实测手机宽 411dp 属 4 列档：内容宽 = 411 − 40 = 371dp，与量到的卡片宽度吻合。
> 建议代码里用窗口宽度类 `WindowWidthSizeClass` 或自定义 `windowWidth >= 600.dp` 二档（Material 断点）进行布局，HIG 三档用于精细适配。

### 5.4 Compose：Dimens

```kotlin
object OriginDimens {
    val pageMargin = 20.dp
    val topBarHeight = 64.dp
    val iconButtonSize = 40.dp
    val rowHeight = 54.dp
    val rowHorizontalPadding = 34.dp
    val sectionTitleIndent = 24.dp
    val cardRadius = 18.dp
    val cardPadding = 16.dp
    val cardGap = 12.dp
    val segmentHeight = 32.dp
    val floatingBarHeight = 54.dp
    val fabSize = 54.dp
    val minTouchTarget = 48.dp
}
```

---

## 6. 材质、深度与光效

### 6.1 深度等级（L0–L4）【HIG】

| 等级 | 表现 | 典型对象 |
|---|---|---|
| L0 | 纯画布，无阴影无描边 | 页面背景 |
| L1 | 卡片：`surface` + 无阴影（或 1dp 极浅边线） | 设置卡片、列表卡、统计卡 |
| L2 | 悬浮条 / FAB：轻柔投影（半径 8–12dp，透明度 8–12%） | 悬浮导航、FAB、吸底栏 |
| L3 | 半模态抽屉 / 菜单：阴影 12–16dp + 背景调光（scrim 30–40%）+ 可选模糊 | 底部抽屉、PopupMenu |
| L4 | 全页模态 / 对话框：更大阴影 + scrim 40–50% + 背景模糊 | 全屏编辑页、AlertDialog |

规则【HIG】：
- 阴影轻柔、干净，禁止多层重阴影；卡片层级优先用**底色差**（画布 `#F2F2F5` vs 卡片 `#FFFFFF`）而非投影。
- 背景调光保留上下文；虚化适度，不要过度到丢失空间关系。
- 同层级用同一套深度规则。

### 6.2 材质与毛玻璃（OriginOS 6/7 特征）

真机观察【实测】：
- **控制中心磁贴**（`04-control-center.png`）：大圆角（约 24dp）半透明卡片，随背景壁纸取色，带**高光边缘**与**实时模糊**；蓝色激活态（wifi / 蓝牙）用 `#0079FF` 系填充，未激活为白 15–25% 半透明 + 白色图标。
- **桌面 Dock / 悬浮条**：胶囊或大圆角条，半透明磨砂，透出壁纸颜色并略微提亮。
- **全屏编辑页**（`07-fullscreen-editor.png`）：顶部 28–32dp 圆角、浅灰底上叠纯白卡片，靠明度差和圆角表达层级。
- **最近任务**（`05-recents.png`）：卡片纵向堆叠并缩放位移，背景强模糊 + 暗化。

Compose 落地：
- **API 31+**：对浮层内容 `Modifier.blur(radius, BlurredEdgeTreatment.Unbounded)`，或对背景层模糊；配合 `Color.copy(alpha = 0.72f)` + 细白描边（`Color.White.copy(alpha = 0.25f)`，1dp）模拟高光边。
- **降级**：API < 31、低端机、开启「移除动画 / 减弱动态效果」时改不透明 `surface` + 1dp `divider` 描边。
- 可做一个 `Modifier.originGlass(level: GlassLevel)` 统一封装，避免页面各自写模糊参数。
- **不要**对长列表 / 滚动密集内容使用实时模糊，成本高且影响可读性。

```kotlin
enum class GlassLevel { None, L2, L3, L4 }

@Composable
fun Modifier.originGlass(level: GlassLevel, shape: Shape = RoundedCornerShape(18.dp)): Modifier {
    if (level == GlassLevel.None) return this
    val enabled = Build.VERSION.SDK_INT >= 31 && !reduceMotion
    return this
        .then(if (enabled) Modifier.blur((level.ordinal * 6f).dp) else Modifier)
        .background(OriginTheme.colors.surface.copy(alpha = if (enabled) 0.74f else 1f), shape)
        .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
}
```

---

## 7. 动效

### 7.1 原则【HIG：原子动效】

- **力的方向 / 速度感知 / 非线性运动**：一切运动有加减速，不做线性匀速。
- **优先 Spring 物理系统**：可打断、带**速度继承**（手势松手后动画接住手指末速度）。
- **空间连续**：「一镜到底」——共享元素 / 容器变换优先于生硬切页；「从哪来回哪去」。
- **克制**：静态足够时不要动；不要阻塞操作；关闭动画时界面仍可用。
- **包容性**：前庭障碍用户 → 用淡入淡出代替大幅位移 / 缩放，禁用视差与大面积模糊；控制闪烁频率。
- 大屏设备可略延长时长，保持跨设备速度感知一致。

### 7.2 动效 Token

| Token | 规格 | 场景 |
|---|---|---|
| `springFast` | `Spring(dampingRatio = 0.82f, stiffness = 900f)` | 按压、开关、chip 选中、图标切换 |
| `springDefault` | `Spring(dampingRatio = 0.80f, stiffness = 420f)` | 抽屉 / 弹层、指示条、卡片展开、选中胶囊滑移 |
| `springSlow` | `Spring(dampingRatio = 0.85f, stiffness = 220f)` | 翻页 / 共享元素 / 弹回归位 |
| `fadeFast` | `tween(160, FastOutSlowInEasing)` | 内容切换、占位淡出 |
| `fadeMedium` | `tween(240, FastOutSlowInEasing)` | 页面级淡入、背景调光 |

实测观察【实测】：最近任务、控制中心、全屏编辑页均使用「位移 + 缩放 + 背景渐进模糊」的组合过渡；选中态变化（分段页签、底部导航胶囊）为 Short Spring。

### 7.3 Compose：Motion

```kotlin
object OriginMotion {
    val springFast = spring<Float>(dampingRatio = 0.82f, stiffness = 900f)
    val springDefault = spring<Float>(dampingRatio = 0.80f, stiffness = 420f)
    val springSlow = spring<Float>(dampingRatio = 0.85f, stiffness = 220f)
    val fadeFast = tween<Float>(160, easing = FastOutSlowInEasing)
}

val isReduceMotion = LocalContext.current.contentResolver
    .getFloat(Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
```

- 手势抽屉用 `AnchoredDraggable` / `draggable` + `animateTo(..., springDefault)`，天然支持速度继承。
- 共享元素（选中的班次块 → 弹层选项）用 `SharedTransitionLayout` / `AnimatedContent`。
- 开启减弱动效时统一替换：`spring → fadeFast`，位移归零。

---

## 8. 图标与图像

- 线宽统一 **2dp** 的线性 / 填充两套图标；**常规态用轮廓，选中态用填充**（底部导航、页签）。推荐 **Material Symbols Rounded / Outlined** 或自绘等线宽 SVG。
- 尺寸：24dp 标准，20dp 紧凑行内，28–32dp 大入口；图标底座（圆形 / 圆角方形）40dp（圆形图标按钮）、44–48dp（九宫格 / 磁贴）。
- 图标颜色跟随文字层级：`textPrimary` / `textSecondary` / `brand`（激活）；**不要彩色图标**，真实 App 图标除外。
- 纯图标按钮必须带 `contentDescription`；含义不明确时用「图标 + 文字」。
- 图像：圆角随容器；头像用圆形；插画使用低饱和、留白充足风格；空状态可选插画或仅 48dp 线性图标 + 文案。

---

## 9. 组件规范

每个组件按「结构 / 尺寸 / 配色 / 状态 / Compose」描述，括号内为实测值或 HIG 依据。

### 9.1 顶栏（页面标题栏）

```
┌──────────────────────────────────────────────┐  高 64dp
│ (○返回)  页面标题                    (○搜索)(○更多) │  背景 = canvas（随页面滚动不变色或吸顶）
└──────────────────────────────────────────────┘
```

- 高 **64dp**【实测】；内容水平边距 20dp；返回圆形按钮 40dp（视觉 38dp，底色 `surfaceVariant` `#F8F8F9`，图标 `textPrimary`）；标题 `titleLarge`（20sp SemiBold），距按钮 8dp（左起 68dp）【实测】。
- 尾部操作：**圆形图标按钮**（40dp 圆底）或文字按钮（`brand` 色）；一个顶栏最多 2 个图标 + 1 个主操作。
- 大标题页（如"闹钟""全部"）：标题 28–30sp 加粗，位于左上，滚动时可收缩成普通顶栏。
- 强调操作（完成 / 保存）：可做成 40dp 圆形 `brand` 底 + 白色勾；未满足条件时用 `brandDisabled`【实测，见 07 图】。

### 9.2 底部导航（普通 / 悬浮胶囊）

**普通 `NavigationBar`**：
- 高度 64–80dp + 手势区；3–5 项；图标 24dp + 11–12sp 标签；未选中 `textSecondary`，选中 `brand`（图标切填充）。
- 背景 `surface` + 顶部 1dp `divider`（或悬浮胶囊）。

**悬浮胶囊导航**（vivo 日历 / 便签，可选风格）【实测】：
- 整条胶囊高 **54dp**，圆角 27dp，背景 `#F8F8F8`（≈ `surfaceVariant`）+ 轻柔投影；选中项内嵌 `#E6E7E7`（≈ `surfaceSelected`）小胶囊，文字/图标 `brand`。
- 可左侧胶囊放导航项、右下独立 54dp 圆形 FAB（`danger` 红或 `brand` 蓝或 `warning` 黄，取决于应用）。
- 悬浮条距底 16dp + 手势区；不要遮挡列表最后一项（加 bottom padding）。

**Compose**：`NavigationBar` / 自绘 `Row` + `Surface(shape = CircleShape)` + `animateColorAsState`；选中指示用 `AnimatedContent` 滑移。

### 9.3 分段页签（Segmented Tabs）与胶囊筛选

**分段页签**【实测】：
- 槽：`surfaceContainer` `#F0F0F0`，胶囊圆角，高 30–32dp（建议热区 40dp）；每段等宽 66dp【实测】（5 段占 330dp，居中）。
- 选中段：内嵌白色胶囊 `#FFFFFF`（或 `surfaceSelected` 灰胶囊，见底部导航），文字 `textPrimary` / `brand`，字重 Medium–SemiBold；未选中文字 `textSecondary`。
- 形状可选：**文字分段**（日历 年/月/周/日/日程）或 **图标 + 文字分段**（声音 响铃/振动/静音，3 等分，高 74dp）【实测】。
- 用于：页面顶部同级切换（设置分栏、视图切换）；少量互斥范围；不要同层级叠加两组。

**胶囊筛选（Filter Chips）**：高 28–32dp，左右 12dp 内边距，圆角 pill；选中 `brandContainer` 底 + `brand` 文字；未选 `surfaceContainer` 底 + `textSecondary` 文字；前置可带 16dp 图标 / 下拉箭头。

**Compose**：`SingleChoiceSegmentedButtonRow` 改造或用 `Row + Box + animateDpAsState` 自绘（更贴近 OriginOS 的"白块在灰槽内滑动"）。Chips 用 `FilterChip` 或自绘 `Surface(shape = pill)`。

### 9.4 卡片（SectionCard）

- 容器：`surface` 白底，圆角 18dp，**无阴影**；宽 = 屏幕 − 40dp；卡片之间垂直间距 12–16dp【实测/推导】。
- 卡片与分组：分组小标题（`labelMedium` 12sp `textSecondary`，左缩进 24dp，距上方 24dp、下方 12dp）+ 卡片。
- 卡片内列表行：高 54dp、文字左 34dp、行间 1px `#D9D9D9` 分隔线（左右缩进到文字起点或通栏，视设计而定；vivo 是通栏细线）【实测】。
- 卡片里可出现：列表行、开关行、滑块行、单选卡片、2 列网格。
- 可点击卡片带 `ripple`（按压态 `surfaceSelected`）或缩放 0.98 微交互。

```kotlin
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = OriginTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(18.dp)).background(c.surface),
        content = content,
    )
}
```

### 9.5 列表行（List Row）

结构：`[前置图标 24dp 可选] 标题（15sp, textPrimary） + 可选副标题（12sp, textSecondary） …… 尾部值（12sp, textTertiary）+ 箭头（10×24dp） / 开关 / 单选`。

- 高 54dp（带开关 50–54dp）【实测】；纯文本起点 34dp，有前置图标时图标在 34dp、文字在 70dp【实测，声音页】。
- 分隔线：1px `#D9D9D9`，多行时从文字起点开始（vivo 在设置页是通栏，选择一种全应用统一）。
- 行尾箭头 `chevron_right` 10×24dp，颜色 `textTertiary`，距右 24dp。
- 禁用行：文字 `#BABABA`、图标与开关置灰、不可点。
- 整行可点热区（≥48dp）；开关行整行 toggleable【实测热区 371×50dp】。

### 9.6 按钮 / FAB / 图标按钮

| 类型 | 规格 | 说明 |
|---|---|---|
| 主按钮 Filled | 高 48–52dp，圆角 pill 或 12dp；`brand` 底 + 白字；禁用 `brandDisabled` | 一个区域最多一个 |
| 次按钮 Tonal | `brandContainer` 底 + `brand` 字 | 次要但重要的操作 |
| 文本按钮 | `brand` 字，无底，热区 48dp | 取消、了解更多 |
| 危险按钮 | `danger` 底 / 字 | 删除、清空，配确认框 |
| 圆形图标按钮 | 40dp 圆底（`surfaceVariant` / `#F8F8F9`），图标 20–24dp | 顶栏、行内辅助操作 |
| FAB | 直径 54dp【实测】，圆角圆形，`brand` / `danger` / `warning` 底 + 白色图标；带柔光或淡阴影 | 新建 / 主操作，右下方、距底 ≥16dp + 手势区 |
| 胶囊按钮 | 高 36–40dp，水平 16–20dp 内边距，pill | 悬浮条按钮、筛选项 |

### 9.7 开关（Switch）

- 关闭：轨道 `#CCCCCC`（或 `#D9D9D9`），滑块白色，尺寸约 46×46dp 触控区（视觉轨道约 46×26dp）【实测】；开启：轨道 `brand` `#0079FF`，滑块白。
- 关闭态可用性低（略灰）是允许的；但热区仍需覆盖整行。
- Compose：`Switch(colors = SwitchDefaults.colors(checkedTrackColor = c.brand, uncheckedTrackColor = c.switchTrackOff, checkedThumbColor = Color.White, uncheckedThumbColor = Color.White))`，或用 Material3 `Switch` 默认比例（52×32dp）。

### 9.8 滑块（SeekBar / Slider）

- 布局：`[左图标 24] — 轨道 — [右图标 24]`，左右图标在 34dp 处，轨道起点约 58dp【实测】。
- 轨道高 4–6dp（圆角），已选段 `brand`，未选段 `#F0F0F0`；滑块圆点直径 18dp，白心 + `brand` 边框 2–3dp（或实心 `brand`）。
- 多行滑块（声音页）：每行 `34dp 图标 + 文字（上方 12sp 标签）+ 下方滑块`，行高约 68–70dp【实测】。
- 触控热区 48dp 高；无障碍加 `semantics { setProgress { } }`。

```kotlin
// Compose：优先 Slider，调整 colors / thumb / track
Slider(
    value = v, onValueChange = { onValue(it) }, valueRange = 0f..100f,
    colors = SliderDefaults.colors(
        thumbColor = c.surface, activeTrackColor = c.brand,
        inactiveTrackColor = c.surfaceContainer,
    ),
)
```

### 9.9 单选 / 复选

- 单选：18dp 圆形 RadioButton【实测】，选中为 `brand` 实心环 / 圆点；**整项可点**；可用于"卡片单选"布局：上方 99×128dp 预览卡（18dp 圆角）+ 下方 15sp 标签 + 单选圆点居中（显示亮度页）【实测】。
- 复选：20dp 方形圆角 4dp，选中 `brand` 实心 + 白色勾。
- 一组单选 / 复选放在同一列，行高 ≥48dp；互斥选项不要用 Switch。

### 9.10 输入框

- 形式 A（表单行）：白卡片内一行，高 46–54dp，左侧标签或直接 `BasicTextField` 占位、右侧辅助（如"个人 ∧"）。无边框，靠卡片底与分隔线区分【实测，见 07 图】。
- 形式 B（独立输入）：`surface` 底、12dp 圆角、`controlOutline` 1dp 描边（默认）/ 聚焦 `brand` 2dp / 错误 `danger`；高 48–52dp，左右 16dp 内边距。
- 聚焦光标 `brand`；占位文字 `textTertiary`；错误文案 12sp `danger` 放下方 4dp。
- Compose：`OutlinedTextField`（改形状 / 配色）或 `BasicTextField` + 自定义装饰。

### 9.11 全屏 / 半屏模态与对话框

**全页模态（Full-screen modal）**【实测，见 07 图】：
- 从底部升起，顶部**大圆角 28–32dp**；背景 `canvas` `#F2F2F5`；顶部一行：左 40dp 圆形「×」（`surfaceVariant` 底）/ 中部分段页签 / 右 40dp 圆形「✓」（`brand` 底，未满足时 `brandDisabled`）；位置 y=59dp、距左右 24dp。
- 内容为白卡片（18dp 圆角、卡片间距 12dp、左右 20dp）；底部随键盘上推（`imePadding()` + `verticalScroll`）。
- 用于：新建 / 编辑长表单、多步流程、选择器；必须有退出方式（×、系统返回，必要时未保存确认）。

**半模态抽屉（Bottom Sheet）**：
- 顶部 24dp 圆角；拖拽把手 32×4dp（`textTertiary` 40%）；标题 `titleMedium` 左对齐；底部操作吸底（主按钮通栏或右对齐）；遮罩 40%。
- 用于：轻量选择、筛选、快速编辑（如改一个班次 / 几条选项）。高度自适应内容，最高不超过 85% 屏。

**对话框（AlertDialog）**：
- 圆角 32dp，白底，内边距 24dp；标题 `titleMedium`，正文 `bodyMedium textSecondary`；按钮区右对齐（"取消" 文本按钮 + "确认" `brand` 文本 / 填充按钮）；危险确认用 `danger`。
- 破坏性操作必须写清**影响范围与是否可恢复**；删除类可加"需输入名称确认"的二次确认。
- Compose：`AlertDialog` / `ModalBottomSheet` / 全屏 `Dialog(usePlatformDefaultWidth = false)` 或 Nav 页面。

### 9.12 控制中心式磁贴（可选）

【实测，见 04 图】适合快捷控制、仪表盘、状态总览：

- 大磁贴：圆角 24dp，最小 140×140dp，半透明透彩底；内部左上 44–48dp 圆角图标底座（激活 `brand` 实心 / 未激活白 20% 透明）；标题 15–17sp，状态副标题 12sp。
- 开关网格：圆角方形 64–72dp，圆角 20–22dp，居中 24dp 图标；激活 `brand`、未选白色半透明。
- 纵向滑块磁贴：宽约 64–72dp、高约 140–180dp，底部圆角，已填部分白色、未填半透明，底部 24dp 图标。
- 分组容器：未编辑时透明，编辑时虚线 1dp 圆角容器 + 左上去除角标（白底红杠）。
- 背景：整个面板覆盖实时模糊（见 §6.2）。

### 9.13 提示与反馈

- Snackbar / Toast：底部、高于悬浮导航条 12dp；`surfaceInverse` 深底白字或白底深字 + 圆角 12dp；短文本 2.6–8s，可手动关闭，悬停 / 触摸暂停。
- 行内错误：输入框下方 12sp `danger`。
- 加载：骨架占位（`surfaceContainer` 圆角块）优于转圈；按钮加载替换文字为小圆环。
- 空状态：48dp 线性图标（`textTertiary`）+ 标题 `titleMedium` + 说明 `bodyMedium textSecondary` + 可选主按钮；整体居中，上下 32dp。

### 9.14 其他实测组件速查

| 组件 | 实测规格 |
|---|---|
| 圆形图标按钮（返回 / 更多） | 直径 38→40dp，底 `#F8F8F9`，图标 `#191919`【01/03 图】 |
| 年份大标题 | 约 30sp 粗体，紧贴左 20dp【03 图】 |
| 事件卡 | 白底 18dp，内边距 16dp，标题 15sp，副标题 12sp `textSecondary`，前置 10dp 绿点 |
| 底部悬浮胶囊条 | 高 54dp，底 `#F8F8F8`，选中胶囊 `#E6E7E7`，图标+文字 11–12sp |
| 音量胶囊 | 宽约 48dp、高约 160dp 全胶囊，半透明灰底，已填段白，底部 24dp 图标；独立静音胶囊贴其下方 |
| 桌面 Dock | 高约 64dp 胶囊，半透明磨砂，图标 48–56dp【home 截图，未入库】 |
| Widget 卡片 | 圆角约 24dp，半透明透彩，左上标题 12sp + 图标；右下圆形 36dp「+」按钮 |

---

## 10. 页面模板

### 10.1 设置 / 分组表单页（`01-settings.png`）

```
顶栏（返回圆钮 + 标题）
[分组标题 12sp 灰]
[白色卡片 18dp：行 54dp / 分隔线 1px / 尾箭头或开关 / 单选卡 / 滑块]
（卡片间距 12dp）
[分组标题] …
```

### 10.2 列表 + 悬浮导航 / FAB 页（`03-list-tabs-fab.png`）

```
大标题 / 顶栏
分段页签槽（灰底白块）
筛选行（胶囊 chip + 右侧图标按钮）
内容卡片列表（18dp，左 20dp 右 20dp，卡片间距 12dp）
悬浮胶囊底栏（居下，距底 16dp + 手势区）+ 右下独立 FAB
```

### 10.3 全屏编辑 / 表单页（`07-fullscreen-editor.png`）

```
顶部大圆角面板（32dp）
顶栏：× | 分段页签 | ✓（主操作）
白卡片：输入行（无边框）+ 分隔线
白卡片：开关行 / 时间行 / 单选行
底部随键盘上推
```

### 10.4 数据 / 仪表盘页（控制中心风格）

```
大圆角磁贴网格（24dp 圆角，透彩磨砂底）
关键数字 display 字号 + 等宽数字
快捷操作圆角方形块（20–22dp 圆角、24dp 图标）
分组用 12dp 间距与容器区分
```

---

## 11. 无障碍

- 文本对比度 ≥4.5:1，大字 / 图标 ≥3:1；提供高对比度 / 深色模式验证。
- 触控热区 ≥48dp；相邻目标间距 ≥8dp。
- 状态不靠颜色单独表达：颜色 + 图标 / 文字 / 形状。
- 所有可点元素 `contentDescription` / `onClickLabel`；装饰图标 `null`。
- 支持 200% 动态字号：文字不截断、行高自适应、按钮可换行或增高；避免固定高度容器装文字。
- 遵循移除动画、减弱动态效果、TalkBack 焦点顺序（按视觉阅读顺序组织语义）。
- 表单错误同时用文字说明并关联到对应字段。

---

## 12. Compose 落地

### 12.1 主题装配

```kotlin
@Composable
fun OriginTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // 状态栏 / 导航栏图标深浅跟随主题
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(LocalOriginColors provides colors) {
        MaterialTheme(
            colorScheme = if (darkTheme) darkScheme(colors) else lightScheme(colors),
            typography = OriginTypography,
            shapes = OriginShapes,
            content = content,
        )
    }
}

object OriginTheme {
    val colors: OriginColors @Composable get() = LocalOriginColors.current
    val dimens get() = OriginDimens
}
```

### 12.2 建议目录

```
ui/theme/   Color.kt  Type.kt  Shape.kt  Dimens.kt  Motion.kt  Theme.kt
ui/compose/ OriginTopBar  SectionCard  ListRow  SegmentedTabs  FilterChipRow
            OriginSwitch  OriginSlider  OriginDialog  HalfSheet  FullModal
            FloatingNavBar  FAB  EmptyState  SectionTitle
```

### 12.3 交付前检查清单

- [ ] 页面左右边距 20dp、卡片全宽、卡片间距 12dp；无多余嵌套边距
- [ ] 圆角只用 8/12/18/24/32/pill；同屏不超过 3 档；嵌套同心
- [ ] 卡片不投影或仅极轻描边；浮层有明确调光 + 阴影 / 模糊
- [ ] 颜色、字号、间距、圆角均来自 Token，无硬编码 hex / sp / dp 魔法值
- [ ] 主操作唯一；危险操作有确认且写清后果
- [ ] 列表行高 54dp、热区整行；图标按钮有描述
- [ ] 浅色 / 深色 / 200% 字号 / 减弱动效 四态 Preview 通过
- [ ] 键盘、手势条、状态栏安全区处理正确

---

## 13. 实测数据附录

**设备**：vivo V2408A · OriginOS 17.0（Android 17）· 屏幕 1440×3168 · density 560dpi（3.5 px/dp）· 逻辑窗口 411×905dp。

**截图索引**（`docs/originos-ref/`，已缩至 540 宽）：

| 文件 | 页面 | 取到的规范 |
|---|---|---|
| `01-settings.png` | 设置 · 显示、亮度与护眼 | 画布 / 卡片 / 分隔线 / 文字层级 / 单选卡 / 滑块 / 开关 / 禁用行 |
| `02-segmented-slider.png` | 设置 · 声音与振动 | 图标分段控件 / 多行滑块 / 行高 / 卡片间距 |
| `03-list-tabs-fab.png` | 日历 · 日程列表 | 分段页签 / 大标题 / 事件卡 / 悬浮胶囊底栏 / 54dp FAB |
| `04-control-center.png` | 控制中心 | 透彩大磁贴 / 圆角方形开关 / 纵向滑块磁贴 / 实时模糊 |
| `05-recents.png` | 最近任务 | 卡片堆叠 / 背景虚化 / 大圆角 |
| `06-volume.png` | 音量面板 | 胶囊滑块 / 独立静音胶囊 |
| `07-fullscreen-editor.png` | 日历 · 新建日程 | 全页模态 / 顶部圆角 / 圆形 × 与 ✓ / 无边框表单行 / 键盘避让 |

**实测尺寸汇总**：见 §5.2；**实测色值汇总**：见 §2.2。

**未覆盖 / 待补**：
- 深色模式真机取值（§2.3 为推导值）；
- 折叠屏 / 平板 / 横屏布局实测；
- 应用抽屉、锁屏、通知栏、原子组件选择器的细化测量；
- OriginOS 版本差异（本数据来自 OriginOS 17，旧版圆角 / 色彩可能有细微差别）。

---

## 14. 来源

- vivo HIG（设计理念 / 基础 / 控件 / 多设备体验 / 系统特性）：<https://developers.vivo.com/hig>
- 原子组件设计尺寸：<https://dev.vivo.com.cn/documentCenter/doc/835>；产品规范 `doc/841`；技术规范 `doc/845`
- vivo Sans 字体：<https://developers.vivo.com/doc/d/314fa33cbaec4a93be351cd44757d9d9/>
- OriginOS 6 特性说明（光影空间 / 渐进模糊 / 堆叠式 / 材质）：vivo 官网服务问答与社区
- 真机截图与测量：本仓库 `docs/originos-ref/`，采集方式见 §0
