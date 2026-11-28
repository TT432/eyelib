package io.github.tt432.eyelib.importer.model.importer;

import io.github.tt432.eyelib.model.Model;
import io.github.tt432.eyelib.importer.model.bbmodel.BBModel;
import io.github.tt432.eyelib.importer.model.bbmodel.BBModelLoader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

/** BBModel 文件的导入器，负责解析、重打包纹理并构建中间表示。
 * @author TT432 */
public final class BlockbenchModelImporter {
    private BlockbenchModelImporter() {
    }

    public static ImportedModelData importSource(Path path) throws IOException {
        BBModel source = new BBModelLoader().load(path);
        return ImportedModelData.fromBlockbench(source);
    }

    public static Map<String, Model> importFile(Path path) throws IOException {
        ImportedModelData source = importSource(path);
        ImportedModelData repacked = ImportedModelTextureRepacker.repack(source);
        return Map.of(repacked.name(), ImportedModelBuilder.build(repacked));
    }

    static ModelImporter.ImportResult importResult(BBModel source) {
        return importResult(ImportedModelData.fromBlockbench(source));
    }

    /** 从已有中间模型构建运行时模型，供整份 .bbmodel 的两阶段导入复用。 */
    public static ModelImporter.ImportResult importResult(ImportedModelData intermediate) {
        ImportedModelData imported = ImportedModelTextureRepacker.repack(intermediate);
        return new ModelImporter.ImportResult(
                ImportedModelBuilder.build(imported),
                imported.textures().isEmpty() ? null : imported.textures().get(0).imageData()
        );
    }
}