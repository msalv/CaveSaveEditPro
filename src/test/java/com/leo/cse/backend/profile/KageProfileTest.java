package com.leo.cse.backend.profile;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.model.KageGlobalSaveData;
import com.leo.cse.backend.profile.model.KageProfile;
import com.leo.cse.backend.profile.model.Profile;
import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class KageProfileTest {
    public static CborValue intArray(int length, int value) {
        final CborValue array = CborValue.array();
        for (int i = 0; i < length; i++) {
            array.getArray().add(CborValue.integer(value));
        }
        return array;
    }

    public static CborValue boolArray(int length) {
        final CborValue array = CborValue.array();
        for (int i = 0; i < length; i++) {
            array.getArray().add(CborValue.bool(i == 0));
        }
        return array;
    }

    public static CborValue mapOf(Object... pairs) {
        final CborValue map = CborValue.map();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], (CborValue) pairs[i + 1]);
        }
        return map;
    }

    public static CborValue validSaveRoot() {
        final CborValue root = CborValue.map();
        root.put("a", CborValue.integer(0));
        final CborValue code = CborValue.array();
        for (byte b : "Do041220".getBytes(StandardCharsets.US_ASCII)) {
            code.getArray().add(CborValue.integer(b & 0xFF));
        }
        root.put("code", code);
        root.put("stage", CborValue.integer(13));
        root.put("music", CborValue.integer(8));
        root.put("x", CborValue.integer(88576));
        root.put("y", CborValue.integer(73728));
        root.put("direct", CborValue.integer(0));

        final CborValue flags = CborValue.array();
        for (int i = 0; i < 10000; i++) {
            flags.getArray().add(CborValue.bool(i == 0 || i == 9999));
        }
        root.put("flags", flags);

        final CborValue items = CborValue.array();
        for (int i = 0; i < 32; i++) {
            items.getArray().add(mapOf("code", CborValue.integer(0), "count", CborValue.integer(i == 2 ? 5 : 0)));
        }
        root.put("items", items);

        final CborValue arms = CborValue.array();
        for (int i = 0; i < 8; i++) {
            arms.getArray().add(mapOf("code", CborValue.integer(i == 0 ? 2 : 0), "max_num", CborValue.integer(i == 0 ? 40 : 0)));
        }
        root.put("arms", arms);

        final CborValue armsLvl = CborValue.array();
        final CborValue lvl0 = CborValue.array();
        final CborValue lvl1 = CborValue.array();
        for (int i = 0; i < 8; i++) {
            lvl0.getArray().add(mapOf("exp", CborValue.integer(5), "level", CborValue.integer(2), "num", CborValue.integer(7)));
            lvl1.getArray().add(mapOf("exp", CborValue.integer(0), "level", CborValue.integer(1), "num", CborValue.integer(0)));
        }
        armsLvl.getArray().add(lvl0);
        armsLvl.getArray().add(lvl1);
        root.put("arms_lvl", armsLvl);

        root.put("life", intArray(2, 6));
        root.put("max_life", intArray(2, 3));
        root.put("permit_mapping", boolArray(128));
        root.put("permitstage", CborValue.array());
        for (int i = 0; i < 8; i++) {
            root.get("permitstage").getArray().add(mapOf("event", CborValue.integer(i), "index", CborValue.integer(i * 10)));
        }
        root.put("equip", CborValue.integer(0));
        root.put("select_arms", CborValue.integer(0));
        root.put("star", CborValue.integer(1));
        root.put("difficulty", CborValue.text("normal"));
        root.put("counter", CborValue.integer(18881));
        root.put("wii_time", CborValue.integer(1798388783));
        root.put("future", mapOf("keep", CborValue.text("me"), "number", CborValue.integer(123)));
        return root;
    }

    public static CborValue validGlobalRoot() {
        final CborValue root = CborValue.map();
        root.put("CostumeUnlocks", boolArray(4));
        root.put("future_list", boolArray(3));
        final CborValue options = CborValue.map();
        options.put("beat_hell", CborValue.bool(true));
        options.put("developer_mode", CborValue.bool(false));
        options.put("flags1", CborValue.integer(0));
        options.put("framebuffer_shader", CborValue.text("Stretch"));
        options.put("graphics", CborValue.text(""));
        options.put("language", CborValue.integer(0));
        options.put("modern_speed", CborValue.bool(true));
        options.put("music_bits", boolArray(8));
        options.put("music_mode", CborValue.text("Remastered"));
        options.put("music_volume", CborValue.integer(8));
        options.put("rumble_enabled", CborValue.bool(true));
        options.put("sfx_volume", CborValue.integer(10));
        options.put("shared_health_bar", CborValue.bool(false));
        options.put("unlock_notifications", CborValue.bool(true));
        options.put("future_option", CborValue.text("untouched"));
        root.put("options", options);
        return root;
    }

    @Test
    public void editsOnlyKnownLeaves() throws Exception {
        final byte[] original = CborCodec.encode(validSaveRoot());
        final KageProfile profile = new KageProfile(original);

        assertEquals(10000, profile.getFlagCount());
        assertEquals(32, profile.getItemCount());
        assertEquals(8, profile.getWeaponCount());
        assertEquals(8, profile.getWarpCount());
        assertEquals(13, profile.getField(ProfileFields.FIELD_MAP, Profile.NO_INDEX));
        assertEquals((short) 346, profile.getField(ProfileFields.FIELD_X_POSITION, Profile.NO_INDEX));
        assertEquals((short) 6, profile.getField(ProfileFields.FIELD_CURRENT_HEALTH, Profile.NO_INDEX));
        assertTrue((Boolean) profile.getField(ProfileFields.FIELD_FLAGS, 9999));
        assertFalse((Boolean) profile.getField(ProfileFields.FIELD_FLAGS, 5000));

        profile.setField(ProfileFields.FIELD_MAP, Profile.NO_INDEX, 20);
        profile.setField(ProfileFields.FIELD_X_POSITION, Profile.NO_INDEX, (short) 100);
        profile.setField(ProfileFields.FIELD_FLAGS, 5000, true);
        profile.setField(ProfileFields.FIELD_WEAPON_IDS, 1, 12);
        profile.setField(ProfileFields.FIELD_ITEMS, 3, 4);
        profile.setField(ProfileFields.FIELD_DIFFICULTY, Profile.NO_INDEX, (short) 4);

        final CborValue decoded = CborCodec.decode(profile.serialize());
        assertEquals(20, decoded.get("stage").asInt());
        assertEquals(100 * 256, decoded.get("x").asInt());
        assertTrue(decoded.get("flags").getArray().get(5000).asBoolean());
        assertEquals(12, decoded.get("arms").getArray().get(1).get("code").asInt());
        assertEquals(40, decoded.get("arms").getArray().get(0).get("max_num").asInt());
        assertEquals(4, decoded.get("items").getArray().get(3).get("code").asInt());
        assertEquals(5, decoded.get("items").getArray().get(2).get("count").asInt());
        assertEquals("hard", decoded.get("difficulty").asText());

        // The second arms_lvl row and unknown keys must not be touched.
        assertEquals(1, decoded.get("arms_lvl").getArray().get(1).getArray().get(0).get("level").asInt());
        assertEquals("me", decoded.get("future").get("keep").asText());
        assertEquals(123, decoded.get("future").get("number").asInt());
        assertEquals(0, decoded.get("a").asInt());

        // Editing an unrelated field must not change anything else.
        profile.setField(ProfileFields.FIELD_MAXIMUM_HEALTH, Profile.NO_INDEX, (short) 9);
        final CborValue after = CborCodec.decode(profile.serialize());
        assertEquals(9, after.get("max_life").getArray().get(0).asInt());
        assertEquals(3, after.get("max_life").getArray().get(1).asInt());
        assertEquals("me", after.get("future").get("keep").asText());
    }

    @Test
    public void editsGlobalSaveData() throws Exception {
        final KageGlobalSaveData data = new KageGlobalSaveData(CborCodec.encode(validGlobalRoot()));
        assertEquals(Profile.Kind.GLOBAL_SETTINGS, data.getKind());
        assertTrue((Boolean) data.getField(ProfileFields.FIELD_KAGE_MODERN_SPEED, Profile.NO_INDEX));
        assertEquals(8, data.getField(ProfileFields.FIELD_MUSIC_VOLUME, Profile.NO_INDEX));

        data.setField(ProfileFields.FIELD_KAGE_MODERN_SPEED, Profile.NO_INDEX, false);
        data.setField(ProfileFields.FIELD_MUSIC_VOLUME, Profile.NO_INDEX, 5);
        data.setField(ProfileFields.FIELD_KAGE_COSTUME_UNLOCKS, 2, true);
        // flags1 == 0 means Seasonal Art is enabled (bit 0 is inverted).
        assertTrue((Boolean) data.getField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX));
        data.setField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX, false);
        assertEquals(1, CborCodec.decode(data.serialize()).get("options").get("flags1").asInt());
        data.setField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX, true);
        data.setField(ProfileFields.FIELD_KAGE_FRAMEBUFFER_SHADER, Profile.NO_INDEX, "CRT-Curved");
        data.setField(ProfileFields.FIELD_KAGE_GRAPHICS, Profile.NO_INDEX, "Neo-Classic");
        data.setField(ProfileFields.FIELD_LANGUAGE, Profile.NO_INDEX, 1);
        data.setField(ProfileFields.FIELD_KAGE_MUSIC_MODE, Profile.NO_INDEX, "CaveStory+");

        final CborValue decoded = CborCodec.decode(data.serialize());
        final CborValue options = decoded.get("options");
        assertFalse(options.get("modern_speed").asBoolean());
        assertEquals(5, options.get("music_volume").asInt());
        assertEquals(0, options.get("flags1").asInt());
        assertEquals("CaveStory+", options.get("music_mode").asText());
        assertEquals("CRT-Curved", options.get("framebuffer_shader").asText());
        assertEquals("Neo-Classic", options.get("graphics").asText());
        assertTrue(options.get("language").isInteger());
        assertEquals(1, options.get("language").asInt());
        assertTrue(options.get("beat_hell").asBoolean());
        assertTrue(decoded.get("CostumeUnlocks").getArray().get(2).asBoolean());
        assertEquals("untouched", options.get("future_option").asText());
        assertEquals(3, decoded.get("future_list").size());
    }

    @Test
    public void seasonalArtUsesInvertedFlagsBitAndPreservesOtherFlags() throws Exception {
        final CborValue root = validGlobalRoot();
        root.get("options").put("flags1", CborValue.integer(0xA2));
        final KageGlobalSaveData data = new KageGlobalSaveData(CborCodec.encode(root));
        assertTrue((Boolean) data.getField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX));

        data.setField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX, false);
        CborValue decoded = CborCodec.decode(data.serialize());
        assertEquals(0xA3, decoded.get("options").get("flags1").asInt());
        assertFalse((Boolean) data.getField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX));

        data.setField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX, true);
        decoded = CborCodec.decode(data.serialize());
        assertEquals(0xA2, decoded.get("options").get("flags1").asInt());
        assertTrue((Boolean) data.getField(ProfileFields.FIELD_KAGE_SEASONAL_ART, Profile.NO_INDEX));
    }

    @Test
    public void beatHellIsPlainBooleanForBestEnding() throws Exception {
        final KageGlobalSaveData data = new KageGlobalSaveData(CborCodec.encode(validGlobalRoot()));
        assertTrue((Boolean) data.getField(ProfileFields.FIELD_BEAT_HELL, Profile.NO_INDEX));

        data.setField(ProfileFields.FIELD_BEAT_HELL, Profile.NO_INDEX, false);
        CborValue options = CborCodec.decode(data.serialize()).get("options");
        assertTrue(options.get("beat_hell").isBoolean());
        assertFalse(options.get("beat_hell").asBoolean());

        data.setField(ProfileFields.FIELD_BEAT_HELL, Profile.NO_INDEX, true);
        options = CborCodec.decode(data.serialize()).get("options");
        assertTrue(options.get("beat_hell").isBoolean());
        assertTrue(options.get("beat_hell").asBoolean());
    }

    @Test
    public void detectorRecognizesKageAndRejectsBinary() {
        assertEquals(ProfileFormat.KAGE_SAVE, ProfileFormatDetector.detect(CborCodec.encode(validSaveRoot())));
        assertEquals(ProfileFormat.KAGE_GLOBAL, ProfileFormatDetector.detect(CborCodec.encode(validGlobalRoot())));

        final byte[] binary = new byte[0x20FB0];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, binary, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, binary, 0x27C, 4);
        assertEquals(ProfileFormat.KAGE_BINARY, ProfileFormatDetector.detect(binary));

        final byte[] legacyPlus = new byte[0x20020];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, legacyPlus, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, legacyPlus, 0x218, 4);
        assertEquals(ProfileFormat.LEGACY_PLUS, ProfileFormatDetector.detect(legacyPlus));

        final byte[] legacyNormal = new byte[0x604];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, legacyNormal, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, legacyNormal, 0x218, 4);
        assertEquals(ProfileFormat.FREEWARE, ProfileFormatDetector.detect(legacyNormal));

        final byte[] shortKage = new byte[0x680];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, shortKage, 0, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, shortKage, 0x27C, 4);
        assertEquals(ProfileFormat.KAGE_BINARY_SLOT, ProfileFormatDetector.detect(shortKage));

        // Legacy Plus with slot 0 deleted (the whole first section is zero).
        final byte[] deletedSlotZero = new byte[0x20020];
        assertEquals(ProfileFormat.LEGACY_PLUS, ProfileFormatDetector.detect(deletedSlotZero));

        // Legacy Plus whose only remaining slot is not slot 0.
        final byte[] otherSlotOnly = new byte[0x20020];
        System.arraycopy("Do041220".getBytes(StandardCharsets.US_ASCII), 0, otherSlotOnly, 0x620, 8);
        System.arraycopy("FLAG".getBytes(StandardCharsets.US_ASCII), 0, otherSlotOnly, 0x620 + 0x218, 4);
        assertEquals(ProfileFormat.LEGACY_PLUS, ProfileFormatDetector.detect(otherSlotOnly));

        assertEquals(ProfileFormat.UNKNOWN, ProfileFormatDetector.detect(new byte[]{1, 2, 3}));
    }

    @Test
    public void invalidKageDataIsRejected() {
        final CborValue root = validSaveRoot();
        root.put("code", CborValue.text("wrong"));
        try {
            new KageProfile(CborCodec.encode(root));
            fail("Expected ProfileFieldException");
        } catch (Exception expected) {
            assertTrue(expected.getMessage().contains("code"));
        }
    }

    @Test
    public void rejectsMalformedArrayTypesAndLengths() throws Exception {
        final CborValue emptyLife = validSaveRoot();
        emptyLife.put("life", CborValue.array());
        try {
            new KageProfile(CborCodec.encode(emptyLife));
            fail("Expected ProfileFieldException");
        } catch (com.leo.cse.backend.profile.exceptions.ProfileFieldException expected) {
            assertTrue(expected.getMessage().contains("life"));
        }

        final CborValue badFlags = validSaveRoot();
        final CborValue flags = badFlags.get("flags");
        flags.getArray().set(5, CborValue.integer(1));
        try {
            new KageProfile(CborCodec.encode(badFlags));
            fail("Expected ProfileFieldException");
        } catch (com.leo.cse.backend.profile.exceptions.ProfileFieldException expected) {
            assertTrue(expected.getMessage().contains("flags"));
        }
    }

    @Test
    public void modifyDateUsesLongRange() throws Exception {
        final KageProfile profile = new KageProfile(CborCodec.encode(validSaveRoot()));
        profile.setField(ProfileFields.FIELD_MODIFY_DATE, Profile.NO_INDEX, 4102444800L);
        final CborValue decoded = CborCodec.decode(profile.serialize());
        assertEquals(4102444800L, decoded.get("wii_time").asLong());
        assertEquals(Long.valueOf(4102444800L), profile.getField(ProfileFields.FIELD_MODIFY_DATE, Profile.NO_INDEX));
    }
}
