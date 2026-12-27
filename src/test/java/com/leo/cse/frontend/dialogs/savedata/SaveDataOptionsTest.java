package com.leo.cse.frontend.dialogs.savedata;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

public class SaveDataOptionsTest {
    @Test
    public void knownValuesHaveReadableLabels() {
        assertEquals("Stretch", SaveDataOptions.stringLabel(SaveDataOptions.SHADERS, "Stretch"));
        assertEquals("CRT (Curved)", SaveDataOptions.stringLabel(SaveDataOptions.SHADERS, "CRT-Curved"));
        assertEquals("CRT (Flat)", SaveDataOptions.stringLabel(SaveDataOptions.SHADERS, "CRT-Flat"));
        assertEquals("Default", SaveDataOptions.stringLabel(SaveDataOptions.GRAPHICS, ""));
        assertEquals("Classic", SaveDataOptions.stringLabel(SaveDataOptions.GRAPHICS, "Classic"));
        assertEquals("Neo-Classic", SaveDataOptions.stringLabel(SaveDataOptions.GRAPHICS, "Neo-Classic"));
        assertEquals("Organya", SaveDataOptions.stringLabel(SaveDataOptions.MUSIC_MODES, "Organya"));
        assertEquals("Cave Story+", SaveDataOptions.stringLabel(SaveDataOptions.MUSIC_MODES, "CaveStory+"));
        assertEquals("Remastered", SaveDataOptions.stringLabel(SaveDataOptions.MUSIC_MODES, "Remastered"));
        assertEquals("Famitracks", SaveDataOptions.stringLabel(SaveDataOptions.MUSIC_MODES, "Famitracks"));
        assertEquals("Ridiculon", SaveDataOptions.stringLabel(SaveDataOptions.MUSIC_MODES, "Ridiculon"));
        assertEquals("English", SaveDataOptions.intLabel(SaveDataOptions.LANGUAGES, 0));
        assertEquals("Japanese", SaveDataOptions.intLabel(SaveDataOptions.LANGUAGES, 1));
        assertEquals("Unknown (2)", SaveDataOptions.intLabel(SaveDataOptions.LANGUAGES, 2));
    }

    @Test
    public void unknownCurrentValuesAreKeptInTheList() {
        final List<SaveDataOptions.Choice<String>> shaders =
                SaveDataOptions.stringChoicesWithCurrent(SaveDataOptions.SHADERS, "Custom");
        assertEquals(SaveDataOptions.SHADERS.size() + 1, shaders.size());
        assertEquals("Custom (unknown)", shaders.get(0).toString());
        assertEquals("Custom", shaders.get(0).value);

        assertSame(SaveDataOptions.GRAPHICS,
                SaveDataOptions.stringChoicesWithCurrent(SaveDataOptions.GRAPHICS, "Classic"));

        final List<SaveDataOptions.Choice<Integer>> languages =
                SaveDataOptions.intChoicesWithCurrent(SaveDataOptions.LANGUAGES, 7);
        assertEquals(SaveDataOptions.LANGUAGES.size() + 1, languages.size());
        assertEquals("Unknown (7)", languages.get(0).toString());
        assertEquals(Integer.valueOf(7), languages.get(0).value);
    }
}
