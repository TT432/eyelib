package io.github.tt432.eyelib.bridge.particle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import io.github.tt432.eyelib.bridge.network.adapter.EyelibNetworkTransport;
import io.github.tt432.eyelib.bridge.network.particle.SpawnParticlePacket;
import io.github.tt432.eyelib.particle.runtime.ParticleCommandRuntime;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.UUID;

//? if <1.20.6 {
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
//?} else {
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
//?}

/**
 * 基岩版 {@code /particle <effect: string> [position: x y z]} 的服务端实现。
 * <p>
 * 该命令使用独立根名（{@code /bedrockparticle}）而不是复用原版 {@code particle}：基岩版与 Java 版
 * 的同名命令语法不同，挂在原版节点上会让两个语法共用补全与报错路径（用户决策，见
 * {@code docs/specs/bedrock-particle-command-spec.md}）。
 * <p>
 * 粒子定义属于客户端资源（资源包/附加包），服务端不持有 ID 清单，因此命令只校验标识符形状，
 * 生成请求经 {@link SpawnParticlePacket} 广播给同维度客户端，由各客户端按自己的定义表决定能否渲染。
 *
 * @author TT432
 */
//? if <1.20.6 {
@Mod.EventBusSubscriber
//?} else {
@EventBusSubscriber(modid = "eyelib")
//?}
public final class BedrockParticleCommand {
    /**
     * 命令根名。与基岩版 {@code particle} 区分，避免与原版 Java 版同名命令争夺同一节点。
     */
    public static final String NAME = "bedrockparticle";

    private static final String EFFECT_ARGUMENT = "effect";
    private static final String POSITION_ARGUMENT = "position";

    private static final SimpleCommandExceptionType ERROR_INVALID_EFFECT =
            new SimpleCommandExceptionType(Component.literal("无效的粒子标识符（需要 命名空间:路径 形式）"));

    private BedrockParticleCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    /**
     * 注册命令。拆成公开方法便于单元测试直接向测试 dispatcher 注册。
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal(NAME)
                        .requires(BedrockParticleCommand::mayExecute)
                        .then(Commands.argument(EFFECT_ARGUMENT, effectArgument())
                                .executes(context -> spawn(context, context.getSource().getPosition()))
                                .then(Commands.argument(POSITION_ARGUMENT, Vec3Argument.vec3())
                                        .executes(context -> spawn(
                                                context, Vec3Argument.getVec3(context, POSITION_ARGUMENT))
                                        )
                                )
                        )
        );
    }

    /**
     * 复用原版的资源位置参数类型：它已随原版命令树注册进网络序列化表，
     * 自建 {@link ArgumentType} 需要在三个版本的命令参数注册表里各写一份序列化器，否则进服时同步命令树会崩。
     */
    private static ArgumentType<?> effectArgument() {
        //? if <26.1 {
        return net.minecraft.commands.arguments.ResourceLocationArgument.id();
        //?} else {
        return net.minecraft.commands.arguments.IdentifierArgument.id();
        //?}
    }

    //? if <26.1 {
    private static boolean mayExecute(CommandSourceStack source) {
        return source.hasPermission(Commands.LEVEL_GAMEMASTERS);
    }
    //?} else {
    private static boolean mayExecute(CommandSourceStack source) {
        return Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(source);
    }
    //?}

    private static int spawn(CommandContext<CommandSourceStack> context, Vec3 position) throws CommandSyntaxException {
        // 取原文而不是参数值：资源位置参数会把省略命名空间的输入补成 minecraft:，而基岩版要求写全命名空间。
        String effect = rawEffectToken(context);
        if (!ParticleCommandRuntime.isValidEffectId(effect)) {
            throw ERROR_INVALID_EFFECT.create();
        }

        ParticleCommandRuntime.SpawnParticleRequest request = ParticleCommandRuntime.buildSpawnParticleRequest(
                effect, position.x, position.y, position.z, BedrockParticleCommand::newSpawnId);
        SpawnParticlePacket packet = new SpawnParticlePacket(
                request.spawnId(),
                request.particleId(),
                new Vector3f(request.x(), request.y(), request.z())
        );

        // 基岩版 /particle 没有 Java 版的 32/512 格可见范围参数，生成请求发给同维度全部玩家；
        // 结果计数固定为 1（基岩版成功即 1），不按在线人数返回，也不输出聊天反馈。
        CommandSourceStack source = context.getSource();
        MinecraftServer server = source.getServer();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() == source.getLevel()) {
                EyelibNetworkTransport.sendToPlayer(player, packet);
            }
        }
        return 1;
    }

    private static String rawEffectToken(CommandContext<CommandSourceStack> context) {
        for (ParsedCommandNode<CommandSourceStack> parsed : context.getNodes()) {
            if (EFFECT_ARGUMENT.equals(parsed.getNode().getName())) {
                StringRange range = parsed.getRange();
                return context.getInput().substring(range.getStart(), range.getEnd());
            }
        }
        throw new IllegalStateException("命令树缺少 " + EFFECT_ARGUMENT + " 参数节点");
    }

    private static String newSpawnId() {
        return UUID.randomUUID().toString();
    }
}
