package io.github.tt432.eyelib.bridge.particle.adapter;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.tt432.eyelib.material.port.PortRenderPass;
import io.github.tt432.eyelib.util.PortResourceLocation;
import io.github.tt432.eyelib.bridge.material.RenderTypeResolver;
import io.github.tt432.eyelib.bridge.material.adapter.RenderPassAdapter;
import io.github.tt432.eyelib.material.render.EntityRenderTypeData;
import io.github.tt432.eyelib.particle.runtime.ParticleDefinition;
import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleEmitter;
import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleInstance;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.ParticleComponentManager;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.ParticleParticleComponent;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance.ParticleAppearanceBillboard;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance.ParticleAppearanceLighting;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance.ParticleAppearanceTinting;
import io.github.tt432.eyelib.particle.runtime.support.ParticleMath;
import io.github.tt432.eyelib.particle.ParticleRenderManager;
import net.minecraft.client.Minecraft;
//? if <26.1 {
import net.minecraft.client.renderer.LightTexture;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
//? if <26.1 {
import net.minecraft.util.FastColor;
//?} else {
import net.minecraft.util.ARGB;
//?}
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.List;
import java.util.Map;

/**
 * Minecraft render-buffer adapter for module-owned Bedrock particle instances.
 */
/** @author TT432 */
public final class BedrockParticleRenderer implements ParticleRenderManager.ParticleRenderer {
    private final PoseStack poseStack;

    //? if >=26.1 {
    /** 26.1 提交制：本帧待写粒子按 RenderType 分组（identity 分组键即 {@link CachedRender#renderType()} 实例）。 */
    private final java.util.Map<Object, java.util.List<BedrockParticleInstance>> pendingByRenderType =
            new java.util.IdentityHashMap<>();
    private final net.minecraft.client.renderer.SubmitNodeCollector collector;
    //?}

    //? if <26.1 {
    public BedrockParticleRenderer(PoseStack poseStack) {
        this.poseStack = poseStack;
    }
    //?} else {
    /**
     * 26.1 构造：{@code poseStack} 为关卡根位姿（相机相对坐标由本类自行换算），
     * {@code collector} 为关卡提交收集器；实际绘制发生在 {@link #finish()} 提交的回调里。
     */
    public BedrockParticleRenderer(PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector) {
        this.poseStack = poseStack;
        this.collector = collector;
    }
    //?}

    /**
     * 每 definition 缓存一次渲染所需的静态数据：组件三元组与 RenderType。
     * 此前每个粒子每帧都会重新 decode 全部组件（含 molang 编译）并重建 RenderType，
     * 占渲染线程 ~73%。组件实现均为无状态 record，缓存安全。
     * 访问全部发生在渲染线程（ParticleRenderManager 经 runtimeServices.submit 串行化），
     * 故用普通 WeakHashMap，无同步开销；弱键保证资源重载后旧 definition 条目被回收。
     */
    private static final Map<ParticleDefinition, CachedRender> RENDER_CACHE = new java.util.WeakHashMap<>();

    @Override
    public void render(BedrockParticleInstance particle) {
        CachedRender cached = RENDER_CACHE.computeIfAbsent(particle.emitter().definition(), CachedRender::create);
        //? if <1.20.6 {
        net.minecraft.client.renderer.RenderType type = (net.minecraft.client.renderer.RenderType) cached.renderType();
        if (io.github.tt432.eyelib.bridge.material.adapter.TextureColorMaterial.contains(type)) {
            if (io.github.tt432.eyelib.bridge.client.compat.oculus.OculusCompat.renderingShadowPass()) return;
            if (io.github.tt432.eyelib.bridge.client.render.adapter.TextureColorWorldPass.collecting()) {
                render(particle, poseStack, io.github.tt432.eyelib.bridge.client.render.adapter.TextureColorWorldPass.buffer(type), cached);
                return;
            }
        }
        //?}
        //? if <26.1 {
        VertexConsumer buffer = Minecraft.getInstance().renderBuffers().bufferSource()
                .getBuffer((net.minecraft.client.renderer.RenderType) cached.renderType());
        render(particle, poseStack, buffer, cached);
        //?} else {
        // 26.1 是提交制：此刻只记录待写粒子，绘制回调在 renderSolid/TranslucentFeatures 阶段执行。
        pendingByRenderType.computeIfAbsent(cached.renderType(), ignored -> new java.util.ArrayList<>()).add(particle);
        //?}
    }

