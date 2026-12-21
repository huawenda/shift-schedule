# 构建、签名与发布

> 工程在 `android/`；根目录不再保留 Node / Web / Tauri 工具链（唯一例外是 `android/tools/gen-lunar-data.mjs` 这个可选生成脚本）。

## 1. 环境与版本

| 项 | 值 |
|---|---|
| JDK | 17（`compileOptions` / `jvmTarget` 均为 17） |
| 构建 | Gradle Wrapper 8.13（`android/gradlew`、`android/gradlew.bat`） |
| Android Gradle Plugin / Kotlin | 8.13.2 / 2.2.21 |
| SDK | `compileSdk = 36`、`targetSdk = 36`、`minSdk = 26` |
| 应用 ID / 命名空间 | `com.huawenda.shift`，应用名「昼夜」 |
| 版本 | `versionCode = 4`、`versionName = "1.0.1"`（`android/app/build.gradle.kts`） |
| Compose BOM | 2025.12.01；Material3 仅作基座，视觉走 `ui/theme/` |
| 依赖清单 | `android/gradle/libs.versions.toml`（版本说明见 [architecture.md](architecture.md) §6） |

`android/local.properties` 的 `sdk.dir`（或环境变量 `ANDROID_HOME`）指向本机 Android SDK；该文件不入库。

## 2. 常用命令

在 `android/` 目录执行（Windows 用 `gradlew.bat`）：

| 命令 | 作用 |
|---|---|
| `./gradlew testDebugUnitTest` | JVM 单测（64 条，秒级） |
| `./gradlew lintDebug` | Android Lint（报告在 `app/build/reports/lint-results-debug.html`） |
| `./gradlew assembleDebug` | debug APK（约 33 MB，未混淆） |
| `./gradlew installDebug` | 安装 debug 到已连接设备 |
| `./gradlew assembleRelease` | release APK（R8 + 资源压缩，约 1.7 MB） |
| `./gradlew clean` | 清理构建目录 |

`android/.gitignore` 已忽略 `build/`、`.gradle/`、`local.properties`、`keystore.properties` 等。

## 3. Release 配置

- `buildTypes.release`：`isMinifyEnabled = true`、`isShrinkResources = true`，规则文件 `app/proguard-rules.pro`（当前为空说明：JSON 全部手动 `JsonObject` 构建，未用 `@Serializable` 反射，无需额外 keep 规则）。
- 包体构成：dex 约 1 MB（R8 后）；不内置字体（使用系统默认字体）；图标为矢量 + 小尺寸 PNG。
- 字体策略与体积来源见 [decisions.md](decisions.md) D3。

### 3.1 签名

**方式 A（推荐）：`android/keystore.properties`（不入库，已在 `android/.gitignore`）**

```properties
storeFile=C:/Users/<you>/.android/your-release.keystore
storePassword=<store password>
keyAlias=<alias>
keyPassword=<key password>
```

- 文件存在时 `app/build.gradle.kts` 自动创建名为 `release` 的 `signingConfigs` 并用于 release 构建；`storeFile` 建议写绝对路径（相对路径按 `android/app/` 解析）。
- 配置好后 `./gradlew assembleRelease` 直接产出已签名包 `app/build/outputs/apk/release/app-release.apk`。
- 自用无正式 keystore 时，也可以用 `~/.android/debug.keystore`（`keyAlias=androiddebugkey`，密码 `android`）走方式 B。

**方式 B（手工，临时自用）：`zipalign` + `apksigner`**

```bash
# Windows Git Bash：先取消路径转换；build-tools 版本按本机 SDK 调整
export MSYS_NO_PATHCONV=1
cd android/app/build/outputs/apk/release
BT=/d/Android/Sdk/build-tools/36.0.0
$BT/zipalign -f -p 4 app-release-unsigned.apk app-release-aligned.apk
$BT/apksigner.bat sign --ks "C:/Users/<you>/.android/debug.keystore" \
  --ks-pass pass:android --ks-key-alias androiddebugkey --key-pass pass:android \
  --out app-release-signed.apk app-release-aligned.apk
$BT/apksigner.bat verify app-release-signed.apk
```

> debug keystore 只适合自用测试；正式分发用自己保管的 keystore，绝不入库。

