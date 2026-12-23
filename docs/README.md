# 文档地图

本文档系统按「读者要完成的事」组织，每份文档只回答一类问题。**遇有出入时以代码与 JVM 单测为准**，发现不一致请顺手修文档。

## 1. 从这里开始

| 文档 | 回答什么问题 | 什么时候读 |
|---|---|---|
| [../README.md](../README.md) | 项目是什么、功能、业务规则摘要、快速构建 | 第一次接触项目 |
| [../AGENTS.md](../AGENTS.md) | 开发硬规则、必读清单、自查项 | 每次动手前 |
| [architecture.md](architecture.md) | 代码怎么分层、数据怎么流、启动/写入/导入流程 | 改代码结构、加功能前 |
| [domain-rules.md](domain-rules.md) | 业务口径：结算月、班序、加班/法定/事假、统计与薪资、待办、成员/分组/本人、导入 | 动任何业务逻辑前 |
| [data-and-backup.md](data-and-backup.md) | 本地存储键与 JSON、备份 v5 格式、导入校验、损坏恢复、表格导入格式 | 改数据模型、备份、导入导出时 |
| [ui-guide.md](ui-guide.md) | 颜色/字阶/尺寸 token、组件清单、页面结构 | 改界面、加控件时 |
| [motion-guide.md](motion-guide.md) | 动效原则、timing/spring token、分组件动效规格、全盘审计与整改顺序 | 加/改动效、写过渡与选中反馈前 |
| [development.md](development.md) | 环境、目录归位、命名约定、测试写法、常见坑 | 上手开发、写测试时 |
| [build-and-release.md](build-and-release.md) | 构建命令、签名、R8、图标/农历数据工具、CI、发版清单 | 打包、发布、改构建时 |
| [decisions.md](decisions.md) | 关键取舍及原因（纯安卓、复刻 Web、系统字体、Double 口径等） | 想推翻旧设计前 |
| [architecture-audit.md](architecture-audit.md) | 2026-12-21 架构审计快照与整改进展（历史档案） | 了解历史问题与已修项 |

## 2. 改动 → 同步文档

| 你改了什么 | 至少同步 |
|---|---|
| 业务规则 / 计算公式 | [domain-rules.md](domain-rules.md)、对应 JVM 单测；影响展示时同步 [ui-guide.md](ui-guide.md) |
| 数据模型字段 / 存储键 / 备份格式 | [data-and-backup.md](data-and-backup.md)、`BackupCodec` 相关单测；否则旧备份无法读回 |
| 新增 / 调整 UI 组件、token、页面结构 | [ui-guide.md](ui-guide.md) |
| 新增 / 调整动效、过渡、选中反馈 | [motion-guide.md](motion-guide.md) |
| 构建脚本、依赖、签名、CI、工具脚本 | [build-and-release.md](build-and-release.md) |
| 分层、依赖方向、跨模块流程 | [architecture.md](architecture.md) |
| 推翻或新增重要取舍 | [decisions.md](decisions.md)（追加一条，不改旧条目） |
| 修掉审计里的问题 | [architecture-audit.md](architecture-audit.md) 的「整改进展」表 |

## 3. 维护约定

1. **单一职责**：业务口径只写在 `domain-rules.md`，格式字段只写在 `data-and-backup.md`，其余文档链接过去，不复制粘贴。
2. **写事实不写愿望**：文档描述当前代码行为；未做的计划放 `architecture-audit.md` 的「仍待处理」或单开条目。
3. **给路径不给全文**：引用文件/函数时写路径与名称（如 `domain/roster/Commands.kt` 的 `addMember`），不要贴整段代码。
4. **小节编号稳定**：给编号的章节改动时保留原编号语义，避免别处链接失效。
5. **审计文档是快照**：`architecture-audit.md` 保留 2026-12-21 原始发现与处理结果，不回改历史结论。
6. **TODOs**：文档里不写「待补」占位；确实缺的写进下方缺口清单。

## 4. 已知缺口（暂不需要）

- 无用户手册：界面自解释（首开为单步登录页，设置页说明齐全），如需上架再补。
- 无 `androidTest` / UI 测试说明：目前以真机手工验收为主（见 [development.md](development.md)），引入仪器化测试后在此登记。
- 无独立 CHANGELOG：版本记录放在 [build-and-release.md](build-and-release.md) 的版本表里。
