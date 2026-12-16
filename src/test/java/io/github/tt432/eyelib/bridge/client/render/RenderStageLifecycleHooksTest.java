package io.github.tt432.eyelib.bridge.client.render;

import com.tngtech.archunit.core.domain.JavaEnumConstant;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import io.github.tt432.eyelib.bridge.client.render.adapter.RenderStageLifecycleHooks;
//? if <1.20.6 {
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
//?} else {
import net.neoforged.fml.common.EventBusSubscriber;
//?}
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RenderStageLifecycleHooksTest {
    @Test
    void onlyThePhysicalClientBootstrapsRenderStages() {
        // 直接读字节码，避免反射解析注解时在单测进程中初始化 Forge 事件总线。
        var hooks = new ClassFileImporter().importClass(RenderStageLifecycleHooks.class);
        var subscriber = hooks.getAnnotationOfType(EventBusSubscriber.class.getName());
        var sides = (JavaEnumConstant[]) subscriber.getExplicitlyDeclaredProperty("value");
        assertEquals(1, sides.length);
        assertEquals("CLIENT", sides[0].name());
    }
}