    //? if >=26.1 {
    @Override
    public void finish() {
        if (pendingByRenderType.isEmpty()) {
            return;
        }
        pendingByRenderType.forEach((renderType, group) -> {
            // 每个 RenderType 一个提交节点：节点内位姿是提交时刻的关卡根位姿快照，
            // 按粒子逐个 push/pop 复用同一份快照，避免每粒子一个节点。
            collector.submitCustomGeometry(poseStack, (net.minecraft.client.renderer.rendertype.RenderType) renderType,
                    (submitPose, consumer) -> {
                        PoseStack scratch = new PoseStack();
                        scratch.last().set(submitPose);
                        for (BedrockParticleInstance particle : group) {
                            render(particle, scratch, consumer,
                                    RENDER_CACHE.computeIfAbsent(particle.emitter().definition(), CachedRender::create));
                        }
                    });
        });
        pendingByRenderType.clear();
    }
    //?}

    private record CachedRender(
            @Nullable ParticleAppearanceBillboard billboard,
            @Nullable ParticleAppearanceLighting lighting,
            @Nullable ParticleAppearanceTinting tinting,
            Object renderType
    ) {
        private static CachedRender create(ParticleDefinition definition) {
            List<ParticleParticleComponent> components = ParticleComponentManager.particleComponents(definition);
            ParticleAppearanceBillboard billboard = component(components, ParticleAppearanceBillboard.class);
            ParticleAppearanceLighting lighting = component(components, ParticleAppearanceLighting.class);
            ParticleAppearanceTinting tinting = component(components, ParticleAppearanceTinting.class);

            EntityRenderTypeData factory = RenderTypeResolver.resolveParticle(
                    definition.material(), lighting != null);
            // 粒子光照语义（ADR-0033）：有 lighting 组件 → AMBIENT（仅环境光 tint），
            // 无 → NONE（全亮）；两者都无 vanilla entity shader 的方向光（视角相关明暗根因）
            PortResourceLocation texture = PortResourceLocation.parse(definition.texture());
            PortResourceLocation texturePng = PortResourceLocation.of(texture.namespace(), texture.path() + ".png");
            PortRenderPass pass = factory.factory().apply(texturePng);
            Object renderType = RenderPassAdapter.toRenderType(pass, texturePng);
            return new CachedRender(billboard, lighting, tinting, renderType);
        }
    }

    private static void render(BedrockParticleInstance particle, PoseStack poseStack, VertexConsumer vertexConsumer, CachedRender cached) {
        BedrockParticleEmitter emitter = particle.emitter();
        ParticleAppearanceBillboard billboard = cached.billboard();
        ParticleAppearanceLighting lighting = cached.lighting();
        ParticleAppearanceTinting tinting = cached.tinting();

        poseStack.pushPose();
        //? if <26.1 {
        Vector3f cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().toVector3f();
        //?} else {
        Vector3f cameraPos = Minecraft.getInstance().gameRenderer.getMainCamera().position().toVector3f();
        //?}

        PoseStack.Pose last = poseStack.last();
        Matrix4f pose = last.pose();
        Matrix3f normalPose = last.normal();

        pose.translate(new Vector3f(cameraPos).negate()).translate(particle.position());

        if (emitter.space().position() && emitter.space().rotation()) {
            pose.mul(emitter.baseRotation()).rotateY(ParticleMath.PI);
        } else {
            pose.translate(emitter.position());
        }

        if (billboard != null) {
            ParticleAppearanceBillboard.CameraAccess camera = new ParticleAppearanceBillboard.CameraAccess(
                    Minecraft.getInstance().gameRenderer.getMainCamera().rotation(),
                    cameraPos
            );
            //? if <1.20.6
            pose.rotate(billboard.getRotation(particle, camera, Minecraft.getInstance().getPartialTick()));
            //? if >=1.20.6 && <26.1
            pose.rotate(billboard.getRotation(particle, camera, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true)));
            //? if >=26.1
            pose.rotate(billboard.getRotation(particle, camera, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(true)));
        }

        pose.rotateZ((float) Math.toRadians(particle.rotation()));

        Vector2f size = billboard == null ? new Vector2f(1, 1) : billboard.getSize(particle);
        Vector4f uv = billboard == null ? new Vector4f(0, 0, 1, 1) : billboard.getUV(particle);
        int color = tinting == null ? 0xFF_FF_FF_FF : tinting.getColor(particle);

