# 昼夜 · 个人倒班记录本（Android）

离线、无账号的个人倒班记录 App，Kotlin + Jetpack Compose 原生实现，工程在 `android/`。
界面复刻 Web 移动端版式，支持浅色 / 深色（跟随系统或手动切换）。

## 功能

- **月度概览**：值班牌（当前 / 下一班与倒计时）、个人月历（农历与节日角标，点日期改班 / 加班 / 法定 / 事假）、本月待办、四块统计（本月概览、加班分布、薪资计算、每日明细）。
- **全员矩阵**：今日三格概览、按班次 / 按姓名两种视图、分组筛选，点格子直接改班。
- **设置**：人员配置（20 条内置班序只读 + 自建班序、成员 / 分组 / 排序 / Excel·CSV 导入）与个人资料（本人与薪资、外观、备份导出导入、清空数据、关于）。
- **首开向导**：仅成员为空时出现，填写姓名 / 班序 / 岗位即可开始使用。

## 业务规则

- 结算月：上月 20 日 ～ 本月 19 日。
- 班序：24 天循环，锚点 2026-06-07；内置 20 条只读（4A–4X），可自建最多 10 条。
- 班次：白 / 夜 / 休 / 白特 / 夜特 / 事假。
- 加班：可记在白 / 夜 / 白特 / 夜特，0.5h 步进、上限 24h；加班费 1.5 / 2 / 3 倍三档；夜班津贴 15 元 / 夜。
- 法定：可标在工作日与休息日；事假：半天 4h / 一天 8h，按小时扣款。
- 统计：月计薪天数 21.75、每天 8h；薪资四项以字符串保存，金额按 `Double` + 分位舍入（`StatsCalculator.roundMoney`）计算。
- 备份：固定版本 **v5**（JSON），只接受 v5。
- 个人日历只显示本人；同事仅用于全员矩阵。
- 规则实现全部在 `android/app/src/main/java/com/huawenda/shift/domain/`，以 JVM 单测为准。

## 构建

环境：JDK 17+、Android SDK（`ANDROID_HOME` 或 `android/local.properties` 的 `sdk.dir`）、Gradle 8.13（用仓库内 wrapper）。

```bash
cd android
./gradlew.bat testDebugUnitTest     # JVM 单测
./gradlew.bat assembleDebug          # debug APK
./gradlew.bat installDebug           # 安装到已连接设备
./gradlew.bat assembleRelease        # release 包（已开启 R8 + 资源压缩）
```

- 可选发布签名：在 `android/keystore.properties` 写入 `storeFile` / `storePassword` / `keyAlias` / `keyPassword`（不入库），`assembleRelease` 会直接产出已签名包；未配置时产出未签名包。
- 包名 `com.huawenda.shift`，minSdk 26，compileSdk / targetSdk 36。
- 单测在 `android/app/src/test/java/com/huawenda/shift/`；`android/tools/gen-lunar-data.mjs` 是可选的农历数据生成工具（1900–2100），需临时 `npm install --no-save lunar-javascript`，不参与 Gradle 构建。

## 文档

文档地图见 [docs/README.md](docs/README.md)（含「改什么同步哪份文档」规则）。常用入口：

- [AGENTS.md](AGENTS.md) — 开发前必读与硬规则
- [docs/architecture.md](docs/architecture.md) — 分层、数据流与关键流程
- [docs/domain-rules.md](docs/domain-rules.md) — 业务规则与统计口径
- [docs/data-and-backup.md](docs/data-and-backup.md) — 本地存储、备份 v5 与表格导入格式
- [docs/ui-guide.md](docs/ui-guide.md) — UI token / 组件 / 页面结构
- [docs/development.md](docs/development.md) — 开发约定、测试与常见坑
- [docs/build-and-release.md](docs/build-and-release.md) — 构建、签名、发版、CI 与工具脚本
- [docs/decisions.md](docs/decisions.md) — 关键决策记录
- [docs/architecture-audit.md](docs/architecture-audit.md) — 2026-12-21 架构审计快照与整改进展
