package io.github.tt432.eyelib.particle.runtime;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.regex.Pattern;

/**
 * 粒子命令运行时：提供粒子 ID 校验、补全与生成请求构建工具。
 *
 * @author TT432
 */
public final class ParticleCommandRuntime {
    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("[A-Za-z0-9_.-]+");
    private static final Pattern PATH_PATTERN = Pattern.compile("[A-Za-z0-9_./-]+");

    private ParticleCommandRuntime() {
    }

    /**
     * 判断字符串是否为带命名空间的基岩版粒子标识符。
     * <p>
     * 基岩版 {@code /particle} 要求 effect 参数写全命名空间（{@code namespace:path}）。服务端不持有
     * 粒子定义清单，形状校验是命令侧唯一能给出的前置检查；是否存在由客户端定义表决定。
     */
    public static boolean isValidEffectId(String effectId) {
        int colon = effectId.indexOf(':');
        if (colon <= 0 || colon != effectId.lastIndexOf(':') || colon == effectId.length() - 1) {
            return false;
        }
        return NAMESPACE_PATTERN.matcher(effectId.substring(0, colon)).matches()
                && PATH_PATTERN.matcher(effectId.substring(colon + 1)).matches();
    }

    public static List<String> suggestEffectIds(
            String remaining,
            Iterable<String> candidateIds,
            Predicate<String> isValidId
    ) {
        String normalizedRemaining = remaining == null ? "" : remaining.toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();

        for (String candidateId : candidateIds) {
            String normalizedCandidate = candidateId.toLowerCase(Locale.ROOT);
            if (!normalizedCandidate.startsWith(normalizedRemaining)) {
                continue;
            }
            if (!isValidId.test(candidateId)) {
                continue;
            }
            suggestions.add(candidateId);
        }

        return suggestions;
    }

    public static SpawnParticleRequest buildSpawnParticleRequest(
            String particleId,
            double x,
            double y,
            double z,
            Supplier<String> spawnIdSupplier
    ) {
        return new SpawnParticleRequest(
                spawnIdSupplier.get(),
                particleId,
                (float) x,
                (float) y,
                (float) z
        );
    }

    public static String spawnSuccessMessage(SpawnParticleRequest request) {
        return "已生成粒子: " + request.particleId() + " @ " + request.x() + ", " + request.y() + ", " + request.z();
    }

    public record SpawnParticleRequest(
            String spawnId,
            String particleId,
            float x,
            float y,
            float z
    ) {
    }
}