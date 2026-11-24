package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.tt432.eyelib.importer.model.importer.ImportedImageData;
import io.github.tt432.eyelib.importer.model.importer.ImportedModelData;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 读取源文件及可选磁盘资产，形成不接触注册表的中间数据。 */
final class BbModelIntermediateConverter {
    private BbModelIntermediateConverter() {
    }

    static BbModelIntermediate convert(BBModel source, @Nullable Path sourceDirectory) throws IOException {
        String prefix = BbModelImportNames.requirePrefix(source);
        ImportedModelData model = ImportedModelData.fromBlockbench(source);
        List<String> warnings = new ArrayList<>();
        List<BbModelIntermediate.ParticleAsset> particles = new ArrayList<>();
        for (BbModelParticle particle : source.particles()) {
            particles.add(readParticle(particle, sourceDirectory, warnings));
        }
        List<BbModelIntermediate.SoundAsset> sounds = new ArrayList<>();
        for (BbModelSound sound : source.sounds()) {
            sounds.add(readSound(sound, sourceDirectory, warnings));
        }
        return new BbModelIntermediate(prefix, source, model, particles, sounds, warnings);
    }

    private static BbModelIntermediate.ParticleAsset readParticle(
            BbModelParticle source,
            @Nullable Path sourceDirectory,
            List<String> warnings
    ) throws IOException {
        JsonObject content = source.content();
        if (content == null) {
            Path particlePath = existingFile(sourceDirectory, source.path(), source.relativePath());
            if (particlePath != null) {
                try {
                    var parsed = JsonParser.parseString(Files.readString(particlePath, StandardCharsets.UTF_8));
                    if (!parsed.isJsonObject()) {
                        throw new IOException("粒子 JSON 顶层不是对象");
                    }
                    content = parsed.getAsJsonObject();
                } catch (Exception exception) {
                    warnings.add("粒子 " + displayName(source.name(), source.path(), source.uuid())
                            + " 的磁盘内容读取失败：" + exception.getMessage());
                }
            }
        }
        if (content == null) {
            warnings.add("粒子 " + displayName(source.name(), source.path(), source.uuid())
                    + " 没有内嵌内容，磁盘引用也不可用");
        }

        ImportedImageData texture = null;
        if (!source.texture().isBlank()) {
            byte[] bytes = BbModelDataUrl.decode(source.texture(), "粒子 " + source.name() + " 的贴图").bytes();
            texture = ImportedImageData.decodePng(bytes);
        } else {
            Path texturePath = existingFile(sourceDirectory, source.texturePath(), source.relativeTexturePath());
            if (texturePath != null) {
                try {
                    texture = ImportedImageData.decodePng(Files.readAllBytes(texturePath));
                } catch (Exception exception) {
                    warnings.add("粒子 " + source.name() + " 的贴图读取失败：" + exception.getMessage());
                }
            }
        }
        if (texture == null && !source.texturePath().isBlank()) {
            warnings.add("粒子 " + source.name() + " 的贴图不可用，保留粒子 JSON 中的原贴图引用");
        }
        return new BbModelIntermediate.ParticleAsset(source, content, texture);
    }

    private static BbModelIntermediate.SoundAsset readSound(
            BbModelSound source,
            @Nullable Path sourceDirectory,
            List<String> warnings
    ) throws IOException {
        String fallbackExtension = extensionOf(source.path().isBlank() ? source.name() : source.path());
        byte[] bytes = new byte[0];
        String extension = fallbackExtension;
        if (!source.source().isBlank()) {
            var decoded = BbModelDataUrl.decode(source.source(), "声音 " + source.name());
            bytes = decoded.bytes();
            extension = decoded.extension(fallbackExtension);
        } else {
            Path path = existingFile(sourceDirectory, source.path(), source.relativePath());
            if (path != null) {
                try {
                    bytes = Files.readAllBytes(path);
                    extension = extensionOf(path.getFileName().toString());
                } catch (Exception exception) {
                    warnings.add("声音 " + displayName(source.name(), source.path(), source.uuid())
                            + " 的磁盘内容读取失败：" + exception.getMessage());
                }
            }
        }
        if (bytes.length == 0) {
            warnings.add("声音 " + displayName(source.name(), source.path(), source.uuid())
                    + " 没有内嵌内容，磁盘引用也不可用");
        }
        return new BbModelIntermediate.SoundAsset(source, bytes, extension);
    }

    @Nullable
    private static Path existingFile(@Nullable Path sourceDirectory, String path, String relativePath) {
        Path direct = resolve(sourceDirectory, path);
        if (direct != null && Files.isRegularFile(direct)) {
            return direct;
        }
        Path relative = resolve(sourceDirectory, relativePath);
        return relative != null && Files.isRegularFile(relative) ? relative : null;
    }

    @Nullable
    private static Path resolve(@Nullable Path sourceDirectory, String value) {
        if (value.isBlank()) {
            return null;
        }
        try {
            Path path = Path.of(value);
            if (path.isAbsolute() || sourceDirectory == null) {
                return path.normalize();
            }
            return sourceDirectory.resolve(path).normalize();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    static String displayName(String name, String path, String uuid) {
        if (!name.isBlank()) {
            return name;
        }
        String fromPath = fileName(path);
        if (!fromPath.isBlank()) {
            return fromPath;
        }
        return uuid.isBlank() ? "未命名资产" : uuid;
    }

    static String assetName(String name, String path, String uuid, String fallback) {
        if (!name.isBlank()) {
            return name;
        }
        String fromPath = fileName(path);
        if (!fromPath.isBlank()) {
            return stripExtension(fromPath);
        }
        return uuid.isBlank() ? fallback : uuid;
    }

    private static String fileName(String value) {
        String normalized = value.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        return slash < 0 ? normalized : normalized.substring(slash + 1);
    }

    private static String stripExtension(String value) {
        int dot = value.lastIndexOf('.');
        return dot > 0 ? value.substring(0, dot) : value;
    }

    private static String extensionOf(String value) {
        String fileName = fileName(value);
        int dot = fileName.lastIndexOf('.');
        return dot >= 0 && dot + 1 < fileName.length()
                ? fileName.substring(dot + 1).toLowerCase(Locale.ROOT)
                : "ogg";
    }
}
