package com.leo.cse.backend.cbor;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Small CBOR (RFC 8949) reader/writer used for the Cave Story+ 2026 save files.
 * Supports the complete data model needed by the game (integers, strings, byte
 * strings, arrays, maps, booleans, null, floats, simple values and tags).
 */
public final class CborCodec {
    private static final int MAX_NESTING_DEPTH = 64;
    private static final int MAX_NODES = 1_000_000;

    private CborCodec() {
    }

    public static CborValue decode(byte[] data) throws CborException {
        final Reader reader = new Reader(data);
        final CborValue value = reader.readValue();
        if (reader.position != data.length) {
            throw new CborException("Trailing data after CBOR value at offset " + reader.position);
        }
        return value;
    }

    public static byte[] encode(CborValue value) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        write(out, value);
        return out.toByteArray();
    }

    private static final class Reader {
        private final byte[] data;
        private int position;
        private int depth;
        private int nodeCount;

        Reader(byte[] data) {
            this.data = data;
        }

        CborValue readValue() throws CborException {
            if (depth >= MAX_NESTING_DEPTH) {
                throw new CborException("CBOR nesting is too deep");
            }
            if (++nodeCount > MAX_NODES) {
                throw new CborException("CBOR document has too many values");
            }
            if (position >= data.length) {
                throw new CborException("Unexpected end of CBOR data");
            }
            depth++;
            try {
                final int initial = readByte();
                final int major = initial >>> 5;
                final int ai = initial & 0x1F;

                switch (major) {
                    case 0:
                        return CborValue.integer(readUnsignedArgument(ai));
                    case 1:
                        return CborValue.integer(-1L - readUnsignedArgument(ai));
                    case 2:
                        return CborValue.bytes(readByteString(ai));
                    case 3:
                        return CborValue.text(readTextString(ai));
                    case 4:
                        return readArray(ai);
                    case 5:
                        return readMap(ai);
                    case 6: {
                        final long tag = readUnsignedArgument(ai);
                        return CborValue.tagged(tag, readValue());
                    }
                    case 7:
                        return readSimple(ai);
                    default:
                        throw new CborException("Invalid CBOR major type: " + major);
                }
            } finally {
                depth--;
            }
        }

        private CborValue readArray(int ai) throws CborException {
            final CborValue result = CborValue.array();
            final List<CborValue> items = result.getArray();
            if (ai == 31) {
                while (!isBreak()) {
                    items.add(readValue());
                }
                position++; // break
                return result;
            }
            final long length = readLength(ai);
            checkCollectionLength(length);
            for (long i = 0; i < length; i++) {
                items.add(readValue());
            }
            return result;
        }

        private CborValue readMap(int ai) throws CborException {
            final CborValue result = CborValue.map();
            if (ai == 31) {
                while (!isBreak()) {
                    readMapEntry(result);
                }
                position++; // break
                return result;
            }
            final long length = readLength(ai);
            checkCollectionLength(length);
            for (long i = 0; i < length; i++) {
                readMapEntry(result);
            }
            return result;
        }

        private void readMapEntry(CborValue result) throws CborException {
            final CborValue key = readValue();
            if (!key.isText()) {
                throw new CborException("Only text map keys are supported");
            }
            result.put(key.asText(), readValue());
        }

        private void checkCollectionLength(long length) throws CborException {
            if (length < 0 || length > data.length - position) {
                // Every element takes at least one byte; this also protects against OOM on broken input.
                throw new CborException("CBOR collection length is too large: " + length);
            }
        }

        private byte[] readByteString(int ai) throws CborException {
            if (ai == 31) {
                final ByteArrayOutputStream out = new ByteArrayOutputStream();
                while (!isBreak()) {
                    final int initial = readByte();
                    final int major = initial >>> 5;
                    if (major != 2) {
                        throw new CborException("Invalid chunk in indefinite byte string");
                    }
                    final byte[] chunk = readFixedBytes(readLength(initial & 0x1F));
                    out.write(chunk, 0, chunk.length);
                }
                position++;
                return out.toByteArray();
            }
            return readFixedBytes(readLength(ai));
        }

        private String readTextString(int ai) throws CborException {
            if (ai == 31) {
                final StringBuilder sb = new StringBuilder();
                while (!isBreak()) {
                    final int initial = readByte();
                    final int major = initial >>> 5;
                    if (major != 3) {
                        throw new CborException("Invalid chunk in indefinite text string");
                    }
                    final byte[] chunk = readFixedBytes(readLength(initial & 0x1F));
                    sb.append(new String(chunk, StandardCharsets.UTF_8));
                }
                position++;
                return sb.toString();
            }
            return new String(readFixedBytes(readLength(ai)), StandardCharsets.UTF_8);
        }

        private CborValue readSimple(int ai) throws CborException {
            if (ai == 20) return CborValue.bool(false);
            if (21 == ai) return CborValue.bool(true);
            if (22 == ai) return CborValue.nul();
            if (ai == 23) return CborValue.simple(23);
            if (ai == 24) {
                final int value = readByte();
                if (value < 32) {
                    throw new CborException("Invalid simple value " + value);
                }
                return CborValue.simple(value);
            }
            if (ai == 25) {
                return CborValue.floating(readHalfFloat());
            }
            if (ai == 26) {
                return CborValue.floating(Float.intBitsToFloat((int) readFixedUnsigned(4)));
            }
            if (ai == 27) {
                return CborValue.floating(Double.longBitsToDouble(readFixedUnsigned(8)));
            }
            throw new CborException("Invalid simple/float additional information: " + ai);
        }

        private double readHalfFloat() throws CborException {
            final int half = (int) readFixedUnsigned(2);
            final int sign = (half & 0x8000) != 0 ? -1 : 1;
            final int exponent = (half >>> 10) & 0x1F;
            final int fraction = half & 0x3FF;
            final double value;
            if (exponent == 0) {
                value = Math.scalb((double) fraction, -24);
            } else if (exponent == 31) {
                value = fraction == 0 ? Double.POSITIVE_INFINITY : Double.NaN;
            } else {
                value = Math.scalb((double) (fraction + 1024), exponent - 25);
            }
            return sign * value;
        }

        private long readUnsignedArgument(int ai) throws CborException {
            if (ai < 24) return ai;
            if (ai == 24) return readFixedUnsigned(1);
            if (ai == 25) return readFixedUnsigned(2);
            if (ai == 26) return readFixedUnsigned(4);
            if (ai == 27) {
                final long value = readFixedUnsigned(8);
                if (value < 0) {
                    throw new CborException("CBOR integer is outside the signed 64-bit range");
                }
                return value;
            }
            if (ai == 31) {
                throw new CborException("Indefinite length is not allowed here");
            }
            throw new CborException("Invalid CBOR additional information: " + ai);
        }

        private long readLength(int ai) throws CborException {
            final long length = readUnsignedArgument(ai);
            if (length < 0) {
                throw new CborException("Length is too large: " + length);
            }
            return length;
        }

        private long readFixedUnsigned(int count) throws CborException {
            if (data.length - position < count) {
                throw new CborException("Unexpected end of CBOR data");
            }
            long value = 0;
            for (int i = 0; i < count; i++) {
                value = (value << 8) | (data[position++] & 0xFFL);
            }
            return value;
        }

        private byte[] readFixedBytes(long length) throws CborException {
            if (length < 0 || length > Integer.MAX_VALUE || data.length - position < length) {
                throw new CborException("Invalid CBOR byte/string length: " + length);
            }
            final int len = (int) length;
            final byte[] result = new byte[len];
            System.arraycopy(data, position, result, 0, len);
            position += len;
            return result;
        }

        private boolean isBreak() throws CborException {
            if (position >= data.length) {
                throw new CborException("Unexpected end of CBOR data");
            }
            return data[position] == (byte) 0xFF;
        }

        private int readByte() throws CborException {
            if (position >= data.length) {
                throw new CborException("Unexpected end of CBOR data");
            }
            return data[position++] & 0xFF;
        }
    }

    private static void write(ByteArrayOutputStream out, CborValue value) {
        switch (value.getType()) {
            case INTEGER:
                writeInteger(out, value.asLong());
                break;
            case BYTES: {
                final byte[] bytes = value.asBytes();
                writeTypeAndLength(out, 2, bytes.length);
                out.write(bytes, 0, bytes.length);
                break;
            }
            case TEXT: {
                final byte[] bytes = value.asText().getBytes(StandardCharsets.UTF_8);
                writeTypeAndLength(out, 3, bytes.length);
                out.write(bytes, 0, bytes.length);
                break;
            }
            case ARRAY: {
                final List<CborValue> items = value.getArray();
                writeTypeAndLength(out, 4, items.size());
                for (CborValue item : items) {
                    write(out, item);
                }
                break;
            }
            case MAP: {
                final java.util.Map<String, CborValue> map = value.getMap();
                writeTypeAndLength(out, 5, map.size());
                for (java.util.Map.Entry<String, CborValue> entry : map.entrySet()) {
                    write(out, CborValue.text(entry.getKey()));
                    write(out, entry.getValue());
                }
                break;
            }
            case BOOLEAN:
                out.write(value.asBoolean() ? 0xF5 : 0xF4);
                break;
            case NULL:
                out.write(0xF6);
                break;
            case FLOAT: {
                out.write(0xFB);
                final long bits = Double.doubleToRawLongBits(value.asDouble());
                for (int shift = 56; shift >= 0; shift -= 8) {
                    out.write((int) (bits >>> shift) & 0xFF);
                }
                break;
            }
            case SIMPLE: {
                final int simple = value.getSimple();
                if (simple < 32) {
                    throw new IllegalArgumentException("Invalid simple value: " + simple);
                }
                if (simple < 24) {
                    out.write(0xE0 | simple);
                } else {
                    out.write(0xF8);
                    out.write(simple & 0xFF);
                }
                break;
            }
            case TAG:
                writeTypeAndLength(out, 6, value.getTag());
                write(out, value.getTagged());
                break;
            default:
                throw new IllegalArgumentException("Unsupported CBOR value: " + value.getType());
        }
    }

    private static void writeInteger(ByteArrayOutputStream out, long value) {
        if (value >= 0) {
            writeTypeAndLength(out, 0, value);
        } else {
            writeTypeAndLength(out, 1, -1L - value);
        }
    }

    private static void writeTypeAndLength(ByteArrayOutputStream out, int major, long length) {
        if (length < 0) {
            throw new IllegalArgumentException("CBOR length cannot be negative");
        }
        final int prefix = major << 5;
        if (length < 24) {
            out.write(prefix | (int) length);
        } else if (length <= 0xFFL) {
            out.write(prefix | 24);
            out.write((int) length);
        } else if (length <= 0xFFFFL) {
            out.write(prefix | 25);
            writeFixed(out, length, 2);
        } else if (length <= 0xFFFFFFFFL) {
            out.write(prefix | 26);
            writeFixed(out, length, 4);
        } else {
            out.write(prefix | 27);
            writeFixed(out, length, 8);
        }
    }

    private static void writeFixed(ByteArrayOutputStream out, long value, int count) {
        for (int shift = (count - 1) * 8; shift >= 0; shift -= 8) {
            out.write((int) (value >>> shift) & 0xFF);
        }
    }
}
