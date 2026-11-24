package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.importer.util.ImporterCodecUtil;

import java.util.List;

/** .bbmodel 内部的动画控制器结构；状态间的链接使用 UUID。 */
public record BbModelAnimationController(
        String uuid,
        String name,
        String initialState,
        List<State> states
) {
    public static final Codec<BbModelAnimationController> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            Codec.STRING.optionalFieldOf("uuid", "").forGetter(BbModelAnimationController::uuid),
            Codec.STRING.fieldOf("name").forGetter(BbModelAnimationController::name),
            Codec.STRING.optionalFieldOf("initial_state", "").forGetter(BbModelAnimationController::initialState),
            State.CODEC.listOf().optionalFieldOf("states", List.of()).forGetter(BbModelAnimationController::states)
    ).apply(ins, BbModelAnimationController::new));

    public record State(
            String uuid,
            String name,
            List<AnimationLink> animations,
            List<Transition> transitions,
            List<SoundEffect> sounds,
            List<ParticleEffect> particles,
            String onEntry,
            String onExit,
            JsonElement blendTransition,
            boolean blendViaShortestPath
    ) {
        public static final Codec<State> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.optionalFieldOf("uuid", "").forGetter(State::uuid),
                Codec.STRING.fieldOf("name").forGetter(State::name),
                AnimationLink.CODEC.listOf().optionalFieldOf("animations", List.of()).forGetter(State::animations),
                Transition.CODEC.listOf().optionalFieldOf("transitions", List.of()).forGetter(State::transitions),
                SoundEffect.CODEC.listOf().optionalFieldOf("sounds", List.of()).forGetter(State::sounds),
                ParticleEffect.CODEC.listOf().optionalFieldOf("particles", List.of()).forGetter(State::particles),
                Codec.STRING.optionalFieldOf("on_entry", "").forGetter(State::onEntry),
                Codec.STRING.optionalFieldOf("on_exit", "").forGetter(State::onExit),
                ImporterCodecUtil.JSON_ELEMENT_CODEC.optionalFieldOf("blend_transition", new JsonPrimitive(0F))
                        .forGetter(State::blendTransition),
                Codec.BOOL.optionalFieldOf("blend_via_shortest_path", false).forGetter(State::blendViaShortestPath)
        ).apply(ins, State::new));
    }

    public record AnimationLink(
            String uuid,
            String key,
            String animation,
            String blendValue
    ) {
        public static final Codec<AnimationLink> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.optionalFieldOf("uuid", "").forGetter(AnimationLink::uuid),
                Codec.STRING.optionalFieldOf("key", "").forGetter(AnimationLink::key),
                Codec.STRING.optionalFieldOf("animation", "").forGetter(AnimationLink::animation),
                Codec.STRING.optionalFieldOf("blend_value", "").forGetter(AnimationLink::blendValue)
        ).apply(ins, AnimationLink::new));
    }

    public record Transition(
            String uuid,
            String target,
            String condition
    ) {
        public static final Codec<Transition> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.optionalFieldOf("uuid", "").forGetter(Transition::uuid),
                Codec.STRING.optionalFieldOf("target", "").forGetter(Transition::target),
                Codec.STRING.optionalFieldOf("condition", "").forGetter(Transition::condition)
        ).apply(ins, Transition::new));
    }

    public record SoundEffect(
            String effect,
            String file
    ) {
        public static final Codec<SoundEffect> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.optionalFieldOf("effect", "").forGetter(SoundEffect::effect),
                Codec.STRING.optionalFieldOf("file", "").forGetter(SoundEffect::file)
        ).apply(ins, SoundEffect::new));
    }

    public record ParticleEffect(
            String effect,
            String locator,
            boolean bindToActor,
            String preEffectScript,
            String file
    ) {
        public static final Codec<ParticleEffect> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.STRING.optionalFieldOf("effect", "").forGetter(ParticleEffect::effect),
                Codec.STRING.optionalFieldOf("locator", "").forGetter(ParticleEffect::locator),
                Codec.BOOL.optionalFieldOf("bind_to_actor", true).forGetter(ParticleEffect::bindToActor),
                Codec.STRING.optionalFieldOf("pre_effect_script", "").forGetter(ParticleEffect::preEffectScript),
                Codec.STRING.optionalFieldOf("file", "").forGetter(ParticleEffect::file)
        ).apply(ins, ParticleEffect::new));
    }
}
