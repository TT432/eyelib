//? if <1.20.6 {
package io.github.tt432.eyelib.smoke;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import io.github.tt432.clientsmoke.runtime.ClientSmokeVisualHooks;
import io.github.tt432.clientsmokeannotation.ClientSmoke;
import io.github.tt432.eyelib.bridge.material.RenderTypeResolver;
import io.github.tt432.eyelib.bridge.material.adapter.ParticleUnlitShaders;
import io.github.tt432.eyelib.bridge.material.adapter.RenderPassAdapter;
import io.github.tt432.eyelib.material.render.BrRenderState;
import io.github.tt432.eyelib.util.PortResourceLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * 真实 GPU 像素验证：particles_add 加色叠层累积（含 opaque→blend→add 交替）、
 * particles_blend 低纹理 Alpha（&lt;0.1）保留，以及半透明烟层不写深度不遮挡后绘加色粒子。
 */
@ClientSmoke(description = "粒子加色混合、软边缘保留与半透明深度写像素验证", priority = 3)
@SuppressWarnings("PMD.UseUtilityClass")
public class ParticleDisplaySmoke {
    public ParticleDisplaySmoke() {
        ClientSmokeVisualHooks.set(mc -> {
            // 1. 验证三类无方向光粒子 shader 变体均已注册且未误共用
            BrRenderState cutoutState = RenderTypeResolver.builtinParticleState("particles_alpha", false).orElseThrow();
            BrRenderState blendState = RenderTypeResolver.builtinParticleState("particles_blend", false).orElseThrow();
            BrRenderState addState = RenderTypeResolver.builtinParticleState("particles_add", false).orElseThrow();
            ShaderInstance cutoutShader = ParticleUnlitShaders.unlitShader(cutoutState);
            ShaderInstance blendShader = ParticleUnlitShaders.unlitShader(blendState);
            ShaderInstance addShader = ParticleUnlitShaders.unlitShader(addState);
            if (cutoutShader == null || blendShader == null || addShader == null) {
                throw new AssertionError("粒子 unlit shader 变体未全部注册: cutout=" + cutoutShader
                        + " blend=" + blendShader + " add=" + addShader);
            }
            if (cutoutShader == blendShader || blendShader == addShader) {
                throw new AssertionError("cutout/soft/add 粒子 shader 变体必须区分");
            }

            // 2. 准备 1x1 纯白与 1x1 柔边低透明（alpha=16/255≈0.063 < 0.1）两张动态贴图
            NativeImage whiteImg = new NativeImage(1, 1, false);
            whiteImg.setPixelRGBA(0, 0, 0xFFFFFFFF);
            NativeImage softImg = new NativeImage(1, 1, false);
            softImg.setPixelRGBA(0, 0, 0x10FFFFFF);

            ResourceLocation whiteLoc = new ResourceLocation("eyelib", "particle_smoke_white");
            ResourceLocation softLoc = new ResourceLocation("eyelib", "particle_smoke_soft");
            mc.getTextureManager().register(whiteLoc, new DynamicTexture(whiteImg));
            mc.getTextureManager().register(softLoc, new DynamicTexture(softImg));

            PortResourceLocation whitePort = PortResourceLocation.of("eyelib", "particle_smoke_white");
            PortResourceLocation softPort = PortResourceLocation.of("eyelib", "particle_smoke_soft");

            RenderType opaqueType = resolveParticleRenderType("particles_opaque", whitePort);
            RenderType blendWhiteType = resolveParticleRenderType("particles_blend", whitePort);
            RenderType blendSoftType = resolveParticleRenderType("particles_blend", softPort);
            RenderType addWhiteType = resolveParticleRenderType("particles_add", whitePort);

            Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
            VertexSorting sorting = RenderSystem.getVertexSorting();
            PoseStack mv = RenderSystem.getModelViewStack();
            mv.pushPose();
            try {
                mv.setIdentity();
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.DISTANCE_TO_ORIGIN);
                RenderSystem.setShaderColor(1, 1, 1, 1);
                RenderSystem.clearColor(0, 0, 0, 1);
                RenderSystem.depthMask(true);
                RenderSystem.clear(16640, false);

                MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();

                // 先刷一次不透明 pass 触发 BlendMode 状态切换，复现最坏混合状态场景
                drawQuad(buf.getBuffer(opaqueType), -0.99F, -0.94F, 0F, 0.2F, 0.2F, 0.2F, 1.0F);
                buf.endBatch(opaqueType);

                // 区域 1 (x≈0.175): 1 层 particles_add (#1A9437FF)
                float r = 0x94 / 255.0F;
                float g = 0x37 / 255.0F;
                float b = 1.0F;
                float a = 0x1A / 255.0F;
                drawQuad(buf.getBuffer(addWhiteType), -0.85F, -0.45F, 0F, r, g, b, a);
                buf.endBatch(addWhiteType);

                // 区域 2 (x≈0.40): 交替 blend → add → blend 绘制 30 层 particles_add (#1A9437FF)
                for (int i = 0; i < 30; i++) {
                    if (i % 10 == 0) {
                        drawQuad(buf.getBuffer(blendWhiteType), -0.99F, -0.95F, 0F, 0.1F, 0.1F, 0.1F, 0.1F);
                        buf.endBatch(blendWhiteType);
                    }
                    drawQuad(buf.getBuffer(addWhiteType), -0.40F, 0.00F, 0F, r, g, b, a);
                    buf.endBatch(addWhiteType);
                }

                // 区域 3 (x≈0.625): 纹理 Alpha=16/255 (<0.1) 的 particles_blend，不得被 cutout 裁剪
                drawQuad(buf.getBuffer(blendSoftType), 0.05F, 0.45F, 0F, 1.0F, 1.0F, 1.0F, 1.0F);
                buf.endBatch(blendSoftType);

                // 区域 4 (x≈0.85): 先绘近处 0% Alpha 的 particles_blend (z=-0.5)，再绘远处纯绿 particles_add (z=+0.5)
                drawQuad(buf.getBuffer(blendWhiteType), 0.50F, 0.90F, -0.5F, 1.0F, 1.0F, 1.0F, 0.0F);
                buf.endBatch(blendWhiteType);
                drawQuad(buf.getBuffer(addWhiteType), 0.50F, 0.90F, 0.5F, 0.0F, 1.0F, 0.0F, 1.0F);
                buf.endBatch(addWhiteType);
            } finally {
                mv.popPose();
                RenderSystem.applyModelViewMatrix();
                RenderSystem.setProjectionMatrix(projection, sorting);
                mc.getTextureManager().release(whiteLoc);
                mc.getTextureManager().release(softLoc);
            }
        }, image -> {
            int single = sample(image, 0.175F);
            int stacked = sample(image, 0.40F);
            int soft = sample(image, 0.625F);
            int behindBlend = sample(image, 0.85F);

            int sR = single & 255;
            int sB = (single >>> 16) & 255;
            if (sR < 8 || sR > 25 || sB < 16 || sB > 38) {
                throw new AssertionError("单层 particles_add 亮度异常: " + rgbaStr(single));
            }

            // 30 层加色应累积突破单层颜色 (148, 55, 255) 的普通混合上限，形成明亮紫白核心
            int stR = stacked & 255;
            int stG = (stacked >>> 8) & 255;
            int stB = (stacked >>> 16) & 255;
            if (stR < 235 || stG < 120 || stB < 245) {
                throw new AssertionError("30 层 particles_add 未按加色累积（疑被普通透明混合覆盖）: " + rgbaStr(stacked));
            }

            // 纹理 alpha=16/255 (<0.1) 不得被 0.1 cutout 丢弃成黑
            int softR = soft & 255;
            if (softR < 10) {
                throw new AssertionError("particles_blend 纹理 alpha<0.1 被误裁剪: " + rgbaStr(soft));
            }

            // 近处 0% alpha particles_blend 不写深度，远处纯绿 particles_add 必须可见
            int bgG = (behindBlend >>> 8) & 255;
            if (bgG < 230) {
                throw new AssertionError("近处 particles_blend 写深度遮挡了后绘 particles_add: " + rgbaStr(behindBlend));
            }
        });
    }

    private static RenderType resolveParticleRenderType(String material, PortResourceLocation texture) {
        var pass = RenderTypeResolver.resolveParticle(material, false).factory().apply(texture);
        return RenderPassAdapter.toRenderType(pass, texture);
    }

    private static void drawQuad(VertexConsumer c, float left, float right, float z,
                                 float r, float g, float b, float a) {
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        c.vertex(left, -0.8F, z, r, g, b, a, 0.5F, 0.5F, overlay, light, 0F, 0F, 1F);
        c.vertex(right, -0.8F, z, r, g, b, a, 0.5F, 0.5F, overlay, light, 0F, 0F, 1F);
        c.vertex(right, 0.8F, z, r, g, b, a, 0.5F, 0.5F, overlay, light, 0F, 0F, 1F);
        c.vertex(left, 0.8F, z, r, g, b, a, 0.5F, 0.5F, overlay, light, 0F, 0F, 1F);
    }

    private static int sample(NativeImage image, float x) {
        return image.getPixelRGBA((int) (image.getWidth() * x), image.getHeight() / 2);
    }

    private static String rgbaStr(int pixel) {
        return String.format("R=%d G=%d B=%d A=%d (0x%08X)",
                pixel & 255, (pixel >>> 8) & 255, (pixel >>> 16) & 255, (pixel >>> 24) & 255, pixel);
    }
}
//?}
