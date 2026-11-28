package io.github.tt432.eyelib.importer.animation.bedrock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.molang.MolangValue;
import java.util.Optional;

/** Bedrock 效果关键帧，定义特定时间点的粒子或声音效果。
 * @author TT432 */
public record BrEffectsKeyFrame(
        float timestamp,
        String effect,
        Optional<String> locator,
        Optional<MolangValue> preEffectScript,
        boolean bindToActor
) {
    public BrEffectsKeyFrame(float timestamp, String effect, Optional<String> locator,
                             Optional<MolangValue> preEffectScript) {
        this(timestamp, effect, locator, preEffectScript, true);
    }

    public record Factory(
            String effect,
            Optional<String> locator,
            Optional<MolangValue> preEffectScript,
            boolean bindToActor
    ) {
        public Factory(String effect, Optional<String> locator, Optional<MolangValue> preEffectScript) {
            this(effect, locator, preEffectScript, true);
        }

        public static final Codec<Factory> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.fieldOf("effect").forGetter(o -> o.effect),
                Codec.STRING.optionalFieldOf("locator").forGetter(o -> o.locator),
                MolangValue.CODEC.optionalFieldOf("pre_effect_script").forGetter(o -> o.preEffectScript),
                Codec.BOOL.optionalFieldOf("bind_to_actor", true).forGetter(o -> o.bindToActor)
        ).apply(ins, Factory::new));

        public BrEffectsKeyFrame to(float timestamp) {
            return new BrEffectsKeyFrame(timestamp, effect, locator, preEffectScript, bindToActor);
        }

        public static Factory from(BrEffectsKeyFrame keyFrame) {
            return new Factory(keyFrame.effect(), keyFrame.locator(), keyFrame.preEffectScript(), keyFrame.bindToActor());
        }
    }
}