//? if <1.20.6 {
package io.github.tt432.eyelib.bridge.client.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.tt432.eyelib.bridge.client.render.adapter.LegacyBufferCleanup;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;

class LegacyBufferOwnershipTest {
    @Test
    void releaseDetachesCurrentAllocationEvenAfterGrowth() {
        var builder = new BufferBuilder(2);
        try {
            var initial = builder.buffer;
            builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            builder.vertex(0, 0, 0).endVertex();
            assertNotSame(initial, builder.buffer);
        } finally {
            LegacyBufferCleanup.releaseOwned(builder);
        }
        assertNull(builder.buffer);
    }

    @Test
    void repeatedCleanupSkipsAnAlreadyDetachedBuffer() {
        var builder = new BufferBuilder(16);
        LegacyBufferCleanup.releaseOwned(builder);
        assertNull(builder.buffer);
        LegacyBufferCleanup.releaseOwned(builder);
        assertNull(builder.buffer);
    }
}
//?}
