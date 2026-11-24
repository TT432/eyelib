package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.tt432.eyelib.importer.addon.BedrockBinaryAsset;
import io.github.tt432.eyelib.importer.addon.BedrockResourceValue;
import io.github.tt432.eyelib.importer.addon.BrSoundDefinitions;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationSet;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSet;
import io.github.tt432.eyelib.importer.model.importer.BlockbenchModelImporter;
import io.github.tt432.eyelib.importer.model.importer.ImportedImageData;
import io.github.tt432.eyelib.importer.model.importer.ImportedModelData;
import io.github.tt432.eyelib.importer.model.importer.ModelImporter;
import io.github.tt432.eyelib.model.Model;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 从整份 .bbmodel 中间数据分别生成六类资源。 */
public final class BbModelResourceConverters {
    private BbModelResourceConverters() {
    }

    public record SoundResources(
            Map<String, BrSoundDefinitions> definitionFiles,
            Map<String, BedrockBinaryAsset> files,
            Map<String, String> assetIds,
            List<String> warnings
    ) {
        public SoundResources {
            warnings = List.copyOf(warnings);
        }
    }

    public record ParticleResources(
            Map<String, JsonElement> particles,
            Map<String, ImportedImageData> textures,
            Map<String, String> assetIds,
            List<String> warnings
    ) {
        public ParticleResources {
            warnings = List.copyOf(warnings);
        }
    }

    public static BbModelImportedResources convert(BbModelIntermediate intermediate) {
        ModelImporter.ImportResult modelResult = modelAndAtlas(intermediate);
        Map<String, Model> models = new LinkedHashMap<>();
        models.put(modelResult.model().name(), modelResult.model());

        Map<String, ImportedImageData> textures = toTextures(intermediate, modelResult.atlasImageData());
        BbModelAnimationControllers.Result controllers = toAnimationControllers(intermediate);
        SoundResources sounds = toSounds(intermediate);
        ParticleResources particles = toParticles(intermediate);
        textures.putAll(particles.textures());

        List<String> warnings = new ArrayList<>(intermediate.warnings());
        warnings.addAll(controllers.warnings());
        warnings.addAll(sounds.warnings());
        warnings.addAll(particles.warnings());
        warnings.addAll(validateEffectReferences(intermediate, sounds, particles));
        return new BbModelImportedResources(
                models,
                toAnimations(intermediate),
                controllers.controllers(),
                textures,
                sounds.definitionFiles(),
                sounds.files(),
                particles.particles(),
                warnings
        );
    }

    public static Model toModel(BbModelIntermediate intermediate) {
        return modelAndAtlas(intermediate).model();
    }

    public static BrAnimationSet toAnimations(BbModelIntermediate intermediate) {
        return BbModelAnimations.toAnimationSet(intermediate.source(), intermediate.prefix());
    }

    public static BbModelAnimationControllers.Result toAnimationControllers(BbModelIntermediate intermediate) {
        return BbModelAnimationControllers.convert(intermediate.source(), intermediate.prefix());
    }

    public static Map<String, ImportedImageData> toTextures(BbModelIntermediate intermediate) {
        Map<String, ImportedImageData> result = toTextures(intermediate, modelAndAtlas(intermediate).atlasImageData());
        result.putAll(toParticles(intermediate).textures());
        return result;
    }

    public static SoundResources toSounds(BbModelIntermediate intermediate) {
        String prefix = intermediate.prefix();
        LinkedHashMap<String, BedrockResourceValue.ObjectValue> definitions = new LinkedHashMap<>();
        Map<String, BedrockBinaryAsset> files = new LinkedHashMap<>();
        Map<String, String> assetIds = new LinkedHashMap<>();
        Map<String, Integer> usedNames = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        for (BbModelIntermediate.SoundAsset asset : intermediate.soundAssets()) {
            if (asset.bytes().length == 0) {
                continue;
            }
            BbModelSound source = asset.source();
            String requestedName = BbModelIntermediateConverter.assetName(source.name(), source.path(), source.uuid(), "sound");
            String name = uniqueName(requestedName, usedNames, source.uuid());
            if (!name.equals(requestedName)) {
                warnings.add("声音 " + requestedName + " 重名，改用 " + name);
            }
            String id = BbModelImportNames.soundId(prefix, name);
            String path = BbModelImportNames.soundPath(prefix, name);
            String extension = asset.extension().toLowerCase(java.util.Locale.ROOT);

            JsonObject definition = new JsonObject();
            JsonArray sounds = new JsonArray();
            sounds.add(path);
            definition.add("sounds", sounds);
            definitions.put(id, (BedrockResourceValue.ObjectValue) BedrockResourceValue.fromJsonElement(definition));
            files.put("sounds/" + path + "." + extension, new BedrockBinaryAsset(extension, asset.bytes()));
            assetIds.put(source.uuid(), id);
        }

        Map<String, BrSoundDefinitions> definitionFiles = new LinkedHashMap<>();
        if (!definitions.isEmpty()) {
            String key = "bbmodel/" + BbModelImportNames.escapeResourceSegment(prefix) + "/sound_definitions.json";
            definitionFiles.put(key, new BrSoundDefinitions("1.14.0", definitions));
        }
        return new SoundResources(definitionFiles, files, assetIds, warnings);
    }

