# Eyelib 文档体系

> 架构知识按 **Diátaxis** 组织：概念（concepts/）/ 决策（decisions/）/ 规格（specs/）/ 差距分析（gap-analysis/）。
> 另有五类**专题档案**（不是新的类型，只是按主题聚合的存放位置）：`architecture/`（Port 清单与提取进度）、`molang/`（Molang 路线图与设计草案）、`perf/`（性能基线与 benchmark 记录）、`research/`（调研与计划）、`vanilla_research/`（原版逆向记录）。
> 操作流程（How-to）以 opencode Skill 形式维护，由 AGENTS.md 加载，位于 [.opencode/skills/](../.opencode/skills/)。

## 快速导航

| 你在找什么？ | 去哪里？ |
|-------------|---------|
| 项目规则（注释、编辑、构建、文档同步） | [AGENTS.md](../AGENTS.md) |
| 操作流程（构建、调试、截帧、域提取、验收闸门） | [.opencode/skills/](../.opencode/skills/) — 见下方 Skill 索引 |
| 架构决策（为什么这么设计） | [decisions/](decisions/) — ADR 编号索引 |
| 系统架构总览（构建布局 + 模块分层） | [concepts/architecture.md](concepts/architecture.md) |
| 行为规格（测试 oracle） | [specs/](specs/) |
| 模型动画的摄像机朝向查询 | [specs/molang-render-camera.md](specs/molang-render-camera.md) |
| 基岩版 `/particle` 命令行为规格 | [specs/bedrock-particle-command-spec.md](specs/bedrock-particle-command-spec.md) |
| `.bbmodel` 全资源导入规格 | [specs/bbmodel-import-spec.md](specs/bbmodel-import-spec.md) |
| Bedrock 差距分析 | [gap-analysis/](gap-analysis/) |
| 下游消费方集成缺口（motions4 视角） | [gap-analysis/downstream-consumer-gaps.md](gap-analysis/downstream-consumer-gaps.md) |
| 六边形架构 Port 清单与提取进度 | [architecture/domain-module-map.md](architecture/domain-module-map.md) |
| Molang 重构路线图 | [molang/ROADMAP.md](molang/ROADMAP.md) |
| Bedrock JE/BE 复刻对比方法 | [concepts/bedrock-parity-investigation.md](concepts/bedrock-parity-investigation.md) |
| Spark 性能基线与优化 | [perf/spark-baseline-and-optimizations.md](perf/spark-baseline-and-optimizations.md) |
| 渲染 FPS / 稳定性 Benchmark | [perf/render-fps-benchmark.md](perf/render-fps-benchmark.md) |
| Heap 泄漏定位案例（JFR + full-GC histogram） | [perf/heap-leak-investigation.md](perf/heap-leak-investigation.md) |
| 渲染系统 GPU 化调研（可行边界 + 分阶段路线图） | [research/2026-08-26-render-gpu-offload.md](research/2026-08-26-render-gpu-offload.md) |
| C1 GPU 蒙皮 26.1.2 结果（正确性通过、性能中性） | [perf/c1-gpu-skinning-26.1.2.md](perf/c1-gpu-skinning-26.1.2.md) |
| C1 GPU 蒙皮 ≤26.1 结果（1.20.1/1.21.1，正确性通过、性能中性） | [perf/c1-gpu-skinning-legacy.md](perf/c1-gpu-skinning-legacy.md) |
| C2 静态实例化结果（非动画实体，三版本 rw_p50 降 11–27%） | [perf/c2-static-entity-instancing.md](perf/c2-static-entity-instancing.md) |
| Wintersky 移植与集成（as-is 移植 ADR-0034 / 集成设计 ADR-0035） | [concepts/wintersky-integration.md](concepts/wintersky-integration.md) |
| Snowstorm 编辑器游戏内复刻（完整复刻设计 ADR-0036） | [concepts/snowstorm-editor-port.md](concepts/snowstorm-editor-port.md) |

## Skill 索引

操作流程全部以 opencode Skill 形式维护，由 AGENTS.md 加载。项目相关 Skill 位于 `.opencode/skills/`：

