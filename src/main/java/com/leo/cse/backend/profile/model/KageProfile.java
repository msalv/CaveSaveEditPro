package com.leo.cse.backend.profile.model;

import com.leo.cse.backend.cbor.CborCodec;
import com.leo.cse.backend.cbor.CborException;
import com.leo.cse.backend.cbor.CborValue;
import com.leo.cse.backend.profile.ProfileFields;
import com.leo.cse.backend.profile.ProfileFormat;
import com.leo.cse.backend.profile.exceptions.ProfileFieldException;
import com.leo.cse.backend.profile.fields.CborField;
import com.leo.cse.backend.profile.fields.ProfileField;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cave Story+ 2026 (KAGE) story-mode save stored as a CBOR map.
 *
 * <p>The model mutates only known leaves of the original tree. Everything else
 * (unknown keys, unknown sub-keys, alternate structures) is written back
 * unchanged.</p>
 */
public class KageProfile extends Profile {
    private static final int COORD_SCALE = 256;

    private static final String K_STAGE = "stage";
    private static final String K_MUSIC = "music";
    private static final String K_X = "x";
    private static final String K_Y = "y";
    private static final String K_DIRECT = "direct";
    private static final String K_FLAGS = "flags";
    private static final String K_ITEMS = "items";
    private static final String K_ARMS = "arms";
    private static final String K_ARMS_LVL = "arms_lvl";
    private static final String K_LIFE = "life";
    private static final String K_MAX_LIFE = "max_life";
    private static final String K_PERMIT_MAPPING = "permit_mapping";
    private static final String K_PERMIT_STAGE = "permitstage";
    private static final String K_EQUIP = "equip";
    private static final String K_SELECT_ARMS = "select_arms";
    private static final String K_STAR = "star";
    private static final String K_DIFFICULTY = "difficulty";
    private static final String K_COUNTER = "counter";
    private static final String K_WII_TIME = "wii_time";

    private static final String[] REQUIRED_KEYS = {
            K_STAGE, K_MUSIC, K_X, K_Y, K_DIRECT, K_FLAGS, K_ITEMS, K_ARMS,
            K_ARMS_LVL, K_LIFE, K_MAX_LIFE, K_PERMIT_MAPPING, K_PERMIT_STAGE,
            K_EQUIP, K_SELECT_ARMS, K_STAR, K_DIFFICULTY, K_COUNTER, K_WII_TIME
    };

    private final CborValue root;
    private final Map<String, ProfileField> fields = new HashMap<>();

    public KageProfile(byte[] data) throws ProfileFieldException {
        super(data);
        try {
            root = CborCodec.decode(data);
        } catch (CborException e) {
            throw new ProfileFieldException("Invalid CBOR save: " + e.getMessage());
        }
        validate();
        registerFields();
    }

    private void validate() throws ProfileFieldException {
        if (!root.isMap()) {
            throw new ProfileFieldException("CBOR save root is not a map");
        }
        final CborValue code = root.get("code");
        if (code == null || !code.isArray() || code.size() != DEFAULT_HEADER.length()) {
            throw new ProfileFieldException("Not a Cave Story save: invalid 'code'");
        }
        final byte[] expected = DEFAULT_HEADER.getBytes(StandardCharsets.US_ASCII);
        for (int i = 0; i < expected.length; i++) {
            final CborValue item = code.getArray().get(i);
            if (!item.isInteger() || item.asLong() != (expected[i] & 0xFF)) {
                throw new ProfileFieldException("Not a Cave Story save: invalid 'code'");
            }
        }
        for (String key : REQUIRED_KEYS) {
            if (!root.has(key)) {
                throw new ProfileFieldException("CBOR save is missing '" + key + "'");
            }
        }

        requireInteger(K_STAGE);
        requireInteger(K_MUSIC);
        requireInteger(K_X);
        requireInteger(K_Y);
        requireInteger(K_DIRECT);
        requireInteger(K_EQUIP);
        requireInteger(K_SELECT_ARMS);
        requireInteger(K_STAR);
        requireInteger(K_COUNTER);
        requireInteger(K_WII_TIME);
        if (!root.get(K_DIFFICULTY).isText()) {
            throw new ProfileFieldException("CBOR save key 'difficulty' is not text");
        }

        validateBooleanArray(K_FLAGS);
        validateBooleanArray(K_PERMIT_MAPPING);
        validateIntArray(K_LIFE, 1);
        validateIntArray(K_MAX_LIFE, 1);

        final CborValue arms = requireArray(K_ARMS);
        for (int i = 0; i < arms.size(); i++) {
            requireMapInts(arms.getArray().get(i), K_ARMS, "code", "max_num");
        }

        final CborValue armsLvl = requireArray(K_ARMS_LVL);
        if (armsLvl.size() < 1) {
            throw new ProfileFieldException("CBOR save key 'arms_lvl' has an invalid layout");
        }
        for (int set = 0; set < armsLvl.size(); set++) {
            final CborValue row = armsLvl.getArray().get(set);
            if (!row.isArray() || row.size() < arms.size()) {
                throw new ProfileFieldException("CBOR save key 'arms_lvl' has an invalid layout");
            }
            for (int i = 0; i < row.size(); i++) {
                requireMapInts(row.getArray().get(i), K_ARMS_LVL, "exp", "level", "num");
            }
        }

        final CborValue items = requireArray(K_ITEMS);
        for (int i = 0; i < items.size(); i++) {
            requireMapInts(items.getArray().get(i), K_ITEMS, "code", "count");
        }

        final CborValue warps = requireArray(K_PERMIT_STAGE);
        for (int i = 0; i < warps.size(); i++) {
            requireMapInts(warps.getArray().get(i), K_PERMIT_STAGE, "index", "event");
        }
    }

