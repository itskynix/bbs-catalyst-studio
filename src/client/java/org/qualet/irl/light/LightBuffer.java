package org.qualet.irl.light;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL43;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public final class LightBuffer
{
    public static final int BINDING = 7;
    public static final int MAX_LIGHTS = 2048;

    private static final int HEADER_BYTES = 16;
    private static final int LIGHT_BYTES = 96;
    private static final int CAPACITY = HEADER_BYTES + MAX_LIGHTS * LIGHT_BYTES;

    private static int ssbo = 0;
    private static ByteBuffer scratch = null;
    private static boolean initialized = false;
    private static int count = 0;
    private static float vlGlobalIntensity = 1F;
    private static int vlFlags = 0x3;

    private LightBuffer()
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

        initialized = true;
    }

    public static void begin()
    {
        if (!initialized)
        {
            init();
        }

        count = 0;
        LightProfilesBuffer.begin();
        scratch.clear();
        scratch.position(HEADER_BYTES);
    }

    public static void addPoint(float x, float y, float z, float r, float g, float b, float intensity, float radius, float lightMask, float anisotropy, float density, float beam, float shadowTile, float bulbSize)
    {
        if (count >= MAX_LIGHTS)
        {
            return;
        }

        scratch.putFloat(x).putFloat(y).putFloat(z).putFloat(radius);
        scratch.putFloat(r).putFloat(g).putFloat(b).putFloat(intensity);
        scratch.putFloat(0F).putFloat(0F).putFloat(0F).putFloat(0F);
        scratch.putFloat(1F).putFloat(1F).putFloat(lightMask).putFloat(bulbSize);
        scratch.putFloat(anisotropy).putFloat(density).putFloat(beam).putFloat(shadowTile);
        scratch.putFloat(-1F).putFloat(0F).putFloat(1F).putFloat(0F);

        count++;
    }

    public static void addSpot(float x, float y, float z, float dx, float dy, float dz, float r, float g, float b, float intensity, float radius, float cosOuter, float cosInner, float lightMask, float anisotropy, float density, float beam, float shadowTile, float bulbSize, float cookieLayer, float cookieRot, float cookieScale, float cookieFlags)
    {
        if (count >= MAX_LIGHTS)
        {
            return;
        }

        scratch.putFloat(x).putFloat(y).putFloat(z).putFloat(radius);
        scratch.putFloat(r).putFloat(g).putFloat(b).putFloat(intensity);
        scratch.putFloat(dx).putFloat(dy).putFloat(dz).putFloat(1F);
        scratch.putFloat(cosOuter).putFloat(cosInner).putFloat(lightMask).putFloat(bulbSize);
        scratch.putFloat(anisotropy).putFloat(density).putFloat(beam).putFloat(shadowTile);
        scratch.putFloat(cookieLayer).putFloat(cookieRot).putFloat(cookieScale).putFloat(cookieFlags);

        count++;
    }

    public static void setVlGlobalIntensity(float v)
    {
        vlGlobalIntensity = v >= 1e-6F ? v : 1e-6F;
    }

    public static void setVlFlags(int flags)
    {
        vlFlags = flags;
    }

    public static void upload()
    {
        if (!initialized)
        {
            return;
        }

        scratch.putInt(0, count);
        scratch.putFloat(4, vlGlobalIntensity);
        scratch.putInt(8, vlFlags);
        scratch.putInt(12, LightProfilesBuffer.MAGIC);

        int used = scratch.position();
        scratch.position(0);
        scratch.limit(used);

        GL30.glBindBufferBase(GL43.GL_SHADER_STORAGE_BUFFER, BINDING, ssbo);
        LightProfilesBuffer.prepare(count);
        GL15.glBufferSubData(GL43.GL_SHADER_STORAGE_BUFFER, 0L, scratch);
        GL15.glBindBuffer(GL43.GL_SHADER_STORAGE_BUFFER, 0);

        scratch.clear();

        VlGlobalsBuffer.upload();
    }

    public static void uploadEmpty()
    {
        if (!initialized)
        {
            return;
        }

        begin();
        upload();
    }

    public static void delete()
    {
        if (ssbo != 0)
        {
            GL15.glDeleteBuffers(ssbo);
            ssbo = 0;
        }

        if (scratch != null)
        {
            MemoryUtil.memFree(scratch);
            scratch = null;
        }

        initialized = false;

        VlGlobalsBuffer.delete();
        LightProfilesBuffer.delete();
    }

    static void addProfile(LightProfile profile)
    {
        LightProfilesBuffer.add(profile);
    }
}
