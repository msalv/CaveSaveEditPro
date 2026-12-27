package com.leo.cse.backend.res;

import com.leo.cse.backend.exe.MapInfo;
import com.leo.cse.backend.res.loading.impl.KageResourcesLoader;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.imageio.ImageIO;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class KageResourcesLoaderTest {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private void write(File file, byte[] data) throws Exception {
        file.getParentFile().mkdirs();
        Files.write(file.toPath(), data);
    }

    private void writeText(File file, String text) throws Exception {
        file.getParentFile().mkdirs();
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write(text);
        }
    }

    private void writePng(File file, int width, int height) throws Exception {
        file.getParentFile().mkdirs();
        final BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        ImageIO.write(img, "png", file);
    }

    private byte[] xpxm(int width, int height, int... tiles) {
        final ByteBuffer buf = ByteBuffer.allocate(10 + tiles.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        buf.put("XPXM".getBytes(StandardCharsets.US_ASCII));
        buf.putShort((short) 0x1000);
        buf.putShort((short) width);
        buf.putShort((short) height);
        for (int tile : tiles) {
            buf.putShort((short) tile);
        }
        return buf.array();
    }

    @Test
    public void loadsMetadataMapsAndImages() throws Exception {
        final File data = tmp.newFolder("game", "data");
        writeText(new File(data, "Setting.json"), "{}");
        writeText(new File(data, "Start.json"), "{\"stage\":0,\"x\":2,\"y\":3}");
        writeText(new File(data, "Stage/Table/0/Metadata.json"),
                "{\"name\":\"Test Map\",\"map\":\"Test\",\"parts\":\"Cave\",\"back\":\"bk0\",\"bkType\":4,\"npc\":\"0\"}");
        writeText(new File(data, "Stage/Table/1/Metadata.json"),
                "{\"name\":\"Old PXM\",\"map\":\"Old\",\"parts\":\"Cave\",\"back\":\"bk0\",\"bkType\":4}");

        // 3x2 map: tile 300 is a wide tile, tile 0x33 is foreground according to PXA.
        write(new File(data, "Stage/Test.pxm"), xpxm(3, 2, 1, 300, 0x33, 2, 0, 0));

        final byte[] pxa = new byte[512];
        pxa[0x33] = 0x41;
        pxa[300] = 0x41;
        write(new File(data, "Stage/Cave.pxa"), pxa);
        writePng(new File(data, "Stage/PrtCave.1.png"), 64, 64);
        writePng(new File(data, "bk0.1.png"), 32, 32);
        writePng(new File(data, "MyChar/MyChar01.1.png"), 64, 64);

        // Legacy PXM fallback: "PXM", marker byte, width=2, height=1, uint8 tiles.
        final ByteBuffer old = ByteBuffer.allocate(10).order(ByteOrder.LITTLE_ENDIAN);
        old.put("PXM".getBytes(StandardCharsets.US_ASCII));
        old.put((byte) 0x10);
        old.putShort((short) 2);
        old.putShort((short) 1);
        old.put((byte) 1);
        old.put((byte) 2);
        write(new File(data, "Stage/Old.pxm"), old.array());

        final File selected = new File(data, "Setting.json");
        assertTrue(KageResourcesLoader.isKageInstallation(selected));
        assertNotNull(KageResourcesLoader.findDataDirectory(new File(tmp.getRoot(), "game/CaveStory+.exe")));

        final KageResourcesLoader loader = new KageResourcesLoader(selected, new byte[]{1}, "UTF-8", true);
        loader.setCallback(p -> {});
        final GameResources resources = loader.load();

        assertFalse(resources.supportsNpcSprites());
        assertEquals(2, resources.getMapInfoCount());
        final MapInfo first = resources.getMapInfo(0);
        assertEquals("Test Map", first.getMapName());
        assertEquals("Test", first.getFileName());
        assertEquals(3, first.getMap()[0][0].length);
        assertEquals(2, first.getMap()[0].length);
        assertEquals(300, first.getMap()[1][0][1]);
        assertEquals(0, first.getMap()[0][0][1]);
        assertEquals(0x33, first.getMap()[1][0][2]);
        assertEquals(0, first.getMap()[0][0][2]);
        assertEquals(0x41, first.calcPxa(300, resources));
        assertNotNull(resources.getImage(first.getTilesetFile()));
        assertNotNull(resources.getImage(first.getBgImageFile()));
        assertEquals("", MapInfo.getMissingAssets(first, resources, true));

        final MapInfo second = resources.getMapInfo(1);
        assertEquals(2, second.getMap()[0][0].length);
        assertEquals(2, second.getMap()[0][0][1]);
        assertEquals(0x41, first.calcPxa(0x33, resources));
        assertNotNull(resources.getImage(resources.getMyCharFile()));
        assertEquals(0, resources.getStartPoint().map);
        assertEquals(2, resources.getStartPoint().positionX);

        // Optional graphics missing in the 2026 layout must not throw.
        assertNull(resources.getNpcReguImage(new java.awt.Rectangle(0, 0, 32, 32)));
        assertNull(resources.getWarpSlotImage(10));
    }

    @Test
    public void legacyGameIsNotRecognized() throws Exception {
        final File game = tmp.newFolder("legacy");
        writeText(new File(game, "data/Stage/Table/0/Metadata.json"), "{}");
        assertNull(KageResourcesLoader.findDataDirectory(new File(game, "CaveStory+.exe")));
        assertFalse(KageResourcesLoader.isKageInstallation(new File(game, "CaveStory+.exe")));
    }
}
