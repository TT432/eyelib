package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonElement;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAcParticleEffect;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAcState;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSchema;
import io.github.tt432.eyelib.importer.animation.bedrock.controller.BrAnimationControllerSet;
import io.github.tt432.eyelib.molang.MolangValue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** .bbmodel 内部动画控制器到 Bedrock 控制器 schema 的转换。 */
public final class BbModelAnimationControllers {
    private BbModelAnimationControllers() {
    }

    public record Result(BrAnimationControllerSet controllers, List<String> warnings) {
        public Result {
            warnings = List.copyOf(warnings);
        }
    }

    public static Result convert(BBModel source, String prefix) {
        Map<String, String> animationNames = new LinkedHashMap<>();
        for (BbModelAnimation animation : source.animations()) {
            animationNames.put(animation.uuid(), shortName(animation.name()));
        }

        Map<String, BrAnimationControllerSchema> controllers = new LinkedHashMap<>();
        List<String> warnings = new ArrayList<>();
        for (BbModelAnimationController controller : source.animationControllers()) {
            if (controller.states().isEmpty()) {
                warnings.add("动画控制器 " + controller.name() + " 没有状态，已跳过");
                continue;
            }
            Map<String, BrAcState> states = new LinkedHashMap<>();
            for (BbModelAnimationController.State state : controller.states()) {
                BrAcState converted = convertState(controller, state, animationNames, warnings);
                if (states.put(state.name(), converted) != null) {
                    warnings.add("动画控制器 " + controller.name() + " 有重复状态名 " + state.name() + "，后一个状态已替换前一个");
                }
            }
            String initialState = initialState(controller);
            String id = BbModelImportNames.qualify(prefix, controller.name());
            if (controllers.put(id, new BrAnimationControllerSchema(initialState, states)) != null) {
                warnings.add("动画控制器 " + controller.name() + " 重名，后一个控制器已替换前一个");
            }
        }
        return new Result(new BrAnimationControllerSet(controllers), warnings);
    }

    private static BrAcState convertState(
            BbModelAnimationController controller,
            BbModelAnimationController.State state,
            Map<String, String> animationNames,
            List<String> warnings
    ) {
        Map<String, MolangValue> animations = new LinkedHashMap<>();
        for (BbModelAnimationController.AnimationLink link : state.animations()) {
            String name = animationNames.get(link.animation());
            if (name == null) {
                name = link.key();
                if (!link.animation().isBlank()) {
                    warnings.add("控制器 " + controller.name() + " 的状态 " + state.name()
                            + " 引用了不存在的动画 UUID " + link.animation() + "，改用短名 " + name);
                }
            }
            if (name.isBlank()) {
                warnings.add("控制器 " + controller.name() + " 的状态 " + state.name() + " 有一个空动画引用，已跳过");
                continue;
            }
            animations.put(name, link.blendValue().isBlank()
                    ? MolangValue.TRUE_VALUE
                    : new MolangValue(link.blendValue()));
        }

        Map<String, String> stateNames = new LinkedHashMap<>();
        for (BbModelAnimationController.State candidate : controller.states()) {
            stateNames.put(candidate.uuid(), candidate.name());
        }
        Map<String, MolangValue> transitions = new LinkedHashMap<>();
        for (BbModelAnimationController.Transition transition : state.transitions()) {
            String target = stateNames.get(transition.target());
            if (target == null) {
                target = "missing_state";
                warnings.add("控制器 " + controller.name() + " 的状态 " + state.name()
                        + " 有无法解析的状态转移 " + transition.target());
            }
            transitions.put(target, molang(transition.condition().replace("\n", "")));
        }

        List<BrAcParticleEffect> particles = state.particles().stream()
                .map(particle -> new BrAcParticleEffect(
                        optional(particle.effect()),
                        optional(particle.locator()),
                        particle.bindToActor(),
                        molang(particle.preEffectScript())
                ))
                .toList();
        List<String> sounds = state.sounds().stream().map(BbModelAnimationController.SoundEffect::effect).toList();

        return new BrAcState(
                animations,
                multilineScript(state.onEntry()),
                multilineScript(state.onExit()),
                particles,
                sounds,
                transitions,
                blendTransition(controller, state, warnings),
                state.blendViaShortestPath()
        );
    }

    private static String initialState(BbModelAnimationController controller) {
        for (BbModelAnimationController.State state : controller.states()) {
            if (state.uuid().equals(controller.initialState()) || state.name().equals(controller.initialState())) {
                return state.name();
            }
        }
        return controller.states().get(0).name();
    }

    private static float blendTransition(
            BbModelAnimationController controller,
            BbModelAnimationController.State state,
            List<String> warnings
    ) {
        JsonElement value = state.blendTransition();
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            return value.getAsFloat();
        }
        if (value.isJsonObject()) {
            float maximum = 0F;
            for (String key : value.getAsJsonObject().keySet()) {
                try {
                    maximum = Math.max(maximum, Float.parseFloat(key));
                } catch (NumberFormatException exception) {
                    warnings.add("控制器 " + controller.name() + " 的状态 " + state.name()
                            + " 有无效混合时间 " + key + "，按 0 处理");
                }
            }
            warnings.add("控制器 " + controller.name() + " 的状态 " + state.name()
                    + " 使用混合曲线；当前运行时只保留总混合时间 " + maximum + "，不保留曲线形状");
            return maximum;
        }
        warnings.add("控制器 " + controller.name() + " 的状态 " + state.name() + " 有无效 blend_transition，按 0 处理");
        return 0F;
    }

    private static MolangValue multilineScript(String script) {
        if (script.isBlank()) {
            return MolangValue.ZERO;
        }
        StringBuilder result = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!trimmed.startsWith("/") && !trimmed.matches(".*;\\s*$")) {
                trimmed = trimmed + ";";
            }
            result.append(trimmed);
        }
        return result.isEmpty() ? MolangValue.ZERO : new MolangValue(result.toString());
    }

    private static MolangValue molang(String script) {
        return script.isBlank() ? MolangValue.ZERO : new MolangValue(script);
    }

    private static Optional<String> optional(String value) {
        return value.isBlank() ? Optional.empty() : Optional.of(value);
    }

    private static String shortName(String name) {
        int separator = name.lastIndexOf('.');
        return separator < 0 ? name : name.substring(separator + 1);
    }
}
