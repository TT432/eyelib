package io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.molang.MolangScope;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.molang.MolangValue4;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.ParticleParticleComponent;
import org.jspecify.annotations.Nullable;
import org.joml.Vector4f;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** @author TT432 */
public record ParticleAppearanceTinting(
        boolean isGradient,
        @Nullable MolangValue4 staticColor,
        @Nullable Color gradientColor
) implements ParticleParticleComponent {
    public static final Codec<ParticleAppearanceTinting> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            Codec.either(Color.CODEC, MolangValue4.CODEC).fieldOf("color").forGetter(t -> t.isGradient
                    ? Either.left(t.gradientColor)
                    : Either.right(t.staticColor))
    ).apply(ins, e -> e.map(
            color -> new ParticleAppearanceTinting(true, null, color),
            mv4 -> new ParticleAppearanceTinting(false, mv4, null)
    )));

    public int getColor(ParticleAccess particle) {
        if (!isGradient) {
            // 不变量：!isGradient 时 staticColor 必非空（CODEC 工厂保证）
            Vector4f rgba = Objects.requireNonNull(staticColor).eval(particle.molangScope());
            int r = toColorChannel(rgba.x);
            int g = toColorChannel(rgba.y);
            int b = toColorChannel(rgba.z);
            int a = toColorChannel(rgba.w);
            return (a << 24) | (r << 16) | (g << 8) | b;
        }
        // 不变量：isGradient 时 gradientColor 必非空（CODEC 工厂保证）
        return Objects.requireNonNull(gradientColor).getColor(particle.molangScope());
    }

    private static int toColorChannel(float value) {
        if (!Float.isFinite(value) || value <= 0F) {
            return 0;
        }
        if (value >= 1F) {
            return 255;
        }
        return (int) (value * 255F);
    }

    public record Color(
            TreeMap<Float, Integer> gradient,
            MolangValue interpolant
    ) {
        public static final Codec<Color> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.unboundedMap(Codec.STRING, Codec.STRING).xmap(Color::decodeGradient, Color::encodeGradient)
                        .fieldOf("gradient").forGetter(Color::gradient),
                MolangValue.CODEC.fieldOf("interpolant").forGetter(Color::interpolant)
        ).apply(ins, Color::new));

        public int getColor(MolangScope scope) {
            if (gradient.isEmpty()) {
                return 0xFF_FF_FF_FF;
            }
            float raw = interpolant.eval(scope);
            float v = Float.isFinite(raw) ? raw : 0F;
            var before = gradient.floorEntry(v);
            var after = gradient.higherEntry(v);

            if (before == null) {
                return after.getValue();
            }
            if (after == null) {
                return before.getValue();
            }
            return interpolateColor(before.getValue(), after.getValue(),
                    (v - before.getKey()) / (after.getKey() - before.getKey()));
        }

        public static int interpolateColor(int c1, int c2, float t) {
            int c1a = c1 >>> 24;
            int c1r = (c1 >> 16) & 255;
            int c1g = (c1 >> 8) & 255;
            int c1b = c1 & 255;

            int c2a = c2 >>> 24;
            int c2r = (c2 >> 16) & 255;
            int c2g = (c2 >> 8) & 255;
            int c2b = c2 & 255;

            int a = (int) (c1a + (c2a - c1a) * t);
            int r = (int) (c1r + (c2r - c1r) * t);
            int g = (int) (c1g + (c2g - c1g) * t);
            int b = (int) (c1b + (c2b - c1b) * t);
            return (a << 24) | (r << 16) | (g << 8) | b;
        }

        private static TreeMap<Float, Integer> decodeGradient(Map<String, String> values) {
            TreeMap<Float, Integer> result = new TreeMap<>(Comparator.comparingDouble(k -> k));
            values.forEach((key, value) -> result.put(Float.parseFloat(key), parseHexColor(value)));
            return result;
        }

        private static int parseHexColor(String value) {
            String hex = value.startsWith("#") ? value.substring(1) : value;
            int parsed = Integer.parseUnsignedInt(hex, 16);
            return hex.length() <= 6 ? (0xFF_00_00_00 | parsed) : parsed;
        }

        private static Map<String, String> encodeGradient(TreeMap<Float, Integer> values) {
            Map<String, String> result = new LinkedHashMap<>();
            values.forEach((key, value) -> result.put(Float.toString(key), "#" + Integer.toUnsignedString(value, 16)));
            return result;
        }
    }
}