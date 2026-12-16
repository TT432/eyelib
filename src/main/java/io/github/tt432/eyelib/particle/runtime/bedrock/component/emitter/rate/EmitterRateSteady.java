package io.github.tt432.eyelib.particle.runtime.bedrock.component.emitter.rate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.emitter.EmitterParticleComponent;

/** @author TT432 */
public record EmitterRateSteady(
        MolangValue spawnRate,
        MolangValue maxParticles
) implements EmitterParticleComponent {
    public static final Codec<EmitterRateSteady> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            MolangValue.CODEC.fieldOf("spawn_rate").forGetter(EmitterRateSteady::spawnRate),
            MolangValue.CODEC.fieldOf("max_particles").forGetter(EmitterRateSteady::maxParticles)
    ).apply(ins, EmitterRateSteady::new));

    /** 单步发射安全上限，防止恶意/极端 Molang 表达式在单帧拖死渲染线程。 */
    private static final int MAX_EMITS_PER_TICK = 10000;
    /** 补偿 float32 步进时间（如 1/30f、0.7f）相对双精度间隔的舍入误差，避免整步边界漏发。 */
    private static final double INTERVAL_EPSILON_RATIO = 1.0e-6;

    private static final class Data {
        boolean initialized;
        double lastAge;
        double accumulatedTime;
        double nextInterval;
        boolean hasNextInterval;

        void reset(double age) {
            this.initialized = true;
            this.lastAge = age;
            this.accumulatedTime = 0.0;
            this.nextInterval = 0.0;
            this.hasNextInterval = false;
        }
    }

    @Override
    public void onTick(EmitterAccess emitter) {
        Data data = emitter.blackboard().getOrCreate("emitter_rate_steady", Data.class, new Data());
        double age = emitter.age();
        if (!Double.isFinite(age)) {
            return;
        }
        if (!data.initialized) {
            data.initialized = true;
            data.lastAge = 0.0;
            data.accumulatedTime = 0.0;
            data.hasNextInterval = false;
        }

        double dt = age - data.lastAge;
        data.lastAge = age;
        if (dt <= 0.0) {
            return;
        }
        if (!emitter.enabled() || !canEmit(emitter)) {
            // 休眠或达到存活上限期间不攒欠账，避免恢复后一次性爆量补发
            data.accumulatedTime = 0.0;
            data.hasNextInterval = false;
            return;
        }

        data.accumulatedTime += dt;

        int emittedThisTick = 0;
        while (emittedThisTick < MAX_EMITS_PER_TICK) {
            if (!emitter.enabled() || !canEmit(emitter)) {
                data.accumulatedTime = 0.0;
                data.hasNextInterval = false;
                break;
            }
            if (!data.hasNextInterval) {
                float rate = spawnRate.eval(emitter.molangScope());
                if (!Float.isFinite(rate) || rate <= 0.0F) {
                    data.accumulatedTime = 0.0;
                    break;
                }
                data.nextInterval = 1.0 / rate;
                data.hasNextInterval = true;
            }

            if (data.accumulatedTime + data.nextInterval * INTERVAL_EPSILON_RATIO < data.nextInterval) {
                break;
            }

            data.accumulatedTime = Math.max(0.0, data.accumulatedTime - data.nextInterval);
            // Bedrock 语义：spawn_rate 每次发射粒子后重新求值，支持动态 Molang 表达式
            data.hasNextInterval = false;
            emitter.emit();
            emittedThisTick++;
        }

        if (emittedThisTick >= MAX_EMITS_PER_TICK) {
            data.accumulatedTime = 0.0;
            data.hasNextInterval = false;
        }
    }

    @Override
    public void onLoop(EmitterAccess emitter) {
        Data data = emitter.blackboard().getOrCreate("emitter_rate_steady", Data.class, new Data());
        double age = emitter.age();
        data.reset(Double.isFinite(age) ? age : 0.0);
    }

    @Override
    public boolean canEmit(EmitterAccess emitter) {
        float max = maxParticles.eval(emitter.molangScope());
        return Float.isFinite(max) && emitter.emitCount() < max;
    }
}