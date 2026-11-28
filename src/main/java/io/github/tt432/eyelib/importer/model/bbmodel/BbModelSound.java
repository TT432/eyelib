package io.github.tt432.eyelib.importer.model.bbmodel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** 社区版 Blockbench 内嵌的声音资产。 */
public record BbModelSound(
        String uuid,
        String name,
        String path,
        String relativePath,
        String source,
        boolean saved
) {
    public static final Codec<BbModelSound> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            Codec.STRING.optionalFieldOf("uuid", "").forGetter(BbModelSound::uuid),
            Codec.STRING.optionalFieldOf("name", "").forGetter(BbModelSound::name),
            Codec.STRING.optionalFieldOf("path", "").forGetter(BbModelSound::path),
            Codec.STRING.optionalFieldOf("relative_path", "").forGetter(BbModelSound::relativePath),
            Codec.STRING.optionalFieldOf("source", "").forGetter(BbModelSound::source),
            Codec.BOOL.optionalFieldOf("saved", false).forGetter(BbModelSound::saved)
    ).apply(ins, BbModelSound::new));
}
