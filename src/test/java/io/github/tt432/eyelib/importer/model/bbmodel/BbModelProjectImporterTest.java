package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.tt432.eyelib.TestCodecUtil;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationEntrySchema;
import io.github.tt432.eyelib.importer.animation.bedrock.BrEffectsKeyFrame;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAcState;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSchema;
import io.github.tt432.eyelib.importer.model.importer.ModelImportException;
import io.github.tt432.eyelib.molang.MolangValue;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BbModelProjectImporterTest {
    @Test
    void importsRealForkEffectAssets() throws Exception {
        BbModelImportedResources resources = BbModelProjectImporter.importFile(fixturePath("smoke_roundtrip.bbmodel"));

        assertTrue(resources.models().containsKey("smoke.geometry.smoke"));
        BrAnimationEntrySchema animation = resources.animations().animations().get("smoke.smoke_anim");
        assertNotNull(animation);

        BrEffectsKeyFrame particleFrame = animation.particleEffects().firstEntry().getValue().get(0);
        assertEquals("smoke:test_particle", particleFrame.effect());
        assertTrue(particleFrame.bindToActor());
        BrEffectsKeyFrame soundFrame = animation.soundEffects().firstEntry().getValue().get(0);
        assertEquals("smoke_sound", soundFrame.effect());

        String particleId = "smoke.smoke:test_particle";
        JsonObject particle = resources.particles().get(particleId).getAsJsonObject();
        JsonObject description = particle.getAsJsonObject("particle_effect").getAsJsonObject("description");
        assertEquals(particleId, description.get("identifier").getAsString());
        assertEquals("eyelib:textures/bbmodel/smoke/particles/smoke_particle",
                description.getAsJsonObject("basic_render_parameters").get("texture").getAsString());
        assertTrue(resources.textures().containsKey("eyelib:textures/bbmodel/smoke/particles/smoke_particle.png"));

        var definitions = resources.soundDefinitionFiles().values().iterator().next().soundDefinitions();
        assertTrue(definitions.containsKey("smoke.smoke_sound"));
        var sound = resources.soundFiles().get("sounds/bbmodel/smoke/smoke_sound.wav");
        assertNotNull(sound);
        assertEquals("wav", sound.extension());
        assertEquals(8044, sound.bytes().length);
        assertTrue(resources.warnings().isEmpty(), () -> "真实内嵌夹具不应产生警告：" + resources.warnings());
    }

    @Test
    void convertsControllerUuidLinksAndEffects() throws Exception {
        BbModelImportedResources resources = BbModelProjectImporter.importFile(fixturePath("controller.bbmodel"));

        BrAnimationControllerSchema controller = resources.animationControllers().animationControllers()
                .get("hero.controller.animation.robot");
        assertNotNull(controller);
        assertEquals("moving", controller.initialState());
        assertEquals(2, controller.states().size());

        BrAcState idle = controller.states().get("idle");
        assertSame(MolangValue.TRUE_VALUE, idle.animations().get("walk"));
        assertEquals("query.is_moving", idle.transitions().get("moving").toString());
        assertEquals(List.of("smoke_sound"), idle.soundEffects());

        BrAcState moving = controller.states().get("moving");
        assertEquals("0.5", moving.animations().get("walk").toString());
        assertEquals("!query.is_moving", moving.transitions().get("idle").toString());
        assertEquals("v.foo = 1;v.bar = 2;", moving.onEntry().toString());
        assertEquals(0.35F, moving.blendTransition());
        assertTrue(moving.blendViaShortestPath());
        assertFalse(moving.particleEffects().get(0).bindToActor());
        assertEquals("hand", moving.particleEffects().get(0).locator().orElseThrow());
        assertEquals("v.p = 1;", moving.particleEffects().get(0).preEffectScript().toString());
        assertTrue(resources.warnings().stream().anyMatch(warning -> warning.contains("sound-uuid")));
        assertTrue(resources.warnings().stream().anyMatch(warning -> warning.contains("particle-uuid")));
    }

    @Test
    void importsMinimizedRealControllerFixture() throws Exception {
        BbModelImportedResources resources = BbModelProjectImporter.importFile(
                fixturePath("diaolingniang_controller.bbmodel"));

        assertTrue(resources.models().containsKey("凋灵娘.unknown"));
        assertTrue(resources.animations().animations().containsKey("凋灵娘.眼神A"));
        BrAnimationControllerSchema controller = resources.animationControllers().animationControllers()
                .get("凋灵娘.player.pre_parallel_2");
        assertNotNull(controller);
        assertEquals("default", controller.initialState());
        assertEquals(6, controller.states().get("default").animations().size());
        assertEquals("v.roaming.eyes_transition==0",
                controller.states().get("default").animations().get("眼神A").toString());
        assertTrue(resources.warnings().isEmpty(), () -> "真实控制器夹具不应产生警告：" + resources.warnings());
    }

    @Test
    void extendedCodecRoundTripsFixtures() throws Exception {
        for (String fixture : List.of(
                "smoke_roundtrip.bbmodel", "controller.bbmodel", "diaolingniang_controller.bbmodel")) {
            BBModel original = new BBModelLoader().load(fixturePath(fixture));
            JsonElement encoded = TestCodecUtil.unwrap(BBModel.CODEC.encodeStart(JsonOps.INSTANCE, original));
            BBModel decoded = TestCodecUtil.unwrap(BBModel.CODEC.parse(JsonOps.INSTANCE, encoded));
            assertEquals(original, decoded, fixture);
        }
    }

    @Test
    void keepsDuplicateSoundAndParticleAssetsWithDistinctNames() throws Exception {
        BBModel source = new BBModelLoader().load(fixturePath("smoke_roundtrip.bbmodel"));
        BbModelSound sound = source.sounds().get(0);
        BbModelParticle particle = source.particles().get(0);
        BBModel duplicated = source.withSounds(List.of(sound, sound)).withParticles(List.of(particle, particle));

        BbModelImportedResources resources = BbModelProjectImporter.importSource(duplicated);

        assertEquals(2, resources.soundFiles().size());
        assertEquals(2, resources.particles().size());
        assertEquals(2, resources.textures().size());
        assertTrue(resources.soundDefinitionFiles().values().iterator().next().soundDefinitions()
                .containsKey("smoke.smoke_sound-02e93258"));
        assertTrue(resources.particles().containsKey("smoke.smoke:test_particle-3c8d637d"));
        assertTrue(resources.warnings().stream().anyMatch(warning -> warning.contains("重名")));
        assertTrue(resources.warnings().stream().anyMatch(warning -> warning.contains("重复")));
    }

    @Test
    void rejectsBlankProjectPrefix() throws Exception {
        BBModel source = new BBModelLoader().load(fixturePath("smoke_roundtrip.bbmodel"));
        assertThrows(ModelImportException.class, () -> BbModelProjectImporter.importSource(source.withName("  ")));
    }

    @Test
    void rejectsInvalidEmbeddedSoundDataUrl() throws Exception {
        BBModel source = new BBModelLoader().load(fixturePath("smoke_roundtrip.bbmodel"));
        BbModelSound sound = source.sounds().get(0);
        BBModel invalid = source.withSounds(List.of(new BbModelSound(
                sound.uuid(), sound.name(), sound.path(), sound.relativePath(), "not-a-data-url", sound.saved())));
        assertThrows(ModelImportException.class, () -> BbModelProjectImporter.importSource(invalid));
    }

    private static Path fixturePath(String fileName) {
        return Path.of("src", "test", "resources", "io", "github", "tt432", "eyelib", "importer",
                "model", "importer", "blockbench", fileName);
    }
}
