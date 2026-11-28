package io.github.tt432.eyelib.client.loader;

import io.github.tt432.eyelib.animation.bedrock.BrAnimation;
import io.github.tt432.eyelib.animation.bedrock.controller.BrAnimationControllers;
import io.github.tt432.eyelib.bridge.client.render.texture.NativeImagePort;
import io.github.tt432.eyelib.bridge.client.sound.AddonSoundPort;
import io.github.tt432.eyelib.bridge.event.TextureChangedEventPublisher;
import io.github.tt432.eyelib.client.manager.ModelManager;
import io.github.tt432.eyelib.client.registry.AnimationAssetRegistry;
import io.github.tt432.eyelib.importer.addon.SoundAssetRegistry;
import io.github.tt432.eyelib.importer.model.bbmodel.BbModelImportedResources;
import io.github.tt432.eyelib.particle.loading.ParticleResourcePublication;
import org.slf4j.Logger;

import java.util.Map;

/** 把整份 .bbmodel 的转换结果发布到各运行时资源表。 */
public final class BbModelResourcePublication {
    private BbModelResourcePublication() {
    }

    public static void publish(Object sourceKey, BbModelImportedResources resources, Logger logger) {
        publish(sourceKey, resources, logger, false);
    }

    public static void publish(Object sourceKey, BbModelImportedResources resources, Logger logger,
                               boolean lowPriorityAnimations) {
        resources.warnings().forEach(warning -> logger.warn("{}: {}", sourceKey, warning));
        ModelManager.INSTANCE.putAll(resources.models());

        BrAnimation animations = BrAnimation.fromSchemaSet(resources.animations());
        Map<String, BrAnimation> animationMap = Map.of(sourceKey.toString(), animations);
        if (lowPriorityAnimations) {
            AnimationAssetRegistry.stageAnimationsLowPriority(sourceKey, animationMap);
        } else {
            AnimationAssetRegistry.stageAnimations(sourceKey, animationMap);
        }
        BrAnimationControllers controllers = BrAnimationControllers.fromSchemaSet(resources.animationControllers());
        AnimationAssetRegistry.stageControllers(sourceKey, Map.of(sourceKey.toString(), controllers));

        ParticleResourcePublication.replaceFromJsonResources(sourceKey, resources.particles(), logger);
        SoundAssetRegistry.stageBbModelSounds(sourceKey, resources.soundDefinitionFiles(), resources.soundFiles());
        AddonSoundPort.triggerSoundReload();

        boolean uploaded = false;
        for (var texture : resources.textures().entrySet()) {
            try {
                NativeImagePort.uploadFromImportedImageData(texture.getKey(), texture.getValue());
                uploaded = true;
            } catch (RuntimeException exception) {
                logger.error("can't upload bbmodel texture {} from {}.", texture.getKey(), sourceKey, exception);
            }
        }
        if (uploaded) {
            NativeImagePort.evictDerivedTextures();
            TextureChangedEventPublisher.post();
        }
    }
}
