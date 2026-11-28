package io.github.tt432.eyelib.importer.model.bbmodel;

import org.jspecify.annotations.Nullable;

import java.util.Set;

/**
 * .bbmodel 所属格式的 per_texture_uv_size 特性判定。
 *
 * <p>Blockbench 决定 UV 坐标空间的来源是：
 * {@code getUVWidth() { return Format.per_texture_uv_size ? texture.uv_width : Project.texture_width }}
 * （js/texturing/textures.js:268）。开启该特性的格式见各自格式定义：free（js/formats/generic.ts:23）、
 * image（js/formats/image.ts:199）、optifine_entity（js/formats/optifine/optifine_jem.js:395）、
 * optifine_part（js/formats/optifine/optifine_jpm.js:63）。bedrock 实体的该特性随
 * multi_file_ruleset 动态开启（js/formats/bedrock/bedrock.js:1598-1600）；其余格式未定义，
 * 即始终使用项目 resolution。
 */
public final class BbModelFormatSemantics {
    private static final Set<String> PER_TEXTURE_UV_SIZE_FORMATS = Set.of(
            "free", "image", "optifine_entity", "optifine_part"
    );

    private BbModelFormatSemantics() {
    }

    public static boolean perTextureUvSize(@Nullable String modelFormat, @Nullable String multiFileRuleset) {
        if (modelFormat == null) {
            return false;
        }
        if ("bedrock".equals(modelFormat)) {
            return multiFileRuleset != null && !multiFileRuleset.isEmpty();
        }
        return PER_TEXTURE_UV_SIZE_FORMATS.contains(modelFormat);
    }
}
