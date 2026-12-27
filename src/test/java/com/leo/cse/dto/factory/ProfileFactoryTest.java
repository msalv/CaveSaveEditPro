package com.leo.cse.dto.factory;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.ProfileFields;
import com.leo.cse.backend.profile.ProfileFormat;
import com.leo.cse.backend.profile.UnsupportedProfileFormatException;
import com.leo.cse.backend.profile.model.Profile;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class ProfileFactoryTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void opensAndSavesKageCborSave() throws Exception {
        final CborValue root = com.leo.cse.backend.profile.KageProfileTest.validSaveRoot();
        final File file = tmp.newFile("Profile-StoryMode-2.dat");
        Files.write(file.toPath(), CborCodec.encode(root));

        assertEquals(ProfileFormat.KAGE_SAVE, ProfileFactory.detectFormat(file));
        Profile profile = ProfileFactory.fromFile(file);
        profile.setField(ProfileFields.FIELD_MAP, Profile.NO_INDEX, 20);
        Files.write(file.toPath(), profile.serialize());

        profile = ProfileFactory.fromFile(file);
        assertEquals(20, profile.getField(ProfileFields.FIELD_MAP, Profile.NO_INDEX));
        final CborValue decoded = CborCodec.decode(Files.readAllBytes(file.toPath()));
        assertEquals("me", decoded.get("future").get("keep").asText());
        assertEquals(123, decoded.get("future").get("number").asInt());
    }

    @Test
    public void opensSaveDataAndRejectsNewBinaryProfile() throws Exception {
        final File global = tmp.newFile("Save.dat");
        Files.write(global.toPath(), CborCodec.encode(com.leo.cse.backend.profile.KageProfileTest.validGlobalRoot()));
        assertEquals(ProfileFormat.KAGE_GLOBAL, ProfileFactory.detectFormat(global));
        assertTrue(ProfileFactory.fromFile(global).getKind() == Profile.Kind.GLOBAL_SETTINGS);

        final File binary = tmp.newFile("Profile.dat");
        final byte[] data = new byte[0x20FB0];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, data, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, data, 0x27C, 4);
        Files.write(binary.toPath(), data);
        try {
            ProfileFactory.fromFile(binary);
            fail("Expected UnsupportedProfileFormatException");
        } catch (UnsupportedProfileFormatException expected) {
            assertEquals(ProfileFormat.KAGE_BINARY, expected.getFormat());
        }
        try {
            ProfileFactory.detectFormat(binary);
            fail("Expected UnsupportedProfileFormatException");
        } catch (UnsupportedProfileFormatException expected) {
            assertEquals(ProfileFormat.KAGE_BINARY, expected.getFormat());
            assertTrue(expected.getMessage().contains("compatibility container"));
        }

        final File binarySlot = tmp.newFile("Profile-StoryMode-0.dat");
        final byte[] slotData = new byte[0x680];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, slotData, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, slotData, 0x27C, 4);
        Files.write(binarySlot.toPath(), slotData);
        try {
            ProfileFactory.fromFile(binarySlot);
            fail("Expected UnsupportedProfileFormatException");
        } catch (UnsupportedProfileFormatException expected) {
            assertEquals(ProfileFormat.KAGE_BINARY_SLOT, expected.getFormat());
            assertTrue(expected.getMessage().contains("binary slot"));
        }
    }
}
