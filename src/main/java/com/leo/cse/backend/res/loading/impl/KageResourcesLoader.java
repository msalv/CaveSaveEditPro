package com.leo.cse.backend.res.loading.impl;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leo.cse.backend.exe.ExePointers;
import com.leo.cse.backend.exe.GameResourcesLoadingPayload;
import com.leo.cse.backend.exe.MapInfo;
import com.leo.cse.backend.exe.Mapdata;
import com.leo.cse.backend.profile.model.Profile;
import com.leo.cse.backend.res.GameResources;
import com.leo.cse.backend.res.KageGameResources;
import com.leo.cse.dto.StartPoint;
import com.leo.cse.log.AppLogger;
import com.leo.cse.util.ColorUtils;
import com.leo.cse.util.FileUtils;

import java.awt.Color;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.TreeMap;

import javax.imageio.ImageIO;

/**
 * Loads "Cave Story+ 2026" resources from the loose data/ directory:
 * Stage/Table/{id}/Metadata.json, Stage/{map}.pxm/.pxa and suffixed .1.png images.
 */
public class KageResourcesLoader extends GameResourcesLoader {
    private static final int TILE_SIZE = 32;
    private static final int MAX_MAP_DIMENSION = 4096;
    private static final int MAX_PXA_LENGTH = 65536;

    private File dataRoot;
    private File gameRoot;

    public KageResourcesLoader(File sourceFile, byte[] data, String encoding, boolean shouldLoadNpc) {
        super(sourceFile, data, shouldLoadNpc, encoding);
    }

    /**
     * Returns the data/ directory if the selected file belongs to a 2026
     * installation, otherwise null. Detection is based on the directory layout
     * and does not depend on the selected file name.
     */
    public static File findDataDirectory(File selected) {
        if (selected == null) {
            return null;
        }
        File current = selected.getAbsoluteFile();
        if (!current.isDirectory()) {
            current = current.getParentFile();
        }
        while (current != null) {
            if (isDataDirectory(current)) {
                return current;
            }
            final File childData = findExisting(new File(current, "data"));
            if (childData != null && isDataDirectory(childData)) {
                return childData;
            }
            current = current.getParentFile();
        }
        return null;
    }

    public static boolean isKageInstallation(File selected) {
        return findDataDirectory(selected) != null;
    }

    /**
     * True when the selected file is the game's executable at the root of a
     * 2026 installation (data/ is a direct child). This avoids stealing a
     * legacy exe that merely lives somewhere below a 2026 game folder.
     */
    public static boolean isKageExecutable(File selected) {
        if (selected == null || !selected.isFile()) {
            return false;
        }
        final File parent = selected.getAbsoluteFile().getParentFile();
        if (parent == null) {
            return false;
        }
        final File childData = findExisting(new File(parent, "data"));
        return childData != null && isDataDirectory(childData);
    }

