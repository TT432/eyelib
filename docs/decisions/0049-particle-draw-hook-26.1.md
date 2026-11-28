# ADR-0049：26.1 粒子绘制入口——SubmitCustomGeometryEvent 与延迟提交

> **状态**：已实施（2026-11-22）
> **关联**：ADR-0033（粒子光照模型轴）、ADR-0035（Wintersky 集成）、ADR-0045（渲染 sink 批次与阶段优先级）

---

## 背景

`ParticleRenderManager` 管理的基岩粒子有三个来源：命令（`/bedrockparticle`）、实体动画与网络包。在 ≤1.21.1，
`bridge/particle/ParticleRenderHooks` 用 `RenderLevelStageEvent.AFTER_ENTITIES` 每帧调用
`ParticleRenderManager.renderAfterEntities`，`BedrockParticleRenderer` 立即往 `MultiBufferSource` 写顶点。

26.1 的关卡渲染改成「提交制」：vanilla 先在 `LevelRenderer.renderLevel` 里把实体、方块实体、原版粒子提交给
`SubmitNodeCollector`，再由 `FeatureRenderDispatcher` 按 RenderType 统一绘制。`RenderLevelStageEvent.Stage` 枚举不存在了，
`ParticleRenderHooks` 的 AFTER_ENTITIES 钩子被 `//? if <26.1` 挡掉后没有替代入口
（`ParticleRenderManager.renderAfterEntities` 曾全仓库零调用点），于是 26.1 上基岩粒子只模拟、不渲染。

同处 26.1 分支的 `BedrockParticleRenderer` 还把顶点写进 `Minecraft.renderBuffers().bufferSource()`；
该缓冲在实体几何提交后即被 `endBatch()`，之后写入的顶点不会被任何阶段绘制。

2026-11-22 以 `/bedrockparticle` 实测确认：命令下发正常、客户端 `getEmitterCount()=1`、`getParticleCount()=8`，
画面没有任何粒子。

## 决策

1. **绘制入口**：26.1 订阅 `net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent`。它由 vanilla 在提交完
   实体、方块实体、原版粒子之后、`renderSolidFeatures()` 之前触发，携带关卡根位姿与 `SubmitNodeCollector`，
   是 NeoForge 为「非实体/非方块实体/非原版粒子的世界几何」提供的官方入口。
2. **提交粒度**：`BedrockParticleRenderer` 的 26.1 构造接收 `SubmitNodeCollector`；`render(particle)` 只按
   `CachedRender#renderType()`（同一 `ParticleDefinition` 的缓存实例）把粒子分组暂存，不写顶点。
3. **完成信号**：`ParticleRenderManager.ParticleRenderer` 新增 `default void finish() {}`，
   `renderAfterEntities` 在遍历结束后调用。26.1 实现在 `finish()` 里对每个 RenderType 提交**一个**
   `submitCustomGeometry` 节点，节点回调把该组粒子逐个写成四边形（复用既有
   `render(particle, poseStack, consumer, cached)`），并把节点的 `PoseStack.Pose` 快照复制进临时 `PoseStack` 后
   push/pop 复用。`<26.1` 不覆盖 `finish()`，行为不变。
4. **不改立即绘制路径**：≤1.21.1 仍用 `AFTER_ENTITIES` + `MultiBufferSource`。

## 后果

- 26.1 与 ≤1.21.1 的基岩粒子都能绘制；命令、动画、网络包三条来源共用同一条绘制链。
- 同一 `ParticleDefinition` 的整帧粒子共享一个提交节点（RenderType 实例由定义缓存），不同定义即使材质相同也各占一个节点。
  节点数上限为「当帧活跃粒子定义数」，与粒子数无关。
- 26.1 的绘制时机归 vanilla：不透明粒子进 `renderSolidFeatures`，半透明/叠加进 `renderTranslucentFeatures`，
  提交顺序不保证等于绘制顺序（与实体几何相同的既有约束）。
- `ParticleRenderer` 保持函数式接口（`finish` 是 default 方法），既有实现与测试不用改。
- 26.1 的 clientsmoke 帧捕获被 `//? if <26.1` 关闭，粒子像素没有常驻回归用例；本次验证用临时截图探针完成，
  探针已在验证后删除。

## 验证

| 验证点 | 方法 | 结果 |
|--------|------|------|
| 26.1.2 绘制 | `/bedrockparticle eyelib:test_unlit_add ~ ~2 ~4`，经客户端内临时截图探针取帧并读图 | 屏幕中心出现白色粒子四边形，修复前同场景无任何粒子 |
| 26.1.2 命令链未回归 | 同一命令后读 `getEmitterCount()/getParticleCount()` | 1 / 8 |
| 1.20.1 立即绘制未回归 | 同一命令 + `Screenshot.grab` 取帧 | 画面同样出现该四边形 |
| 三节点编译/NullAway/单测 | `:1.20.1`、`:1.21.1`、`:26.1.2` 的 build / nullawayMain / test | 全绿 |
| clientsmoke | 1.20.1 与 26.1.2 的 `mcmcp_clientsmoke` | 12/12、9/9 通过（不含粒子像素用例） |
