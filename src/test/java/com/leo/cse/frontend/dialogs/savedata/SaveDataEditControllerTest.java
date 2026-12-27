package com.leo.cse.frontend.dialogs.savedata;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.ProfileFields;
import com.leo.cse.backend.profile.ProfileFormat;
import com.leo.cse.backend.profile.model.Profile;
import com.leo.cse.dto.factory.ProfileFactory;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SaveDataEditControllerTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void opensEditsAndSavesSaveDataWithBackup() throws Exception {
        final File file = tmp.newFile("Save.dat");
        final byte[] original = CborCodec.encode(com.leo.cse.backend.profile.KageProfileTest.validGlobalRoot());
        Files.write(file.toPath(), original);

        final SaveDataEditController controller = new SaveDataEditController();
        assertTrue(controller.loadInitial(file, null));
        assertTrue(controller.hasData());
        assertFalse(controller.isModified());
        assertEquals(file.getAbsolutePath(), com.leo.cse.frontend.Config.get(com.leo.cse.frontend.Config.KEY_LAST_SAVE_DATA, ""));

        controller.getData().setField(ProfileFields.FIELD_KAGE_MODERN_SPEED, Profile.NO_INDEX, false);
        controller.getData().setField(ProfileFields.FIELD_MUSIC_VOLUME, Profile.NO_INDEX, 4);
        controller.markModified();
        assertTrue(controller.isModified());

        assertTrue(controller.save(null));
        assertFalse(controller.isModified());

        final File backup = new File(file.getAbsolutePath() + ".bkp");
        assertTrue(backup.isFile());
        assertArrayEquals(original, Files.readAllBytes(backup.toPath()));

        assertEquals(ProfileFormat.KAGE_GLOBAL, ProfileFactory.detectFormat(file));
        final CborValue saved = CborCodec.decode(Files.readAllBytes(file.toPath()));
        assertFalse(saved.get("options").get("modern_speed").asBoolean());
        assertEquals(4, saved.get("options").get("music_volume").asInt());
        assertEquals("untouched", saved.get("options").get("future_option").asText());
    }
}
