package io.github.tt432.eyelib.importer.model.importer;

import io.github.tt432.eyelib.importer.model.bbmodel.BBModel;
import io.github.tt432.eyelib.importer.model.bbmodel.BBModelLoader;
import org.joml.Vector2f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * bbmodel 的 UV 坐标空间按 Blockbench 的 Project.getUVWidth/getUVHeight 语义取：
 * 开启 per_texture_uv_size 的格式用 texture.uv_width，其余用顶层 resolution。
 */
class BbModelUvSemanticsTest {
    @TempDir
    Path tempDir;

    @Test
    void bedrockFormatUsesProjectResolutionInsteadOfTextureUvSize() throws Exception {
        BBModel model = load(modelJson("bedrock", "", 64, 64, 16, 16, 32, 32, 32, ""));

        ImportedModelData data = ImportedModelData.fromBlockbench(model);

        assertEquals(0.5F, maxU(data), 1.0E-5F, "bedrock 格式没有 per_texture_uv_size，UV 应除以 resolution 64");
        assertEquals(16, data.textures().get(0).width(), "贴图宽度应取图片像素尺寸 16，而不是 UV 尺寸 32");
        assertEquals(16, data.textures().get(0).height());
    }

    @Test
    void freeFormatUsesTextureUvSize() throws Exception {
        BBModel model = load(modelJson("free", "", 64, 64, 16, 16, 32, 32, 32, ""));

        ImportedModelData data = ImportedModelData.fromBlockbench(model);

        assertEquals(1.0F, maxU(data), 1.0E-5F, "free 格式开启 per_texture_uv_size，UV 应除以 texture.uv_width 32");
    }

    @Test
    void bedrockWithMultiFileRulesetUsesTextureUvSize() throws Exception {
        BBModel model = load(modelJson("bedrock", "  \"multi_file_ruleset\": \"multi_texture\",\n", 64, 64, 16, 16, 32, 32, 32, ""));

        ImportedModelData data = ImportedModelData.fromBlockbench(model);

        assertEquals(1.0F, maxU(data), 1.0E-5F, "multi_file_ruleset 开启后 bedrock 也应使用 per-texture UV 尺寸");
    }

    @Test
    void textureWithoutEmbeddedImageFallsBackToJsonPixelSize() throws Exception {
        BBModel model = load(modelJson("free", "", 16, 16, 32, 24, 16, 16, 16, ""));

        ImportedModelData data = ImportedModelData.fromBlockbench(model);

        assertEquals(32, data.textures().get(0).width(), "没有内嵌图片时应使用 JSON 的 width，而不是 UV 尺寸");
        assertEquals(24, data.textures().get(0).height());
    }

    @Test
    void bedrockFixtureWithoutUvFieldsUsesResolutionAndPixelSize() throws Exception {
        BBModel model = new BBModelLoader().load(fixturePath("blockbench/bedrock_minimal.bbmodel"));

        ImportedModelData data = ImportedModelData.fromBlockbench(model);

        assertEquals(0.25F, maxU(data), 1.0E-5F, "resolution 64、面 UV 16，应归一化为 0.25");
        assertEquals(16, data.textures().get(0).width(), "贴图像素尺寸应为 16，而不是 resolution 64");
        assertEquals(16, data.textures().get(0).height());
    }

    private static Path fixturePath(String relativePath) throws Exception {
        return Path.of(BbModelUvSemanticsTest.class
                .getResource("/io/github/tt432/eyelib/importer/model/importer/" + relativePath)
                .toURI());
    }

    private float maxU(ImportedModelData data) {
        List<Vector2f> uvs = data.bones().get(0).cubes().get(0).faces().get(0).uvs();
        return uvs.stream().map(uv -> uv.x).max(Float::compare).orElseThrow();
    }

    private BBModel load(String json) throws IOException {
        Path file = tempDir.resolve("uv_semantics.bbmodel");
        Files.writeString(file, json, StandardCharsets.UTF_8);
        return new BBModelLoader().load(file);
    }

    private static String modelJson(String modelFormat, String multiFileRulesetField,
                                    int resolutionWidth, int resolutionHeight,
                                    int pixelWidth, int pixelHeight,
                                    int uvWidth, int uvHeight,
                                    int faceUv, String source) {
        return """
                {
                  "meta": {"format_version": "5.0", "model_format": "%s", "box_uv": false},
                  "name": "uv_semantics",
                  "model_identifier": "geometry.uv_semantics",
                  "visible_box": [1.0, 1.0, 1.0],
                %s  "resolution": {"width": %d, "height": %d},
                  "elements": [
                    {
                      "name": "cube", "box_uv": false, "from": [0, 0, 0], "to": [16, 16, 16],
                      "origin": [8, 8, 8], "uv_offset": [0, 0], "inflate": 0, "type": "cube",
                      "uuid": "cube-1",
                      "faces": {
                        "north": {"uv": [0, 0, %d, %d], "texture": 0},
                        "east": {"uv": [0, 0, %d, %d], "texture": 0},
                        "south": {"uv": [0, 0, %d, %d], "texture": 0},
                        "west": {"uv": [0, 0, %d, %d], "texture": 0},
                        "up": {"uv": [0, 0, %d, %d], "texture": 0},
                        "down": {"uv": [0, 0, %d, %d], "texture": 0}
                      }
                    }
                  ],
                  "outliner": [
                    {
                      "name": "root", "origin": [8, 8, 8], "rotation": [0, 0, 0],
                      "uuid": "root-1", "children": ["cube-1"],
                      "isOpen": true, "export": true, "locked": false,
                      "visibility": true, "mirror_uv": false, "color": 0, "autouv": 0
                    }
                  ],
                  "textures": [
                    {
                      "path": "t.png", "name": "t", "id": "0",
                      "width": %d, "height": %d,
                      "uv_width": %d, "uv_height": %d,
                      "source": "%s"
                    }
                  ],
                  "groups": []
                }
                """.formatted(modelFormat, multiFileRulesetField,
                resolutionWidth, resolutionHeight,
                faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv, faceUv,
                pixelWidth, pixelHeight, uvWidth, uvHeight, source);
    }
}
