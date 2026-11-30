package org.qualet.irl.light;

public final class LightRegistry
{
    private static final int MAX = LightBuffer.MAX_LIGHTS;

    private static final int[] type = new int[MAX];
    private static final LightProfile[] profiles = new LightProfile[MAX];
    private static final boolean[] hasProfile = new boolean[MAX];
    private static final double[] px = new double[MAX];
    private static final double[] py = new double[MAX];
    private static final double[] pz = new double[MAX];
    private static final float[] cr = new float[MAX];
    private static final float[] cg = new float[MAX];
    private static final float[] cb = new float[MAX];
    private static final float[] intensity = new float[MAX];
    private static final float[] radius = new float[MAX];
    private static final float[] dx = new float[MAX];
    private static final float[] dy = new float[MAX];
    private static final float[] dz = new float[MAX];
    private static final float[] cosOuter = new float[MAX];
    private static final float[] cosInner = new float[MAX];
    private static final boolean[] entitiesOnly = new boolean[MAX];
    private static final boolean[] blocksOnly = new boolean[MAX];
    private static final float[] anisotropy = new float[MAX];
    private static final float[] density = new float[MAX];
    private static final float[] beam = new float[MAX];
    private static final float[] bulbSize = new float[MAX];
    private static final float[] cookieLayer = new float[MAX];
    private static final float[] cookieRot = new float[MAX];
    private static final float[] cookieScale = new float[MAX];
    private static final float[] cookieFlags = new float[MAX];
    private static final boolean[] shadows = new boolean[MAX];
    private static final int[] shadowTile = new int[MAX];
    private static final long[] id = new long[MAX];

    private static final int HASH_CAP = 4096;
    private static final long[] keys = new long[HASH_CAP];
    private static final int[] slots = new int[HASH_CAP];
    private static final int[] stamp = new int[HASH_CAP];
    private static int generation = 1;

    private static int count;

    private static final int[] order = new int[MAX];
    private static final int[] orderScratch = new int[MAX];
    private static final double[] priorityScore = new double[MAX];
    private static int orderedCount = -1;

    private static final double HYSTERESIS = 8.0;

    private static final double BEAM_BONUS = 64.0;

    private static int uploadCap = 0;

    private static final long[] uploadedIds = new long[MAX];
    private static int uploadedCount;

    private LightRegistry()
    {}

    public static void registerPoint(float x, float y, float z, float r, float g, float b, float in, float rad, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, long identity)
    {
        registerPoint((double) x, (double) y, (double) z, r, g, b, in, rad, eOnly, bOnly, aniso, dens, bm, bulb, castsShadows, identity);
    }

    public static void registerPoint(double x, double y, double z, float r, float g, float b, float in, float rad, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, long identity)
    {
        int i = slot(identity);
        if (i < 0)
        {
            return;
        }

        type[i] = 0;
        hasProfile[i] = false;
        px[i] = x; py[i] = y; pz[i] = z;
        cr[i] = r; cg[i] = g; cb[i] = b;
        intensity[i] = in; radius[i] = rad;
        dx[i] = 0F; dy[i] = 0F; dz[i] = 0F;
        cosOuter[i] = 1F; cosInner[i] = 1F;
        entitiesOnly[i] = eOnly; blocksOnly[i] = bOnly;
        anisotropy[i] = aniso; density[i] = dens; beam[i] = bm;
        bulbSize[i] = bulb; shadows[i] = castsShadows;
    }

    public static void registerSpot(float x, float y, float z, float ndx, float ndy, float ndz, float r, float g, float b, float in, float range, float cosO, float cosI, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, long identity)
    {
        registerSpot(x, y, z, ndx, ndy, ndz, r, g, b, in, range, cosO, cosI, eOnly, bOnly, aniso, dens, bm, bulb, castsShadows, -1F, 0F, 1F, 0F, identity);
    }

    public static void registerSpot(double x, double y, double z, float ndx, float ndy, float ndz, float r, float g, float b, float in, float range, float cosO, float cosI, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, long identity)
    {
        registerSpot(x, y, z, ndx, ndy, ndz, r, g, b, in, range, cosO, cosI, eOnly, bOnly, aniso, dens, bm, bulb, castsShadows, -1F, 0F, 1F, 0F, identity);
    }

    public static void registerSpot(float x, float y, float z, float ndx, float ndy, float ndz, float r, float g, float b, float in, float range, float cosO, float cosI, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, float cLayer, float cRot, float cScale, float cFlags, long identity)
    {
        registerSpot((double) x, (double) y, (double) z, ndx, ndy, ndz, r, g, b, in, range, cosO, cosI, eOnly, bOnly, aniso, dens, bm, bulb, castsShadows, cLayer, cRot, cScale, cFlags, identity);
    }

