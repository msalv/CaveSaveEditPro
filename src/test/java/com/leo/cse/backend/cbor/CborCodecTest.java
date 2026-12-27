package com.leo.cse.backend.cbor;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class CborCodecTest {
    @Test
    public void roundTripsObservedTypes() throws Exception {
        final CborValue root = CborValue.map();
        root.put("a", CborValue.integer(0));
        root.put("negative", CborValue.integer(-42));
        root.put("text", CborValue.text("normal"));
        root.put("bytes", CborValue.bytes(new byte[]{1, 2, 3}));
        root.put("bool", CborValue.bool(true));
        root.put("null", CborValue.nul());
        final CborValue array = CborValue.array();
        array.getArray().add(CborValue.integer(1));
        array.getArray().add(CborValue.map());
        root.put("array", array);

        final byte[] encoded = CborCodec.encode(root);
        final CborValue decoded = CborCodec.decode(encoded);

        assertEquals(root, decoded);
        assertTrue(decoded.get("bool").asBoolean());
        assertTrue(decoded.get("null").getType() == CborValue.Type.NULL);
    }

    @Test
    public void preservesKeyOrder() throws Exception {
        final CborValue root = CborValue.map();
        root.put("zeta", CborValue.integer(1));
        root.put("alpha", CborValue.integer(2));
        root.put("mid", CborValue.integer(3));

        final CborValue decoded = CborCodec.decode(CborCodec.encode(root));
        final String[] keys = decoded.getMap().keySet().toArray(new String[0]);
        assertArrayEquals(new String[]{"zeta", "alpha", "mid"}, keys);
    }

    @Test
    public void decodesIndefiniteCollections() throws Exception {
        // {_ "a": [_ 1, 2], "b": (_ "x", "y")}
        final byte[] data = new byte[]{
                (byte) 0xBF,
                0x61, 'a',
                (byte) 0x9F, 0x01, 0x02, (byte) 0xFF,
                0x61, 'b',
                0x7F, 0x61, 'x', 0x61, 'y', (byte) 0xFF,
                (byte) 0xFF
        };
        final CborValue root = CborCodec.decode(data);
        assertEquals(2, root.get("a").size());
        assertEquals(1, root.get("a").getArray().get(0).asInt());
        assertEquals("xy", root.get("b").asText());
    }

    @Test
    public void encodesBasicValues() throws Exception {
        assertArrayEquals(new byte[]{0x00}, CborCodec.encode(CborValue.integer(0)));
        assertArrayEquals(new byte[]{0x17}, CborCodec.encode(CborValue.integer(23)));
        assertArrayEquals(new byte[]{0x18, 0x18}, CborCodec.encode(CborValue.integer(24)));
        assertArrayEquals(new byte[]{0x20}, CborCodec.encode(CborValue.integer(-1)));
        assertArrayEquals(new byte[]{(byte) 0xF4}, CborCodec.encode(CborValue.bool(false)));
        assertArrayEquals(new byte[]{0x62, 'h', 'i'}, CborCodec.encode(CborValue.text("hi")));
        assertArrayEquals("hi".getBytes(StandardCharsets.UTF_8), CborCodec.decode(new byte[]{0x62, 'h', 'i'}).asText().getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void supportsFloatsAndTags() throws Exception {
        final CborValue root = CborValue.map();
        root.put("float", CborValue.floating(1.5));
        root.put("tag", CborValue.tagged(1, CborValue.integer(7)));
        final CborValue decoded = CborCodec.decode(CborCodec.encode(root));
        assertEquals(1.5, decoded.get("float").asDouble(), 0.0);
        assertEquals(1, decoded.get("tag").getTag());
        assertEquals(7, decoded.get("tag").getTagged().asInt());
    }

    @Test
    public void roundTripsLongMinValue() throws Exception {
        final byte[] encoded = CborCodec.encode(CborValue.integer(Long.MIN_VALUE));
        assertEquals(Long.MIN_VALUE, CborCodec.decode(encoded).asLong());
    }

    @Test
    public void rejectsExcessiveNesting() {
        final byte[] data = new byte[200];
        for (int i = 0; i < data.length - 1; i++) {
            data[i] = (byte) 0x81; // array of length 1
        }
        data[data.length - 1] = 0;
        try {
            CborCodec.decode(data);
            fail("Expected CborException");
        } catch (CborException expected) {
            assertTrue(expected.getMessage().contains("deep"));
        }
    }

    @Test
    public void rejectsTruncatedData() {
        try {
            CborCodec.decode(new byte[]{(byte) 0xA1, 0x61, 'a'});
            fail("Expected CborException");
        } catch (CborException expected) {
            assertTrue(expected.getMessage().contains("CBOR"));
        }
    }

    @Test
    public void rejectsTrailingData() {
        try {
            CborCodec.decode(new byte[]{0x00, 0x01});
            fail("Expected CborException");
        } catch (CborException expected) {
            assertTrue(expected.getMessage().contains("Trailing"));
        }
    }
}
