package io.github.tt432.eyelib.particle.runtime.bedrock.component;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.tt432.eyelib.TestCodecUtil;
import io.github.tt432.eyelib.molang.MolangScope;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.particle.ParticleClientRuntimeServices;
import io.github.tt432.eyelib.particle.ParticleRenderManager;
import io.github.tt432.eyelib.particle.runtime.ParticleDefinition;
import io.github.tt432.eyelib.particle.runtime.ParticleDefinitionAdapter;
import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleEmitter;
import io.github.tt432.eyelib.particle.runtime.bedrock.BedrockParticleRuntime;
import io.github.tt432.eyelib.particle.runtime.bedrock.ParticleRuntimeEnvironment;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.emitter.EmitterParticleComponent;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.emitter.rate.EmitterRateSteady;
import io.github.tt432.eyelib.particle.runtime.support.ParticleBlackboard;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** @author TT432 */
class EmitterRateSteadyTest {
    @Test
    void onTickEmitsAtSpecifiedRate() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(2), MolangValue.getConstant(10));
        emitter.age = 0.5F;
        steady.onTick(emitter);

        assertEquals(1, emitter.emitCalls);
    }

    @Test
    void onTickAccumulatesDeltaAndEmitsPeriodically() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(2), MolangValue.getConstant(10));
        emitter.age = 0.25F;
        steady.onTick(emitter);
        assertEquals(0, emitter.emitCalls, "2/s 间隔 0.5s，0.25s 时不应提前发射");

        emitter.age = 0.5F;
        steady.onTick(emitter);
        assertEquals(1, emitter.emitCalls);

        emitter.age = 1.0F;
        steady.onTick(emitter);
        assertEquals(2, emitter.emitCalls);
    }

    @ParameterizedTest
    @CsvSource({
            "0,    9,  0",
            "30,   9,  9",
            "40,   9,  12",
            "150,  9,  45",
            "400,  9,  120"
    })
    void fixed30HzStepsMatchTargetEmissionRate(float spawnRate, int steps, int expectedEmits) {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(spawnRate), MolangValue.getConstant(1000));
        for (int step = 1; step <= steps; step++) {
            emitter.age = step / 30.0F;
            if (steady.canEmit(emitter)) {
                steady.onTick(emitter);
            }
        }

        assertEquals(expectedEmits, emitter.emitCalls);
    }

    @Test
    void subUnitRateAccumulatesAcrossSeconds() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(0.5F), MolangValue.getConstant(100));
        for (int step = 1; step <= 120; step++) {
            emitter.age = step / 30.0F;
            steady.onTick(emitter);
        }

        assertEquals(2, emitter.emitCalls, "0.5/s 持续 4 秒应发射 2 个粒子");
    }

    @ParameterizedTest
    @CsvSource({"10", "30", "60", "120"})
    void cumulativeEmissionIsStableAcrossStepFrequencies(int hz) {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(150), MolangValue.getConstant(1000));
        int totalSteps = Math.round(0.3F * hz);
        for (int step = 1; step <= totalSteps; step++) {
            emitter.age = step / (float) hz;
            steady.onTick(emitter);
        }

        assertEquals(45, emitter.emitCalls);
    }

    @Test
    void onTickRespectsMaxParticlesAndDropsDebtWhileCapped() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(150), MolangValue.getConstant(10));
        for (int step = 1; step <= 9; step++) {
            emitter.age = step / 30.0F;
            steady.onTick(emitter);
        }
        assertEquals(10, emitter.emitCalls);
        assertEquals(10, emitter.emitCount);

        // 释放 5 个槽位后再前进 1/30 秒（150/s → 5 个），不应把之前触顶期间的时间补发成 10+ 个
        emitter.emitCount = 5;
        emitter.age = 10 / 30.0F;
        steady.onTick(emitter);
        assertEquals(15, emitter.emitCalls);
    }

    @Test
    void disabledWindowDoesNotAccumulateBurstDebt() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(false);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(150), MolangValue.getConstant(1000));
        emitter.age = 0.5F;
        steady.onTick(emitter);
        assertEquals(0, emitter.emitCalls);

        emitter.setEnabled(true);
        emitter.age = 0.5F + (1.0F / 30.0F);
        steady.onTick(emitter);
        assertEquals(5, emitter.emitCalls);
    }

    @Test
    void dynamicAndInvalidRatesAreHandledSafely() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);
        emitter.scope.set("variable.rate", () -> -5.0F);

        EmitterRateSteady dynamic = new EmitterRateSteady(
                TestCodecUtil.unwrap(MolangValue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("\"variable.rate\""))),
                MolangValue.getConstant(100)
        );

        emitter.age = 0.1F;
        dynamic.onTick(emitter);
        assertEquals(0, emitter.emitCalls, "负发射率不应发射");

        emitter.scope.set("variable.rate", () -> Float.NaN);
        emitter.age = 0.2F;
        dynamic.onTick(emitter);
        assertEquals(0, emitter.emitCalls, "NaN 发射率不应发射");

        emitter.scope.set("variable.rate", () -> 60.0F);
        emitter.age = 0.3F;
        dynamic.onTick(emitter);
        assertEquals(6, emitter.emitCalls, "恢复正发射率后应按增量正常发射");
    }

    @Test
    void onLoopResetsAccumulatorForNewLoop() {
        FakeEmitter emitter = new FakeEmitter();
        emitter.setEnabled(true);

        EmitterRateSteady steady = new EmitterRateSteady(MolangValue.getConstant(2), MolangValue.getConstant(10));
        emitter.age = 0.4F;
        steady.onTick(emitter);
        assertEquals(0, emitter.emitCalls);

        emitter.age = 0.0F;
        steady.onLoop(emitter);
        emitter.age = 0.4F;
        steady.onTick(emitter);
        assertEquals(0, emitter.emitCalls, "onLoop 后不得沿用上轮余量");

        emitter.age = 0.5F;
        steady.onTick(emitter);
        assertEquals(1, emitter.emitCalls);
    }

    @Test
    void shortEmitterWithLongParticleLifetimeEmitsExpectedCountAndFadesOutNaturally() {
        // 覆盖两种 JSON 键序（rate 在 lifetime 前 vs lifetime 在 rate 前），验证发射总数与尾粒子自然消退
        String lifetimeFirst = """
                "minecraft:emitter_lifetime_once": { "active_time": 0.3 },
                "minecraft:emitter_rate_steady": { "spawn_rate": 150, "max_particles": 1000 },
                "minecraft:emitter_shape_point": {},
                "minecraft:particle_lifetime_expression": { "max_lifetime": 3.0 }
                """;
        String rateFirst = """
                "minecraft:emitter_rate_steady": { "spawn_rate": 150, "max_particles": 1000 },
                "minecraft:emitter_lifetime_once": { "active_time": 0.3 },
                "minecraft:emitter_shape_point": {},
                "minecraft:particle_lifetime_expression": { "max_lifetime": 3.0 }
                """;

        for (String components : new String[]{lifetimeFirst, rateFirst}) {
            FakeEnvironment env = new FakeEnvironment();
            ParticleRenderManager manager = new ParticleRenderManager(ParticleClientRuntimeServices.immediate());
            BedrockParticleEmitter emitter = new BedrockParticleRuntime(definition(components), env, manager::spawnParticle)
                    .createEmitter(Optional.empty(), new Vector3f());
            manager.spawnEmitter("smoke", emitter);

            // 推进 0.5 秒（10 ticks）：emitter 在 0.3s 处停止并移除，但 3s 寿命粒子应全部存活
            for (int t = 0; t <= 10; t++) {
                env.ticks = t;
                manager.onRenderTickStart();
            }
            assertTrue(emitter.removed(), "短寿命发射器应在 active_time 后移除");
            assertEquals(0, manager.getEmitterCount());
            assertEquals(45, manager.getParticleCount(), "150/s × 0.3s 应生成 45 个存活粒子");

            // 推进至 3.5 秒（70 ticks）：所有粒子完成自身 3s 寿命后自然归零
            env.ticks = 70;
            manager.onRenderTickStart();
            manager.onRenderTickStart();
            assertEquals(0, manager.getParticleCount(), "粒子到达自身 max_lifetime 后应自然消退归零");
        }
    }

    private static ParticleDefinition definition(String componentsJson) {
        String json = """
                {
                  "format_version": "1.10.0",
                  "particle_effect": {
                    "description": {
                      "identifier": "eyerepro:emission_150",
                      "basic_render_parameters": {
                        "material": "particles_blend",
                        "texture": "eyerepro:textures/particle/soft"
                      }
                    },
                    "components": {
                      %s
                    }
                  }
                }
                """.formatted(componentsJson);
        return TestCodecUtil.unwrap(ParticleDefinitionAdapter.fromSchema(
                TestCodecUtil.unwrap(io.github.tt432.eyelib.importer.particle.BrParticle.CODEC
                        .parse(JsonOps.INSTANCE, JsonParser.parseString(json)))
        ));
    }

    private static final class FakeEnvironment implements ParticleRuntimeEnvironment {
        int ticks;

        @Override
        public int ticks() { return ticks; }

        @Override
        public float partialTick() { return 0; }
    }

    private static final class FakeEmitter implements EmitterParticleComponent.EmitterAccess {
        final MolangScope scope = new MolangScope();
        final ParticleBlackboard blackboard = new ParticleBlackboard();
        int emitCalls;
        int emitCount;
        int loopStarts;
        float age;
        boolean enabled;
        boolean removed;

        @Override
        public MolangScope molangScope() { return scope; }
        @Override
        public ParticleBlackboard blackboard() { return blackboard; }
        @Override
        public float age() { return age; }
        @Override
        public int emitCount() { return emitCount; }
        @Override
        public void emit() { emitCalls++; emitCount++; }
        @Override
        public void onLoopStart() { loopStarts++; }
        @Override
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        @Override
        public boolean enabled() { return enabled; }
        @Override
        public void remove() { removed = true; }
    }
}