    public static void registerSpot(double x, double y, double z, float ndx, float ndy, float ndz, float r, float g, float b, float in, float range, float cosO, float cosI, boolean eOnly, boolean bOnly, float aniso, float dens, float bm, float bulb, boolean castsShadows, float cLayer, float cRot, float cScale, float cFlags, long identity)
    {
        int i = slot(identity);
        if (i < 0)
        {
            return;
        }

        type[i] = 1;
        hasProfile[i] = false;
        px[i] = x; py[i] = y; pz[i] = z;
        cr[i] = r; cg[i] = g; cb[i] = b;
        intensity[i] = in; radius[i] = range;
        dx[i] = ndx; dy[i] = ndy; dz[i] = ndz;
        cosOuter[i] = cosO; cosInner[i] = cosI;
        entitiesOnly[i] = eOnly; blocksOnly[i] = bOnly;
        anisotropy[i] = aniso; density[i] = dens; beam[i] = bm;
        bulbSize[i] = bulb; shadows[i] = castsShadows;
        cookieLayer[i] = cLayer; cookieRot[i] = cRot; cookieScale[i] = cScale; cookieFlags[i] = cFlags;
    }

    private static int slot(long identity)
    {
        final int mask = HASH_CAP - 1;
        int j = mix64(identity) & mask;
        for (int probe = 0; probe < HASH_CAP; probe++)
        {
            if (stamp[j] != generation)
            {
                if (count >= MAX)
                {
                    return -1;
                }

                int i = count++;
                id[i] = identity;
                shadowTile[i] = -1;
                cookieLayer[i] = -1F;
                cookieScale[i] = 1F;

                keys[j] = identity;
                slots[j] = i;
                stamp[j] = generation;
                return i;
            }
            if (keys[j] == identity)
            {
                return slots[j];
            }
            j = (j + 1) & mask;
        }
        return -1;
    }

    private static int mix64(long k)
    {
        k ^= k >>> 33;
        k *= 0xff51afd7ed558ccdL;
        k ^= k >>> 33;
        k *= 0xc4ceb9fe1a85ec53L;
        k ^= k >>> 33;
        return (int) k;
    }

    public static void setProfile(long identity, LightProfile profile)
    {
        int j = mix64(identity) & (HASH_CAP - 1);
        for (int probe = 0; probe < HASH_CAP && stamp[j] == generation; probe++)
        {
            if (keys[j] == identity)
            {
                int i = slots[j];
                hasProfile[i] = profile != null;
                if (profile != null)
                {
                    if (profiles[i] == null) profiles[i] = new LightProfile();
                    profiles[i].copyFrom(profile);
                }
                return;
            }
            j = (j + 1) & (HASH_CAP - 1);
        }
    }

    public static int getCount()
    {
        return count;
    }

    public static int getType(int i)
    {
        return type[i];
    }

    public static float getX(int i) { return (float) px[i]; }
    public static float getY(int i) { return (float) py[i]; }
    public static float getZ(int i) { return (float) pz[i]; }

    public static double getXd(int i) { return px[i]; }
    public static double getYd(int i) { return py[i]; }
    public static double getZd(int i) { return pz[i]; }
    public static float getDirX(int i) { return dx[i]; }
    public static float getDirY(int i) { return dy[i]; }
    public static float getDirZ(int i) { return dz[i]; }
    public static float getRange(int i) { return radius[i]; }
    public static float getCosOuter(int i) { return cosOuter[i]; }
    public static boolean getShadows(int i) { return shadows[i]; }

    public static long getId(int i) { return id[i]; }

    private static final int SHADOW_PENDING = -2;

    public static void setShadowTile(int i, int tile)
    {
        if (i >= 0 && i < count)
        {
            shadowTile[i] = tile;
        }
    }

    public static void setShadowPending(int i)
    {
        if (i >= 0 && i < count)
        {
            shadowTile[i] = SHADOW_PENDING;
        }
    }

    public static void clear()
    {
        count = 0;
        orderedCount = -1;
        uploadedCount = 0;
        resetIndex();
    }

    private static void resetIndex()
    {
        if (generation == Integer.MAX_VALUE)
        {
            java.util.Arrays.fill(stamp, 0);
            generation = 1;
        }
        else
        {
            generation++;
        }
    }