| Skill | 用途 |
|-------|------|
| `eyelib` | 项目总索引——概览、Skill 导航、跨域约束 |
| `eyelib-build` | 构建、测试、环境——Gradle(Stonecutter 多版本) + eyelib-debug MCP 全流程 |
| `eyelib-release` | 发版——Maven Central（Portal bundle）+ CurseForge（legacy Upload API）三节点发布与验收 |
| `eyelib-debug` | MCP 调试——启动客户端、/eval 执行代码、渲染诊断 Phase |
| `eyelib-clientsmoke` | Clientsmoke 客户端烟雾测试 |
| `bedrock-parity` | 真实 Bedrock addon 对照验证实体、Molang 与材质渲染 |
| `eyelib-renderdoc` | GPU 调试——RenderDoc 截帧、headless 回放 |
| `eyelib-hexagonal-gates` | 六边形架构验收闸门——G1(ArchUnit)→G2(spec-test)→G3(RenderDoc) |
| `eyelib-domain-extraction` | Domain Port 提取操作手册——定位 MC 接触点、创建 Port、迁移 bridge |
| `codec-design` | Codec 数据转换设计与实现——序列化、loader/schema Codec 化 |
| `mixin-writing` | Mixin accessor/injector 编写——反射替换、vanilla 注入、双版本模式 |
| `molang-refactor-supervisor` | molang 包重构切片协调——子代理设计/实现/审查/验证 |
| `progressive-exploration` | 运行时状态交互式探索——probe 屏幕、检查游戏状态、UI 导航 |
| `smoke-test` | ClientSmoke 视觉行为测试——渲染输出、GL 状态、纹理正确性 |
| `testing` | 测试策略决策框架——progressive / unit / smoke 选择 |
| `unit-test` | JUnit 5 单元测试——结构不变量、边界、codec 往返、null 安全 |

## ADR 索引

| 编号 | 标题 | 状态 |
|------|------|------|
| 0001 | 模块架构控制规范 | Accepted |
| 0002 | 模块边界 | Accepted |
| 0003 | Side 边界 | Accepted |
| 0004 | 生成代码策略 | Accepted |
| 0005 | MC 功能债务台账 | Active |
| 0006 | 关键架构决策 | Accepted |
| 0007 | 已知陷阱与反模式 | Accepted |
| 0008 | Item Track 设计 | Accepted |
| 0009 | Domain 事件—粒子交互 | Implemented (Phase 1 + Phase 2) |
| 0010 | 六边形架构 — Domain/Bridge 分层 | Implemented (partially) |
| 0011 | 文档设计基线 | Accepted (2026-06-09) |
| 0012 | System 层测试策略 | Proposed (2026-06-09) |
| 0013 | 基岩版动画控制器 & 动画计算逻辑（C++ 侧逆向分析） | Reference |
| 0013a | 附录 A：基岩版 `query.*` 函数完整清单（316 个，随 0013 归档，非独立 ADR） | Reference |
| 0014 | 模块扁平合并 — 取消 Gradle 子项目 | Accepted (2026-06-17) |
| 0015 | Stonecutter 多版本改造与 ArchUnit 恢复 | Accepted (2026-06-18) |
| 0016 | 库隔离标准 — DDD 分层与 ACL 职责边界 | Accepted (2026-06-25) |
| 0017 | 移除 migrate26Renames 文本替换，统一用 `//?` 条件注释 | Accepted (2026-06-28) |
| 0018 | 孤立静止片段架构（IQF）—— 片段形状判据 + ACL 开放契约（反射调度） | Accepted (2026-06-28) |
| 0019 | Attachable 派生渲染缓存生命周期 | Accepted (2026-07-22) |
| 0020 | 调试服务器归属与 mcmcp 拓展 | Accepted (2026-07-22) |
| 0021 | 节点图可视化 Molang 语言与 LDLib 可选前置 | Accepted (2026-08-02) |
| 0022 | 节点图工作台——JSON 反编译导入与图内 Molang 调试 | Accepted |
| 0023 | 节点图短名称消除——派生短名与协议名保留 | Accepted |
| 0024 | eproject 容器、变量节点化与资产选择器 | Accepted |
| 0025 | 声明连线语义 + 闭包导入 + 诊断中心 | Accepted |
| 0026 | RenderController 内联进实体画布 | Accepted |
| 0027 | COLOR 复合端口类型与 ANY 内联字面值 | Accepted (2026-08-04) |
| 0028 | ldlib1 退役，节点图编辑器全版本统一 LDLib2 | Accepted (2026-08-07) |
| 0029 | 执行时机事件化（Event 节点） | Accepted (2026-08-15) |
| 0030 | LDLib2 随产物 jarJar 内嵌——节点图编辑器非开发环境可用 | Superseded by 0031 (2026-08-26) |
| 0031 | LDLib2 保持可选前置——编辑器可用性经由用户安装 LDLib2 达成 | Accepted (2026-08-26，用户决策) |
| 0032 | 薄映射层原则修订——允许自有 shader 与 GPU 驻留几何（GPU 蒙皮） | Accepted |
| 0033 | 渲染状态增加光照模型轴——粒子光照根修（取代 PR #25 局部修补） | Accepted (2026-09-26) |
| 0034 | Wintersky 基岩粒子运行时的 as-is Java 移植 | Accepted (2026-09-29，用户决策) |
| 0035 | Wintersky 融入 eyelib 的集成架构决策（双运行时共存/渲染旁路/渲染帧驱动） | Accepted (2026-09-29) |
| 0036 | Snowstorm 粒子编辑器游戏内完整复刻（用户决策 U1-U3：完整复刻/全屏 Screen/贴图编辑器 V1） | Accepted (2026-09-29，用户决策) |
| 0037 | 贴图原色材质的世界渲染通道 | Implemented (Forge 1.20.1) |
| 0038 | 实体姿态管道必须早于光影 shadow pass | Accepted (2026-11-03) |
| 0039 | Iris 光影下 26.1 GPU 蒙皮必须回退 CPU 路径 | Accepted (2026-11-04) |
| 0040 | 实体材质默认光照模型改为 LIGHTMAP_ONLY——26.1 方向光根修 | Accepted (2026-11-04) |
| 0041 | 26.1 自定义实体 pipeline 按 ShaderKey 精确登记——光影下不透明实体消失 | Accepted (2026-11-05) |
| 0042 | 实体 pass 状态的单一权威（alpha test / 深度写 / cull） | Accepted (2026-11-06) |
| 0043 | 装备挂载抽象——item 骨骼锚点与 body-part 骨骼绑定（手持物 + 盔甲） | Accepted (2026-11-08)；挂载执行迁入声明式插槽见 0044 |
| 0044 | 可嵌入渲染 API——宿主抽象、渲染产物与外部挂载声明（G1–G3） | Implemented (2026-11-17)；§2.2 词表与 §2.4 调用方契约补充 2026-11-25 |
| 0045 | 渲染 sink 批次作用域与阶段订阅优先级契约（G4/G9） | Implemented (2026-11-17) |
| 0046 | client entity 绑定语义二分与解码规范化钩子（G5/G6） | Implemented (2026-11-17) |
| 0047 | molang 命名空间委派与单实体渲染 tick / 烘焙预热 API（G7/G8） | Implemented (2026-11-17) |
| 0048 | 非动画 ClientEntity 的静态实例化渲染（摊平几何 + 逐实例 root 位姿） | Implemented (2026-11-17) |
| 0049 | 26.1 粒子绘制入口——SubmitCustomGeometryEvent 与延迟提交 | Implemented (2026-11-22) |
| 0050 | `.bbmodel` 通过统一中间数据导入六类资源 | Implemented (2026-11-24) |

