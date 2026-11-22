package io.github.tt432.eyelib.particle.runtime;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertIterableEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** @author TT432 */
class ParticleCommandRuntimeTest {
    @Test
    void isValidEffectIdAcceptsNamespacedBedrockIdentifiers() {
        assertTrue(ParticleCommandRuntime.isValidEffectId("minecraft:dragon_breath_fire"));
        assertTrue(ParticleCommandRuntime.isValidEffectId("eyelib:test_unlit_alpha"));
        assertTrue(ParticleCommandRuntime.isValidEffectId("custom.pack_1:rain/snow"));
    }

    @Test
    void isValidEffectIdRejectsIdentifiersWithoutCompleteNamespace() {
        assertFalse(ParticleCommandRuntime.isValidEffectId("snow"));
        assertFalse(ParticleCommandRuntime.isValidEffectId(""));
        assertFalse(ParticleCommandRuntime.isValidEffectId(":snow"));
        assertFalse(ParticleCommandRuntime.isValidEffectId("minecraft:"));
        assertFalse(ParticleCommandRuntime.isValidEffectId("minecraft:a:b"));
        assertFalse(ParticleCommandRuntime.isValidEffectId("minecraft:消防"));
    }

    @Test
    void suggestEffectIdsFiltersCaseInsensitivelyAndRejectsInvalidIds() {
        List<String> suggestions = ParticleCommandRuntime.suggestEffectIds(
                "eyelib:p",
                List.of("eyelib:particle", "eyelib:invalid id", "minecraft:smoke"),
                id -> !id.contains(" ")
        );

        assertIterableEquals(List.of("eyelib:particle"), suggestions);
    }

    @Test
    void suggestEffectIdsKeepsValidActiveIdsInCandidateOrder() {
        List<String> suggestions = ParticleCommandRuntime.suggestEffectIds(
                "",
                List.of("eyelib:alpha", "bad id"),
                id -> !id.contains(" ")
        );

        assertIterableEquals(List.of("eyelib:alpha"), suggestions);
    }

    @Test
    void buildSpawnParticleRequestUsesSupplierAndCopiesCoordinatesAsFloats() {
        ParticleCommandRuntime.SpawnParticleRequest request = ParticleCommandRuntime.buildSpawnParticleRequest(
                "eyelib:particle",
                1.25,
                2.5,
                -3.75,
                () -> "spawn-id"
        );

        assertEquals("spawn-id", request.spawnId());
        assertEquals("eyelib:particle", request.particleId());
        assertEquals(1.25F, request.x());
        assertEquals(2.5F, request.y());
        assertEquals(-3.75F, request.z());
    }

    @Test
    void spawnSuccessMessageUsesNormalizedRequestPayload() {
        ParticleCommandRuntime.SpawnParticleRequest request = new ParticleCommandRuntime.SpawnParticleRequest(
                "spawn-id",
                "eyelib:particle",
                1F,
                2F,
                3F
        );

        assertEquals("已生成粒子: eyelib:particle @ 1.0, 2.0, 3.0", ParticleCommandRuntime.spawnSuccessMessage(request));
    }
}