    public static void prioritize(double camX, double camY, double camZ)
    {
        buildOrder(camX, camY, camZ);
    }

    public static int orderedIndex(int k)
    {
        return orderedCount == count ? order[k] : k;
    }

    public static void setUploadCap(int cap)
    {
        uploadCap = cap;
    }

    public static int getUploadedCount()
    {
        return uploadedCount;
    }

    private static void buildOrder(double camX, double camY, double camZ)
    {
        int n = count;
        for (int i = 0; i < n; i++)
        {
            double ddx = px[i] - camX;
            double ddy = py[i] - camY;
            double ddz = pz[i] - camZ;
            double s = Math.sqrt(ddx * ddx + ddy * ddy + ddz * ddz) - radius[i];
            if (s < 0.0)
            {
                s = 0.0;
            }
            if (wasUploaded(id[i]))
            {
                s -= HYSTERESIS;
            }
            if (beam[i] > 0.0F)
            {
                s -= BEAM_BONUS;
            }
            priorityScore[i] = s;
            order[i] = i;
        }
        sortOrder(n);
        orderedCount = n;
    }

    private static boolean wasUploaded(long identity)
    {
        return uploadedCount > 0 && java.util.Arrays.binarySearch(uploadedIds, 0, uploadedCount, identity) >= 0;
    }

    private static void sortOrder(int n)
    {
        for (int width = 1; width < n; width <<= 1)
        {
            for (int lo = 0; lo < n; lo += width << 1)
            {
                int mid = Math.min(lo + width, n);
                int hi = Math.min(lo + (width << 1), n);
                mergeRuns(lo, mid, hi);
            }
        }
    }

    private static void mergeRuns(int lo, int mid, int hi)
    {
        int i = lo, j = mid, k = lo;
        while (i < mid && j < hi)
        {
            orderScratch[k++] = precedes(order[i], order[j]) ? order[i++] : order[j++];
        }
        while (i < mid)
        {
            orderScratch[k++] = order[i++];
        }
        while (j < hi)
        {
            orderScratch[k++] = order[j++];
        }
        System.arraycopy(orderScratch, lo, order, lo, hi - lo);
    }

    private static boolean precedes(int a, int b)
    {
        double sa = priorityScore[a], sb = priorityScore[b];
        if (sa != sb)
        {
            return sa < sb;
        }
        return id[a] <= id[b];
    }

    public static void flush()
    {
        flush(0.0, 0.0, 0.0);
    }

    public static void flush(double originX, double originY, double originZ)
    {
        VlGlobalsBuffer.setOrigin(originX, originY, originZ);

        LightBuffer.begin();
        ClusterGridBuffer.begin();

        if (orderedCount != count)
        {
            buildOrder(originX, originY, originZ);
        }

        int cap = uploadCap <= 0 ? count : Math.min(count, uploadCap);
        uploadedCount = 0;

        for (int k = 0; k < cap; k++)
        {
            int i = orderedIndex(k);

            if (shadowTile[i] == SHADOW_PENDING)
            {
                continue;
            }

            float lightMask = entitiesOnly[i] ? 1F : (blocksOnly[i] ? 2F : 0F);

            float rx = (float) (px[i] - originX);
            float ry = (float) (py[i] - originY);
            float rz = (float) (pz[i] - originZ);

            if (type[i] == 0)
            {
                LightBuffer.addPoint(rx, ry, rz, cr[i], cg[i], cb[i], intensity[i], radius[i], lightMask, anisotropy[i], density[i], beam[i], (float) shadowTile[i], bulbSize[i]);
            }
            else
            {
                LightBuffer.addSpot(rx, ry, rz, dx[i], dy[i], dz[i], cr[i], cg[i], cb[i], intensity[i], radius[i], cosOuter[i], cosInner[i], lightMask, anisotropy[i], density[i], beam[i], (float) shadowTile[i], bulbSize[i], cookieLayer[i], cookieRot[i], cookieScale[i], cookieFlags[i]);
            }

            if (uploadedCount < ClusterGridBuffer.WIDE_LIGHTS)
            {
                ClusterGridBuffer.record(uploadedCount, rx, ry, rz, radius[i]);
            }

            uploadedIds[uploadedCount++] = id[i];
            LightBuffer.addProfile(hasProfile[i] ? profiles[i] : null);
        }

        ClusterGridBuffer.markSnapshotFresh();

        LightBuffer.upload();

        java.util.Arrays.sort(uploadedIds, 0, uploadedCount);

        count = 0;
        orderedCount = -1;
        resetIndex();
    }
}
