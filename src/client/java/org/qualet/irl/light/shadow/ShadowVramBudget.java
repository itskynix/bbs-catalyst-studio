package org.qualet.irl.light.shadow;

public final class ShadowVramBudget
{
    private static final int NVX_CURRENT_AVAILABLE = 0x9049;
    private static Boolean nvxMemoryInfo;

    private static final long RESERVE_BYTES =
        Long.getLong("irlite.shadowVramReserveMb", 2560L) << 20;

    private static final long FORCED_FREE_BYTES;

    static final long FALLBACK_CHAIN_BYTES = 3072L << 20;

    private static final int[] CHUNK = { 2, 3, 4 };

    private static final int[] approvedBlocks = { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE };

    static
    {
        long forcedMb = Long.getLong("irlite.shadowVramBudgetMb", -1L);
        FORCED_FREE_BYTES = forcedMb > 0 ? forcedMb << 20 : -1L;
    }

    private ShadowVramBudget()
    {}

    static long freeVramBytes()
    {
        if (FORCED_FREE_BYTES > 0)
        {
            return FORCED_FREE_BYTES;
        }
        try
        {
            if (nvxMemoryInfo == null)
            {
                nvxMemoryInfo = org.lwjgl.opengl.GL.getCapabilities().GL_NVX_gpu_memory_info;
            }
            if (nvxMemoryInfo)
            {
                return (org.lwjgl.opengl.GL11.glGetInteger(NVX_CURRENT_AVAILABLE) & 0xffffffffL) << 10;
            }
        }
        catch (Throwable ignored)
        {
        }
        return -1L;
    }

    static long chainBudgetBytes(long residentSameChainBytes)
    {
        long free = freeVramBytes();
        if (free < 0)
        {
            return -1L;
        }
        return Math.max(0L, (free + residentSameChainBytes - RESERVE_BYTES) / 2L);
    }

    private static int faceLevels(int face)
    {
        return Integer.numberOfTrailingZeros(Integer.highestOneBit(face));
    }

    static long pointTierBlockBytes(int tier, int t0Face)
    {
        int face = t0Face >> tier;
        int base = face / 2;
        int levels = faceLevels(face);
        return (ShadowAllocLog.mipChainBytes(base, levels, 8L)
              + ShadowAllocLog.mipChainBytes(base, levels, 16L)) * 6L;
    }

    public static long pointMinFootprintBytes(int t0Face)
    {
        long side = 6L * t0Face;
        long depth = 2L * side * side * 4L;
        long tier0 = pointTierBlockBytes(0, t0Face) * PointDepthAtlas.tierBlockCount(0);
        long half = t0Face / 2;
        long temp = half * half * 6L * 16L;
        return depth + tier0 + temp;
    }

    public static long spotFullFootprintBytes(int tile, int evsmShift)
    {
        long atlas = 4L * tile;
        long depth = 2L * atlas * atlas * 4L;
        int pyrBase = (int) (atlas / 2L);
        long pyr = ShadowAllocLog.mipChainBytes(pyrBase, pyrBase, faceLevels(pyrBase) + 1, 8L);
        int evsmBase = (int) (atlas >> evsmShift);
        int evsmLevels = Math.max(1, faceLevels(tile) - evsmShift + 1);
        long evsm = ShadowAllocLog.mipChainBytes(evsmBase, evsmBase, evsmLevels, 16L);
        long scratchSide = Math.max(1, tile >> evsmShift);
        long scratch = 2L * scratchSide * scratchSide * 16L;
        return depth + pyr + evsm + scratch;
    }

    public static void updatePointCaps()
    {
        boolean fullyBacked = true;
        for (int t = 0; t < 3; t++)
        {
            int full = PointDepthAtlas.tierBlockCount(t);
            if (physicalPointBlocks(t) < full)
            {
                fullyBacked = false;
            }
            else
            {
                approvedBlocks[t] = full;
            }
        }
        if (fullyBacked)
        {
            return;
        }
        int t0Face = PointDepthAtlas.getTileSize();
        long free = freeVramBytes();
        long headroom = free < 0 ? Long.MAX_VALUE / 4 : free - RESERVE_BYTES;
        long half = t0Face / 2;
        long tempBytes = half * half * 6L * 16L;
        boolean tempCharged = false;
        for (int t = 0; t < 3; t++)
        {
            tempCharged |= physicalPointBlocks(t) > 0;
        }
        for (int t = 0; t < 3; t++)
        {
            int full = PointDepthAtlas.tierBlockCount(t);
            int phys = physicalPointBlocks(t);
            if (phys >= full)
            {
                approvedBlocks[t] = full;
                continue;
            }
            long blockBytes = pointTierBlockBytes(t, t0Face);
            int floor = Math.min(full, Math.max(phys, ShadowBaker.ownedPointBlocks(t)));
            long committed = (long) (floor - phys) * blockBytes;
            if (floor > phys && !tempCharged)
            {
                committed += tempBytes;
                tempCharged = true;
            }
            headroom -= committed;
            int target = Math.min(full, Math.max(floor, phys + CHUNK[t]));
            long cost = (long) (target - floor) * blockBytes;
            if (target > phys && !tempCharged)
            {
                cost += tempBytes;
            }
            if (headroom >= cost)
            {
                approvedBlocks[t] = target;
                headroom -= cost;
                if (target > phys)
                {
                    tempCharged = true;
                }
            }
            else
            {
                approvedBlocks[t] = floor;
            }
        }
    }

    public static int approvedPointBlocks(int t)
    {
        return Math.min(approvedBlocks[t], PointDepthAtlas.tierBlockCount(t));
    }

    private static int physicalPointBlocks(int t)
    {
        int full = PointDepthAtlas.tierBlockCount(t);
        int pyr = PointShadowPyramid.inert() ? full : PointShadowPyramid.allocatedBlocks(t);
        int ev = PointShadowEvsm.inert() ? full : PointShadowEvsm.allocatedBlocks(t);
        return Math.min(pyr, ev);
    }
}
