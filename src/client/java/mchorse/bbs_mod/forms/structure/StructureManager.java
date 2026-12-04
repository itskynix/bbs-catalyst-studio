package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.StructureSaver;
import net.minecraft.client.MinecraftClient;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
//? if >=1.21 {
import net.minecraft.nbt.NbtSizeTracker;
//?} else if >=1.20.4 {
/*import net.minecraft.nbt.NbtTagSizeTracker;
*///?}
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.io.File;
import java.io.InputStream;
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public class StructureManager
{
    private static final Map<String, SoftReference<StructureRenderData>> CACHE = new HashMap<>();
    private static final Set<String> FAILED = new HashSet<>();

    private static StructureRenderData preview;

    private static final String PREVIEW_PREFIX = "bbs:preview/";

    private static final String ASSETS_PREFIX = Link.ASSETS + Link.SOURCE_SEPARATOR;

    private static final String EXTENSION = ".nbt";

    private static int previews;

    private static MinecraftServer lastServer;
    private static int generation;

    public static void setPreview(StructureRenderData data)
    {
        preview = data;
    }

    public static String nextPreviewId()
    {
        return PREVIEW_PREFIX + (++previews);
    }

    public static int getGeneration()
    {
        checkServer();

        return generation;
    }

    public static void invalidate()
    {
        CACHE.clear();
        FAILED.clear();

        generation += 1;
    }

    private static void checkServer()
    {
        MinecraftServer server = MinecraftClient.getInstance().getServer();

        if (server != lastServer)
        {
            lastServer = server;

            invalidate();
        }
    }

    private static Path getGeneratedPath()
    {
        MinecraftServer server = MinecraftClient.getInstance().getServer();

        return server == null ? null : server.getSavePath(WorldSavePath.GENERATED);
    }

    public static File getAssetsFolder()
    {
        return BBSMod.getAssetsPath(StructureSaver.ASSETS_FOLDER);
    }

    public static String assetId(String path)
    {
        return ASSETS_PREFIX + path;
    }

    private static String toAssetId(Link link)
    {
        String path = link.path.substring(StructureSaver.ASSETS_FOLDER.length() + 1);

        return assetId(path.substring(0, path.length() - EXTENSION.length()));
    }

    private static Link toAssetLink(String id)
    {
        return Link.assets(StructureSaver.ASSETS_FOLDER + "/" + id.substring(ASSETS_PREFIX.length()) + EXTENSION);
    }

    public static List<String> getStructureIds()
    {
        checkServer();

        List<String> ids = new ArrayList<>();

        collectAssetIds(ids);
        collectWorldIds(ids);

        return ids;
    }

    private static void collectAssetIds(List<String> ids)
    {
        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets(StructureSaver.ASSETS_FOLDER)))
        {
            if (link.path.endsWith(EXTENSION))
            {
                ids.add(toAssetId(link));
            }
        }
    }

    private static void collectWorldIds(List<String> ids)
    {
        Path generated = getGeneratedPath();

        if (generated == null || !Files.isDirectory(generated))
        {
            return;
        }

        try (Stream<Path> namespaces = Files.list(generated))
        {
            namespaces.filter(Files::isDirectory).forEach((namespace) ->
            {
                Path structures = namespace.resolve("structures");

                if (!Files.isDirectory(structures))
                {
                    return;
                }

                try (Stream<Path> files = Files.walk(structures))
                {
                    files.filter((p) -> p.getFileName().toString().endsWith(EXTENSION)).forEach((file) ->
                    {
                        String relative = structures.relativize(file).toString().replace(java.io.File.separatorChar, '/');

                        relative = relative.substring(0, relative.length() - EXTENSION.length());
                        ids.add(namespace.getFileName() + ":" + relative);
                    });
                }
                catch (Exception e)
                {
                    e.printStackTrace();
                }
            });
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    public static StructureRenderData get(String id)
    {
        checkServer();

        if (id != null && id.startsWith(PREVIEW_PREFIX))
        {
            return preview != null && preview.id.equals(id) ? preview : null;
        }

        if (id == null || id.isEmpty() || FAILED.contains(id))
        {
            return null;
        }

        SoftReference<StructureRenderData> cached = CACHE.get(id);
        StructureRenderData data = cached == null ? null : cached.get();

        if (data != null)
        {
            return data;
        }

        try
        {
            NbtCompound root = id.startsWith(ASSETS_PREFIX) ? readAsset(id) : readGenerated(id);

            if (root == null)
            {
                FAILED.add(id);

                return null;
            }

            data = StructureRenderData.parse(id, root);
            CACHE.put(id, new SoftReference<>(data));

            return data;
        }
        catch (Exception e)
        {
            e.printStackTrace();
            FAILED.add(id);

            return null;
        }
    }

    private static NbtCompound readAsset(String id) throws Exception
    {
        Link link = toAssetLink(id);

        if (link.path.contains("..") || !BBSMod.getProvider().hasAsset(link))
        {
            return null;
        }

        try (InputStream stream = BBSMod.getProvider().getAsset(link))
        {
            //? if >=1.21 {
            return NbtIo.readCompressed(stream, NbtSizeTracker.ofUnlimitedBytes());
            //?} else if >=1.20.4 {
            /*return NbtIo.readCompressed(stream, NbtTagSizeTracker.ofUnlimitedBytes());
            *///?} else {
            /*return NbtIo.readCompressed(stream);
            *///?}
        }
    }

    private static NbtCompound readGenerated(String id) throws Exception
    {
        Path generated = getGeneratedPath();

        if (generated == null)
        {
            return null;
        }

        int colon = id.indexOf(':');
        String namespace = colon < 0 ? "minecraft" : id.substring(0, colon);
        String path = colon < 0 ? id : id.substring(colon + 1);

        Path file = generated.resolve(namespace).resolve("structures").resolve(path + EXTENSION).normalize();

        if (!file.startsWith(generated.normalize()) || !Files.isRegularFile(file))
        {
            return null;
        }

        //? if >=1.21 {
        return NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        //?} else if >=1.20.4 {
        /*return NbtIo.readCompressed(file, NbtTagSizeTracker.ofUnlimitedBytes());
        *///?} else {
        /*return NbtIo.readCompressed(file.toFile());
        *///?}
    }
}
