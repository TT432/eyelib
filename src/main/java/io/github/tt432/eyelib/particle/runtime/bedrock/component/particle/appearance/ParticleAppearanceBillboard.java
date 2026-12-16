package io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.appearance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.tt432.eyelib.molang.MolangScope;
import io.github.tt432.eyelib.molang.MolangValue;
import io.github.tt432.eyelib.molang.MolangValue2;
import io.github.tt432.eyelib.molang.MolangValue3;
import io.github.tt432.eyelib.particle.runtime.bedrock.component.particle.ParticleParticleComponent;
import io.github.tt432.eyelib.particle.runtime.support.ParticleMath;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** @author TT432 */
public record ParticleAppearanceBillboard(
        MolangValue2 size,
        FaceCameraMode facingCameraMode,
        Direction direction,
        UV uv
) implements ParticleParticleComponent {
    private static final Logger LOGGER = LoggerFactory.getLogger(ParticleAppearanceBillboard.class);

    public static final Codec<ParticleAppearanceBillboard> CODEC = RecordCodecBuilder.create(ins -> ins.group(
            MolangValue2.CODEC.fieldOf("size").forGetter(ParticleAppearanceBillboard::size),
            FaceCameraMode.CODEC.optionalFieldOf("facing_camera_mode", FaceCameraMode.ROTATE_XYZ).forGetter(ParticleAppearanceBillboard::facingCameraMode),
            Direction.CODEC.optionalFieldOf("direction", Direction.EMPTY).forGetter(ParticleAppearanceBillboard::direction),
            UV.CODEC.optionalFieldOf("uv", UV.EMPTY).forGetter(ParticleAppearanceBillboard::uv)
    ).apply(ins, ParticleAppearanceBillboard::new));

    public Vector4f getUV(ParticleAccess particle) {
        return uv.getUV(particle.molangScope(), particle.lifetime(), particle.age());
    }

    public Vector2f getSize(ParticleAccess particle) {
        return size.eval(particle.molangScope());
    }

    public Quaternionf getRotation(ParticleAccess particle, CameraAccess camera, float partialTick) {
        Quaternionf quaternion = new Quaternionf();
        facingCameraMode.setRotation(particle, quaternion, camera, partialTick);
        return quaternion;
    }

    public record CameraAccess(Quaternionf rotation, Vector3f position) {
        public CameraAccess {
            rotation = new Quaternionf(rotation);
            position = new Vector3f(position);
        }
    }

    public record UV(
            int textureWidth,
            int textureHeight,
            MolangValue2 uv,
            MolangValue2 uvSize,
            Flipbook flipbook
    ) {
        public static final UV EMPTY = new UV(1, 1, MolangValue2.ZERO, MolangValue2.ONE, Flipbook.EMPTY);

        public static final Codec<UV> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Codec.INT.optionalFieldOf("texture_width", 1).forGetter(UV::textureWidth),
                Codec.INT.optionalFieldOf("texture_height", 1).forGetter(UV::textureHeight),
                MolangValue2.CODEC.optionalFieldOf("uv", MolangValue2.ZERO).forGetter(UV::uv),
                MolangValue2.CODEC.optionalFieldOf("uv_size", MolangValue2.ONE).forGetter(UV::uvSize),
                Flipbook.CODEC.optionalFieldOf("flipbook", Flipbook.EMPTY).forGetter(UV::flipbook)
        ).apply(ins, UV::new));

        public Vector4f getUV(MolangScope scope, float lifetime, float time) {
            float tw = textureWidth > 0 ? textureWidth : 1F;
            float th = textureHeight > 0 ? textureHeight : 1F;
            if (flipbook.isEmpty()) {
                Vector2f base = uv.eval(scope);
                Vector2f size = uvSize.eval(scope);
                return new Vector4f(base.x, base.y, size.x, size.y)
                        .div(tw, th, tw, th);
            }
            return flipbook.get(scope, lifetime, time, tw, th)
                    .div(tw, th, tw, th);
        }

        public record Flipbook(
                @Nullable MolangValue2 baseUV,
                @Nullable MolangValue2 sizeUV,
                @Nullable MolangValue2 stepUV,
                @Nullable MolangValue framesPerSecond,
                @Nullable MolangValue maxFrame,
                boolean stretchToLifetime,
                boolean loop
        ) {
            public static final Flipbook EMPTY = new Flipbook(null, null, null, null, null, false, false);

            public static final Codec<Flipbook> CODEC = RecordCodecBuilder.create(ins -> {
                var baseUv = MolangValue2.CODEC.fieldOf("base_UV").forGetter(Flipbook::baseUV);
                var sizeUv = MolangValue2.CODEC.fieldOf("size_UV").forGetter(Flipbook::sizeUV);
                var stepUv = MolangValue2.CODEC.fieldOf("step_UV").forGetter(Flipbook::stepUV);
                var framesPerSecond = MolangValue.CODEC.optionalFieldOf("frames_per_second", MolangValue.ZERO).forGetter(Flipbook::framesPerSecond);
                // max_frame 官方为可选字段（缺省时按纹理网格推导帧数），见
                // particle_appearance_billboard_flipbook_data：Default Value 为 not set
                var maxFrame = MolangValue.CODEC.optionalFieldOf("max_frame").forGetter((Flipbook f) -> Optional.ofNullable(f.maxFrame));
                var stretchToLifetime = Codec.BOOL.optionalFieldOf("stretch_to_lifetime", false).forGetter(Flipbook::stretchToLifetime);
                var loop = Codec.BOOL.optionalFieldOf("loop", false).forGetter(Flipbook::loop);
                return ins.group(baseUv, sizeUv, stepUv, framesPerSecond, maxFrame, stretchToLifetime, loop)
                        .apply(ins, (b, s, st, fps, mf, stl, lp) -> new Flipbook(b, s, st, fps, mf.orElse(null), stl, lp));
            });

            public Vector4f get(MolangScope scope, float lifetime, float time, float textureWidth, float textureHeight) {
                // 调用方契约：仅在非 EMPTY 实例上调用（getUV 已用 isEmpty 守卫）
                MolangValue2 buv = Objects.requireNonNull(baseUV);
                MolangValue2 suv = Objects.requireNonNull(stepUV);
                MolangValue2 szuv = Objects.requireNonNull(sizeUV);
                Vector2f baseVec = buv.eval(scope);
                Vector2f stepVec = suv.eval(scope);
                float sizeX = szuv.getX(scope);
                float sizeY = szuv.getY(scope);
                int frameCount = resolveFrameCount(scope, baseVec, stepVec, sizeX, sizeY, textureWidth, textureHeight);
                if (frameCount <= 1) {
                    return new Vector4f(baseVec.x, baseVec.y, sizeX, sizeY);
                }

                int frame;
                if (stretchToLifetime) {
                    if (!Float.isFinite(lifetime) || lifetime <= 0F || !Float.isFinite(time) || time <= 0F) {
                        frame = 0;
                    } else {
                        // Bedrock / Wintersky 语义：N 帧均分整个 lifetime（fps = N / lifetime），末帧占满最后 1/N 时长
                        double progress = (double) time / (double) lifetime;
                        frame = (int) Math.floor(progress * frameCount);
                    }
                } else {
                    float fps = Objects.requireNonNull(framesPerSecond).eval(scope);
                    if (!Float.isFinite(fps) || fps <= 0F || !Float.isFinite(time) || time <= 0F) {
                        frame = 0;
                    } else {
                        frame = (int) Math.floor((double) fps * (double) time);
                    }
                }

                if (frame < 0) {
                    frame = 0;
                } else if (frame >= frameCount) {
                    frame = loop ? frame % frameCount : frameCount - 1;
                }

                Vector2f uv = baseVec.add(stepVec.mul(frame));
                return new Vector4f(uv.x, uv.y, sizeX, sizeY);
            }

            private int resolveFrameCount(MolangScope scope, Vector2f baseVec, Vector2f stepVec,
                                          float sizeX, float sizeY, float textureWidth, float textureHeight) {
                if (maxFrame != null) {
                    float evaluated = maxFrame.eval(scope);
                    if (!Float.isFinite(evaluated) || evaluated < 1F) {
                        return 1;
                    }
                    return (int) Math.floor(evaluated);
                }
                // max_frame 缺省：按 base_UV 沿 step_UV 在纹理边界内可步进的有效帧数推导，避免图外采样
                if (!Float.isFinite(textureWidth) || !Float.isFinite(textureHeight)
                        || textureWidth <= 0F || textureHeight <= 0F
                        || !Float.isFinite(sizeX) || !Float.isFinite(sizeY)
                        || sizeX <= 0F || sizeY <= 0F) {
                    return 1;
                }
                int framesAlongX = framesAlongAxis(baseVec.x, stepVec.x, sizeX, textureWidth);
                int framesAlongY = framesAlongAxis(baseVec.y, stepVec.y, sizeY, textureHeight);
                if (framesAlongX == Integer.MAX_VALUE && framesAlongY == Integer.MAX_VALUE) {
                    return 1;
                }
                return Math.max(1, Math.min(framesAlongX, framesAlongY));
            }

            private static int framesAlongAxis(float base, float step, float size, float limit) {
                if (!Float.isFinite(step) || step == 0F) {
                    return Integer.MAX_VALUE;
                }
                if (step > 0F) {
                    double available = (double) limit - (double) base - (double) size;
                    if (available < 0.0) {
                        return 1;
                    }
                    return (int) Math.floor(available / step) + 1;
                }
                if (base <= 0F) {
                    return 1;
                }
                return (int) Math.floor((double) base / -step) + 1;
            }

            public boolean isEmpty() {
                return this == EMPTY;
            }
        }
    }

    @FunctionalInterface
    private interface FacingCameraMode {
        void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick);
    }

    public enum FaceCameraMode implements FacingCameraMode {
        ROTATE_XYZ {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                quaternion.set(camera.rotation());
            }
        },
        ROTATE_Y {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                quaternion.set(0, camera.rotation().y, 0, camera.rotation().w);
            }
        },
        LOOKAT_XYZ {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f pp = particle.position();
                Vector3f ep = particle.emitterPosition();
                Vector3f cp = camera.position();
                new Matrix4f().lookAt(pp.x + ep.x, pp.y + ep.y, pp.z + ep.z,
                        cp.x, cp.y, cp.z, 0, 1, 0).invert().rotateY(ParticleMath.PI).getNormalizedRotation(quaternion);
            }
        },
        LOOKAT_Y {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f pp = particle.position();
                Vector3f ep = particle.emitterPosition();
                Vector3f cp = camera.position();
                new Matrix4f().lookAt(pp.x + ep.x, pp.y + ep.y, pp.z + ep.z,
                        cp.x, pp.y + ep.y, cp.z, 0, 1, 0).invert().rotateY(ParticleMath.PI).getNormalizedRotation(quaternion);
            }
        },
        DIRECTION_X {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f vec = particle.velocity();
                double y = Math.atan2(vec.x, vec.z);
                double z = Math.atan2(vec.y, Math.sqrt(Math.pow(vec.x, 2) + Math.pow(vec.z, 2)));
                quaternion.rotateY((float) (y - Math.PI / 2)).rotateZ((float) z);
            }
        },
        DIRECTION_Y {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f vec = particle.velocity();
                double y = Math.atan2(vec.x, vec.z);
                double x = Math.atan2(vec.y, Math.sqrt(Math.pow(vec.x, 2) + Math.pow(vec.z, 2)));
                quaternion.identity().rotateY((float) (y - Math.PI)).rotateX((float) (x - Math.PI / 2));
            }
        },
        DIRECTION_Z {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f vec = particle.velocity();
                double y = Math.atan2(vec.x, vec.z);
                double x = Math.atan2(vec.y, Math.sqrt(Math.pow(vec.x, 2) + Math.pow(vec.z, 2)));
                quaternion.identity().rotateY((float) y).rotateX((float) -x);
            }
        },
        EMITTER_TRANSFORM_XY {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
            }
        },
        EMITTER_TRANSFORM_XZ {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                quaternion.rotateX(90 * ParticleMath.DEGREES_TO_RADIANS);
            }
        },
        EMITTER_TRANSFORM_YZ {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                quaternion.rotateY(90 * ParticleMath.DEGREES_TO_RADIANS);
            }
        },
        LOOKAT_DIRECTION {
            @Override
            public void setRotation(ParticleAccess particle, Quaternionf quaternion, CameraAccess camera, float partialTick) {
                Vector3f vel = particle.velocity();
                if (vel.x == 0 && vel.y == 0 && vel.z == 0) {
                    quaternion.identity();
                } else {
                    Vector3f pp = particle.position();
                    Vector3f forward = new Vector3f(vel).normalize();
                    Vector3f up = new Vector3f(0, 1, 0);
                    if (Math.abs(forward.dot(up)) > 0.999) up = new Vector3f(0, 0, 1);
                    new Matrix4f().lookAt(pp.x, pp.y, pp.z, pp.x + forward.x, pp.y + forward.y, pp.z + forward.z,
                            0, 1, 0).invert().getNormalizedRotation(quaternion);
                }
            }
        };

        public static final Codec<FaceCameraMode> CODEC = Codec.STRING.xmap(
                FaceCameraMode::byName,
                mode -> mode.name().toLowerCase(Locale.ROOT)
        );

        private static FaceCameraMode byName(String name) {
            try {
                return FaceCameraMode.valueOf(name.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                LOGGER.warn("Unknown particle facing_camera_mode '{}', falling back to rotate_xyz", name);
                return ROTATE_XYZ;
            }
        }
    }

    public record Direction(
            Mode mode,
            float minSpeedThreshold,
            MolangValue3 customDirection
    ) {
        public static final Direction EMPTY = new Direction(Mode.DERIVE_FROM_VELOCITY, 0.01F, MolangValue3.ZERO);
        public static final Codec<Direction> CODEC = RecordCodecBuilder.create(ins -> ins.group(
                Mode.CODEC.optionalFieldOf("mode", Mode.DERIVE_FROM_VELOCITY).forGetter(Direction::mode),
                Codec.FLOAT.optionalFieldOf("min_speed_threshold", 0.01F).forGetter(Direction::minSpeedThreshold),
                MolangValue3.CODEC.optionalFieldOf("custom_direction", MolangValue3.ZERO).forGetter(Direction::customDirection)
        ).apply(ins, Direction::new));

        public enum Mode {
            DERIVE_FROM_VELOCITY,
            CUSTOM_DIRECTION;

            public static final Codec<Mode> CODEC = Codec.STRING.xmap(
                    Mode::byName,
                    mode -> mode.name().toLowerCase(Locale.ROOT)
            );

            private static Mode byName(String name) {
                return switch (name.toLowerCase(Locale.ROOT)) {
                    // Bedrock 官方值为 custom_direction；部分资源包写作 custom，按同一语义兼容
                    case "custom_direction", "custom" -> CUSTOM_DIRECTION;
                    case "derive_from_velocity" -> DERIVE_FROM_VELOCITY;
                    default -> {
                        LOGGER.warn("Unknown particle direction mode '{}', falling back to derive_from_velocity", name);
                        yield DERIVE_FROM_VELOCITY;
                    }
                };
            }
        }
    }
}