package com.leo.cse.backend.profile.model;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborException;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.ProfileFields;
import com.leo.cse.backend.profile.ProfileFormat;
import com.leo.cse.backend.profile.exceptions.ProfileFieldException;
import com.leo.cse.backend.profile.fields.CborField;
import com.leo.cse.backend.profile.fields.ProfileField;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cave Story+ 2026 global Save.dat: options and account-wide unlock lists.
 */
public class KageGlobalSaveData extends Profile {
    private static final String K_OPTIONS = "options";
    private static final String K_COSTUME_UNLOCKS = "CostumeUnlocks";
    private static final String K_ARMS_OBTAINED = "arms_ever_obtained";
    private static final String K_ITEMS_OBTAINED = "items_ever_obtained";

    private static final String O_BEAT_HELL = "beat_hell";
    private static final String O_FLAGS1 = "flags1";
    private static final String O_DEVELOPER_MODE = "developer_mode";
    private static final String O_SHADER = "framebuffer_shader";
    private static final String O_GRAPHICS = "graphics";
    private static final String O_LANGUAGE = "language";
    private static final String O_MODERN_SPEED = "modern_speed";
    private static final String O_MUSIC_BITS = "music_bits";
    private static final String O_MUSIC_MODE = "music_mode";
    private static final String O_MUSIC_VOLUME = "music_volume";
    private static final String O_RUMBLE = "rumble_enabled";
    private static final String O_SFX_VOLUME = "sfx_volume";
    private static final String O_SHARED_HEALTH_BAR = "shared_health_bar";
    private static final String O_UNLOCK_NOTIFICATIONS = "unlock_notifications";

    private final CborValue root;
    private final CborValue options;
    private final Map<String, ProfileField> fields = new HashMap<>();

    public KageGlobalSaveData(byte[] data) throws ProfileFieldException {
        super(data);
        try {
            root = CborCodec.decode(data);
        } catch (CborException e) {
            throw new ProfileFieldException("Invalid CBOR Save.dat: " + e.getMessage());
        }
        if (!root.isMap()) {
            throw new ProfileFieldException("Save.dat root is not a map");
        }
        final CborValue opts = root.get(K_OPTIONS);
        if (opts == null || !opts.isMap()) {
            throw new ProfileFieldException("Save.dat has no options map");
        }
        options = opts;
        registerFields();
    }

    @Override
    protected Map<String, ProfileField> getFields() {
        return fields;
    }

    @Override
    public ProfileFormat getFormat() {
        return ProfileFormat.KAGE_GLOBAL;
    }

    @Override
    public Kind getKind() {
        return Kind.GLOBAL_SETTINGS;
    }

    @Override
    public boolean hasSaveEventFlag() {
        return false;
    }

    @Override
    public int getWeaponCount() {
        return 0;
    }

    @Override
    public int getItemCount() {
        return 0;
    }

    @Override
    public int getWarpCount() {
        return 0;
    }

    @Override
    public int getEquipmentCount() {
        return 0;
    }

    @Override
    public int getFlagCount() {
        return 0;
    }

    @Override
    public int getMapFlagCount() {
        return 0;
    }

    @Override
    public byte[] serialize() {
        final byte[] encoded = CborCodec.encode(root);
        try {
            CborCodec.decode(encoded);
        } catch (CborException e) {
            throw new IllegalStateException("Refusing to write invalid CBOR", e);
        }
        return encoded;
    }

    private static int intValue(CborValue map, String key) {
        final CborValue value = map.get(key);
        return value != null && value.isInteger() ? value.asInt() : 0;
    }

    private static String textValue(CborValue map, String key) {
        final CborValue value = map.get(key);
        return value != null && value.isText() ? value.asText() : "";
    }

    private static boolean booleanValue(CborValue map, String key) {
        final CborValue value = map.get(key);
        if (value == null) {
            return false;
        }
        if (value.isBoolean()) {
            return value.asBoolean();
        }
        return value.isInteger() && value.asLong() != 0;
    }

    /**
     * "flags1" is a byte of flags. Bit 0 is inverted: it is set when
     * Seasonal Art is disabled (the game reads the option as NOT bit 0).
     * Other bits are preserved when the option is toggled.
     */
    private static final int FLAGS1_SEASONAL_ART_DISABLED = 1;

    private static int flags1Raw(CborValue options) {
        final CborValue value = options.get(O_FLAGS1);
        if (value == null) {
            return 0;
        }
        if (value.isInteger()) {
            return value.asInt();
        }
        // The game's CBOR-to-byte conversion accepts booleans as 0/1 too.
        if (value.isBoolean()) {
            return value.asBoolean() ? 1 : 0;
        }
        return 0;
    }

    private static boolean flags1Value(CborValue options) {
        return (flags1Raw(options) & FLAGS1_SEASONAL_ART_DISABLED) == 0;
    }

