package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.annotations.SerializedName;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import lombok.With;
import java.util.List;

/** @author TT432 */
@With
@SuppressWarnings("NullAway")
public record BBModel(
        Meta meta,
        String name,
        @SerializedName("model_identifier")
        String modelIdentifier,
        @SerializedName("visible_box")
        List<Double> visibleBox,
        Resolution resolution,
        List<Element> elements,
        List<Outliner.CubeOrOutliner> outliner,
        List<Texture> textures,
        List<Group> groups,
        List<BbModelAnimation> animations,
        List<BbModelParticle> particles,
        List<BbModelSound> sounds,
        @SerializedName("animation_controllers")
        List<BbModelAnimationController> animationControllers,
        @SerializedName("multi_file_ruleset")
        String multiFileRuleset
) {
    private static final Codec<Outliner.CubeOrOutliner> ROOT_OUTLINER_CODEC = Codec.either(
            Outliner.CODEC,
            Codec.STRING
    ).xmap(
            entry -> entry.map(
                    outliner -> new Outliner.CubeOrOutliner(outliner, null),
                    uuid -> new Outliner.CubeOrOutliner(null, uuid)
            ),
            entry -> entry.outliner() != null
                    ? Either.left(entry.outliner())
                    : Either.right(entry.uuid())
    );

    public static final Codec<BBModel> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            Meta.CODEC.fieldOf("meta").forGetter(BBModel::meta),
            Codec.STRING.fieldOf("name").forGetter(BBModel::name),
            Codec.STRING.fieldOf("model_identifier").forGetter(BBModel::modelIdentifier),
            Codec.DOUBLE.listOf().fieldOf("visible_box").forGetter(BBModel::visibleBox),
            Resolution.CODEC.fieldOf("resolution").forGetter(BBModel::resolution),
            Element.CODEC.listOf().fieldOf("elements").forGetter(BBModel::elements),
            ROOT_OUTLINER_CODEC.listOf().fieldOf("outliner").forGetter(BBModel::outliner),
            Texture.CODEC.listOf().fieldOf("textures").forGetter(BBModel::textures),
            Group.CODEC.listOf().optionalFieldOf("groups", List.of()).forGetter(BBModel::groups),
            BbModelAnimation.CODEC.listOf().optionalFieldOf("animations", List.of()).forGetter(BBModel::animations),
            BbModelParticle.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(BBModel::particles),
            BbModelSound.CODEC.listOf().optionalFieldOf("sounds", List.of()).forGetter(BBModel::sounds),
            BbModelAnimationController.CODEC.listOf().optionalFieldOf("animation_controllers", List.of())
                    .forGetter(BBModel::animationControllers),
            Codec.STRING.optionalFieldOf("multi_file_ruleset", "").forGetter(BBModel::multiFileRuleset)
    ).apply(ins, (meta, name, modelIdentifier, visibleBox, resolution, elements, outliner, textures, groups, animations,
                  particles, sounds, animationControllers, multiFileRuleset) ->
            new BBModel(meta, name, modelIdentifier, visibleBox, resolution, elements, outliner,
                    normalizeTextureUvSize(textures, resolution), groups, animations, particles, sounds, animationControllers,
                    multiFileRuleset)));

    /**
     * 补齐 Blockbench 给 texture 的默认 UV 尺寸：加载时 Project.texture_width/height 来自 resolution，
     * Texture 构造函数把 uv_width/uv_height 默认设成这两个值（textures.js:35-36）。
     * 这里只补默认值，不代表 UV 空间就该用 per-texture 值——是否采信该字段由
     * {@link BbModelFormatSemantics#perTextureUvSize(String, String)} 按格式决定。
     */
    private static List<Texture> normalizeTextureUvSize(List<Texture> textures, Resolution resolution) {
        return textures.stream()
                .map(t -> t.uvWidth() > 0 && t.uvHeight() > 0
                        ? t
                        : t.withUvWidth(t.uvWidth() > 0 ? t.uvWidth() : resolution.width())
                          .withUvHeight(t.uvHeight() > 0 ? t.uvHeight() : resolution.height()))
                .toList();
    }
}
