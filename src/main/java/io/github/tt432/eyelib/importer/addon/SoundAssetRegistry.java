package io.github.tt432.eyelib.importer.addon;

import com.google.gson.JsonObject;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Bedrock 音效资产注册表：addon 基础资产整体替换，独立 .bbmodel 按来源暂存并合并。
 * sound_definitions 的「音效 id → 定义 JSON」（sounds/category）与 sounds/ 目录的
 * 音频字节（BedrockBinaryAsset）。消费方：缺失引用检查（D2）与音效预览播放（D5）。
 *
 * @author TT432
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SoundAssetRegistry {
    private static Map<String, JsonObject> baseDefinitions = Map.of();
    private static Map<String, BedrockBinaryAsset> baseFiles = Map.of();
    private static final Map<Object, Map<String, JsonObject>> STAGED_DEFINITIONS = new LinkedHashMap<>();
    private static final Map<Object, Map<String, BedrockBinaryAsset>> STAGED_FILES = new LinkedHashMap<>();
    private static Map<String, JsonObject> definitions = Map.of();
    private static Map<String, BedrockBinaryAsset> files = Map.of();

    /** 替换 addon 或资源目录提供的基础声音；独立 .bbmodel 来源继续保留。 */
    public static synchronized void stageSounds(Map<String, BrSoundDefinitions> definitionFiles,
                                                 Map<String, BedrockBinaryAsset> soundFiles) {
        baseDefinitions = flattenDefinitions(definitionFiles);
        baseFiles = Map.copyOf(soundFiles);
        flush();
    }

    /** 替换一个 .bbmodel 来源的声音贡献，不清除其他来源。 */
    public static synchronized void stageBbModelSounds(Object sourceKey,
                                                        Map<String, BrSoundDefinitions> definitionFiles,
                                                        Map<String, BedrockBinaryAsset> soundFiles) {
        Objects.requireNonNull(sourceKey, "sourceKey");
        STAGED_DEFINITIONS.remove(sourceKey);
        STAGED_DEFINITIONS.put(sourceKey, flattenDefinitions(definitionFiles));
        STAGED_FILES.remove(sourceKey);
        STAGED_FILES.put(sourceKey, Map.copyOf(soundFiles));
        flush();
    }

    /** 测试钩子：清空基础声音与全部独立来源。 */
    public static synchronized void resetStaging() {
        baseDefinitions = Map.of();
        baseFiles = Map.of();
        STAGED_DEFINITIONS.clear();
        STAGED_FILES.clear();
        definitions = Map.of();
        files = Map.of();
    }

    private static Map<String, JsonObject> flattenDefinitions(Map<String, BrSoundDefinitions> definitionFiles) {
        Map<String, JsonObject> defs = new LinkedHashMap<>();
        for (BrSoundDefinitions file : definitionFiles.values()) {
            file.soundDefinitions().forEach((id, obj) -> defs.putIfAbsent(id, obj.toJsonElement().getAsJsonObject()));
        }
        return Map.copyOf(defs);
    }

    private static void flush() {
        Map<String, JsonObject> mergedDefinitions = new LinkedHashMap<>(baseDefinitions);
        STAGED_DEFINITIONS.values().forEach(mergedDefinitions::putAll);
        Map<String, BedrockBinaryAsset> mergedFiles = new LinkedHashMap<>(baseFiles);
        STAGED_FILES.values().forEach(mergedFiles::putAll);
        definitions = Map.copyOf(mergedDefinitions);
        files = Map.copyOf(mergedFiles);
    }

    /** 已定义音效 id 全集（缺失引用判定）。 */
    public static Set<String> knownSoundIds() {
        return definitions.keySet();
    }

    /** 音效定义 JSON（含 sounds 数组与 category），供 sounds.json 合成。 */
    public static Optional<JsonObject> definition(String soundId) {
        return Optional.ofNullable(definitions.get(soundId));
    }

    /** 音频文件字节视图：键为包内有效路径（sounds/xxx.ogg）。 */
    public static Map<String, BedrockBinaryAsset> filesView() {
        return files;
    }
}
