# AGENTS.md

本项目是「昼夜 · 个人倒班记录本」的 **Android 原生**客户端（Kotlin + Jetpack Compose），代码在 `android/`。

## 开发前必读

| 改动范围 | 必读文档 |
|---|---|
| 全部（`android/`） | [docs/ui-guide.md](docs/ui-guide.md)（UI 现状：token、组件、页面结构）、[docs/architecture-audit.md](docs/architecture-audit.md)（已知问题与处理顺序） |

界面已放弃 OriginOS 方向，按 Web 移动端复刻；视觉以 `ui/theme/` token 为准。

## 硬规则

1. **每次开发前先读上表文档**，再动代码；业务口径以 `domain/` 与 JVM 单测为准。
2. **样式只从 token 取**：颜色、字号、间距、圆角、动效一律从 `ui/theme/` 取，页面与组件里不准硬写 hex / 字号 / 圆角。
3. **复用阈值 ≥ 2**：同一展示形式出现两次就抽组件或公共 Composable，禁止在页面里复制一套。
4. **目录归位**：页面进 `ui/overview|matrix|settings|wizard/`，可复用组件进 `ui/components/`，Token 进 `ui/theme/`，纯规则进 `domain/`，持久化与文件读写进 `data/`。
5. **改完先自查再上报**：
   - 有没有绕开 token / 公共组件？
   - 有没有把业务逻辑塞进 Composable / ViewModel？
   - 业务规则改动补了 JVM 单测吗？在 `android/` 下跑 `./gradlew.bat testDebugUnitTest`。
6. **非必要不截图、不跑全量 verify**：小改动先自查，确实需要截图或自动化证据时再说明原因。
