package io.github.tt432.eyelib.importer.addon;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SoundAssetRegistryTest {
    @AfterEach
    void resetRegistry() {
        SoundAssetRegistry.resetStaging();
    }

    @Test
    void keepsIndependentBbModelSoundSources() {
        SoundAssetRegistry.stageSounds(Map.of("base", definitions("base.sound")), Map.of());
        SoundAssetRegistry.stageBbModelSounds("a", Map.of("a", definitions("a.sound")), Map.of());
        SoundAssetRegistry.stageBbModelSounds("b", Map.of("b", definitions("b.sound")), Map.of());

        assertEquals(Set.of("base.sound", "a.sound", "b.sound"), SoundAssetRegistry.knownSoundIds());

        SoundAssetRegistry.stageSounds(Map.of(), Map.of());
        assertEquals(Set.of("a.sound", "b.sound"), SoundAssetRegistry.knownSoundIds());

        SoundAssetRegistry.stageBbModelSounds("a", Map.of(), Map.of());
        assertEquals(Set.of("b.sound"), SoundAssetRegistry.knownSoundIds());
    }

    private static BrSoundDefinitions definitions(String id) {
        JsonObject root = JsonParser.parseString("""
                {
                  "format_version": "1.14.0",
                  "sound_definitions": {
                    "%s": {"sounds": ["bbmodel/test/sound"]}
                  }
                }
                """.formatted(id)).getAsJsonObject();
        return BrSoundDefinitions.parse(root);
    }
}
