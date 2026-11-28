package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonElement;
import io.github.tt432.eyelib.importer.addon.BedrockBinaryAsset;
import io.github.tt432.eyelib.importer.addon.BrSoundDefinitions;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationSet;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSet;
import io.github.tt432.eyelib.importer.model.importer.ImportedImageData;
import io.github.tt432.eyelib.model.Model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 第二阶段生成的六类资源；此类型本身不执行注册。 */
public record BbModelImportedResources(
        Map<String, Model> models,
        BrAnimationSet animations,
        BrAnimationControllerSet animationControllers,
        Map<String, ImportedImageData> textures,
        Map<String, BrSoundDefinitions> soundDefinitionFiles,
        Map<String, BedrockBinaryAsset> soundFiles,
        Map<String, JsonElement> particles,
        List<String> warnings
) {
    public BbModelImportedResources {
        models = new LinkedHashMap<>(models);
        textures = new LinkedHashMap<>(textures);
        soundDefinitionFiles = new LinkedHashMap<>(soundDefinitionFiles);
        soundFiles = new LinkedHashMap<>(soundFiles);
        particles = new LinkedHashMap<>(particles);
        warnings = List.copyOf(warnings);
    }

    public static BbModelImportedResources merge(List<BbModelImportedResources> inputs) {
        Map<String, Model> models = new LinkedHashMap<>();
        Map<String, io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationEntrySchema> animations = new LinkedHashMap<>();
        Map<String, io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSchema> controllers =
                new LinkedHashMap<>();
        Map<String, ImportedImageData> textures = new LinkedHashMap<>();
        Map<String, BrSoundDefinitions> soundDefinitions = new LinkedHashMap<>();
        Map<String, BedrockBinaryAsset> soundFiles = new LinkedHashMap<>();
        Map<String, JsonElement> particles = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        for (BbModelImportedResources input : inputs) {
            models.putAll(input.models);
            animations.putAll(input.animations.animations());
            controllers.putAll(input.animationControllers.animationControllers());
            textures.putAll(input.textures);
            soundDefinitions.putAll(input.soundDefinitionFiles);
            soundFiles.putAll(input.soundFiles);
            particles.putAll(input.particles);
            warnings.addAll(input.warnings);
        }
        return new BbModelImportedResources(
                models,
                new BrAnimationSet(animations),
                new BrAnimationControllerSet(controllers),
                textures,
                soundDefinitions,
                soundFiles,
                particles,
                warnings
        );
    }
}
