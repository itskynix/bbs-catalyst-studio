package org.qualet.irl.light;

import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public final class VlGlobalsBuffer
{
    public static final int BINDING = 7;

    private static final int CAPACITY = 176;

    private static final int FLAG_HEIGHT_FOG = 1 << 18;

    private static boolean fogPending = false;
    private static float fogR, fogG, fogB, fogDensity;
    private static double fogBase, fogBottom, fogTop, fogCentreX, fogCentreZ;
    private static float fogFalloff, fogHalfWidth, fogHalfLength;
    private static float fogNoiseIntensity, fogNoiseScale, fogWindSpeed, fogTime;

    private static double originX, originY, originZ;

    private static final int FLAG_GLOBALS_VALID = 1 << 7;

    private static final int FLAG_SURFACE_VALID = 1 << 14;

    private static int ubo = 0;
    private static ByteBuffer scratch = null;
    private static boolean initialized = false;

    private static float intensity = 1F;
    private static float maxDist = 96F;
    private static float tipBoost = 1.5F;
    private static float tipRadius = 1.5F;
    private static float noiseAmount = 0.6F;
    private static float noiseScale = 2F;
    private static float noiseSpeed = 0.25F;
    private static float noiseMorph = 0F;
    private static int stepMax = 48;
    private static int shadowStride = 2;
    private static int noiseStride = 2;
    private static int flags = 0x7F;

    private static float outlineStrength = 0.65F;
    private static float outlineFresnelPower = 2.2F;
    private static float outlineBack = 1F;
    private static float outlineFrontStrength = 0.3F;
    private static float outlineGlowStrength = 0.12F;
    private static float outlinePixelSize = 6F;
    private static int outlineFlags = (1 << 8) | (1 << 11);

    private static float shadowSize = 0.10F;
    private static int shadowFlags = 0;

    private static float surfaceIntensity = 1F;
    private static float specularIntensity = 1F;
    private static float toonBands = 3F;
    private static float toonSmooth = 0.10F;
    private static int surfaceFlags = (1 << 15) | (1 << 16);

    private static int frameIndex = 0;

    private VlGlobalsBuffer()
    {}

    private static void init()
    {
        if (initialized)
        {
            return;
        }

        ubo = GL15.glGenBuffers();
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, ubo);
        GL15.glBufferData(GL31.GL_UNIFORM_BUFFER, CAPACITY, GL15.GL_DYNAMIC_DRAW);
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);

        scratch = MemoryUtil.memAlloc(CAPACITY);

        initialized = true;
    }

    public static void set(float intensity, float maxDist, float tipBoost, float tipRadius, float noiseAmount, float noiseScale, float noiseSpeed, float noiseMorph, int stepMax, int shadowStride, int noiseStride, int flags)
    {
        VlGlobalsBuffer.intensity = intensity >= 1e-6F ? intensity : 1e-6F;
        VlGlobalsBuffer.maxDist = maxDist;
        VlGlobalsBuffer.tipBoost = tipBoost;
        VlGlobalsBuffer.tipRadius = tipRadius;
        VlGlobalsBuffer.noiseAmount = noiseAmount;
        VlGlobalsBuffer.noiseScale = noiseScale;
        VlGlobalsBuffer.noiseSpeed = Math.round(noiseSpeed * 4F) / 4F;
        VlGlobalsBuffer.noiseMorph = Math.max(0F, Math.min(3F, Math.round(noiseMorph * 4F) / 4F));
        VlGlobalsBuffer.stepMax = Math.max(1, Math.min(96, stepMax));
        VlGlobalsBuffer.shadowStride = Math.max(1, Math.min(8, shadowStride));
        VlGlobalsBuffer.noiseStride = Math.max(1, Math.min(8, noiseStride));
        VlGlobalsBuffer.flags = flags;
    }

    public static void setOutline(boolean enabled, int target, float strength, float fresnelPower,
                                  float back, boolean front, float frontStrength,
                                  boolean glow, float glowStrength, int pixelSize)
    {
        VlGlobalsBuffer.outlineStrength = strength;
        VlGlobalsBuffer.outlineFresnelPower = Math.max(1e-3F, fresnelPower);
        VlGlobalsBuffer.outlineBack = back;
        VlGlobalsBuffer.outlineFrontStrength = frontStrength;
        VlGlobalsBuffer.outlineGlowStrength = glowStrength;
        VlGlobalsBuffer.outlinePixelSize = Math.max(1, Math.min(6, pixelSize));
        VlGlobalsBuffer.outlineFlags = (enabled ? 1 << 8 : 0)
            | (front ? 1 << 9 : 0)
            | (glow ? 1 << 10 : 0)
            | ((Math.max(0, Math.min(2, target)) & 3) << 11);
    }

    public static void setShadow(boolean enabled, float size)
    {
        VlGlobalsBuffer.shadowSize = Math.max(0F, size);
        VlGlobalsBuffer.shadowFlags = enabled ? 0 : 1 << 13;
    }

    public static void setSurface(boolean diffuse, float intensity, boolean specular, float specularIntensity,
                                  boolean toon, int toonBands, float toonSmooth)
    {
        VlGlobalsBuffer.surfaceIntensity = intensity >= 0F ? intensity : 0F;
        VlGlobalsBuffer.specularIntensity = specularIntensity >= 0F ? specularIntensity : 0F;
        VlGlobalsBuffer.toonBands = Math.max(2, Math.min(8, toonBands));
        VlGlobalsBuffer.toonSmooth = toonSmooth >= 0F ? Math.min(1F, toonSmooth) : 0F;
        VlGlobalsBuffer.surfaceFlags = (diffuse ? 1 << 15 : 0)
            | (specular ? 1 << 16 : 0)
            | (toon ? 1 << 17 : 0);
    }

    public static void setHeightFog(float r, float g, float b, float density, double base, float falloff, double bottom, double top,
                                    double centreX, double centreZ, float halfWidth, float halfLength,
                                    float noiseIntensity, float noiseScale, float windSpeed, float time)
    {
        if (!(density > 0F) || !(top > bottom))
        {
            return;
        }

        fogR = r;
        fogG = g;
        fogB = b;
        fogDensity = Math.min(density, 1F);
        fogBase = base;
        fogFalloff = Math.max(0.1F, falloff);
        fogBottom = bottom;
        fogTop = top;
        fogCentreX = centreX;
        fogCentreZ = centreZ;
        fogHalfWidth = Math.max(0.25F, halfWidth);
        fogHalfLength = Math.max(0.25F, halfLength);
        fogNoiseIntensity = Math.max(0F, Math.min(1F, noiseIntensity));
        fogNoiseScale = Math.max(0.1F, Math.min(5F, noiseScale));
        fogWindSpeed = Math.max(0F, Math.min(5F, windSpeed));
        fogTime = time % 3600F;
        fogPending = true;
    }

    public static void setOrigin(double x, double y, double z)
    {
        originX = x;
        originY = y;
        originZ = z;
    }

    public static void upload()
    {
        if (!initialized)
        {
            init();
        }

        scratch.clear();
        scratch.putFloat(intensity).putFloat(maxDist).putFloat(tipBoost).putFloat(tipRadius);
        scratch.putFloat(noiseAmount).putFloat(noiseScale).putFloat(noiseSpeed).putFloat(frameIndex);
        scratch.putInt(stepMax).putInt(shadowStride).putInt(noiseStride).putInt(flags | outlineFlags | shadowFlags | surfaceFlags | FLAG_GLOBALS_VALID | FLAG_SURFACE_VALID | (fogPending ? FLAG_HEIGHT_FOG : 0));
        scratch.putFloat(noiseMorph).putFloat(0F).putFloat(0F).putFloat(0F);
        scratch.putFloat(outlineStrength).putFloat(outlineFresnelPower).putFloat(outlineBack).putFloat(outlineFrontStrength);
        scratch.putFloat(outlineGlowStrength).putFloat(outlinePixelSize).putFloat(shadowSize).putFloat(0F);
        scratch.putFloat(surfaceIntensity).putFloat(specularIntensity).putFloat(toonBands).putFloat(toonSmooth);

        if (fogPending)
        {
            scratch.putFloat(fogR).putFloat(fogG).putFloat(fogB).putFloat(fogDensity);
            scratch.putFloat((float) (fogBase - originY)).putFloat(fogFalloff).putFloat((float) (fogTop - originY)).putFloat((float) (fogBottom - originY));
            scratch.putFloat((float) (fogCentreX - originX)).putFloat((float) (fogCentreZ - originZ)).putFloat(fogHalfWidth).putFloat(fogHalfLength);
            scratch.putFloat(fogNoiseIntensity).putFloat(fogNoiseScale).putFloat(fogWindSpeed).putFloat(fogTime);
        }
        else
        {
            for (int i = 0; i < 16; i++)
            {
                scratch.putFloat(0F);
            }
        }

        logFogUpload();

        fogPending = false;

        scratch.flip();

        frameIndex = (frameIndex + 1) & 4095;

        GL30.glBindBufferBase(GL31.GL_UNIFORM_BUFFER, BINDING, ubo);
        GL15.glBufferSubData(GL31.GL_UNIFORM_BUFFER, 0L, scratch);
        GL15.glBindBuffer(GL31.GL_UNIFORM_BUFFER, 0);
    }

    private static String lastFogLog = "";
    private static int fogLogCount = 0;

    private static void logFogUpload()
    {
        String line;

        if (fogPending)
        {
            line = String.format("ON, box relative to the eye x %d..%d, y %d..%d, z %d..%d, density %.2f",
                Math.round(fogCentreX - originX - fogHalfWidth), Math.round(fogCentreX - originX + fogHalfWidth),
                Math.round(fogBottom - originY), Math.round(fogTop - originY),
                Math.round(fogCentreZ - originZ - fogHalfLength), Math.round(fogCentreZ - originZ + fogHalfLength),
                fogDensity);
        }
        else
        {
            line = "OFF";
        }

        if (!line.equals(lastFogLog) && fogLogCount < 400)
        {
            lastFogLog = line;
            fogLogCount++;

            System.out.println("[BBS] Height fog upload: " + line + (fogLogCount == 400 ? " (last line logged)" : ""));
        }
    }

    public static String[] liveStatus()
    {
        return new String[] {
            "VlGlobals UBO: binding " + BINDING + ", " + (initialized ? "buffer #" + ubo + ", " + CAPACITY + " bytes" : "not created yet"),
            String.format(java.util.Locale.ROOT, "VL: intensity %.2f, max dist %.0f, steps %d, frame %d", intensity, maxDist, stepMax, frameIndex),
            String.format(java.util.Locale.ROOT, "Flags: vl 0x%X, outline 0x%X, surface 0x%X, shadow 0x%X", flags, outlineFlags, surfaceFlags, shadowFlags),
            "Height fog: " + (lastFogLog.isEmpty() ? "no upload yet" : lastFogLog),
            String.format(java.util.Locale.ROOT, "Fog form: %s, density %.2f, base %.1f, falloff %.1f", fogPending ? "registered" : "idle", fogDensity, fogBase, fogFalloff)
        };
    }

    public static void delete()
    {
        if (ubo != 0)
        {
            GL15.glDeleteBuffers(ubo);
            ubo = 0;
        }

        if (scratch != null)
        {
            MemoryUtil.memFree(scratch);
            scratch = null;
        }

        initialized = false;
    }
}