    public static ParticleResources toParticles(BbModelIntermediate intermediate) {
        String prefix = intermediate.prefix();
        Map<String, JsonElement> particles = new LinkedHashMap<>();
        Map<String, ImportedImageData> textures = new LinkedHashMap<>();
        Map<String, String> assetIds = new LinkedHashMap<>();
        Map<String, Integer> usedIds = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        for (BbModelIntermediate.ParticleAsset asset : intermediate.particleAssets()) {
            JsonObject content = asset.content();
            if (content == null) {
                continue;
            }
            JsonObject particle = content.deepCopy();
            JsonObject description = nestedObject(particle, "particle_effect", "description");
            if (description == null) {
                warnings.add("粒子 " + asset.source().name() + " 缺少 particle_effect.description，已跳过");
                continue;
            }
            JsonElement identifier = description.get("identifier");
            if (identifier == null || !identifier.isJsonPrimitive()
                    || !identifier.getAsJsonPrimitive().isString() || identifier.getAsString().isBlank()) {
                warnings.add("粒子 " + asset.source().name() + " 缺少有效的 particle_effect.description.identifier，已跳过");
                continue;
            }
            String requestedId = identifier.getAsString();
            String originalId = uniqueName(requestedId, usedIds, asset.source().uuid());
            if (!originalId.equals(requestedId)) {
                warnings.add("粒子标识符 " + requestedId + " 重复，改用 " + originalId);
            }
            String id = BbModelImportNames.qualify(prefix, originalId);
            description.addProperty("identifier", id);

            ImportedImageData texture = asset.texture();
            if (texture != null) {
                String name = BbModelIntermediateConverter.assetName(
                        asset.source().name(), asset.source().path(), asset.source().uuid(), "particle");
                String textureKey = BbModelImportNames.textureKey(prefix, "particles", name);
                if (textures.containsKey(textureKey)) {
                    textureKey = BbModelImportNames.textureKey(prefix, "particles", name + "-" + originalId);
                }
                textures.put(textureKey, texture);
                JsonObject renderParameters = nestedObject(description, "basic_render_parameters");
                if (renderParameters != null) {
                    renderParameters.addProperty("texture", BbModelImportNames.textureReference(textureKey));
                } else {
                    warnings.add("粒子 " + asset.source().name() + " 缺少 basic_render_parameters，无法改写内嵌贴图引用");
                }
            }
            particles.put(id, particle);
            assetIds.put(asset.source().uuid(), id);
        }
        return new ParticleResources(particles, textures, assetIds, warnings);
    }

