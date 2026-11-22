package io.github.tt432.eyelib.particle;

import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleEmitter;
import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleInstance;
import it.unimi.dsi.fastutil.objects.Object2ObjectMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectList;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Module-owned client render manager for Bedrock particle emitters and particles.
 * 单例由 bridge 层 {@code ParticleRuntimeBridge} 持有并注入 {@link ParticleClientRuntimeServices}。
 */
/** @author TT432 */
public final class ParticleRenderManager {
    private final Object2ObjectMap<String, BedrockParticleEmitter> emitters = new Object2ObjectOpenHashMap<>();
    /** 活发射器 id 的并发可见视图：updateEmitterPose 提交前判活（见该方法注释）。 */
    private final java.util.Set<String> liveEmitterIds = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private final ObjectList<BedrockParticleInstance> particles = new ObjectArrayList<>();
    private final ParticleClientRuntimeServices runtimeServices;

    private final Predicate<Map.Entry<String, BedrockParticleEmitter>> removeEmitters = entry -> {
        if (entry.getValue().removed()) {
            liveEmitterIds.remove(entry.getKey());
            return true;
        }
        return false;
    };
    private final Consumer<BedrockParticleEmitter> renderEmitters = BedrockParticleEmitter::onRenderFrame;
    private final Predicate<BedrockParticleInstance> removeParticles = BedrockParticleInstance::removed;
    private final Consumer<BedrockParticleInstance> renderParticles = BedrockParticleInstance::onRenderFrame;

    public ParticleRenderManager(ParticleClientRuntimeServices runtimeServices) {
        this.runtimeServices = Objects.requireNonNull(runtimeServices, "runtimeServices");
    }

    public int getEmitterCount() {
        return emitters.size();
    }

    public int getParticleCount() {
        return particles.size();
    }

    public void spawnEmitter(String id, BedrockParticleEmitter emitter) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(emitter, "emitter");
        runtimeServices.submit(() -> {
            if (emitters.containsKey(id)) {
                return;
            }
            emitters.put(id, emitter);
            liveEmitterIds.add(id);
        });
    }

    public void updateEmitterPose(String id, Matrix4fc pose) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(pose, "pose");
        // 提交前判活：动画层对全部历史登记（含发射器已死的条目）每帧调本方法，
        // 不判活会让渲染线程任务队列随动画循环次数线性膨胀（2026-08-18 反馈）。
        if (!liveEmitterIds.contains(id)) {
            return;
        }
        Matrix4f poseCopy = new Matrix4f(pose);
        runtimeServices.submit(() -> {
            BedrockParticleEmitter emitter = emitters.get(id);
            if (emitter != null) {
                emitter.setPose(poseCopy);
            }
        });
    }

    public void removeEmitter(String id) {
        Objects.requireNonNull(id, "id");
        liveEmitterIds.remove(id);
        runtimeServices.submit(() -> emitters.remove(id));
    }

    public void spawnParticle(BedrockParticleInstance particle) {
        Objects.requireNonNull(particle, "particle");
        runtimeServices.submit(() -> particles.add(particle));
    }

    public void onRenderTickStart() {
        emitters.object2ObjectEntrySet().removeIf(removeEmitters);
        emitters.values().forEach(renderEmitters);
        particles.removeIf(removeParticles);
        particles.forEach(renderParticles);
    }

    public void onClientTickStart() {
        emitters.values().forEach(BedrockParticleEmitter::onTick);
    }

    public void renderAfterEntities(ParticleRenderer renderer) {
        Objects.requireNonNull(renderer, "renderer");
        particles.forEach(renderer::render);
        renderer.finish();
    }

    public void clear() {
        emitters.clear();
        liveEmitterIds.clear();
        particles.clear();
    }

    @FunctionalInterface
    public interface ParticleRenderer {
        void render(BedrockParticleInstance particle);

        /**
         * 本帧粒子遍历结束。延迟提交实现（26.1 的 submitCustomGeometry）在这里把整帧几何交给提交收集器，
         * 立即绘制的实现无需动作。
         */
        default void finish() {
        }
    }
}