    private static int flags1WithSeasonalArt(CborValue options, boolean enabled) {
        final int flags = flags1Raw(options);
        return enabled
                ? (flags & ~FLAGS1_SEASONAL_ART_DISABLED)
                : (flags | FLAGS1_SEASONAL_ART_DISABLED);
    }

    private void registerFields() throws ProfileFieldException {
        // Options shared with the Cave Story+ (2011) page.
        addField(ProfileFields.FIELD_MUSIC_VOLUME, new CborField(Integer.class,
                (i) -> intValue(options, O_MUSIC_VOLUME),
                (i, v) -> options.put(O_MUSIC_VOLUME, CborValue.integer((Integer) v))));
        addField(ProfileFields.FIELD_SOUND_VOLUME, new CborField(Integer.class,
                (i) -> intValue(options, O_SFX_VOLUME),
                (i, v) -> options.put(O_SFX_VOLUME, CborValue.integer((Integer) v))));
        addField(ProfileFields.FIELD_LANGUAGE, new CborField(Integer.class,
                (i) -> intValue(options, O_LANGUAGE),
                (i, v) -> options.put(O_LANGUAGE, CborValue.integer((Integer) v))));
        addField(ProfileFields.FIELD_BEAT_HELL, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_BEAT_HELL),
                (i, v) -> options.put(O_BEAT_HELL, CborValue.bool((Boolean) v))));

        // Options that exist only in the 2026 format.
        addField(ProfileFields.FIELD_KAGE_MODERN_SPEED, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_MODERN_SPEED),
                (i, v) -> options.put(O_MODERN_SPEED, CborValue.bool((Boolean) v))));
        addField(ProfileFields.FIELD_KAGE_SHARED_HEALTH_BAR, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_SHARED_HEALTH_BAR),
                (i, v) -> options.put(O_SHARED_HEALTH_BAR, CborValue.bool((Boolean) v))));
        addField(ProfileFields.FIELD_KAGE_RUMBLE_ENABLED, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_RUMBLE),
                (i, v) -> options.put(O_RUMBLE, CborValue.bool((Boolean) v))));
        addField(ProfileFields.FIELD_KAGE_UNLOCK_NOTIFICATIONS, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_UNLOCK_NOTIFICATIONS),
                (i, v) -> options.put(O_UNLOCK_NOTIFICATIONS, CborValue.bool((Boolean) v))));
        addField(ProfileFields.FIELD_KAGE_DEVELOPER_MODE, new CborField(Boolean.class,
                (i) -> booleanValue(options, O_DEVELOPER_MODE),
                (i, v) -> options.put(O_DEVELOPER_MODE, CborValue.bool((Boolean) v))));

        addField(ProfileFields.FIELD_KAGE_MUSIC_MODE, new CborField(String.class,
                (i) -> textValue(options, O_MUSIC_MODE),
                (i, v) -> options.put(O_MUSIC_MODE, CborValue.text((String) v))));
        addField(ProfileFields.FIELD_KAGE_FRAMEBUFFER_SHADER, new CborField(String.class,
                (i) -> textValue(options, O_SHADER),
                (i, v) -> options.put(O_SHADER, CborValue.text((String) v))));
        addField(ProfileFields.FIELD_KAGE_GRAPHICS, new CborField(String.class,
                (i) -> textValue(options, O_GRAPHICS),
                (i, v) -> options.put(O_GRAPHICS, CborValue.text((String) v))));
        addField(ProfileFields.FIELD_KAGE_SEASONAL_ART, new CborField(Boolean.class,
                (i) -> flags1Value(options),
                (i, v) -> options.put(O_FLAGS1, CborValue.integer(
                        flags1WithSeasonalArt(options, (Boolean) v)))));

        registerBooleanArray(ProfileFields.FIELD_KAGE_COSTUME_UNLOCKS, root, K_COSTUME_UNLOCKS);
        registerBooleanArray(ProfileFields.FIELD_KAGE_ARMS_OBTAINED, root, K_ARMS_OBTAINED);
        registerBooleanArray(ProfileFields.FIELD_KAGE_ITEMS_OBTAINED, root, K_ITEMS_OBTAINED);
        registerBooleanArray(ProfileFields.FIELD_KAGE_MUSIC_BITS, options, O_MUSIC_BITS);
    }

    private void registerBooleanArray(String fieldName, CborValue owner, String key) throws ProfileFieldException {
        final CborValue array = owner.get(key);
        if (array == null) {
            return;
        }
        if (!array.isArray()) {
            throw new ProfileFieldException("Save.dat key '" + key + "' is not an array");
        }
        final List<CborValue> values = array.getArray();
        for (CborValue value : values) {
            if (!value.isBoolean()) {
                throw new ProfileFieldException("Save.dat key '" + key + "' contains a non-boolean");
            }
        }
        addField(fieldName, new CborField(Boolean.class, values.size(),
                (i) -> values.get(i).asBoolean(),
                (i, v) -> values.set(i, CborValue.bool((Boolean) v))));
    }
}
