# 基岩版 /particle 命令规格

> 决策依据：用户决策（2026-11-22）——独立根名 `/bedrockparticle`、服务端执行并经网络包下发、同维度全部玩家可见。
> 语义来源：[Minecraft Wiki《命令/particle》](https://zh.minecraft.wiki/w/%E5%91%BD%E4%BB%A4/particle) 的基岩版语法 `particle <effect: string> [position: x y z]`。
> 代码权威：`bridge/particle/command/BedrockParticleCommand`、`particle/runtime/ParticleCommandRuntime`、
> `bridge/network/particle/SpawnParticlePacket`、`network/NetClientHandlers`。

## 背景

Java 版与基岩版的 `/particle` 同名但语义不同：Java 版以原版粒子注册表解析 `<name>`，并用
`<delta> <speed> <count>` 控制散布与数量；基岩版只有粒子标识符与可选坐标，标识符是带命名空间的字符串。

eyelib 的基岩粒子定义来自客户端资源包与附加包（`assets/<ns>/eyelib/particles/*.json`），原版 `/particle`
无法生成它们。同时基岩版行为包的 `queue_command` 以字符串命令入队、由服务端命令分发器执行
（`bridge/behavior/adapter/CommandQueueTickAdapter`），因此本命令必须注册在服务端。

## 语法

```
/bedrockparticle <effect: string> [<position: x y z>]
```

| 参数 | 类型 | 语义 |
|------|------|------|
| `effect` | 字符串 | 基岩粒子标识符，必须写全命名空间（`namespace:path`） |
| `position` | 三个浮点坐标 | 生成位置；允许 `~` 相对坐标与 `^` 局部坐标；省略时取命令源位置 |

示例：`/bedrockparticle minecraft:dragon_breath_fire ~5 ~ ~`、`/bedrockparticle eyelib:test_unlit_add ^ ^1 ^4`。

## 行为

1. **解析**：`effect` 省略命名空间时命令失败并报“无效的粒子标识符（需要 命名空间:路径 形式）”。
   标识符形状校验由 `ParticleCommandRuntime.isValidEffectId` 完成，命名空间与路径字符集为
   `[A-Za-z0-9_.-]` 与 `[A-Za-z0-9_./-]`。服务端不持有粒子定义清单，命令不校验标识符是否存在。
2. **下发**：每次执行生成唯一 `spawnId`（UUID），构造 `SpawnParticlePacket` 发给同维度的全部在线玩家。
   基岩版没有 Java 版的 32/512 格可见范围参数，因此不按距离过滤。
3. **客户端**：收到包后按 `particleId` 在本机粒子定义表中查找，命中则创建发射器；未命中静默忽略
   （该客户端没有对应资源包）。同一 `spawnId` 只创建一次。
4. **结果与输出**：成功返回 1（基岩版成功次数恒为 1），不输出聊天反馈（基岩版 1.17.20.23 起不再输出 0）。
   解析失败返回 0 并给出失败消息。

## 权限

需要权限等级 2（游戏管理员，`Commands.LEVEL_GAMEMASTERS`），与原版 `/particle` 一致。
基岩版的“权限等级 1（操作员）+ 启用作弊”在 Java 版侧没有逐位对应项，操作员在 Java 版权限等级为 2。

## 不变量

1. **不改原版命令**：命令使用独立根名，不修改、不合并原版 `particle` 节点；原版语法与行为不变。
2. **服务端不读客户端状态**：命令只做标识符形状校验与广播，不查询客户端粒子定义表。
3. **独立生成标识**：每次执行使用新 `spawnId`，同名粒子重复执行会叠加多个发射器，互不覆盖。
4. **空房间也成功**：同维度没有玩家时仍返回 1（广播集合为空）。

## 限制

- 服务端无法报告标识符不存在：客户端缺少该定义时表现为“没有任何效果”。
- 循环发射器（`minecraft:emitter_lifetime_looping`）生成后不会自动结束，与基岩版一致；再次执行会叠加。
- 不提供 Java 版的 `delta/speed/count/force/viewers` 参数。
- **26.1.2 上粒子只模拟不绘制**：`bridge/particle/ParticleRenderHooks` 的 AFTER_ENTITIES 绘制钩子仅在
  `<26.1` 分支存在，26.1.2 没有对应的绘制入口。这是粒子渲染侧的预存缺口，不是本命令引入的，
  影响所有经 `ParticleSpawnPacket` / 动画生成的基岩粒子。

## 验证

| 验证点 | 方法 | 结果 |
|--------|------|------|
| 命令注册与解析（1.20.1/1.21.1/26.1.2） | 单机超平坦世界内以服务端命令源执行 `bedrockparticle <id> <坐标>` | 三节点均返回成功；1.20.1 返回 1 |
| 网络下发与客户端生成 | 执行后读 `ParticleRenderManager.getEmitterCount()/getParticleCount()` | 1.20.1 为 1/8、1.21.1 为 1/–、26.1.2 为 1/8 |
| 渲染可见性（1.20.1） | 屏幕截图确认粒子四边形出现在世界画面中 | 通过（`eyelib:test_unlit_add` 在视线上生成可见方块） |
| 省略命名空间 | 执行 `bedrockparticle snow` | 返回 0，报“无效的粒子标识符（需要 命名空间:路径 形式）”，发射器数量不变 |
| 相对/局部坐标 | `~ ~1 ~4` 与 `^ ^ ^3` | 两种写法均落到预期位置 |
| 原版命令不受影响 | 执行 `particle minecraft:flame ~ ~1 ~3` | 返回 1，行为不变 |
| 客户端无该定义 | 广播到未安装对应资源包的客户端 | 静默忽略（`ParticleSpawnRuntimeAdapter.spawn` 查不到定义即返回） |

未覆盖：多人服务端（仅集成服务器实测）、1.21.1 的渲染像素（该节点实测时客户端窗口失焦处于暂停，
渲染钩子与 1.20.1 同为 `<26.1` 分支，未单独取像素）、26.1.2 的绘制（见“限制”）。
