package io.github.tt432.eyelib.importer.model.bbmodel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BbModelImportNamesTest {
    @Test
    void keepsCommonNamesAndEscapesResourcePathCharacters() {
        assertEquals("smoke_sound", BbModelImportNames.escapeResourceSegment("smoke_sound"));
        assertEquals("smoke.smoke_sound", BbModelImportNames.soundId("smoke", "smoke_sound"));

        String escaped = BbModelImportNames.escapeResourceSegment("Hero 模型");
        assertTrue(escaped.matches("[a-z0-9_.-]+"), escaped);
        assertTrue(escaped.startsWith("_x48ero_x20"), escaped);
        assertNotEquals(BbModelImportNames.escapeResourceSegment("hero"), escaped);
    }

    @Test
    void escapeSequencesDoNotCollideWithLiteralNames() {
        assertNotEquals(BbModelImportNames.escapeResourceSegment(" "),
                BbModelImportNames.escapeResourceSegment("_x20"));
        assertNotEquals(BbModelImportNames.escapeResourceSegment(""),
                BbModelImportNames.escapeResourceSegment("_x"));
        assertEquals("eyelib:textures/bbmodel/smoke/particles/smoke_particle.png",
                BbModelImportNames.textureKey("smoke", "particles", "smoke_particle"));
    }
}
