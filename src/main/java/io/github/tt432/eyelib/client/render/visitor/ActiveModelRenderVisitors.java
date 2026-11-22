package io.github.tt432.eyelib.client.render.visitor;

import io.github.tt432.eyelib.animation.ModelRuntimeData;
import io.github.tt432.eyelib.bridge.client.compat.ar.ARCompat;
import io.github.tt432.eyelib.client.render.RenderParams;
import io.github.tt432.eyelib.model.Model;
import io.github.tt432.eyelib.model.ModelVisitContext;
import io.github.tt432.eyelib.model.locator.LocatorEntry;
import org.jspecify.annotations.Nullable;

/**
 * @author TT432
 */
public final class ActiveModelRenderVisitors {
    public static final ModelVisitor RENDER_VISITOR = ARCompat.isArInstalled()
            ? new ARBakedVisitor()
            : new HighSpeedRenderModelVisitor();

    /**
     * 单次渲染作用域的 visitor 覆盖（渲染线程）。用于方块锚定渲染器在 AR 安装时绕过
     * {@link ARBakedVisitor}，强制走静态实例通道；作用域结束后恢复原 visitor。
     */
    private static final ThreadLocal<ModelVisitor> OVERRIDE = new ThreadLocal<>();

    public static ModelVisitor currentRenderVisitor() {
        ModelVisitor override = OVERRIDE.get();
        return override != null ? override : RENDER_WITH_LOCATOR;
    }

    public static Scope withRenderVisitor(ModelVisitor visitor) {
        ModelVisitor previous = OVERRIDE.get();
        OVERRIDE.set(visitor);
        return new Scope(previous);
    }

    public static final class Scope implements AutoCloseable {
        private final @Nullable ModelVisitor previous;

        private Scope(@Nullable ModelVisitor previous) {
            this.previous = previous;
        }

        @Override
        public void close() {
            if (previous == null) {
                OVERRIDE.remove();
            } else {
                OVERRIDE.set(previous);
            }
        }
    }

    /**
     * 单遍 DFS 复合 visitor：渲染回调委托指定 visitor，locator 回调委托
     * {@link BuiltInBrModelRenderVisitors#COLLECT_LOCATOR}。两者在 DFS 帧序列上的姿态状态一致，
     * 合并后每组件每帧只走一遍骨骼遍历（原 render + collectLocators 双 DFS）。
     */
    public static ModelVisitor withLocator(ModelVisitor render) {
        ModelVisitor locatorCollector = BuiltInBrModelRenderVisitors.COLLECT_LOCATOR;
        return new ModelVisitor() {
            @Override
            public void visitPreModel(RenderParams params, ModelVisitContext context, ModelRuntimeData infos, Model model) {
                render.visitPreModel(params, context, infos, model);
            }

            @Override
            public void visitPostModel(RenderParams params, ModelVisitContext context, ModelRuntimeData infos, Model model) {
                render.visitPostModel(params, context, infos, model);
            }

            @Override
            public void visitPreBone(RenderParams renderParams, ModelVisitContext context, Model.Bone bone, ModelRuntimeData data) {
                render.visitPreBone(renderParams, context, bone, data);
            }

            @Override
            public void visitPostBone(RenderParams renderParams, ModelVisitContext context, Model.Bone group, ModelRuntimeData data) {
                render.visitPostBone(renderParams, context, group, data);
            }

            @Override
            public void visitCube(RenderParams renderParams, ModelVisitContext context, Model.Cube cube) {
                render.visitCube(renderParams, context, cube);
            }

            @Override
            public void visitLocator(RenderParams renderParams, ModelVisitContext context, Model.Bone bone,
                                     LocatorEntry locator, ModelRuntimeData data) {
                locatorCollector.visitLocator(renderParams, context, bone, locator, data);
            }
        };
    }

    public static final ModelVisitor RENDER_WITH_LOCATOR = withLocator(RENDER_VISITOR);

    private ActiveModelRenderVisitors() {
    }
}
