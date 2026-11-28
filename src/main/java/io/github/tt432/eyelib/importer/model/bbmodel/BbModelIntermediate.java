package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonObject;
import io.github.tt432.eyelib.importer.model.importer.ImportedImageData;
import io.github.tt432.eyelib.importer.model.importer.ImportedModelData;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** 整份 .bbmodel 的注册表无关中间数据。 */
public record BbModelIntermediate(
        String prefix,
        BBModel source,
        ImportedModelData model,
        List<ParticleAsset> particleAssets,
        List<SoundAsset> soundAssets,
        List<String> warnings
) {
    public BbModelIntermediate {
        particleAssets = List.copyOf(particleAssets);
        soundAssets = List.copyOf(soundAssets);
        warnings = List.copyOf(warnings);
    }

    public record ParticleAsset(
            BbModelParticle source,
            @Nullable JsonObject content,
            @Nullable ImportedImageData texture
    ) {
    }

    public record SoundAsset(
            BbModelSound source,
            byte[] bytes,
            String extension
    ) {
        public SoundAsset {
            bytes = bytes.clone();
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }
}
