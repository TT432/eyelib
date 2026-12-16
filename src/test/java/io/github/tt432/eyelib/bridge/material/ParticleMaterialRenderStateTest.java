package io.github.tt432.eyelib.bridge.material;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.tt432.eyelib.material.gl.BlendFactor;
import io.github.tt432.eyelib.material.render.BrRenderState;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 粒子内建材质渲染状态与无方向光着色器资产契约：
 * 验证 blend/add 粒子关闭深度写入、add 混合因子正确，以及软/加色着色器配置不与 RenderType 冲突。
 */
class ParticleMaterialRenderStateTest {

    @Test
    @DisplayName("particles_blend 与 particles_add 关闭深度写，opaque 与 alpha 保持深度写")
    void builtinParticleDepthWriteSemantics() {
        BrRenderState blend = RenderTypeResolver.builtinParticleState("particles_blend", false).orElseThrow();
        BrRenderState add = RenderTypeResolver.builtinParticleState("particles_add", false).orElseThrow();
        BrRenderState alpha = RenderTypeResolver.builtinParticleState("particles_alpha", false).orElseThrow();
        BrRenderState opaque = RenderTypeResolver.builtinParticleState("particles_opaque", false).orElseThrow();

        assertFalse(blend.writeMask().writeDepth(), "particles_blend 必须关闭深度写，避免低透明烟层遮挡后绘批次");
        assertFalse(add.writeMask().writeDepth(), "particles_add 必须关闭深度写，保证加色叠层无序可累积");
        assertTrue(alpha.writeMask().writeDepth(), "particles_alpha 为硬裁切 cutout，应写深度");
        assertTrue(opaque.writeMask().writeDepth(), "particles_opaque 应写深度");
    }

    @Test
    @DisplayName("particles_add 显式声明加色 RGB 混合因子且保留光照轴")
    void particlesAddUsesAdditiveBlendAndLightingAxis() {
        BrRenderState unlitAdd = RenderTypeResolver.builtinParticleState("particles_add", false).orElseThrow();
        BrRenderState litAdd = RenderTypeResolver.builtinParticleState("particles_add", true).orElseThrow();

        assertEquals(BrRenderState.Transparency.ADDITIVE, unlitAdd.transparency());
        assertEquals(BrRenderState.LightingModel.NONE, unlitAdd.lighting());
        assertEquals(BrRenderState.LightingModel.AMBIENT, litAdd.lighting());
        assertFalse(unlitAdd.cull());

        BrRenderState.Blend blend = unlitAdd.blend().orElseThrow();
        assertEquals(BlendFactor.SourceAlpha, blend.blendSrc());
        assertEquals(BlendFactor.One, blend.blendDst());
        assertEquals(BlendFactor.One, blend.alphaSrc());
        assertEquals(BlendFactor.OneMinusSrcAlpha, blend.alphaDst());
    }

    @Test
    @DisplayName("1.20.1/1.21.1 无方向光粒子着色器：soft/add 使用无 0.1 裁剪片元且 1.20.1 add 声明加色混合")
    void particleUnlitShaderDescriptorsMatchMaterialContracts() throws Exception {
        JsonObject cutout = readShaderJson("assets/eyelib/shaders/core/particle_unlit.json");
        JsonObject soft = readShaderJson("assets/eyelib/shaders/core/particle_unlit_soft.json");
        JsonObject add = readShaderJson("assets/eyelib/shaders/core/particle_unlit_add.json");
        JsonObject cutout121 = readShaderJson("assets/eyelib/shaders/core/particle_unlit_121.json");
        JsonObject soft121 = readShaderJson("assets/eyelib/shaders/core/particle_unlit_121_soft.json");

        assertEquals("minecraft:rendertype_entity_cutout", cutout.get("fragment").getAsString());
        assertEquals("minecraft:rendertype_entity_cutout", cutout121.get("fragment").getAsString());

        assertEquals("minecraft:rendertype_entity_solid", soft.get("fragment").getAsString());
        assertEquals("minecraft:rendertype_entity_solid", add.get("fragment").getAsString());
        assertEquals("minecraft:rendertype_entity_solid", soft121.get("fragment").getAsString());

        JsonObject addBlend = add.getAsJsonObject("blend");
        assertNotNull(addBlend);
        assertEquals("add", addBlend.get("func").getAsString());
        assertEquals("srcalpha", addBlend.get("srcrgb").getAsString());
        assertEquals("1", addBlend.get("dstrgb").getAsString());
        assertEquals("1", addBlend.get("srcalpha").getAsString());
        assertEquals("1-srcalpha", addBlend.get("dstalpha").getAsString());

        JsonObject softBlend = soft.getAsJsonObject("blend");
        assertNotNull(softBlend);
        assertEquals("srcalpha", softBlend.get("srcrgb").getAsString());
        assertEquals("1-srcalpha", softBlend.get("dstrgb").getAsString());
        assertEquals("1", softBlend.get("srcalpha").getAsString());
        assertEquals("1-srcalpha", softBlend.get("dstalpha").getAsString());
    }

    private static JsonObject readShaderJson(String resourcePath) throws Exception {
        var stream = ParticleMaterialRenderStateTest.class.getClassLoader().getResourceAsStream(resourcePath);
        assertNotNull(stream, "缺少着色器资源: " + resourcePath);
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
