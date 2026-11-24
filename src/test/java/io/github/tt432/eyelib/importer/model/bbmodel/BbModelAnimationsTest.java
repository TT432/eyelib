package io.github.tt432.eyelib.importer.model.bbmodel;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.tt432.eyelib.TestCodecUtil;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationEntrySchema;
import io.github.tt432.eyelib.importer.animation.bedrock.BrAnimationSet;
import io.github.tt432.eyelib.importer.animation.bedrock.BrBoneAnimationSchema;
import io.github.tt432.eyelib.importer.animation.bedrock.BrBoneKeyFrameSchema;
import io.github.tt432.eyelib.importer.animation.bedrock.BrLoopType;
import io.github.tt432.eyelib.molang.MolangValue;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** @author TT432 */
class BbModelAnimationsTest {
    private static BBModel parseModel(String animationsJson) {
        String json = """
                {
                  "meta": {"format_version": "4.5", "model_format": "bedrock", "box_uv": false},
                  "name": "test",
                  "model_identifier": "",
                  "visible_box": [1, 1, 1],
                  "resolution": {"width": 16, "height": 16},
                  "elements": [],
                  "outliner": [],
                  "textures": [],
                  "animations": %s
                }
                """.formatted(animationsJson);
        return TestCodecUtil.unwrap(BBModel.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)));
    }

    private static float constantValue(BrBoneAnimationSchema bone, String channel, float time, int axis) {
        var frames = switch (channel) {
            case "position" -> bone.position();
            case "rotation" -> bone.rotation();
            default -> bone.scale();
        };
        BrBoneKeyFrameSchema frame = frames.get(time);
        var point = frame.dataPoints().get(0);
        MolangValue value = switch (axis) {
            case 0 -> point.x();
            case 1 -> point.y();
            default -> point.z();
        };
        return value.constantValueOrNull().asFloat();
    }

    @Test
    void convertsCoordinateConventionAndLoopType() {
        BBModel model = parseModel("""
                [
                  {
                    "name": "据枪",
                    "loop": "loop",
                    "length": 0.5,
                    "override": false,
                    "anim_time_update": "",
                    "blend_weight": "",
                    "start_delay": "",
                    "loop_delay": "",
                    "animators": {
                      "uuid-a": {
                        "name": "arm",
                        "type": "bone",
                        "keyframes": [
                          {"channel": "position", "time": 0.0, "data_points": [{"x": 1.0, "y": 2.0, "z": 3.0}]},
                          {"channel": "rotation", "time": 0.0, "data_points": [{"x": 10.0, "y": 20.0, "z": 30.0}]},
                          {"channel": "scale", "time": 0.0, "data_points": [{"x": 4.0, "y": 5.0, "z": 6.0}]},
                          {"channel": "position", "time": 0.5, "data_points": [{"x": "query.move", "y": 0.0, "z": 0.0}]}
                        ]
                      }
                    }
                  }
                ]
                """);

        BrAnimationSet set = BbModelAnimations.toAnimationSet(model, "test");

        BrAnimationEntrySchema entry = set.animations().get("test.据枪");
        assertEquals(BrLoopType.LOOP, entry.loop());
        assertEquals(0.5F, entry.animationLength());
        // 空串延迟字段回落 schema 默认值
        assertSame(MolangValue.ONE, entry.blendWeight());
        assertSame(MolangValue.ZERO, entry.startDelay());
        assertEquals("query.anim_time + query.delta_time", entry.animTimeUpdate().toString());

        BrBoneAnimationSchema arm = entry.bones().get("arm");
        // 转换期原样透传剪辑空间值（不取反），渲染期由 flipAnimation 统一翻转
        assertEquals(1.0F, constantValue(arm, "position", 0F, 0));
        assertEquals(2.0F, constantValue(arm, "position", 0F, 1));
        assertEquals(3.0F, constantValue(arm, "position", 0F, 2));
        assertEquals(10.0F, constantValue(arm, "rotation", 0F, 0));
        assertEquals(20.0F, constantValue(arm, "rotation", 0F, 1));
        assertEquals(30.0F, constantValue(arm, "rotation", 0F, 2));
        // scale：不取反
        assertEquals(4.0F, constantValue(arm, "scale", 0F, 0));
        // molang 表达式原样透传
        assertEquals("query.move", arm.position().get(0.5F).dataPoints().get(0).x().toString());
    }

    @Test
    void mapsLoopModesAndSkipsNonBoneChannels() {
        BBModel model = parseModel("""
                [
                  {"name": "a", "loop": "once", "animators": {}},
                  {"name": "b", "loop": "hold", "animators": {}},
                  {
                    "name": "c",
                    "animators": {
                      "uuid-e": {
                        "name": "effect",
                        "type": "effect",
                        "keyframes": [{"channel": "effect", "time": 0.0, "data_points": [{"x": 1.0}]}]
                      }
                    }
                  }
                ]
                """);

        BrAnimationSet set = BbModelAnimations.toAnimationSet(model, "test");

        assertEquals(BrLoopType.ONCE, set.animations().get("test.a").loop());
        assertEquals(BrLoopType.HOLD_ON_LAST_FRAME, set.animations().get("test.b").loop());
        // 非 position/rotation/scale 通道不产生骨骼条目
        assertTrue(set.animations().get("test.c").bones().isEmpty());
    }

    @Test
    void convertsEffectAndTimelineChannels() {
        BBModel model = parseModel("""
                [
                  {
                    "name": "effects",
                    "animators": {
                      "effects": {
                        "name": "Effects",
                        "type": "effect",
                        "keyframes": [
                          {
                            "channel": "particle",
                            "time": 0.25,
                            "data_points": [{"effect": "test:dust", "locator": "hand", "script": "v.p = 1;", "file": "particle-uuid", "bind_to_actor": false}]
                          },
                          {
                            "channel": "sound",
                            "time": 0.5,
                            "data_points": [{"effect": "ding", "file": "sound-uuid"}]
                          },
                          {
                            "channel": "timeline",
                            "time": 0.75,
                            "data_points": [{"script": "v.t = 2;"}]
                          }
                        ]
                      }
                    }
                  }
                ]
                """);

        BrAnimationEntrySchema entry = BbModelAnimations.toAnimationSet(model, "test").animations().get("test.effects");
        var particle = entry.particleEffects().get(0.25F).get(0);
        assertEquals("test:dust", particle.effect());
        assertEquals("hand", particle.locator().orElseThrow());
        assertEquals("v.p = 1;", particle.preEffectScript().orElseThrow().toString());
        assertTrue(!particle.bindToActor());
        assertEquals("ding", entry.soundEffects().get(0.5F).get(0).effect());
        assertEquals("v.t = 2;", entry.timeline().get(0.75F).get(0).toString());
        assertTrue(entry.bones().isEmpty());

        var encoded = TestCodecUtil.unwrap(BrAnimationEntrySchema.CODEC.encodeStart(JsonOps.INSTANCE, entry));
        BrAnimationEntrySchema decoded = TestCodecUtil.unwrap(BrAnimationEntrySchema.CODEC.parse(JsonOps.INSTANCE, encoded));
        assertTrue(!decoded.particleEffects().get(0.25F).get(0).bindToActor());
    }
}
