package io.github.tt432.eyelib.client.render;

import io.github.tt432.eyelib.capability.RenderData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 渲染跳过诊断的对外契约（G2 词表的补充项）：未受管实体的回落可被下游读到，且不与真缺陷混同。
 * <p>
 * 断言固定的是**对外承诺**（下游经 {@link EntityRenderOrchestrator#getSkipCount} 判定「这次回落是
 * 正常回落还是库的缺陷」），不是实现细节。
 *
 * @author TT432
 */
class RenderSkipDiagnosticsTest {

    @BeforeEach
    void setUp() {
        RenderDiagnostics.reset();
    }

    @AfterEach
    void tearDown() {
        RenderDiagnostics.setStrictOverrideForTest(RenderDiagnostics.Strictness.DEFAULT);
        RenderDiagnostics.reset();
    }

    /**
     * 严格模式（dev）下记录回落不抛错：UNMANAGED_ENTITY 是「交回上游渲染」，它的记录通路本身不得
     * fail-fast。与 {@link #defectSkipStillFailsFastInStrictMode()} 成对读：回落可数、缺陷仍抛。
     */
    @Test
    void unmanagedFallbackIsCountedWithoutFailingFast() {
        RenderDiagnostics.setStrictOverrideForTest(RenderDiagnostics.Strictness.STRICT);

        assertDoesNotThrow(() -> RenderDiagnostics.recordSkip(RenderSkipReason.UNMANAGED_ENTITY,
                "off-level 实体 minecraft:player 解析不到 client entity，交回上游渲染"));

        assertEquals(1, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.UNMANAGED_ENTITY));
        // 回落不得混进真缺陷的计数：ANIMATION_MISSING 有独立计数槽（其 fail-fast 由下一个用例固定）
        assertEquals(0, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.ANIMATION_MISSING));
        String detail = EntityRenderOrchestrator.getLastSkipDetail();
        assertNotNull(detail);
        assertTrue(detail.contains(RenderSkipReason.UNMANAGED_ENTITY.name()));
    }

    /** 新计数随 benchmark 的孤立测量一起复位，不留上一轮的旧值。 */
    @Test
    void resetClearsUnmanagedEntityCount() {
        RenderDiagnostics.recordSkip(RenderSkipReason.UNMANAGED_ENTITY, "第一次回落");
        RenderDiagnostics.recordSkip(RenderSkipReason.UNMANAGED_ENTITY, "第二次回落");
        assertEquals(2, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.UNMANAGED_ENTITY));

        EntityRenderOrchestrator.resetDiagnostics();

        assertEquals(0, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.UNMANAGED_ENTITY));
        assertNull(EntityRenderOrchestrator.getLastSkipDetail());
    }

    /**
     * 与回落相对照：缺陷类跳过仍经 fail-fast 通道——严格模式下走真实的 {@code render()}
     * 准备入口（缺宿主）直接抛错，不会被新词表项顺带降级。
     */
    @Test
    void defectSkipStillFailsFastInStrictMode() {
        RenderDiagnostics.setStrictOverrideForTest(RenderDiagnostics.Strictness.STRICT);
        SimpleRenderAction<Object> action = SimpleRenderAction
                .builder(null, null, null, new RenderData<>(), 0F)
                .build();

        IllegalStateException thrown = assertThrows(IllegalStateException.class, action::renderResult);
        assertTrue(thrown.getMessage().contains(RenderSkipReason.MISSING_HOST.name()));
        assertEquals(1, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.MISSING_HOST));
        assertEquals(0, EntityRenderOrchestrator.getSkipCount(RenderSkipReason.UNMANAGED_ENTITY));
    }
}
