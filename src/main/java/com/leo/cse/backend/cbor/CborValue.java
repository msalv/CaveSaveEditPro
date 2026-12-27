package com.leo.cse.backend.cbor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Minimal CBOR value tree. Maps keep insertion order and text keys, arrays keep
 * their elements. Values that the application does not understand are still
 * represented and re-encoded as-is.
 */
public final class CborValue {
    public enum Type {
        INTEGER,
        BYTES,
        TEXT,
        ARRAY,
        MAP,
        BOOLEAN,
        NULL,
        FLOAT,
        SIMPLE,
        TAG
    }

    private final Type type;
    private long integer;
    private byte[] bytes;
    private String text;
    private List<CborValue> array;
    private Map<String, CborValue> map;
    private boolean bool;
    private double floating;
    private int simple;
    private long tag;
    private CborValue tagged;

    private CborValue(Type type) {
        this.type = type;
    }

    public static CborValue integer(long value) {
        final CborValue v = new CborValue(Type.INTEGER);
        v.integer = value;
        return v;
    }

    public static CborValue bytes(byte[] value) {
        final CborValue v = new CborValue(Type.BYTES);
        v.bytes = value.clone();
        return v;
    }

    public static CborValue text(String value) {
        final CborValue v = new CborValue(Type.TEXT);
        v.text = value;
        return v;
    }

    public static CborValue array() {
        final CborValue v = new CborValue(Type.ARRAY);
        v.array = new ArrayList<>();
        return v;
    }

    public static CborValue map() {
        final CborValue v = new CborValue(Type.MAP);
        v.map = new LinkedHashMap<>();
        return v;
    }

    public static CborValue bool(boolean value) {
        final CborValue v = new CborValue(Type.BOOLEAN);
        v.bool = value;
        return v;
    }

    public static CborValue nul() {
        return new CborValue(Type.NULL);
    }

    public static CborValue floating(double value) {
        final CborValue v = new CborValue(Type.FLOAT);
        v.floating = value;
        return v;
    }

    public static CborValue simple(int value) {
        final CborValue v = new CborValue(Type.SIMPLE);
        v.simple = value;
        return v;
    }

    public static CborValue tagged(long tag, CborValue value) {
        final CborValue v = new CborValue(Type.TAG);
        v.tag = tag;
        v.tagged = value;
        return v;
    }

    public Type getType() {
        return type;
    }

    public boolean isInteger() {
        return type == Type.INTEGER;
    }

    public boolean isArray() {
        return type == Type.ARRAY;
    }

    public boolean isMap() {
        return type == Type.MAP;
    }

    public boolean isText() {
        return type == Type.TEXT;
    }

    public boolean isBoolean() {
        return type == Type.BOOLEAN;
    }

    public long asLong() {
        if (type != Type.INTEGER) {
            throw new IllegalStateException("CBOR value is " + type + ", not an integer");
        }
        return integer;
    }

    public int asInt() {
        final long value = asLong();
        if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalStateException("CBOR integer does not fit into int: " + value);
        }
        return (int) value;
    }

    public boolean asBoolean() {
        if (type != Type.BOOLEAN) {
            throw new IllegalStateException("CBOR value is " + type + ", not a boolean");
        }
        return bool;
    }

    public String asText() {
        if (type != Type.TEXT) {
            throw new IllegalStateException("CBOR value is " + type + ", not text");
        }
        return text;
    }

    public byte[] asBytes() {
        if (type != Type.BYTES) {
            throw new IllegalStateException("CBOR value is " + type + ", not bytes");
        }
        return bytes.clone();
    }

    public double asDouble() {
        if (type != Type.FLOAT) {
            throw new IllegalStateException("CBOR value is " + type + ", not a float");
        }
        return floating;
    }

    public int getSimple() {
        return simple;
    }

    public long getTag() {
        return tag;
    }

    public CborValue getTagged() {
        return tagged;
    }

    public List<CborValue> getArray() {
        if (type != Type.ARRAY) {
            throw new IllegalStateException("CBOR value is " + type + ", not an array");
        }
        return array;
    }

    public Map<String, CborValue> getMap() {
        if (type != Type.MAP) {
            throw new IllegalStateException("CBOR value is " + type + ", not a map");
        }
        return Collections.unmodifiableMap(map);
    }

    public CborValue get(String key) {
        if (type != Type.MAP) {
            return null;
        }
        return map.get(key);
    }

    public boolean has(String key) {
        return type == Type.MAP && map.containsKey(key);
    }

    public CborValue put(String key, CborValue value) {
        if (type != Type.MAP) {
            throw new IllegalStateException("CBOR value is not a map");
        }
        return map.put(key, value);
    }

    public int size() {
        if (type == Type.ARRAY) {
            return array.size();
        }
        if (type == Type.MAP) {
            return map.size();
        }
        throw new IllegalStateException("CBOR value has no size: " + type);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CborValue)) return false;
        final CborValue other = (CborValue) o;
        if (type != other.type) return false;
        switch (type) {
            case INTEGER:
                return integer == other.integer;
            case BYTES:
                return java.util.Arrays.equals(bytes, other.bytes);
            case TEXT:
                return text.equals(other.text);
            case ARRAY:
                return array.equals(other.array);
            case MAP:
                return map.equals(other.map);
            case BOOLEAN:
                return bool == other.bool;
            case NULL:
                return true;
            case FLOAT:
                return Double.compare(floating, other.floating) == 0;
            case SIMPLE:
                return simple == other.simple;
            case TAG:
                return tag == other.tag && tagged.equals(other.tagged);
            default:
                return false;
        }
    }

    @Override
    public int hashCode() {
        int result = type.hashCode();
        switch (type) {
            case INTEGER:
                result = 31 * result + (int) (integer ^ (integer >>> 32));
                break;
            case BYTES:
                result = 31 * result + java.util.Arrays.hashCode(bytes);
                break;
            case TEXT:
                result = 31 * result + text.hashCode();
                break;
            case ARRAY:
                result = 31 * result + array.hashCode();
                break;
            case MAP:
                result = 31 * result + map.hashCode();
                break;
            case BOOLEAN:
                result = 31 * result + (bool ? 1 : 0);
                break;
            case FLOAT:
                result = 31 * result + Double.valueOf(floating).hashCode();
                break;
            case SIMPLE:
                result = 31 * result + simple;
                break;
            case TAG:
                result = 31 * result + (int) (tag ^ (tag >>> 32));
                result = 31 * result + tagged.hashCode();
                break;
            default:
                break;
        }
        return result;
    }

    @Override
    public String toString() {
        switch (type) {
            case INTEGER: return Long.toString(integer);
            case BYTES: return "bytes[" + bytes.length + "]";
            case TEXT: return '"' + text + '"';
            case ARRAY: return array.toString();
            case MAP: return map.toString();
            case BOOLEAN: return Boolean.toString(bool);
            case NULL: return "null";
            case FLOAT: return Double.toString(floating);
            case SIMPLE: return "simple(" + simple + ")";
            case TAG: return "tag(" + tag + ", " + tagged + ")";
            default: return type.name();
        }
    }
}
