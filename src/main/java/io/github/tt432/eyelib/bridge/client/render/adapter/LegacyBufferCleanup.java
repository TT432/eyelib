//? if <1.20.6 {
package io.github.tt432.eyelib.bridge.client.render.adapter;

import com.mojang.blaze3d.vertex.BufferBuilder;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

/** 1.20.1 中由 Eyelib 自行分配的顶点缓冲的最终释放。 */
public final class LegacyBufferCleanup {
    private LegacyBufferCleanup() {}

    /** 仅用于自建且已无在途绘制的缓冲，不能用于从原版或其他渲染器借来的缓冲。 */
    public static void releaseOwned(BufferBuilder builder) {
        ByteBuffer owned = builder.buffer;
        if (owned == null) return;
        builder.discard();
        // discard 只重置计数；memFree 不会清空地址。先断开引用，避免 ModernFix 在 finalize 中再次释放。
        builder.buffer = null;
        MemoryUtil.memFree(owned);
    }
}
//?}
