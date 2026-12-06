package io.github.tt432.eyelib.particle.runtime.bedrock.component;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.tt432.eyelib.TestCodecUtil;
import io.github.tt432.eyelib.molang.MolangScope;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.molang.MolangValue4;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.ParticleParticleComponent;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance.ParticleAppearanceTinting;
import io.github.tt432.eyelib.particle.runtime.support.ParticleBlackboard;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** @author TT432 */
class ParticleAppearanceTintingTest {
    @Test
    void staticColorReturnsCorrectArgb() {
        FakeParticle particle = new FakeParticle();

        ParticleAppearanceTinting staticTint = new ParticleAppearanceTinting(
                false,
                new MolangValue4(MolangValue.ONE, MolangValue.getConstant(0.5F), MolangValue.ZERO, MolangValue.ONE),
                null
        );
        assertEquals(0xFFFF7F00, staticTint.getColor(particle));
    }

    @Test
    void gradientColorReturnsInterpolatedArgb() {
        FakeParticle particle = new FakeParticle();

        TreeMap<Float, Integer> gradient = new TreeMap<>();
        gradient.put(0F, 0xFF000000);
        gradient.put(1F, 0xFFFFFFFF);
        ParticleAppearanceTinting gradientTint = new ParticleAppearanceTinting(
                true,
                null,
                new ParticleAppearanceTinting.Color(gradient, MolangValue.getConstant(0.5F))
        );
        assertEquals(0xFF7F7F7F, gradientTint.getColor(particle));
    }

    @Test
    void staticColorPreservesAlphaAndClampsChannels() {
        FakeParticle particle = new FakeParticle();

        ParticleAppearanceTinting lowAlpha = new ParticleAppearanceTinting(
                false,
                new MolangValue4(MolangValue.ONE, MolangValue.getConstant(0.5F), MolangValue.ZERO, MolangValue.getConstant(0.25F)),
                null
        );
        assertEquals(0x3FFF7F00, lowAlpha.getColor(particle), "静态 RGBA 必须保留第 4 分量 Alpha");

        ParticleAppearanceTinting outOfRange = new ParticleAppearanceTinting(
                false,
                new MolangValue4(MolangValue.getConstant(-0.5F), MolangValue.getConstant(1.5F),
                        MolangValue.getConstant(Float.NaN), MolangValue.getConstant(2.0F)),
                null
        );
        assertEquals(0xFF00FF00, outOfRange.getColor(particle), "超界与 NaN 通道应钳位到 0..255 不串位");
    }

    @Test
    void gradientDecodesSixAndEightDigitHexColors() {
        var json = JsonParser.parseString("""
                {
                  "color": {
                    "interpolant": "variable.particle_age / variable.particle_lifetime",
                    "gradient": {
                      "0.0": "#1A9437FF",
                      "1.0": "#FFFFFF"
                    }
                  }
                }
                """);
        ParticleAppearanceTinting tinting = TestCodecUtil.unwrap(
                ParticleAppearanceTinting.CODEC.parse(JsonOps.INSTANCE, json));

        FakeParticle start = new FakeParticle();
        start.scope.set("variable.particle_age", () -> 0.0F);
        start.scope.set("variable.particle_lifetime", () -> 1.0F);
        assertEquals(0x1A9437FF, tinting.getColor(start));

        FakeParticle end = new FakeParticle();
        end.scope.set("variable.particle_age", () -> 1.0F);
        end.scope.set("variable.particle_lifetime", () -> 1.0F);
        assertEquals(0xFFFFFFFF, tinting.getColor(end), "6 位 #RRGGBB 梯度应默认不透明 Alpha=0xFF");
    }

    private static final class FakeParticle implements ParticleParticleComponent.ParticleAccess {
        final MolangScope scope = new MolangScope();
        final ParticleBlackboard blackboard = new ParticleBlackboard();
        float lifetime = 2F;
        float age = 0.5F;
        float speed;
        float rotation;
        float rotationRate;
        Vector3f position = new Vector3f();
        Vector3f velocity = new Vector3f();
        boolean removed;
        String blockId;

        @Override
        public MolangScope molangScope() { return scope; }
        @Override
        public ParticleBlackboard blackboard() { return blackboard; }
        @Override
        public float lifetime() { return lifetime; }
        @Override
        public void setLifetime(float lifetime) { this.lifetime = lifetime; }
        @Override
        public float age() { return age; }
        @Override
        public void remove() { removed = true; }
        @Override
        public void setSpeed(float speed) { this.speed = speed; }
        @Override
        public void setRotation(float rotation) { this.rotation = rotation; }
        @Override
        public void setRotationRate(float rotationRate) { this.rotationRate = rotationRate; }
        @Override
        public float rotation() { return rotation; }
        @Override
        public float rotationRate() { return rotationRate; }
        @Override
        public Vector3f position() { return position; }
        @Override
        public Vector3f velocity() { return velocity; }
        @Override
        public void setVelocity(Vector3f velocity) { this.velocity.set(velocity); }
        @Override
        public Optional<String> blockAtPosition() { return Optional.ofNullable(blockId); }
    }
}