    private void requireInteger(String key) throws ProfileFieldException {
        if (!root.get(key).isInteger()) {
            throw new ProfileFieldException("CBOR save key '" + key + "' is not an integer");
        }
    }

    private CborValue requireArray(String key) throws ProfileFieldException {
        final CborValue value = root.get(key);
        if (!value.isArray()) {
            throw new ProfileFieldException("CBOR save key '" + key + "' is not an array");
        }
        return value;
    }

    private void validateBooleanArray(String key) throws ProfileFieldException {
        final CborValue array = requireArray(key);
        for (int i = 0; i < array.size(); i++) {
            if (!array.getArray().get(i).isBoolean()) {
                throw new ProfileFieldException("CBOR save key '" + key + "' contains a non-boolean");
            }
        }
    }

    private void validateIntArray(String key, int minLength) throws ProfileFieldException {
        final CborValue array = requireArray(key);
        if (array.size() < minLength) {
            throw new ProfileFieldException("CBOR save key '" + key + "' is too short");
        }
        for (int i = 0; i < array.size(); i++) {
            if (!array.getArray().get(i).isInteger()) {
                throw new ProfileFieldException("CBOR save key '" + key + "' contains a non-integer");
            }
        }
    }

    private static void requireMapInts(CborValue entry, String arrayKey, String... keys) throws ProfileFieldException {
        if (entry == null || !entry.isMap()) {
            throw new ProfileFieldException("CBOR save key '" + arrayKey + "' contains a non-map entry");
        }
        for (String key : keys) {
            final CborValue value = entry.get(key);
            if (value == null || !value.isInteger()) {
                throw new ProfileFieldException(
                        "CBOR save key '" + arrayKey + "' has an entry without integer '" + key + "'");
            }
        }
    }

    @Override
    protected Map<String, ProfileField> getFields() {
        return fields;
    }

    @Override
    public ProfileFormat getFormat() {
        return ProfileFormat.KAGE_SAVE;
    }

    @Override
    public boolean hasSaveEventFlag() {
        return false;
    }

    @Override
    public int getWeaponCount() {
        return Math.min(root.get(K_ARMS).size(), armsLevels(0).size());
    }

    @Override
    public int getItemCount() {
        return root.get(K_ITEMS).size();
    }

    @Override
    public int getWarpCount() {
        return root.get(K_PERMIT_STAGE).size();
    }

    @Override
    public int getFlagCount() {
        return root.get(K_FLAGS).size();
    }

