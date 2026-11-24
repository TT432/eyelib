package io.github.tt432.eyelib.animation.bedrock;

import io.github.tt432.eyelib.animation.AnimationClipDefinition;
import io.github.tt432.eyelib.animation.AnimationEffect;
import io.github.tt432.eyelib.animation.RuntimeParticlePlayData;
import io.github.tt432.eyelib.animation.AnimationParticleSpawner;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationEntrySchema;
import io.github.tt432.eyelib.importer.animation.bedrock.BrLoopType;
import io.github.tt432.eyelib.model.GlobalBoneIdHandler;
import io.github.tt432.eyelib.molang.MolangScope;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.molang.mapping.api.HostRoles;

import io.github.tt432.eyelib.animation.SoundPlayer;
import io.github.tt432.eyelib.molang.port.PortEntity;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.joml.Vector3f;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.TreeMap;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import java.util.UUID;

/**
 * 动画条目定义，包含动画元数据和轨道集合。
 *
 * @author TT432
 */
public record BrAnimationEntryDefinition(
        String name,
        BrLoopType loop,
        float animationLength,
        boolean overridePreviousAnimation,
        MolangValue animTimeUpdate,
        MolangValue blendWeight,
        @Nullable MolangValue startDelay,
        @Nullable MolangValue loopDelay,
        BrAnimationEntryTracksDefinition namedTracks
) implements AnimationClipDefinition<Integer, BrBoneAnimation, BrLoopType, MolangValue> {
    private static SoundPlayer soundPlayer = (id, x, y, z, v, p) -> {};

    private static LocatorPoseProvider locatorProvider = (scope, locatorName) ->
            scope.getHostContext().get(HostRoles.PORT_ENTITY)
                    .map(e -> new Matrix4f().translation(e.getX(), e.getY(), e.getZ()))
                    .orElseGet(Matrix4f::new);

    /** 模型根空间 locator 位移（块）解析；未安装实现 → null。 */
    private static RootLocatorOffsetProvider rootLocatorOffsetProvider = (scope, locatorName) -> null;

    public static void installSoundPlayer(SoundPlayer sp) {
        soundPlayer = sp;
    }

    /**
     * 经已安装的 {@link SoundPlayer} 播放音效 id（bedrock 音效表值），音量/音高与
     * 时间轴 sound_effects 回调一致。供动画控制器状态级 sound_effects 等非时间轴
     * 入口复用同一播放端口。
     */
    public static void playSound(String soundId, PortEntity entity) {
        soundPlayer.playSound(soundId, entity.getX(), entity.getY(), entity.getZ(), 1f, 1f);
    }

    public static void installLocatorProvider(LocatorPoseProvider provider) {
        locatorProvider = provider;
    }

    public static void installRootLocatorOffsetProvider(RootLocatorOffsetProvider provider) {
        rootLocatorOffsetProvider = provider;
    }

    public static Matrix4f resolveLocatorPose(MolangScope scope, @Nullable String locatorName) {
        return locatorProvider.resolve(scope, locatorName);
    }

    /** 模型根空间（块）的 locator 位移；未安装实现或 locator 不存在 → {@code null}。 */
    public static @Nullable Vector3f resolveRootLocatorOffset(MolangScope scope, String locatorName) {
        return rootLocatorOffsetProvider.resolve(scope, locatorName);
    }

    public static Vector3f resolveLocator(MolangScope scope, @Nullable String locatorName) {
        return resolveLocatorPose(scope, locatorName).getTranslation(new Vector3f());
    }

    public static BrAnimationEntryDefinition fromSchema(String name, BrAnimationEntrySchema schema) {
        TreeMap<Float, List<BrEffectsKeyFrameDefinition>> soundEffectsData = mapEffects(schema.soundEffects());
        TreeMap<Float, List<BrEffectsKeyFrameDefinition>> particleEffectsData = mapEffects(schema.particleEffects());
        TreeMap<Float, List<MolangValue>> timelineData = new TreeMap<>(schema.timeline());
        Int2ObjectMap<BrBoneAnimation> boneAnimations = new Int2ObjectOpenHashMap<>();
        schema.bones().forEach((boneName, boneSchema) ->
                boneAnimations.put(GlobalBoneIdHandler.get(boneName), BrBoneAnimation.fromSchema(boneSchema)));

        return new BrAnimationEntryDefinition(
                name,
                schema.loop(),
                schema.animationLength(),
                schema.overridePreviousAnimation(),
                schema.animTimeUpdate(),
                schema.blendWeight(),
                schema.startDelay(),
                schema.loopDelay(),
                BrAnimationEntryTracksDefinition.of(
                        soundEffect(soundEffectsData),
                        particleEffect(particleEffectsData),
                        timelineEffect(timelineData),
                        boneAnimations
                )
        );
    }

    private static TreeMap<Float, List<BrEffectsKeyFrameDefinition>> mapEffects(java.util.TreeMap<Float, java.util.List<io.github.tt432.eyelib.importer.animation.bedrock.BrEffectsKeyFrame>> schemaData) {
        TreeMap<Float, List<BrEffectsKeyFrameDefinition>> result = new TreeMap<>();
        schemaData.forEach((tick, frames) -> result.put(tick, frames.stream().map(BrEffectsKeyFrameDefinition::fromSchema).toList()));
        return result;
    }

    public static AnimationEffect<BrEffectsKeyFrameDefinition> soundEffect(TreeMap<Float, List<BrEffectsKeyFrameDefinition>> data) {
        return new AnimationEffect<>(data, (scope, ticks, frame) -> {
            scope.getHostContext().get(HostRoles.PORT_ENTITY).ifPresent(e ->
                scope.getHostContext().get(HostRoles.CLIENT_ENTITY).ifPresent(clientEntity -> {
                    String s = clientEntity.sound_effects().get(frame.effect());

                    if (s != null) {
                        soundPlayer.playSound(s, e.getX(), e.getY(), e.getZ(), 1f, 1f);
                    }
                })
            );
        });
    }

    public static AnimationEffect<BrEffectsKeyFrameDefinition> particleEffect(TreeMap<Float, List<BrEffectsKeyFrameDefinition>> data) {
        return new AnimationEffect<>(data, (scope, ticks, frame) ->
                scope.getHostContext().get(HostRoles.CLIENT_ENTITY).ifPresent(clientEntity -> {
                    String effect = clientEntity.particle_effects().get(frame.effect());
                    if (effect == null) {
                        return;
                    }
                    scope.getHostContext().get(HostRoles.ANIMATION_DATA).ifPresent(animationData ->
                            requestParticleSpawn(scope, effect, frame.locator().orElse(null), frame.bindToActor(), ticks,
                                    animationData.owner().particles()::add));
                }));
    }

    public static void requestParticleSpawn(
            MolangScope scope,
            String effect,
            @Nullable String locator,
            boolean bindToActor,
            float ticks,
            Consumer<RuntimeParticlePlayData> registry
    ) {
        AnimationParticleSpawner spawner = scope.getHostContext()
                .get(HostRoles.ANIMATION_PARTICLE_SPAWNER).orElse(null);
        if (spawner == null) {
            return;
        }

        String uuid = UUID.randomUUID().toString();
        Runnable spawn = () -> {
            Matrix4f pose = resolveLocatorPose(scope, locator);
            Vector3f position = pose.getTranslation(new Vector3f());
            if (spawner.spawn(uuid, effect, position)) {
                spawner.updatePose(uuid, pose);
                registry.accept(new RuntimeParticlePlayData(uuid, locator, bindToActor, ticks));
            }
        };
        scope.getHostContext().get(HostRoles.ANIMATION_EFFECTS)
                .ifPresentOrElse(animationEffects -> animationEffects.defer(spawn), spawn);
    }

    public static void updateParticleAnchors(MolangScope scope, io.github.tt432.eyelib.animation.AnimationEffects effects) {
        AnimationParticleSpawner spawner = scope.getHostContext()
                .get(HostRoles.ANIMATION_PARTICLE_SPAWNER).orElse(null);
        if (spawner == null) {
            return;
        }

        Set<String> updated = new HashSet<>();
        for (List<RuntimeParticlePlayData> particles : effects.particles) {
            for (RuntimeParticlePlayData particle : particles) {
                if (particle.bindToActor() && updated.add(particle.particleUUID())) {
                    spawner.updatePose(particle.particleUUID(), resolveLocatorPose(scope, particle.locator()));
                }
            }
        }
    }

    public static AnimationEffect<MolangValue> timelineEffect(TreeMap<Float, List<MolangValue>> data) {
        return new AnimationEffect<>(data, (scope, ticks, mv) -> mv.eval(scope));
    }

    @Override
    public Int2ObjectMap<BrBoneAnimation> tracks() {
        return bones();
    }

    @Override
    public BrBoneAnimation emptyTrack(Integer key) {
        return new BrBoneAnimation(
                io.github.tt432.eyelib.util.collection.ImmutableFloatTreeMap.empty(),
                io.github.tt432.eyelib.util.collection.ImmutableFloatTreeMap.empty(),
                io.github.tt432.eyelib.util.collection.ImmutableFloatTreeMap.empty()
        );
    }

    public AnimationEffect<BrEffectsKeyFrameDefinition> soundEffects() {
        return namedTracks.soundEffects().effect();
    }

    public AnimationEffect<BrEffectsKeyFrameDefinition> particleEffects() {
        return namedTracks.particleEffects().effect();
    }

    public AnimationEffect<MolangValue> timeline() {
        return namedTracks.timeline().effect();
    }

    public Int2ObjectMap<BrBoneAnimation> bones() {
        return namedTracks.bones().bones();
    }
}