        float x = size.x;
        float y = size.y;
        Vector3f p0 = new Vector3f(x, y, 0).mulPosition(pose);
        Vector3f p1 = new Vector3f(-x, y, 0).mulPosition(pose);
        Vector3f p2 = new Vector3f(-x, -y, 0).mulPosition(pose);
        Vector3f p3 = new Vector3f(x, -y, 0).mulPosition(pose);

        normalPose.set(pose).invert().transpose();
        Vector3f normal = new Vector3f(0, 0, 1).mul(normalPose);
        int light = getLight(particle, lighting);

        vertex(vertexConsumer, p0, color, uv.x, uv.y, light, normal);
        vertex(vertexConsumer, p1, color, uv.x + uv.z, uv.y, light, normal);
        vertex(vertexConsumer, p2, color, uv.x + uv.z, uv.y + uv.w, light, normal);
        vertex(vertexConsumer, p3, color, uv.x, uv.y + uv.w, light, normal);

        poseStack.popPose();
    }

    // 包级可见：BedrockParticleRendererVertexColorTest 直接验证顶点颜色契约。
    static void vertex(VertexConsumer vertexConsumer, Vector3f position, int color, float u, float v, int light, Vector3f normal) {
        //? if <1.20.6 {
        // 该版本 VertexConsumer 颜色参数是 0..1 的 float；ARGB32 拆出的是 0..255 的 int，
        // 不除 255 会被 BufferBuilder 强转 byte 溢出成乱色（表现为黑块 + 渐出变渐入）。
        vertexConsumer.vertex(position.x, position.y, position.z,
                FastColor.ARGB32.red(color) / 255.0F,
                FastColor.ARGB32.green(color) / 255.0F,
                FastColor.ARGB32.blue(color) / 255.0F,
                FastColor.ARGB32.alpha(color) / 255.0F,
                u, v,
                OverlayTexture.NO_OVERLAY, light, normal.x, normal.y, normal.z);
        //?} else {
        vertexConsumer.addVertex(position.x, position.y, position.z)
                .setColor(
                        //? if <26.1 {
                        FastColor.ARGB32.red(color),
                        FastColor.ARGB32.green(color),
                        FastColor.ARGB32.blue(color),
                        FastColor.ARGB32.alpha(color)
                        //?} else {
                        ARGB.red(color),
                        ARGB.green(color),
                        ARGB.blue(color),
                        ARGB.alpha(color)
                        //?}
                )
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(normal.x, normal.y, normal.z);
        //?}
    }

    private static int getLight(BedrockParticleInstance particle, @Nullable ParticleAppearanceLighting lighting) {
        // Bedrock 语义：无 lighting 组件的粒子自发光（全亮）；声明 lighting 组件才按环境光照着色。
        // 此前逻辑相反，导致声明了 lighting 的粒子恒全亮、未声明的粒子去查环境光。
        if (lighting == null) {
            return fullBrightLight();
        }
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return fullBrightLight();
        }
        // particle.position() 是发射器本地坐标（渲染路径 pose.translate(particle.position())
        // 之后还叠加发射器位置），须换算到世界坐标再查光照，否则恒查世界原点附近 → 光照 0 → 黑。
        Vector3f worldPosition = particle.position().add(particle.emitter().position(), new Vector3f());
        BlockPos blockPosition = new BlockPos(
                Mth.floor(worldPosition.x),
                Mth.floor(worldPosition.y),
                Mth.floor(worldPosition.z)
        );
        //? if <26.1 {
        return LightTexture.pack(
                level.getBrightness(LightLayer.BLOCK, blockPosition),
                level.getBrightness(LightLayer.SKY, blockPosition)
        );
        //?} else {
        return net.minecraft.util.LightCoordsUtil.pack(
                level.getBrightness(LightLayer.BLOCK, blockPosition),
                level.getBrightness(LightLayer.SKY, blockPosition)
        );
        //?}
    }

    private static int fullBrightLight() {
        //? if <26.1 {
        return LightTexture.FULL_BRIGHT;
        //?} else {
        return net.minecraft.util.LightCoordsUtil.FULL_BRIGHT;
        //?}
    }

    @Nullable
    private static <T> T component(List<ParticleParticleComponent> components, Class<T> type) {
        return components.stream()
                .filter(type::isInstance)
                .map(type::cast)
                .findFirst()
                .orElse(null);
    }
}