    @Override
    public int getMapFlagCount() {
        return root.get(K_PERMIT_MAPPING).size();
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

    // --- tree helpers ---

    private long longValue(String key) {
        final CborValue value = root.get(key);
        return value != null && value.isInteger() ? value.asLong() : 0L;
    }

    private int intValue(String key) {
        return clampToInt(longValue(key));
    }

    private void setIntValue(String key, long value) {
        root.put(key, CborValue.integer(value));
    }

    private static long longValue(CborValue value) {
        return value != null && value.isInteger() ? value.asLong() : 0L;
    }

    private static long longValue(CborValue map, String key) {
        return longValue(map.get(key));
    }

    private static int intValue(CborValue map, String key) {
        return clampToInt(longValue(map, key));
    }

    private static void setIntValue(CborValue map, String key, long value) {
        map.put(key, CborValue.integer(value));
    }

    private static int clampToInt(long value) {
        if (value > Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        if (value < Integer.MIN_VALUE) {
            return Integer.MIN_VALUE;
        }
        return (int) value;
    }

    private static short clampToShort(long value) {
        if (value > Short.MAX_VALUE) {
            return Short.MAX_VALUE;
        }
        if (value < Short.MIN_VALUE) {
            return Short.MIN_VALUE;
        }
        return (short) value;
    }

    private CborValue armsLevels(int set) {
        return root.get(K_ARMS_LVL).getArray().get(set);
    }

    private static short shortCoord(int fixed) {
        final int pixels = fixed / COORD_SCALE;
        return clampToShort(pixels);
    }

    private static int toFixed(int pixels) {
        return pixels * COORD_SCALE;
    }

    private short getShortAt(String key, int index) {
        return clampToShort(longValue(root.get(key).getArray().get(index)));
    }

    private void setShortAt(String key, int index, short value) {
        root.get(key).getArray().set(index, CborValue.integer(value));
    }

    private static short toShort(int value) {
        return clampToShort(value);
    }

    private static short difficultyToShort(String value) {
        if ("easy".equalsIgnoreCase(value)) {
            return 2;
        }
        if ("hard".equalsIgnoreCase(value)) {
            return 4;
        }
        return 0;
    }

    private static String difficultyFromShort(short value) {
        switch (value % 6) {
            case 2:
            case 3:
                return "easy";
            case 4:
            case 5:
                return "hard";
            default:
                return "normal";
        }
    }

    private void registerFields() throws ProfileFieldException {
        addField(ProfileFields.FIELD_MAP_AND_POSITION, new CborField(Integer[].class,
                (i) -> new Integer[]{intValue(K_STAGE), (int) shortCoord(intValue(K_X)), (int) shortCoord(intValue(K_Y))},
                (i, v) -> {
                    final Integer[] values = (Integer[]) v;
                    setIntValue(K_STAGE, values[0]);
                    setIntValue(K_X, toFixed(values[1]));
                    setIntValue(K_Y, toFixed(values[2]));
                }));
        addField(ProfileFields.FIELD_MAP, new CborField(Integer.class,
                (i) -> intValue(K_STAGE),
                (i, v) -> setIntValue(K_STAGE, (Integer) v)));
        addField(ProfileFields.FIELD_SONG, new CborField(Integer.class,
                (i) -> intValue(K_MUSIC),
                (i, v) -> setIntValue(K_MUSIC, (Integer) v)));
        addField(ProfileFields.FIELD_X_POSITION, new CborField(Short.class,
                (i) -> shortCoord(intValue(K_X)),
                (i, v) -> setIntValue(K_X, toFixed((Short) v))));
        addField(ProfileFields.FIELD_Y_POSITION, new CborField(Short.class,
                (i) -> shortCoord(intValue(K_Y)),
                (i, v) -> setIntValue(K_Y, toFixed((Short) v))));
        addField(ProfileFields.FIELD_POSITION, new CborField(Short[].class,
                (i) -> new Short[]{shortCoord(intValue(K_X)), shortCoord(intValue(K_Y))},
                (i, v) -> {
                    final Short[] values = (Short[]) v;
                    setIntValue(K_X, toFixed(values[0]));
                    setIntValue(K_Y, toFixed(values[1]));
                }));
        addField(ProfileFields.FIELD_DIRECTION, new CborField(Integer.class,
                (i) -> intValue(K_DIRECT),
                (i, v) -> setIntValue(K_DIRECT, (Integer) v)));

        addField(ProfileFields.FIELD_MAXIMUM_HEALTH, new CborField(Short.class,
                (i) -> getShortAt(K_MAX_LIFE, 0),
                (i, v) -> setShortAt(K_MAX_LIFE, 0, (Short) v)));
        addField(ProfileFields.FIELD_CURRENT_HEALTH, new CborField(Short.class,
                (i) -> getShortAt(K_LIFE, 0),
                (i, v) -> setShortAt(K_LIFE, 0, (Short) v)));
        addField(ProfileFields.FIELD_STAR_COUNT, new CborField(Short.class,
                (i) -> clampToShort(longValue(K_STAR)),
                (i, v) -> setIntValue(K_STAR, (Short) v)));
        addField(ProfileFields.FIELD_CURRENT_WEAPON, new CborField(Integer.class,
                (i) -> intValue(K_SELECT_ARMS),
                (i, v) -> setIntValue(K_SELECT_ARMS, (Integer) v)));
        addField(ProfileFields.FIELD_TIME_PLAYED, new CborField(Integer.class,
                (i) -> clampToInt(longValue(K_COUNTER)),
                (i, v) -> setIntValue(K_COUNTER, (Integer) v)));
        addField(ProfileFields.FIELD_MODIFY_DATE, new CborField(Long.class,
                (i) -> longValue(K_WII_TIME),
                (i, v) -> setIntValue(K_WII_TIME, (Long) v)));
        addField(ProfileFields.FIELD_DIFFICULTY, new CborField(Short.class,
                (i) -> difficultyToShort(root.get(K_DIFFICULTY).asText()),
                (i, v) -> root.put(K_DIFFICULTY, CborValue.text(difficultyFromShort((Short) v)))));

        addField(ProfileFields.FIELD_EQUIPS, new CborField(Boolean.class, 16,
                (i) -> (intValue(K_EQUIP) & (1 << i)) != 0,
                (i, v) -> {
                    int mask = intValue(K_EQUIP);
                    if ((Boolean) v) {
                        mask |= (1 << i);
                    } else {
                        mask &= ~(1 << i);
                    }
                    setIntValue(K_EQUIP, mask);
                }));

        final int weapons = getWeaponCount();
        addField(ProfileFields.FIELD_WEAPON_IDS, new CborField(Integer.class, weapons,
                (i) -> intValue(root.get(K_ARMS).getArray().get(i), "code"),
                (i, v) -> setIntValue(root.get(K_ARMS).getArray().get(i), "code", (Integer) v)));
        addField(ProfileFields.FIELD_WEAPON_LEVELS, new CborField(Integer.class, weapons,
                (i) -> intValue(armsLevels(0).getArray().get(i), "level"),
                (i, v) -> setIntValue(armsLevels(0).getArray().get(i), "level", (Integer) v)));
        addField(ProfileFields.FIELD_WEAPON_EXP, new CborField(Integer.class, weapons,
                (i) -> intValue(armsLevels(0).getArray().get(i), "exp"),
                (i, v) -> setIntValue(armsLevels(0).getArray().get(i), "exp", (Integer) v)));
        addField(ProfileFields.FIELD_WEAPON_MAXIMUM_AMMO, new CborField(Integer.class, weapons,
                (i) -> intValue(root.get(K_ARMS).getArray().get(i), "max_num"),
                (i, v) -> setIntValue(root.get(K_ARMS).getArray().get(i), "max_num", (Integer) v)));
        addField(ProfileFields.FIELD_WEAPON_CURRENT_AMMO, new CborField(Integer.class, weapons,
                (i) -> intValue(armsLevels(0).getArray().get(i), "num"),
                (i, v) -> setIntValue(armsLevels(0).getArray().get(i), "num", (Integer) v)));

        final int items = getItemCount();
        addField(ProfileFields.FIELD_ITEMS, new CborField(Integer.class, items,
                (i) -> intValue(root.get(K_ITEMS).getArray().get(i), "code"),
                (i, v) -> setIntValue(root.get(K_ITEMS).getArray().get(i), "code", (Integer) v)));

        final int warps = getWarpCount();
        addField(ProfileFields.FIELD_WARP_IDS, new CborField(Integer.class, warps,
                (i) -> intValue(root.get(K_PERMIT_STAGE).getArray().get(i), "index"),
                (i, v) -> setIntValue(root.get(K_PERMIT_STAGE).getArray().get(i), "index", (Integer) v)));
        addField(ProfileFields.FIELD_WARP_LOCATIONS, new CborField(Integer.class, warps,
                (i) -> intValue(root.get(K_PERMIT_STAGE).getArray().get(i), "event"),
                (i, v) -> setIntValue(root.get(K_PERMIT_STAGE).getArray().get(i), "event", (Integer) v)));

        registerBooleanArray(ProfileFields.FIELD_MAP_FLAGS, K_PERMIT_MAPPING);
        registerBooleanArray(ProfileFields.FIELD_FLAGS, K_FLAGS);
    }

    private void registerBooleanArray(String fieldName, String key) throws ProfileFieldException {
        final List<CborValue> values = root.get(key).getArray();
        addField(fieldName, new CborField(Boolean.class, values.size(),
                (i) -> values.get(i).asBoolean(),
                (i, v) -> values.set(i, CborValue.bool((Boolean) v))));
    }
}
