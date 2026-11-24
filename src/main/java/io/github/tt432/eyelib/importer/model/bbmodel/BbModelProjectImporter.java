package io.github.tt432.eyelib.importer.model.bbmodel;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Path;

/** 整份 .bbmodel 的两阶段导入入口。 */
public final class BbModelProjectImporter {
    private BbModelProjectImporter() {
    }

    public static BbModelIntermediate importIntermediate(Path path) throws IOException {
        BBModel source = new BBModelLoader().load(path);
        return BbModelIntermediateConverter.convert(source, path.toAbsolutePath().normalize().getParent());
    }

    public static BbModelIntermediate importIntermediate(BBModel source) throws IOException {
        return importIntermediate(source, null);
    }

    public static BbModelIntermediate importIntermediate(BBModel source, @Nullable Path sourceDirectory) throws IOException {
        return BbModelIntermediateConverter.convert(source, sourceDirectory);
    }

    public static BbModelImportedResources importFile(Path path) throws IOException {
        return BbModelResourceConverters.convert(importIntermediate(path));
    }

    public static BbModelImportedResources importSource(BBModel source) throws IOException {
        return BbModelResourceConverters.convert(importIntermediate(source));
    }

    public static BbModelImportedResources importSource(BBModel source, @Nullable Path sourceDirectory) throws IOException {
        return BbModelResourceConverters.convert(importIntermediate(source, sourceDirectory));
    }
}
