package io.github.tt432.eyelib.client.loader;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import io.github.tt432.eyelib.bridge.client.loader.ResourceLoader;
import io.github.tt432.eyelib.bridge.client.loader.SimpleJsonWithSuffixResourceReloadListener;
import io.github.tt432.eyelib.importer.model.bbmodel.BBModel;
import io.github.tt432.eyelib.importer.model.bbmodel.BbModelImportedResources;
import io.github.tt432.eyelib.importer.model.bbmodel.BbModelProjectImporter;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 加载 bbmodels 目录下的整份 .bbmodel 资源。类名保留原有加载器注册名，
 * 实际发布模型、动画、控制器、贴图、声音和粒子。内嵌动画仍以低优先级暂存，
 * 同名 Bedrock 动画 JSON 可以覆盖它。
 *
 * @author TT432
 */
@ResourceLoader
public class BbModelAnimationLoader extends SimpleJsonWithSuffixResourceReloadListener {
    private static final Logger LOGGER = LoggerFactory.getLogger(BbModelAnimationLoader.class);

    BbModelAnimationLoader() {
        super(new GsonBuilder().setLenient().create(), "bbmodels", "bbmodel");
    }

    @Override
    protected void applyJson(Map<String, JsonElement> pObject, ResourceManager pResourceManager, ProfilerFiller pProfiler) {
        Map<String, BBModel> parsedModels =
                LoaderParsingOps.parseBySourceKey(pObject, BBModel.CODEC, LOGGER, "bbmodel resources");
        List<BbModelImportedResources> imported = new ArrayList<>();
        parsedModels.forEach((location, model) -> {
            try {
                imported.add(BbModelProjectImporter.importSource(model));
            } catch (Exception exception) {
                LOGGER.error("can't convert bbmodel resources in {}", location, exception);
            }
        });
        BbModelResourcePublication.publish(
                "bbmodel-resource-loader", BbModelImportedResources.merge(imported), LOGGER, true);
    }
}