    /**
     * True when the selected file is inside the data directory of a 2026
     * installation (Setting.json, a stage file, etc.).
     */
    public static boolean isKageDataFile(File selected) {
        if (selected == null || !selected.isFile()) {
            return false;
        }
        final File dataDir = findDataDirectory(selected);
        if (dataDir == null) {
            return false;
        }
        try {
            final String filePath = selected.getCanonicalPath();
            final String dataPath = dataDir.getCanonicalPath();
            return filePath.equals(dataPath) || filePath.startsWith(dataPath + File.separator);
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isDataDirectory(File dir) {
        if (dir == null || !dir.isDirectory()) {
            return false;
        }
        final File table = findExisting(new File(dir, "Stage" + File.separator + "Table"));
        final File settings = findExisting(new File(dir, "Setting.json"));
        return table != null && table.isDirectory() && settings != null && settings.isFile();
    }

    private static File findExisting(File file) {
        if (file.exists()) {
            return file;
        }
        final File resolved = FileUtils.newFile(file.getAbsolutePath());
        return resolved != null && resolved.exists() ? resolved : null;
    }

    @Override
    public GameResources load() throws Exception {
        dataRoot = findDataDirectory(sourceFile);
        if (dataRoot == null) {
            throw new IOException("Could not find a Cave Story+ (2026) data directory near " + sourceFile);
        }
        gameRoot = dataRoot.getParentFile() != null ? dataRoot.getParentFile() : dataRoot;

        loadStrings();
        loadKageGraphics();
        fillMapdata();
        initStartPoint();
        if (callback != null) {
            callback.onProgress(new GameResourcesLoadingPayload("Loading Cave Story+ (2026) resources", null, 1, 1));
        }
        return build();
    }

    @Override
    public int getGraphicsResolution() {
        return 2;
    }

    @Override
    protected void loadStrings() {
        setExeString(ExePointers.PROFILE_NAME_PTR, "Profile.dat");
        setExeString(ExePointers.PROFILE_HEADER_PTR, Profile.DEFAULT_HEADER);
        setExeString(ExePointers.PROFILE_FLAGH_PTR, Profile.DEFAULT_FLAGH);
    }

    @Override
    protected void fillMapdata() throws IOException {
        final File tableDir = findExisting(new File(dataRoot, "Stage" + File.separator + "Table"));
        if (tableDir == null || !tableDir.isDirectory()) {
            throw new IOException("No Stage/Table directory found in " + dataRoot);
        }
        final File[] dirs = tableDir.listFiles();
        final TreeMap<Integer, StageMeta> metas = new TreeMap<>();

        if (dirs != null) {
            for (File dir : dirs) {
                if (!dir.isDirectory()) {
                    continue;
                }
                final int id;
                try {
                    id = Integer.parseInt(dir.getName());
                } catch (NumberFormatException e) {
                    continue;
                }
                final File metadata = findExisting(new File(dir, "Metadata.json"));
                if (metadata == null || !metadata.isFile()) {
                    continue;
                }
                try {
                    metas.put(id, StageMeta.read(metadata));
                } catch (Exception e) {
                    AppLogger.error("Failed to read " + metadata, e);
                }
            }
        }

        if (metas.isEmpty()) {
            throw new IOException("No readable stage metadata found in " + tableDir);
        }

        int maxId = 0;
        for (Integer id : metas.keySet()) {
            maxId = Math.max(maxId, id);
        }

        for (int i = 0; i <= maxId; i++) {
            final StageMeta meta = metas.get(i);
            if (meta == null) {
                mapDataList.add(new Mapdata(i, "", "", 4, "", "", "", 0, ""));
                mapInfoList.add(new MapInfo(null, null, null, "", 4, null, null, "", null, new ArrayList<>()));
                continue;
            }
            final Mapdata data = new Mapdata(
                    i,
                    "Prt" + meta.parts,
                    meta.map,
                    meta.bkType,
                    meta.back,
                    meta.npc,
                    "",
                    meta.bossNo,
                    meta.name
            );
            mapDataList.add(data);
            mapInfoList.add(loadMapInfo(meta));
            if (callback != null) {
                callback.onProgress(new GameResourcesLoadingPayload("Loading maps", null, i + 1, maxId + 1));
            }
        }
    }

    private MapInfo loadMapInfo(StageMeta meta) {
        final File tileset = resolvePng("Stage/Prt" + meta.parts, "Stage/Prt0");
        final File bg = resolvePng(meta.back, "bk0");
        addImage(tileset);
        addImage(bg);

        final File pxaFile = new File(dataRoot, "Stage" + File.separator + meta.parts + ".pxa");
        final byte[] pxa = loadPxa(pxaFile);
        final int[][][] map = loadMap(meta.map, pxa);

        return new MapInfo(
                map,
                tileset,
                bg,
                meta.map,
                meta.bkType,
                null,
                null,
                meta.name,
                pxaFile,
                new ArrayList<>()
        );
    }

    private int[][][] loadMap(String mapName, byte[] pxa) {
        final File file = findCaseInsensitive(new File(dataRoot, "Stage" + File.separator + mapName + ".pxm"));
        if (file == null || !file.isFile()) {
            AppLogger.error("PXM not found for map " + mapName);
            return null;
        }
        try {
            final byte[] bytes = Files.readAllBytes(file.toPath());
            final ByteBuffer buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);

            final int width;
            final int height;
            final int start;
            final boolean wideTiles;
            final String magic = new String(bytes, 0, Math.min(4, bytes.length), StandardCharsets.US_ASCII);
            if (magic.startsWith("XPXM")) {
                // magic(4), unknown/version(2), width(2), height(2), uint16 tiles
                width = buf.getShort(6) & 0xFFFF;
                height = buf.getShort(8) & 0xFFFF;
                start = 10;
                wideTiles = true;
            } else if (magic.startsWith("PXM")) {
                // legacy: magic(3)+padding(1), width(2), height(2), uint8 tiles
                width = buf.getShort(4) & 0xFFFF;
                height = buf.getShort(6) & 0xFFFF;
                start = 8;
                wideTiles = false;
            } else {
                AppLogger.error("Unknown PXM magic in " + file);
                return null;
            }

            final int bytesPerTile = wideTiles ? 2 : 1;
            if (width <= 0 || height <= 0
                    || width > MAX_MAP_DIMENSION || height > MAX_MAP_DIMENSION) {
                AppLogger.error("Invalid PXM dimensions " + width + "x" + height + " in " + file);
                return null;
            }
            final long required = (long) start + (long) width * height * bytesPerTile;
            if (required > bytes.length) {
                AppLogger.error("Truncated PXM " + file);
                return null;
            }

            final int[][][] map = new int[2][height][width];
            int offset = start;
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    final int tile = wideTiles
                            ? buf.getShort(offset) & 0xFFFF
                            : bytes[offset] & 0xFF;
                    offset += bytesPerTile;
                    final int attr = tileAttributes(tile, pxa);
                    if (attr > 0x20) {
                        map[1][y][x] = tile;
                    } else {
                        map[0][y][x] = tile;
                    }
                }
            }
            return map;
        } catch (Exception e) {
            AppLogger.error("Failed to load PXM " + file, e);
            return null;
        }
    }

    private static int tileAttributes(int tile, byte[] pxa) {
        if (pxa == null || tile < 0 || tile >= pxa.length) {
            return 0;
        }
        return pxa[tile] & 0xFF;
    }

    private byte[] loadPxa(File pxaFile) {
        final File resolved = findCaseInsensitive(pxaFile);
        if (resolved == null || !resolved.isFile()) {
            return null;
        }
        final int size = (int) Math.min(resolved.length(), (long) MAX_PXA_LENGTH);
        if (size <= 0) {
            return null;
        }
        final byte[] data = new byte[size];
        try (FileInputStream in = new FileInputStream(resolved)) {
            int read = 0;
            while (read < data.length) {
                final int n = in.read(data, read, data.length - read);
                if (n < 0) break;
                read += n;
            }
            pxaMap.put(FileUtils.newFile(resolved.getAbsolutePath()), data);
        } catch (Exception e) {
            AppLogger.error("Failed to load PXA " + resolved, e);
            return null;
        }
        return data;
    }

    @Override
    protected void initStartPoint() {
        startPoint = StartPoint.DEFAULT;
        final File start = findExisting(new File(dataRoot, "Start.json"));
        if (start == null || !start.isFile()) {
            return;
        }
        try (FileInputStream in = new FileInputStream(start)) {
            final JsonObject obj = JsonParser.parseReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            startPoint = new StartPoint(
                    obj.get("stage").getAsInt(),
                    (short) obj.get("x").getAsInt(),
                    (short) obj.get("y").getAsInt(),
                    2,
                    (short) 3,
                    (short) 3
            );
        } catch (Exception e) {
            AppLogger.error("Failed to read Start.json", e);
        }
    }

    @Override
    protected File getDataDirectory(File base) {
        return dataRoot;
    }

    private void loadKageGraphics() {
        title = loadGraphicFile("Title", "Loading");
        myChar = loadGraphicFile("MyChar/MyChar01", "MyChar/MyChar17", "MyChar/MyChar02");
        armsImage = loadGraphicFile("ArmsImage");
        arms = loadGraphicFile("Arms");
        itemImage = loadGraphicFile("ItemImage");
        stageImage = loadGraphicFile("StageImage");
        npcSym = loadGraphicFile("Npc/NpcSym");
        npcRegu = null;
        textBox = loadGraphicFile("TextBox");
        caret = loadGraphicFile("Caret");
        bullet = loadGraphicFile("Bullet");
        face = loadGraphicFile("Face", "Face1");
        fade = loadGraphicFile("Fade");
        loading = loadGraphicFile("Loading");
    }

    private File loadGraphicFile(String... baseNames) {
        for (String base : baseNames) {
            final File file = resolvePng(base, null);
            if (file != null) {
                addImage(file);
                return file;
            }
        }
        return null;
    }

    /**
     * Resolves either the 2x (".1.png") or the 1x (".0.png") image. The 1x image
     * is scaled up to the double-resolution UI size.
     */
    private File resolvePng(String base, String fallbackBase) {
        File file = resolvePngExact(base);
        if (file == null && fallbackBase != null) {
            file = resolvePngExact(fallbackBase);
        }
        return file;
    }

    private File resolvePngExact(String base) {
        final File high = findCaseInsensitive(new File(dataRoot, base + ".1.png"));
        if (high != null && high.isFile()) {
            return high;
        }
        final File low = findCaseInsensitive(new File(dataRoot, base + ".0.png"));
        if (low != null && low.isFile()) {
            return low;
        }
        final File classic = findCaseInsensitive(new File(dataRoot,
                "Graphic" + File.separator + "Classic" + File.separator + "data" + File.separator + base + ".0.png"));
        if (classic != null && classic.isFile()) {
            return classic;
        }
        return null;
    }

    private File findCaseInsensitive(File file) {
        if (file.exists()) {
            return file;
        }
        final File resolved = FileUtils.newFile(file.getAbsolutePath());
        return resolved != null && resolved.exists() ? resolved : null;
    }

    private void addImage(File file) {
        if (file == null) {
            return;
        }
        final File key = FileUtils.newFile(file.getAbsolutePath());
        if (imageMap.containsKey(key)) {
            return;
        }
        try (FileInputStream in = new FileInputStream(file)) {
            BufferedImage image = ImageIO.read(in);
            if (image == null) {
                throw new IOException("Unsupported image");
            }
            image = ColorUtils.replaceColor(image, Color.BLACK, ColorUtils.TRANSPARENT);
            if (file.getName().endsWith(".0.png")) {
                image = scale2x(image);
            }
            imageMap.put(key, image);
        } catch (Exception e) {
            AppLogger.error("Failed to load image " + file, e);
        }
    }

    private static BufferedImage scale2x(BufferedImage src) {
        final int w = src.getWidth();
        final int h = src.getHeight();
        final BufferedImage dst = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_ARGB);
        final AffineTransform at = new AffineTransform();
        at.scale(2.0, 2.0);
        new AffineTransformOp(at, AffineTransformOp.TYPE_NEAREST_NEIGHBOR).filter(src, dst);
        return dst;
    }

    @Override
    protected GameResources build() {
        return new KageGameResources(
                gameRoot,
                startPoint,
                exeStrings,
                mapDataList,
                mapInfoList,
                imageMap,
                pxaMap,
                title,
                myChar,
                armsImage,
                arms,
                itemImage,
                stageImage,
                npcSym,
                npcRegu,
                textBox,
                caret,
                bullet,
                face,
                fade,
                loading
        );
    }

    private static final class StageMeta {
        String name = "";
        String map = "";
        String parts = "0";
        String back = "bk0";
        String npc = "0";
        int bkType = 4;
        int bossNo = 0;

        static StageMeta read(File file) throws IOException {
            final StageMeta meta = new StageMeta();
            try (java.io.Reader reader = new java.io.InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
                final JsonElement element = JsonParser.parseReader(reader);
                final JsonObject obj = element.getAsJsonObject();
                meta.name = string(obj, "name", meta.name);
                meta.map = string(obj, "map", meta.map);
                meta.parts = string(obj, "parts", meta.parts);
                meta.back = string(obj, "back", meta.back);
                meta.npc = string(obj, "npc", meta.npc);
                meta.bkType = integer(obj, "bkType", meta.bkType);
                meta.bossNo = integer(obj, "boss_no", meta.bossNo);
            }
            return meta;
        }

        private static String string(JsonObject obj, String key, String def) {
            final JsonElement e = obj.get(key);
            return e != null && !e.isJsonNull() ? e.getAsString() : def;
        }

        private static int integer(JsonObject obj, String key, int def) {
            final JsonElement e = obj.get(key);
            return e != null && !e.isJsonNull() ? e.getAsInt() : def;
        }
    }
}
