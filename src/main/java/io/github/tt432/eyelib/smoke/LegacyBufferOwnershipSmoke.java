//? if <1.20.6 {
package io.github.tt432.eyelib.smoke;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.tt432.clientsmokeannotation.ClientSmoke;
import io.github.tt432.eyelib.bridge.client.render.BatchPolicy;
import io.github.tt432.eyelib.bridge.client.render.RenderSink;
import io.github.tt432.eyelib.bridge.client.render.adapter.TextureColorWorldPass;
import io.github.tt432.eyelib.bridge.material.BridgeRenderPass;
import io.github.tt432.eyelib.material.port.PortRenderPass;
import io.github.tt432.eyelib.util.PortResourceLocation;
import net.minecraft.client.renderer.RenderType;

import java.util.ArrayList;

/** 检查回收钩子可见的引用，不对已释放的地址做第二次 free。 */
@ClientSmoke(description = "世界队列和合批几何桶归还堆外内存后不再保留引用")
public class LegacyBufferOwnershipSmoke {
    public LegacyBufferOwnershipSmoke() {
        TextureColorWorldPass.begin();
        BufferBuilder world;
        try {
            world = (BufferBuilder) TextureColorWorldPass.buffer(RenderType.solid());
            if (world.buffer == null) throw new AssertionError("世界缓冲未分配");
        } finally {
            TextureColorWorldPass.clear();
        }
        if (world.buffer != null) throw new AssertionError("世界队列仍引用已释放的缓冲");

        RenderSink sink = RenderSink.of(type -> { throw new AssertionError("合批不应借用原版缓冲"); });
        var pass = new BridgeRenderPass(PortRenderPass.Transparency.SOLID, false, RenderType.solid());
        var captured = new ArrayList<BufferBuilder>(1);
        try (var ignored = sink.openBatch(BatchPolicy.MERGE)) {
            sink.submit(pass, PortResourceLocation.of("test", "empty"), new PoseStack(),
                    (pose, consumer, skinning) -> captured.add((BufferBuilder) consumer));
            if (captured.get(0).buffer == null) throw new AssertionError("合批缓冲未分配");
        }
        if (captured.get(0).buffer != null) throw new AssertionError("几何桶仍引用已释放的缓冲");
    }
}
//?}
