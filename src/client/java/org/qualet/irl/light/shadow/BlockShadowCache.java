package org.qualet.irl.light.shadow;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;

import java.util.List;

public final class BlockShadowCache
{
    private static final long EMPTY = 0L;

    private static final class CacheEntry
    {
        long hash;
        List<BlockShadowEntry> list;
        long[] sectionKeys;
        float cx, cy, cz, cr;
        int hostX, hostY, hostZ;
        int minSx, minSy, minSz, maxSx, maxSy, maxSz;
    }

    private static final Long2ObjectOpenHashMap<CacheEntry> byId = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<LongOpenHashSet> sectionToLightIds = new Long2ObjectOpenHashMap<>();

    private BlockShadowCache()
    {
    }

    private static final float SNAP_PAD = 0.87f;

    public static List<BlockShadowEntry> getOrCompute(long id, ClientWorld world,
                                                      float lx, float ly, float lz, float radius)
    {
        float cx = Math.round(lx);
        float cy = Math.round(ly);
        float cz = Math.round(lz);
        float cr = (float) Math.ceil(radius) + SNAP_PAD;
        int hostX = (int) Math.floor(lx);
        int hostY = (int) Math.floor(ly);
        int hostZ = (int) Math.floor(lz);

        long h = hash(cx, cy, cz, cr);
        CacheEntry e = byId.get(id);
        if (e != null && e.hash == h && e.list != null
            && e.hostX == hostX && e.hostY == hostY && e.hostZ == hostZ)
        {
            return e.list;
        }

        List<BlockShadowEntry> fresh = BlockShadowCollector.collectForLight(world, cx, cy, cz, cr, hostX, hostY, hostZ);
        if (e == null)
        {
            e = new CacheEntry();
            byId.put(id, e);
        }
        e.list = fresh;
        e.hash = h;
        e.cx = cx;
        e.cy = cy;
        e.cz = cz;
        e.cr = cr;
        e.hostX = hostX;
        e.hostY = hostY;
        e.hostZ = hostZ;
        rebuildSectionIndex(id, e, cx, cy, cz, cr);
        return fresh;
    }

    public static boolean invalidateAt(BlockPos pos)
    {
        LongOpenHashSet ids = idsCovering(pos);
        if (ids == null)
        {
            return false;
        }
        return invalidateSphere(ids, pos);
    }

    public static boolean invalidateChange(BlockView world, BlockPos pos,
                                           BlockState oldState, BlockState newState)
    {
        LongOpenHashSet ids = idsCovering(pos);
        if (ids == null)
        {
            return false;
        }
        if (BlockShadowCollector.sameSilhouette(world, pos, oldState, newState))
        {
            return false;
        }
        return invalidateSphere(ids, pos);
    }

    private static LongOpenHashSet idsCovering(BlockPos pos)
    {
        long key = sectionKey(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4);
        LongOpenHashSet ids = sectionToLightIds.get(key);
        return (ids == null || ids.isEmpty()) ? null : ids;
    }

    private static boolean invalidateSphere(LongOpenHashSet ids, BlockPos pos)
    {
        float bx = pos.getX() + 0.5f;
        float by = pos.getY() + 0.5f;
        float bz = pos.getZ() + 0.5f;
        boolean any = false;
        for (LongIterator it = ids.iterator(); it.hasNext(); )
        {
            CacheEntry e = byId.get(it.nextLong());
            if (e == null)
            {
                continue;
            }
            float dx = bx - e.cx, dy = by - e.cy, dz = bz - e.cz;
            if (dx * dx + dy * dy + dz * dz > e.cr * e.cr)
            {
                continue;
            }
            e.hash = EMPTY;
            any = true;
        }
        return any;
    }

    public static void retainOnly(LongSet liveIds)
    {
        if (byId.isEmpty())
        {
            return;
        }
        ObjectIterator<Long2ObjectMap.Entry<CacheEntry>> it = byId.long2ObjectEntrySet().iterator();
        while (it.hasNext())
        {
            Long2ObjectMap.Entry<CacheEntry> me = it.next();
            if (!liveIds.contains(me.getLongKey()))
            {
                removeSectionKeys(me.getLongKey(), me.getValue().sectionKeys);
                it.remove();
            }
        }
    }

    private static long hash(float x, float y, float z, float r)
    {
        long h = 1469598103934665603L;
        h = (h ^ Float.floatToRawIntBits(x)) * 1099511628211L;
        h = (h ^ Float.floatToRawIntBits(y)) * 1099511628211L;
        h = (h ^ Float.floatToRawIntBits(z)) * 1099511628211L;
        h = (h ^ Float.floatToRawIntBits(r)) * 1099511628211L;
        return h == EMPTY ? 1L : h;
    }

    private static long sectionKey(int sx, int sy, int sz)
    {
        return ((long) (sx & 0x1FFFFF))
            | (((long) (sy & 0x1FFFFF)) << 21)
            | (((long) (sz & 0x1FFFFF)) << 42);
    }

    private static long[] computeSections(int minSx, int minSy, int minSz,
                                          int maxSx, int maxSy, int maxSz)
    {
        int spanX = maxSx - minSx + 1;
        int spanY = maxSy - minSy + 1;
        int spanZ = maxSz - minSz + 1;
        long[] keys = new long[spanX * spanY * spanZ];
        int k = 0;
        for (int sx = minSx; sx <= maxSx; sx++)
        {
            for (int sy = minSy; sy <= maxSy; sy++)
            {
                for (int sz = minSz; sz <= maxSz; sz++)
                {
                    keys[k++] = sectionKey(sx, sy, sz);
                }
            }
        }
        return keys;
    }

    private static void rebuildSectionIndex(long id, CacheEntry e, float lx, float ly, float lz, float r)
    {
        int minSx = ((int) Math.floor(lx - r)) >> 4;
        int minSy = ((int) Math.floor(ly - r)) >> 4;
        int minSz = ((int) Math.floor(lz - r)) >> 4;
        int maxSx = ((int) Math.floor(lx + r)) >> 4;
        int maxSy = ((int) Math.floor(ly + r)) >> 4;
        int maxSz = ((int) Math.floor(lz + r)) >> 4;
        if (e.sectionKeys != null && e.minSx == minSx && e.minSy == minSy && e.minSz == minSz
            && e.maxSx == maxSx && e.maxSy == maxSy && e.maxSz == maxSz)
        {
            return;
        }

        if (e.sectionKeys != null)
        {
            removeSectionKeys(id, e.sectionKeys);
        }
        long[] newKeys = computeSections(minSx, minSy, minSz, maxSx, maxSy, maxSz);
        for (long key : newKeys)
        {
            LongOpenHashSet s = sectionToLightIds.get(key);
            if (s == null)
            {
                s = new LongOpenHashSet(4);
                sectionToLightIds.put(key, s);
            }
            s.add(id);
        }
        e.sectionKeys = newKeys;
        e.minSx = minSx;
        e.minSy = minSy;
        e.minSz = minSz;
        e.maxSx = maxSx;
        e.maxSy = maxSy;
        e.maxSz = maxSz;
    }

    private static void removeSectionKeys(long id, long[] keys)
    {
        if (keys == null)
        {
            return;
        }
        for (long key : keys)
        {
            LongOpenHashSet s = sectionToLightIds.get(key);
            if (s != null)
            {
                s.remove(id);
                if (s.isEmpty())
                {
                    sectionToLightIds.remove(key);
                }
            }
        }
    }
}
