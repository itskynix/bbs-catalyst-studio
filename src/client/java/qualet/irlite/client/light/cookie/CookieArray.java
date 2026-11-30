package qualet.irlite.client.light.cookie;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.Link;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryUtil;
import org.qualet.irl.light.CookieArrayBase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public final class CookieArray extends CookieArrayBase
{
    private static final Logger LOG = LoggerFactory.getLogger("irlite");

    public static final int RES = CookieArrayBase.RES;
    public static final int MAX_LAYERS = 32;

    private static final CookieArray INSTANCE = new CookieArray();

    private final Map<String, Integer> layerByKey = new HashMap<>();
    private final long[] lastUse = new long[MAX_LAYERS];
    private final Set<String> failed = new HashSet<>();
    private long useCounter = 0;
    private int nextLayer = 0;

    private CookieArray()
    {
        super(MAX_LAYERS);
    }

    public static int getGlTextureId()
    {
        return INSTANCE.textureId();
    }

    public static int resolve(Link link)
    {
        return INSTANCE.resolve0(link);
    }

    private int resolve0(Link link)
    {
        if (link == null)
        {
            return -1;
        }
        String key = link.toString();
        if (key.isEmpty())
        {
            return -1;
        }
        Integer cached = layerByKey.get(key);
        if (cached != null)
        {
            lastUse[cached] = ++useCounter;
            return cached;
        }
        if (failed.contains(key))
        {
            return -1;
        }

        ByteBuffer pixels = decode(link, key);
        if (pixels == null)
        {
            failed.add(key);
            return -1;
        }
        try
        {
            int layer = (nextLayer < MAX_LAYERS) ? nextLayer++ : evictLru();
            uploadLayer(pixels, layer);
            layerByKey.put(key, layer);
            lastUse[layer] = ++useCounter;
            LOG.debug("Cookie loaded '{}' -> layer {}", key, layer);
            return layer;
        }
        finally
        {
            MemoryUtil.memFree(pixels);
        }
    }

    private int evictLru()
    {
        String lruKey = null;
        long lruStamp = Long.MAX_VALUE;
        for (Map.Entry<String, Integer> e : layerByKey.entrySet())
        {
            long stamp = lastUse[e.getValue()];
            if (stamp < lruStamp)
            {
                lruStamp = stamp;
                lruKey = e.getKey();
            }
        }
        int layer = layerByKey.remove(lruKey);
        LOG.debug("Cookie evicted '{}' (array full) -> reusing layer {}", lruKey, layer);
        return layer;
    }

    private ByteBuffer decode(Link link, String key)
    {
        byte[] raw;
        try (InputStream in = BBSMod.getProvider().getAsset(link))
        {
            raw = in.readAllBytes();
        }
        catch (Exception e)
        {
            LOG.warn("Cookie asset read failed: {}", key, e);
            return null;
        }

        ByteBuffer pixels = CookieArrayBase.decode(raw);
        if (pixels == null)
        {
            LOG.warn("Cookie decode failed: {} ({})", key, STBImage.stbi_failure_reason());
        }
        return pixels;
    }

    public static void reload()
    {
        INSTANCE.reload0();
    }

    private void reload0()
    {
        layerByKey.clear();
        Arrays.fill(lastUse, 0L);
        failed.clear();
        useCounter = 0;
        nextLayer = 0;
        deleteTexture();
    }

    public static void delete()
    {
        INSTANCE.deleteTexture();
    }
}
