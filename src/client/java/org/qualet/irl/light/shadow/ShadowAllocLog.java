package org.qualet.irl.light.shadow;

public final class ShadowAllocLog
{
    private static final int NVX_CURRENT_AVAILABLE = 0x9049;
    private static Boolean nvxMemoryInfo;

    private ShadowAllocLog()
    {}

    public static void log(String tag, long bytes)
    {
        String free = "";
        try
        {
            if (nvxMemoryInfo == null)
            {
                nvxMemoryInfo = org.lwjgl.opengl.GL.getCapabilities().GL_NVX_gpu_memory_info;
            }
            if (nvxMemoryInfo)
            {
                long freeKb = org.lwjgl.opengl.GL11.glGetInteger(NVX_CURRENT_AVAILABLE) & 0xffffffffL;
                free = " | vram free " + (freeKb >> 10) + " MiB";
            }
        }
        catch (Throwable ignored)
        {
        }
        System.out.println("[irl-core] alloc: " + tag + " = " + (bytes >> 20) + " MiB" + free);
    }

    public static long mipChainBytes(int base, int levels, long bpp)
    {
        long total = 0;
        for (int l = 0; l < levels; l++)
        {
            long s = Math.max(1, base >> l);
            total += s * s * bpp;
        }
        return total;
    }

    public static long mipChainBytes(int w, int h, int levels, long bpp)
    {
        long total = 0;
        for (int l = 0; l < levels; l++)
        {
            total += Math.max(1L, w >> l) * Math.max(1L, h >> l) * bpp;
        }
        return total;
    }
}
