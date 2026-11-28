package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/** 社区版 Blockbench 内嵌的粒子资产。 */
public record BbModelParticle(
        String uuid,
        String name,
        String path,
        String relativePath,
        String texturePath,
        String relativeTexturePath,
        String texture,
        @Nullable JsonObject content,
        boolean saved
) {
    public static final Codec<BbModelParticle> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            Codec.STRING.optionalFieldOf("uuid", "").forGetter(BbModelParticle::uuid),
            Codec.STRING.optionalFieldOf("name", "").forGetter(BbModelParticle::name),
            Codec.STRING.optionalFieldOf("path", "").forGetter(BbModelParticle::path),
            Codec.STRING.optionalFieldOf("relative_path", "").forGetter(BbModelParticle::relativePath),
            Codec.STRING.optionalFieldOf("texture_path", "").forGetter(BbModelParticle::texturePath),
            Codec.STRING.optionalFieldOf("relative_texture_path", "").forGetter(BbModelParticle::relativeTexturePath),
            Codec.STRING.optionalFieldOf("texture", "").forGetter(BbModelParticle::texture),
            BbModelCodecs.JSON_OBJECT_CODEC.optionalFieldOf("content").forGetter(p -> Optional.ofNullable(p.content)),
            Codec.BOOL.optionalFieldOf("saved", false).forGetter(BbModelParticle::saved)
    ).apply(ins, (uuid, name, path, relativePath, texturePath, relativeTexturePath, texture, content, saved) ->
            new BbModelParticle(uuid, name, path, relativePath, texturePath, relativeTexturePath, texture,
                    content.orElse(null), saved)));
}