## 核心原则

1. **不混类型**：同一篇文档只做一件事。
2. **代码即权威**：包结构、类名、方法签名是"存在什么"的 source of truth。
3. **操作流程在 Skill**：How-to 类知识以 Skill 形式维护，由 AGENTS.md 加载。
4. **ADR 记录决策**：每个架构决策单独一篇 ADR → `decisions/NNNN-title.md`。
5. **不在活跃文档里留历史**：已完成的任务、已解决的问题属于 git history。

## 维护规则

1. 新增或删除模块 → 更新对应 `package-info.java`，跑 `:1.20.1:generateModulesMd` 重新生成 `MODULES.md`。
2. 新增架构决策 → 在 `decisions/` 中创建新 ADR，更新本文件 ADR 索引；若修订旧 ADR，在旧 ADR 头部加 `amended/superseded by` 标注。
3. 发现新陷阱 → 操作类陷阱（执行某流程时易犯）添加到对应 Skill 的 Common Pitfalls 节；架构/领域类陷阱添加到 `decisions/0007-known-pitfalls.md` 或对应 ADR。
4. 新增操作流程 → 创建或更新对应 Skill，更新本文件 Skill 索引。
5. 改 `build.gradle` / `settings.gradle` / Stonecutter node → 同步 AGENTS.md Tooling Restrictions 与本文件导航表（若结构变）。
6. 文档自引用必须验证路径有效性——提交前 grep 全仓库验证无旧路径残留。
7. Skill 的 `references/` 只放支撑该 skill 操作流程的结构化参考（命令清单/模板/API）；架构概念、陷阱根因、实现决策、历史记录归 `docs/`（ADR-0011）。
