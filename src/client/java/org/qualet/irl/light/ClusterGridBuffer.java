package org.qualet.irl.light;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Arrays;

public final class ClusterGridBuffer
{
    public static final int BINDING = 6;
    public static final int GRID_X = 32;
    public static final int GRID_Y = 18;
    public static final int MASK_LIGHTS = 64;
    public static final int WIDE_WORDS = (LightBuffer.MAX_LIGHTS + 31) / 32;
    public static final int WIDE_LIGHTS = WIDE_WORDS * 32;
    public static final float NEAR = 0.05F;

    private static final int TILE_COUNT = GRID_X * GRID_Y;
    private static final int HEADER_BYTES = 16;
    private static final int MASK_BYTES = TILE_COUNT * 8;
    private static final int WIDE_BYTES = TILE_COUNT * WIDE_WORDS * 4;
    private static final int CAPACITY = HEADER_BYTES + MASK_BYTES + WIDE_BYTES;

    private static final float INSIDE_SLACK = 1.05F;
    private static final float NEAR_FLOOD_MARGIN = 1.0F;
    private static final int TILE_SLACK = 1;

    private static int ssbo = 0;
    private static ByteBuffer scratch = null;
    private static java.nio.IntBuffer wideView = null;
    private static boolean initialized = false;

    private static boolean enabled = !Boolean.getBoolean("irlite.noClustering");

    private static final float[] snapRx = new float[WIDE_LIGHTS];
    private static final float[] snapRy = new float[WIDE_LIGHTS];
    private static final float[] snapRz = new float[WIDE_LIGHTS];
    private static final float[] snapRadius = new float[WIDE_LIGHTS];
    private static int snapCount = 0;
    private static boolean snapshotFresh = false;

    private static final int[] maskX = new int[TILE_COUNT];
    private static final int[] maskY = new int[TILE_COUNT];
    private static final int[] wide = new int[TILE_COUNT * WIDE_WORDS];
    private static int activeWords = 1;
    private static final int[] floodWords = new int[WIDE_WORDS];

    private static final Vector4f v4 = new Vector4f();

    private static final int STATE_NEVER = -1;
    private static final int STATE_EMPTY = 0;
    private static final int STATE_ACTIVE = 1;
    private static int lastUploadState = STATE_NEVER;

    private ClusterGridBuffer()
    {}