    private static List<String> validateEffectReferences(
            BbModelIntermediate intermediate,
            SoundResources sounds,
            ParticleResources particles
    ) {
        Map<String, String> soundReferences = new LinkedHashMap<>();
        for (BbModelIntermediate.SoundAsset asset : intermediate.soundAssets()) {
            String id = sounds.assetIds().get(asset.source().uuid());
            if (id != null) {
                registerReference(soundReferences, asset.source().uuid(), id);
                registerReference(soundReferences, asset.source().path(), id);
                registerReference(soundReferences, asset.source().relativePath(), id);
            }
        }
        Map<String, String> particleReferences = new LinkedHashMap<>();
        for (BbModelIntermediate.ParticleAsset asset : intermediate.particleAssets()) {
            String id = particles.assetIds().get(asset.source().uuid());
            if (id != null) {
                registerReference(particleReferences, asset.source().uuid(), id);
                registerReference(particleReferences, asset.source().path(), id);
                registerReference(particleReferences, asset.source().relativePath(), id);
            }
        }

        List<String> warnings = new ArrayList<>();
        for (BbModelAnimation animation : intermediate.source().animations()) {
            for (BbModelAnimation.Animator animator : animation.animators().values()) {
                for (BbModelAnimation.Keyframe keyframe : animator.keyframes()) {
                    for (BbModelAnimation.DataPoint point : keyframe.dataPoints()) {
                        if (keyframe.channel().equals("sound")) {
                            validateReference("动画 " + animation.name() + " 的声音", point.file(), soundReferences, warnings);
                        } else if (keyframe.channel().equals("particle")) {
                            validateReference("动画 " + animation.name() + " 的粒子", point.file(), particleReferences, warnings);
                        }
                    }
                }
            }
        }
        for (BbModelAnimationController controller : intermediate.source().animationControllers()) {
            for (BbModelAnimationController.State state : controller.states()) {
                for (BbModelAnimationController.SoundEffect sound : state.sounds()) {
                    validateReference("控制器 " + controller.name() + " 的声音", sound.file(), soundReferences, warnings);
                }
                for (BbModelAnimationController.ParticleEffect particle : state.particles()) {
                    validateReference("控制器 " + controller.name() + " 的粒子", particle.file(), particleReferences, warnings);
                }
            }
        }
        return warnings;
    }

    private static void registerReference(Map<String, String> references, String reference, String id) {
        if (!reference.isBlank()) {
            references.putIfAbsent(normalizeReference(reference), id);
        }
    }

    private static void validateReference(
            String context,
            String file,
            Map<String, String> references,
            List<String> warnings
    ) {
        if (!file.isBlank() && !references.containsKey(normalizeReference(file))) {
            warnings.add(context + "资产引用无法解析：" + file + "；保留原效果短名");
        }
    }

    private static String normalizeReference(String reference) {
        String normalized = reference.replace('\\', '/').toLowerCase(java.util.Locale.ROOT);
        while (normalized.startsWith("./")) {
            normalized = normalized.substring(2);
        }
        return normalized;
    }

    private static String uniqueName(String requested, Map<String, Integer> used, String uuid) {
        Integer occurrences = used.get(requested);
        if (occurrences == null) {
            used.put(requested, 1);
            return requested;
        }
        String suffix = uuid.isBlank() ? "duplicate" : uuid.substring(0, Math.min(8, uuid.length()));
        int sequence = occurrences + 1;
        String candidate = requested + "-" + suffix;
        while (used.containsKey(candidate)) {
            candidate = requested + "-" + suffix + "-" + sequence;
            sequence++;
        }
        used.put(requested, sequence);
        used.put(candidate, 1);
        return candidate;
    }

    private static ModelImporter.ImportResult modelAndAtlas(BbModelIntermediate intermediate) {
        ImportedModelData model = intermediate.model();
        ImportedModelData named = new ImportedModelData(
                BbModelImportNames.qualify(intermediate.prefix(), intermediate.source().modelIdentifier()),
                model.visibleBox(),
                model.textures(),
                model.bones(),
                model.flipAnimation()
        );
        return BlockbenchModelImporter.importResult(named);
    }

    private static Map<String, ImportedImageData> toTextures(
            BbModelIntermediate intermediate,
            @Nullable ImportedImageData atlas
    ) {
        Map<String, ImportedImageData> textures = new LinkedHashMap<>();
        String prefix = intermediate.prefix();
        int index = 0;
        for (Texture texture : intermediate.source().textures()) {
            ImportedImageData image = texture.imageData();
            if (image == null) {
                continue;
            }
            String fallback = "texture-" + index;
            String name = BbModelIntermediateConverter.assetName(texture.name(), texture.path(), texture.uuid(), fallback);
            String key = BbModelImportNames.textureKey(prefix, "sources", name);
            if (textures.containsKey(key)) {
                key = BbModelImportNames.textureKey(prefix, "sources", name + "-" + index);
            }
            textures.put(key, image);
            index++;
        }
        if (atlas != null) {
            textures.put(BbModelImportNames.textureKey(prefix, "model", "atlas"), atlas);
        }
        return textures;
    }

    @Nullable
    private static JsonObject nestedObject(JsonObject root, String... path) {
        JsonObject current = root;
        for (String segment : path) {
            JsonElement child = current.get(segment);
            if (child == null || !child.isJsonObject()) {
                return null;
            }
            current = child.getAsJsonObject();
        }
        return current;
    }
}