## 4. 发版清单

1. 改 `android/app/build.gradle.kts`：`versionCode + 1`、`versionName` 更新；同步设置页「关于」里显示的版本号（`ui/settings/SettingsScreen.kt` 当前为硬编码文案「版本 X.Y.Z」）。
2. 同步文档：更新下方「版本记录」一行；如业务口径有变同步 [domain-rules.md](domain-rules.md)。
3. 验证：`./gradlew testDebugUnitTest lintDebug assembleRelease` 全过；Lint 新增项需说明（当前余下为版本更新提示类）。
4. 签名与真机冒烟：覆盖安装（同签名可直接 `adb install -r <apk>`），确认启动、原有数据保留、改班/统计/导出导入正常；查看 `adb logcat` 无 `FATAL EXCEPTION`。
5. 记录产物大小与版本号，提交发布相关改动。

### 版本记录

| 版本 | versionCode | 摘要 |
|---|---|---|
| 1.0.0 | 1 | Android 原生首版：三 Tab（全员矩阵 / 月度概览 / 设置）、领域层与备份 v5（此前为 Web / Tauri / 小程序版本） |
| 1.0.1 | 4 | 状态栏与顶栏同色、登录式向导、应用图标；架构整改：R8 开启、改用系统默认字体（29.7 MB → 1.7 MB）、规则下沉 domain、写盘/损坏数据容错、拆文件与 `App*` 命名统一、单测 64 条、CI |

## 5. 资源与图标

- 应用图标（自适应，minSdk 26）：
  - `res/mipmap-anydpi/ic_launcher.xml`、`ic_launcher_round.xml`：背景 `@color/ic_launcher_background`（`#143F4B`）、前景 `@mipmap/ic_launcher_foreground`、单色层 `@drawable/ic_launcher_monochrome`。
  - 前景：`res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher_foreground.png`（84dp 内容居中于 108dp 层）。
  - 单色层：`res/drawable/ic_launcher_monochrome.xml`（108 视口；`<group>` 平移 12 + 缩放 0.4375 复用 192 网格的图形：圆环 + 上半圆 + 星）。图形母本：圆半径 58@192、上半圆路径 `M38,96a58,58 0 0,1 116,0Z`、星 `M96,106 Q96,124 114,124 …`。
  - 不再保留旧版 `ic_launcher.png` / `ic_launcher_round.png`（minSdk 26 用不到）。
- 启动窗口主题：`res/values/themes.xml` 用 `android:Theme.Material.Light.NoActionBar` + 白底。
- 备份规则：`res/xml/backup_rules.xml`、`res/xml/data_extraction_rules.xml`（全部排除，见 [data-and-backup.md](data-and-backup.md) §4）。

## 6. 农历数据生成（可选工具）

- 脚本：`android/tools/gen-lunar-data.mjs`；不参与 Gradle 构建。
- 依赖：Node 18+，临时在仓库根目录安装 `npm install --no-save lunar-javascript`。
- 运行：仓库根目录执行 `node android/tools/gen-lunar-data.mjs`。
- 产物：
  - `android/app/src/main/java/com/huawenda/shift/domain/calendar/LunarData.kt`（1900–2100 年表、节气字节表；文件头标注请勿手改）
  - `android/app/src/test/resources/fixtures/lunar-meta-2025-2036.txt`（2025–2036 共 4383 天对拍夹具）
- 生成后跑 `LunarMetaTest`，逐日对拍必须通过。脚本与夹具的同源逻辑在 `getCalendarMeta`（节日 > 节气 > 农历日，初一换月名）。

## 7. CI

`.github/workflows/android.yml`（远程 `origin` 为 GitHub 仓库）：

- 触发：push 到 `android-rewrite`、任意 pull request、手动 `workflow_dispatch`。
- 环境：`ubuntu-latest`、Temurin JDK 17、`android-actions/setup-android@v3`、`gradle/actions/setup-gradle@v4`；工作目录 `android/`。
- 步骤：`./gradlew testDebugUnitTest` → `lintDebug` → `assembleDebug`。
- 不上传产物、不签名；release 由本地按 §3 出包。
- `android/gradlew` 在 git 中保留可执行位（100755），修改脚本时不要丢。