    private static void init()
    {
        if (initialized)
        {
            return;
        }

        ssbo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, ssbo);
        GL15.glBufferData(GL43.GL_SHADER_STORAGE_BUFFER, CAPACITY, GL15.GL_DYNAMIC_DRAW);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);

        scratch = MemoryUtil.memAlloc(CAPACITY);
        scratch.position(HEADER_BYTES + MASK_BYTES);
        wideView = scratch.asIntBuffer();
        scratch.clear();

        initialized = true;
    }

    public static void setEnabled(boolean value)
    {
        enabled = value;
        if (!value)
        {
            begin();
        }
    }

    public static boolean isEnabled()
    {
        return enabled;
    }

    public static void begin()
    {
        snapCount = 0;
        snapshotFresh = false;
    }

    public static void record(int bit, float rx, float ry, float rz, float radius)
    {
        if (!enabled || bit < 0 || bit >= WIDE_LIGHTS)
        {
            return;
        }

        snapRx[bit] = rx;
        snapRy[bit] = ry;
        snapRz[bit] = rz;
        snapRadius[bit] = radius;
        if (bit + 1 > snapCount)
        {
            snapCount = bit + 1;
        }
    }

    public static void markSnapshotFresh()
    {
        if (enabled)
        {
            snapshotFresh = true;
        }
    }

    public static boolean hasFreshSnapshot()
    {
        return snapshotFresh;
    }

    public static void buildAndUpload(Matrix4f modelView, Matrix4f projection)
    {
        init();

        Arrays.fill(maskX, 0);
        Arrays.fill(maskY, 0);
        activeWords = Math.max(1, (snapCount + 31) / 32);
        Arrays.fill(wide, 0, TILE_COUNT * activeWords, 0);
        Arrays.fill(floodWords, 0, activeWords, 0);

        for (int b = 0; b < snapCount; b++)
        {
            rasterizeLight(b, modelView, projection);
        }
        applyFloodWords();

        writeAndUpload(1);
        lastUploadState = STATE_ACTIVE;
        snapshotFresh = false;
    }

    private static void rasterizeLight(int bit, Matrix4f modelView, Matrix4f projection)
    {
        float r = snapRadius[bit];

        v4.set(snapRx[bit], snapRy[bit], snapRz[bit], 1F);
        modelView.transform(v4);
        float vx = v4.x, vy = v4.y, vz = v4.z;

        float len = (float) Math.sqrt(vx * vx + vy * vy + vz * vz);
        if (len <= r * INSIDE_SLACK + NEAR_FLOOD_MARGIN)
        {
            setAllTiles(bit);
            return;
        }

        float d = -vz;
        if (d + r < NEAR)
        {
            return;
        }

        if (d - r <= NEAR)
        {
            setAllTiles(bit);
            return;
        }

        float minNdcX = Float.POSITIVE_INFINITY, maxNdcX = Float.NEGATIVE_INFINITY;
        float minNdcY = Float.POSITIVE_INFINITY, maxNdcY = Float.NEGATIVE_INFINITY;
        for (int c = 0; c < 8; c++)
        {
            float cx = vx + ((c & 1) == 0 ? -r : r);
            float cy = vy + ((c & 2) == 0 ? -r : r);
            float cz = vz + ((c & 4) == 0 ? -r : r);
            v4.set(cx, cy, cz, 1F);
            projection.transform(v4);
            float inv = 1F / v4.w;
            float ndcX = v4.x * inv;
            float ndcY = v4.y * inv;
            if (ndcX < minNdcX) minNdcX = ndcX;
            if (ndcX > maxNdcX) maxNdcX = ndcX;
            if (ndcY < minNdcY) minNdcY = ndcY;
            if (ndcY > maxNdcY) maxNdcY = ndcY;
        }

        float minU = minNdcX * 0.5F + 0.5F;
        float maxU = maxNdcX * 0.5F + 0.5F;
        float minV = minNdcY * 0.5F + 0.5F;
        float maxV = maxNdcY * 0.5F + 0.5F;

        if (maxU < 0F || minU > 1F || maxV < 0F || minV > 1F)
        {
            return;
        }

        int tx0 = (int) Math.floor(minU * GRID_X) - TILE_SLACK;
        int tx1 = (int) Math.floor(maxU * GRID_X) + TILE_SLACK;
        int ty0 = (int) Math.floor(minV * GRID_Y) - TILE_SLACK;
        int ty1 = (int) Math.floor(maxV * GRID_Y) + TILE_SLACK;

        if (tx0 < 0) tx0 = 0;
        if (ty0 < 0) ty0 = 0;
        if (tx1 > GRID_X - 1) tx1 = GRID_X - 1;
        if (ty1 > GRID_Y - 1) ty1 = GRID_Y - 1;

        int word = bit >> 5;
        int m = 1 << (bit & 31);
        for (int ty = ty0; ty <= ty1; ty++)
        {
            int row = ty * GRID_X;
            for (int tx = tx0; tx <= tx1; tx++)
            {
                setTileBit(row + tx, word, bit, m);
            }
        }
    }

    private static void setAllTiles(int bit)
    {
        floodWords[bit >> 5] |= 1 << (bit & 31);
    }

    private static void applyFloodWords()
    {
        for (int word = 0; word < activeWords; word++)
        {
            int mask = floodWords[word];
            if (mask == 0)
            {
                continue;
            }
            for (int t = 0; t < TILE_COUNT; t++)
            {
                wide[t * activeWords + word] |= mask;
                if (word == 0)
                {
                    maskX[t] |= mask;
                }
                else if (word == 1)
                {
                    maskY[t] |= mask;
                }
            }
        }
    }

    private static void setTileBit(int t, int word, int bit, int m)
    {
        wide[t * activeWords + word] |= m;
        if (bit < 32)
        {
            maskX[t] |= m;
        }
        else if (bit < MASK_LIGHTS)
        {
            maskY[t] |= m;
        }
    }

    private static void writeAndUpload(int flags)
    {
        scratch.clear();
        scratch.putInt(GRID_X).putInt(GRID_Y).putInt(flags).putInt(activeWords);
        for (int t = 0; t < TILE_COUNT; t++)
        {
            scratch.putInt(maskX[t]).putInt(maskY[t]);
        }
        int wideInts = TILE_COUNT * activeWords;
        wideView.clear();
        wideView.put(wide, 0, wideInts);
        scratch.position(scratch.position() + wideInts * Integer.BYTES);
        scratch.flip();

        GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, BINDING, ssbo);
        GL15.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0L, scratch);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);

        scratch.clear();
    }

    public static void uploadEmpty()
    {
        begin();
        init();

        GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, BINDING, ssbo);

        if (lastUploadState != STATE_EMPTY)
        {
            scratch.clear();
            scratch.putInt(GRID_X).putInt(GRID_Y).putInt(0).putInt(0);
            scratch.flip();

            GL15.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0L, scratch);

            scratch.clear();
            lastUploadState = STATE_EMPTY;
        }

        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);
    }

    public static void delete()
    {
        begin();
        if (ssbo != 0)
        {
            GL15.glDeleteBuffers(ssbo);
            ssbo = 0;
        }

        if (scratch != null)
        {
            MemoryUtil.memFree(scratch);
            scratch = null;
            wideView = null;
        }

        initialized = false;
        lastUploadState = STATE_NEVER;
    }
}
