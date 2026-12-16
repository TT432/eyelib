package io.github.tt432.eyelib.bridge.client.render.adapter;

import io.github.tt432.eyelib.util.event.api.RenderStageRegistries;
//? if <1.20.6 {
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
//?} else {
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
//?}

/**
 * 仅在物理客户端的通用设置阶段装配客户端服务并注册渲染阶段订阅者。
 *
 * @author TT432
 */
//? if <1.20.6 {
@Mod.EventBusSubscriber(modid = "eyelib", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
//?} elif <26.1 {
@EventBusSubscriber(modid = "eyelib", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
//?} else {
@EventBusSubscriber(modid = "eyelib", value = Dist.CLIENT)
//?}
public final class RenderStageLifecycleHooks {
    private RenderStageLifecycleHooks() {
    }

    @SubscribeEvent
    public static void onCommonSetup(FMLCommonSetupEvent event) {
        try {
            Class.forName("io.github.tt432.eyelib.client.ClientBootstrap")
                    .getMethod("wire").invoke(null);
        } catch (Exception ignored) {
        }
        RenderStageRegistries.setupRenderStage(new ForgeRenderStageSubscriberDiscovery());
    }
}
