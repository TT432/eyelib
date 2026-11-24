package io.github.tt432.eyelib.client.gui.manager.reload;

import io.github.tt432.eyelib.animation.AnimationRegistries;
import io.github.tt432.eyelib.animation.bedrock.controller.BrAnimationController;
import io.github.tt432.eyelib.client.manager.ModelManager;
import io.github.tt432.eyelib.client.registry.AnimationAssetRegistry;
import io.github.tt432.eyelib.importer.addon.SoundAssetRegistry;
import io.github.tt432.eyelib.particle.loading.ParticleDefinitionRegistry;
import io.github.tt432.eyelib.particle.loading.ParticleResourcePublication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ManagerResourceImportPlannerBbModelTest {
    @TempDir
    Path tempDir;

    @AfterEach
    void resetRegistries() {
        AnimationAssetRegistry.resetStaging();
        ParticleResourcePublication.resetStaging();
        SoundAssetRegistry.resetStaging();
        ModelManager.INSTANCE.replaceAll(Map.of());
    }

    @Test
    void singleFileAndFolderPublishSameControllerResources() throws Exception {
        Path modelDirectory = Files.createDirectories(tempDir.resolve("models"));
        Path file = modelDirectory.resolve("controller.bbmodel");
        Files.copy(fixturePath(), file);
        var logger = LoggerFactory.getLogger(getClass());

        resetRegistries();
        ManagerResourceImportPlanner.loadSingleFile(tempDir, file, logger);
        assertControllerResources();

        resetRegistries();
        ManagerResourceImportPlanner.loadResourceFolder(tempDir, logger);
        assertControllerResources();
    }

    private static void assertControllerResources() {
        assertNotNull(ModelManager.INSTANCE.get("hero.geometry.robot"));
        assertNotNull(AnimationRegistries.animation().get("hero.animation.robot.walk"));
        var controller = AnimationRegistries.animation().get("hero.controller.animation.robot");
        BrAnimationController typed = assertInstanceOf(BrAnimationController.class, controller);
        assertSame(typed.states().get("moving"), typed.initialState());
        assertTrue(SoundAssetRegistry.knownSoundIds().isEmpty());
        assertTrue(ParticleDefinitionRegistry.store().all().isEmpty());
    }

    private static Path fixturePath() {
        return Path.of("src", "test", "resources", "io", "github", "tt432", "eyelib", "importer",
                "model", "importer", "blockbench", "controller.bbmodel");
    }
}
