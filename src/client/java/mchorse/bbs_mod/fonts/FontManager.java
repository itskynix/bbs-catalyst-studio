package mchorse.bbs_mod.fonts;

import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.watchdog.IWatchDogListener;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.Font;
import net.minecraft.client.font.FontStorage;
import net.minecraft.client.font.TextRenderer;
//? if >=1.21 {
/*import net.minecraft.client.font.FontFilterType;
import net.minecraft.client.font.FreeTypeUtil;
import org.lwjgl.PointerBuffer;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FreeType;
*///?}
import net.minecraft.client.font.TrueTypeFont;
import net.minecraft.util.Identifier;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class FontManager implements IWatchDogListener
{
    public static final String FOLDER = "fonts";

    public static final int MIN_SIZE = 4;
    public static final int MAX_SIZE = 96;

    private static final long DELETE_MS = 30_000;

    private static final int MAX_RASTER = 192;

    public static final float MAX_DETAIL = Float.MAX_VALUE;

    private final Map<FontKey, FontEntry> fonts = new HashMap<>();

    public static boolean isFont(String path)
    {
        String lower = path.toLowerCase();

        return lower.endsWith(".ttf") || lower.endsWith(".otf");
    }

    private static final String[] EXTERNAL_FOLDERS = {"config/bbs/fonts", "fonts"};

    private static final Map<String, Long> SCANNED_PACKS = new HashMap<>();

    public static void importExternalFonts()
    {
        File target = getFolder();

        for (String folder : EXTERNAL_FOLDERS)
        {
            File[] files = BBSMod.getGamePath(folder).listFiles();

            if (files == null)
            {
                continue;
            }

            for (File file : files)
            {
                if (!file.isFile() || !isFont(file.getName()))
                {
                    continue;
                }

                File copy = new File(target, file.getName());

                if (!copy.isFile() || file.lastModified() > copy.lastModified())
                {
                    try
                    {
                        target.mkdirs();
                        Files.copy(file.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
                    }
                    catch (Exception e)
                    {
                        e.printStackTrace();
                    }
                }
            }
        }

        File[] packs = BBSMod.getGamePath("resourcepacks").listFiles();

        if (packs == null)
        {
            return;
        }

        for (File pack : packs)
        {
            String name = pack.getName();

            if (!pack.isFile() || !name.toLowerCase().endsWith(".zip") || Long.valueOf(pack.lastModified()).equals(SCANNED_PACKS.get(name)))
            {
                continue;
            }

            SCANNED_PACKS.put(name, pack.lastModified());

            String prefix = name.substring(0, name.length() - 4).replaceAll("[^A-Za-z0-9_.-]", "_") + "_";

            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(pack))
            {
                java.util.Enumeration<? extends java.util.zip.ZipEntry> entries = zip.entries();

                while (entries.hasMoreElements())
                {
                    java.util.zip.ZipEntry entry = entries.nextElement();
                    String path = entry.getName();

                    if (entry.isDirectory() || !isFont(path) || !path.matches("(?i)assets/[^/]+/font/.+"))
                    {
                        continue;
                    }

                    File copy = new File(target, prefix + path.substring(path.lastIndexOf('/') + 1));

                    if (!copy.isFile())
                    {
                        target.mkdirs();

                        try (java.io.InputStream in = zip.getInputStream(entry))
                        {
                            Files.copy(in, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
                        }
                    }
                }
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }
        }
    }

    public static List<Link> getFontLinks()
    {
        importExternalFonts();

        List<Link> links = new ArrayList<>();

        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets(FOLDER)))
        {
            if (isFont(link.path))
            {
                links.add(link);
            }
        }

        return links;
    }

    public static File getFolder()
    {
        return new File(BBSMod.getAssetsFolder(), FOLDER);
    }

    public FontRenderer get(Link link, int size, float scale)
    {
        if (link == null)
        {
            return null;
        }

        FontKey key = new FontKey(link, Math.max(MIN_SIZE, Math.min(MAX_SIZE, size)), scale);
        FontEntry entry = this.fonts.get(key);

        if (entry == null)
        {
            entry = this.load(key);

            this.fonts.put(key, entry);
        }

        entry.lastUsed = System.currentTimeMillis();

        return entry.font;
    }

    public void update()
    {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<FontKey, FontEntry>> it = this.fonts.entrySet().iterator();

        while (it.hasNext())
        {
            FontEntry entry = it.next().getValue();

            if (now - entry.lastUsed > DELETE_MS)
            {
                entry.delete();
                it.remove();
            }
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        if (!isFont(path.toString()))
        {
            return;
        }

        Link link = BBSMod.getProvider().getLink(path.toFile());

        if (link == null)
        {
            return;
        }

        Iterator<Map.Entry<FontKey, FontEntry>> it = this.fonts.entrySet().iterator();

        while (it.hasNext())
        {
            Map.Entry<FontKey, FontEntry> entry = it.next();

            if (entry.getKey().link.equals(link))
            {
                entry.getValue().delete();
                it.remove();
            }
        }
    }

    public void delete()
    {
        for (FontEntry entry : this.fonts.values())
        {
            entry.delete();
        }

        this.fonts.clear();
    }

    private FontEntry load(FontKey key)
    {
        File file = BBSMod.getProvider().getFile(key.link);

        if (file == null || !file.isFile())
        {
            return new FontEntry(null, null);
        }

        ByteBuffer buffer = null;
        STBTTFontinfo info = null;
        boolean adopted = false;

        try
        {
            byte[] bytes = Files.readAllBytes(file.toPath());

            buffer = MemoryUtil.memAlloc(bytes.length);
            buffer.put(bytes);
            buffer.flip();

            info = STBTTFontinfo.malloc();

            int offset = Math.max(0, STBTruetype.stbtt_GetFontOffsetForIndex(buffer, 0));

            if (!STBTruetype.stbtt_InitFont(info, buffer, offset))
            {
                throw new IllegalArgumentException("Not a TrueType or OpenType font: " + key.link);
            }

            boolean cff = bytes.length >= offset + 4 && bytes[offset] == 'O' && bytes[offset + 1] == 'T' && bytes[offset + 2] == 'T' && bytes[offset + 3] == 'O';

            FontMetrics metrics = FontMetrics.read(info, key.size);
            //? if >=1.21 {
            /*info.free();
            info = null;

            FT_Face face;

            synchronized (FreeTypeUtil.LOCK)
            {
                try (MemoryStack stack = MemoryStack.stackPush())
                {
                    PointerBuffer pointer = stack.mallocPointer(1);

                    FreeTypeUtil.checkFatalError(FreeType.FT_New_Memory_Face(FreeTypeUtil.initialize(), buffer, 0L, pointer), "Initializing font face");
                    face = FT_Face.create(pointer.get());
                }

                FreeTypeUtil.checkFatalError(FreeType.FT_Select_Charmap(face, FreeType.FT_ENCODING_UNICODE), "Find unicode charmap");
            }

            TrueTypeFont ttf = new TrueTypeFont(buffer, face, key.size, key.oversample, 0F, 0F, "");
            *///?} else {
            TrueTypeFont ttf = new TrueTypeFont(buffer, info, key.size, key.oversample, 0F, 0F, "");
            //?}

            adopted = true;

            FontStorage storage = new FontStorage(MinecraftClient.getInstance().getTextureManager(), this.getStorageId(key));

            //? if >=1.21 {
            /*storage.setFonts(Collections.singletonList(new Font.FontFilterPair(ttf, FontFilterType.FilterMap.NO_FILTER)), Collections.emptySet());
            *///?} else {
            storage.setFonts(Collections.singletonList(cff ? (Font) ttf : (Font) new OutlineBoundsFont(ttf, info, key.size, key.oversample)));
            //?}

            FontRenderer font = new FontRenderer();

            font.setRenderer(new TextRenderer((id) -> storage, false), metrics.height, metrics.lineHeight);

            return new FontEntry(font, storage);
        }
        catch (Exception e)
        {
            e.printStackTrace();

            if (!adopted)
            {
                if (info != null)
                {
                    info.free();
                }

                if (buffer != null)
                {
                    MemoryUtil.memFree(buffer);
                }
            }

            return new FontEntry(null, null);
        }
    }

    private Identifier getStorageId(FontKey key)
    {
        StringBuilder builder = new StringBuilder("font/");

        for (char c : key.link.path.toLowerCase().toCharArray())
        {
            boolean valid = c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '.' || c == '-' || c == '/';

            builder.append(valid ? c : '_');
        }

        return Ids.of(BBSMod.MOD_ID, builder.append('_').append(key.size).append('x').append(key.oversample).toString());
    }

    private static class FontMetrics
    {
        public final int height;
        public final int lineHeight;

        public static FontMetrics read(STBTTFontinfo info, int size)
        {
            float scale = STBTruetype.stbtt_ScaleForPixelHeight(info, size);
            int ascent;
            int descent;
            int gap;

            try (MemoryStack stack = MemoryStack.stackPush())
            {
                IntBuffer a = stack.mallocInt(1);
                IntBuffer d = stack.mallocInt(1);
                IntBuffer g = stack.mallocInt(1);

                STBTruetype.stbtt_GetFontVMetrics(info, a, d, g);

                ascent = a.get(0);
                descent = d.get(0);
                gap = g.get(0);
            }

            int height = Math.max(1, Math.round(ascent * scale));

            return new FontMetrics(height, Math.max(height + 1, Math.round((ascent - descent + gap) * scale)));
        }

        public FontMetrics(int height, int lineHeight)
        {
            this.height = height;
            this.lineHeight = lineHeight;
        }
    }

    private static class FontKey
    {
        public final Link link;
        public final int size;

        public final int oversample;

        public FontKey(Link link, int size, float scale)
        {
            this.link = link;
            this.size = size;
            this.oversample = Math.max(1, Math.min(Math.max(1, MAX_RASTER / size), Math.round(Math.min(scale, MAX_RASTER))));
        }

        @Override
        public boolean equals(Object obj)
        {
            if (obj instanceof FontKey)
            {
                FontKey key = (FontKey) obj;

                return this.size == key.size && this.oversample == key.oversample && Objects.equals(this.link, key.link);
            }

            return false;
        }

        @Override
        public int hashCode()
        {
            return (this.link.hashCode() * 31 + this.size) * 31 + this.oversample;
        }
    }

    private static class FontEntry
    {
        public final FontRenderer font;

        private final FontStorage storage;

        public long lastUsed;

        public FontEntry(FontRenderer font, FontStorage storage)
        {
            this.font = font;
            this.storage = storage;
            this.lastUsed = System.currentTimeMillis();
        }

        public void delete()
        {
            if (this.storage != null)
            {
                this.storage.close();
            }
        }
    }
}
