# AGENTS.md

本项目是「昼夜 · 个人倒班记录本」的 **Android 原生**客户端（Kotlin + Jetpack Compose），代码在 `android/`。

## 开发前必读

| 改动范围 | 必读文档 |
|---|---|
| 任何改动 | [docs/architecture.md](docs/architecture.md)、[docs/domain-rules.md](docs/domain-rules.md) |
| 界面（`ui/`） | [docs/ui-guide.md](docs/ui-guide.md) |
| 数据 / 备份 / 导入导出 | [docs/data-and-backup.md](docs/data-and-backup.md) |
| 构建 / 依赖 / 发布 | [docs/build-and-release.md](docs/build-and-release.md) |
| 测试与编码约定 | [docs/development.md](docs/development.md) |
| 想改架构取舍前 | [docs/decisions.md](docs/decisions.md) |

文档地图与「改什么同步哪份」见 [docs/README.md](docs/README.md)。界面已放弃 OriginOS 方向，按 Web 移动端复刻；视觉以 `ui/theme/` token 为准。

## 硬规则

1. **每次开发前先读上表对应的文档**，再动代码；业务口径以 `domain/` 与 JVM 单测为准，文档与实现不一致时改文档（或先改本文与单测再改代码）。
2. **样式只从 token 取**：颜色、字号、间距、圆角、动效一律从 `ui/theme/` 取，页面与组件里不准硬写 hex / 字号 / 圆角。
3. **复用阈值 ≥ 2**：同一展示形式出现两次就抽组件或公共 Composable，禁止在页面里复制一套。
4. **目录归位**：页面进 `ui/overview|matrix|settings|wizard/`，可复用组件进 `ui/components/`，Token 进 `ui/theme/`，纯规则进 `domain/`，持久化与文件读写进 `data/`。
5. **改完先自查再上报**：
   - 有没有绕开 token / 公共组件？
   - 有没有把业务逻辑塞进 Composable / ViewModel？
   - 业务规则改动补了 JVM 单测吗？在 `android/` 下跑 `./gradlew.bat testDebugUnitTest`。
6. **非必要不截图、不跑全量 verify**：小改动先自查，确实需要截图或自动化证据时再说明原因。
7. **文档同步**：按 [docs/README.md](docs/README.md) §2 更新对应文档；新模型字段要同步 [docs/data-and-backup.md](docs/data-and-backup.md) 与编解码。
