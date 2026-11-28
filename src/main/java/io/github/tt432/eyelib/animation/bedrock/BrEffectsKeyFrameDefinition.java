package io.github.tt432.eyelib.animation.bedrock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.animation.AnimationKeyframeDefinition;
import io.github.tt432.eyelib.importer.animation.bedrock.BrEffectsKeyFrame;
import io.github.tt432.eyelib.molang.MolangValue;
import java.util.Optional;

/**
 * @author TT432
 */
public record BrEffectsKeyFrameDefinition(
        float timestamp,
        String effect,
        Optional<String> locator,
        Optional<MolangValue> preEffectScript,
        boolean bindToActor
) implements AnimationKeyframeDefinition {
    public BrEffectsKeyFrameDefinition(float timestamp, String effect, Optional<String> locator,
                                       Optional<MolangValue> preEffectScript) {
        this(timestamp, effect, locator, preEffectScript, true);
    }

    public static BrEffectsKeyFrameDefinition fromSchema(BrEffectsKeyFrame schema) {
        return new BrEffectsKeyFrameDefinition(
                schema.timestamp(), schema.effect(), schema.locator(), schema.preEffectScript(), schema.bindToActor());
    }

    public BrEffectsKeyFrame toSchema() {
        return new BrEffectsKeyFrame(timestamp, effect, locator, preEffectScript, bindToActor);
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
                Codec.STRING.fieldOf("effect").forGetter(Factory::effect),
                Codec.STRING.optionalFieldOf("locator").forGetter(Factory::locator),
                MolangValue.CODEC.optionalFieldOf("pre_effect_script").forGetter(Factory::preEffectScript),
                Codec.BOOL.optionalFieldOf("bind_to_actor", true).forGetter(Factory::bindToActor)
        ).apply(ins, Factory::new));

        public BrEffectsKeyFrameDefinition to(float timestamp) {
            return new BrEffectsKeyFrameDefinition(timestamp, effect, locator, preEffectScript, bindToActor);
        }

        public static Factory from(BrEffectsKeyFrameDefinition keyFrame) {
            return new Factory(keyFrame.effect(), keyFrame.locator(), keyFrame.preEffectScript(), keyFrame.bindToActor());
        }
    }
}