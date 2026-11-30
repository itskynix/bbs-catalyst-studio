package org.qualet.irl.light.shadow;

import java.util.Locale;

public final class ShadowClipTelemetry
{
    public static final boolean ENABLED = Boolean.getBoolean("irlite.clipTelemetry");

    static final float PROBE_MUL = floatProp("irlite.clipProbeMul", 2.0f);
    static final float PROBE_ADD = floatProp("irlite.clipProbeAdd", 2.0f);

    private static final float SCALE_REPORT_MIN = 1.05f;

    private static final long WINDOW_NS = 1_000_000_000L;

    private static long windowStart;
    private static int frames;

    private static long curLight;
    private static boolean curSpot;

    private static int rangeMiss;
    private static int rangeType;
    private static float rangeX, rangeY, rangeZ, rangeVal;
    private static long rangeLight;
    private static boolean rangeSpot;

    private static int coneMiss;
    private static int coneType;
    private static float coneX, coneY, coneZ;
    private static long coneLight;

    private static int faceMiss;
    private static int faceType;
    private static float faceX, faceY, faceZ;
    private static int faceMask;
    private static long faceLight;

    private static int farCross;
    private static int farType;
    private static float farX, farY, farZ, farVal;
    private static long farLight;
    private static boolean farSpot;

    private static int rectTight;
    private static int rectPx;
    private static long rectLight;

    private static int poolDrops;

    private static float scaleWorst;
    private static int scaleType;
    private static double scaleX, scaleY, scaleZ;
    private static float scaleForm, scaleCfg, scaleRad;

    private ShadowClipTelemetry()
    {}

    private static float floatProp(String key, float def)
    {
        try
        {
            String v = System.getProperty(key);
            float f = v == null ? def : Float.parseFloat(v);
            return f >= 0f ? f : def;
        }
        catch (Throwable t)
        {
            return def;
        }
    }

    static void beginScan(long lightId, boolean spot)
    {
        curLight = lightId;
        curSpot = spot;
    }

    static void noteRangeMiss(int type, float x, float y, float z, float missBlocks)
    {
        rangeMiss++;
        if (rangeMiss == 1 || missBlocks > rangeVal)
        {
            rangeType = type;
            rangeX = x; rangeY = y; rangeZ = z;
            rangeVal = missBlocks;
            rangeLight = curLight;
            rangeSpot = curSpot;
        }
    }

    static void noteConeMiss(int type, float x, float y, float z)
    {
        coneMiss++;
        coneType = type;
        coneX = x; coneY = y; coneZ = z;
        coneLight = curLight;
    }

    static void noteFaceMiss(int type, float x, float y, float z, int missingMask)
    {
        faceMiss++;
        faceType = type;
        faceX = x; faceY = y; faceZ = z;
        faceMask = missingMask;
        faceLight = curLight;
    }

    static void noteFarCross(int type, float x, float y, float z, float overhang)
    {
        farCross++;
        if (farCross == 1 || overhang > farVal)
        {
            farType = type;
            farX = x; farY = y; farZ = z;
            farVal = overhang;
            farLight = curLight;
            farSpot = curSpot;
        }
    }

    static void noteRectTight(long lightId, int escapePx)
    {
        rectTight++;
        if (rectTight == 1 || escapePx > rectPx)
        {
            rectPx = escapePx;
            rectLight = lightId;
        }
    }

    static void notePoolDrop()
    {
        poolDrops++;
    }

    public static void noteUntrackedScale(int type, double x, double y, double z,
                                          float sphereRadius, float formScale, float cfgScale)
    {
        float combined = formScale * cfgScale;
        if (!(combined > scaleWorst))
        {
            return;
        }
        scaleWorst = combined;
        scaleType = type;
        scaleX = x; scaleY = y; scaleZ = z;
        scaleForm = formScale;
        scaleCfg = cfgScale;
        scaleRad = sphereRadius;
    }

    static void recordFrame()
    {
        frames++;
        long now = System.nanoTime();
        if (windowStart == 0L)
        {
            windowStart = now;
            return;
        }
        if (now - windowStart < WINDOW_NS)
        {
            return;
        }

        boolean gates = rangeMiss > 0 || coneMiss > 0 || faceMiss > 0
            || rectTight > 0 || farCross > 0 || poolDrops > 0;
        if (gates)
        {
            System.out.println(String.format(Locale.ROOT,
                "[irlite] shadow-clip: range-miss %s | cone-miss %s | face-miss %s | rect-tight %s | far-cross %s | pool-drop %d | probe x%.1f+%.1f | %d frames",
                rangeMiss == 0 ? "0" : String.format(Locale.ROOT, "%d (worst %s @%.1f,%.1f,%.1f +%.2f blk, %s)",
                    rangeMiss, typeName(rangeType), rangeX, rangeY, rangeZ, rangeVal, lightLabel(rangeSpot, rangeLight)),
                coneMiss == 0 ? "0" : String.format(Locale.ROOT, "%d (last %s @%.1f,%.1f,%.1f, %s)",
                    coneMiss, typeName(coneType), coneX, coneY, coneZ, lightLabel(true, coneLight)),
                faceMiss == 0 ? "0" : String.format(Locale.ROOT, "%d (last %s @%.1f,%.1f,%.1f faces %s, %s)",
                    faceMiss, typeName(faceType), faceX, faceY, faceZ, faceNames(faceMask), lightLabel(false, faceLight)),
                rectTight == 0 ? "0" : String.format(Locale.ROOT, "%d (max +%d px, %s)",
                    rectTight, rectPx, lightLabel(true, rectLight)),
                farCross == 0 ? "0" : String.format(Locale.ROOT, "%d (worst %s @%.1f,%.1f,%.1f +%.2f blk, %s)",
                    farCross, typeName(farType), farX, farY, farZ, farVal, lightLabel(farSpot, farLight)),
                poolDrops, PROBE_MUL, PROBE_ADD, frames));
        }
        if (scaleWorst >= SCALE_REPORT_MIN)
        {
            System.out.println(String.format(Locale.ROOT,
                "[irlite] shadow-clip(src): untracked scale worst %s @%.1f,%.1f,%.1f form x%.2f cfg x%.2f (sphere r=%.2f)%s",
                typeName(scaleType), scaleX, scaleY, scaleZ, scaleForm, scaleCfg, scaleRad,
                gates ? "" : " | no gate flips this window"));
        }

        windowStart = now;
        frames = 0;
        rangeMiss = 0;
        rangeVal = 0f;
        coneMiss = 0;
        faceMiss = 0;
        farCross = 0;
        farVal = 0f;
        rectTight = 0;
        rectPx = 0;
        poolDrops = 0;
        scaleWorst = 0f;
    }

    private static String lightLabel(boolean spot, long id)
    {
        return (spot ? "spot#" : "point#") + id;
    }

    private static String typeName(int type)
    {
        switch (type)
        {
            case CasterType.ENTITY: return "ENTITY";
            case CasterType.MODEL_BLOCK: return "MODEL_BLOCK";
            case CasterType.REPLAY: return "REPLAY";
            default: return "TYPE" + type;
        }
    }

    private static String faceNames(int mask)
    {
        if (mask == 0)
        {
            return "-";
        }
        StringBuilder sb = new StringBuilder(12);
        String[] names = {"+X", "-X", "+Y", "-Y", "+Z", "-Z"};
        for (int face = 0; face < 6; face++)
        {
            if ((mask & (1 << face)) != 0)
            {
                if (sb.length() > 0)
                {
                    sb.append(',');
                }
                sb.append(names[face]);
            }
        }
        return sb.toString();
    }
}
