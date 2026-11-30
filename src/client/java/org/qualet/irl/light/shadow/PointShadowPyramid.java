package org.qualet.irl.light.shadow;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;

public final class PointShadowPyramid
{
    private static final int[] texId = new int[3];
    private static final int[] levels = new int[3];
    private static final int[] capBlocks = new int[3];
    private static long dirtyMask = 0L;

    private static int progCube = 0;
    private static int progMip = 0;
    private static int uCubeSrc, uCubeSlot, uCubeDstSize, uCubeBlockOrigin;
    private static int uMipSrc, uMipSrcLod, uMipLayerBase, uMipDstSize;
    private static boolean programsAttempted = false;

    private static final String CUBE_SRC =
        "#version 430 core\n" +
        "layout(local_size_x = 8, local_size_y = 8, local_size_z = 1) in;\n" +
        "layout(rg32f, binding = 0) uniform writeonly image2DArray dstMip;\n" +
        "uniform sampler2D srcAtlas;\n" +
        "uniform int slot;\n" +
        "uniform ivec2 dstSize;\n" +
        "uniform ivec2 blockOrigin;\n" +
        "const ivec2 FACE_OFF[6] = ivec2[6](ivec2(0,0), ivec2(1,0), ivec2(2,0),\n" +
        "                                   ivec2(0,1), ivec2(1,1), ivec2(2,1));\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= dstSize.x || g.y >= dstSize.y) return;\n" +
        "    int face = int(gl_GlobalInvocationID.z);\n" +
        "    int srcRes = dstSize.x * 2;\n" +
        "    ivec2 faceBase = blockOrigin + FACE_OFF[face] * srcRes;\n" +
        "    float mn = 1.0;\n" +
        "    float mx = 0.0;\n" +
        "    for (int j = 0; j < 2; j++)\n" +
        "    for (int i = 0; i < 2; i++)\n" +
        "    {\n" +
        "        float d = texelFetch(srcAtlas, faceBase + g * 2 + ivec2(i, j), 0).r;\n" +
        "        mn = min(mn, d);\n" +
        "        mx = max(mx, d);\n" +
        "    }\n" +
        "    imageStore(dstMip, ivec3(g, slot * 6 + face), vec4(mn, mx, 0.0, 0.0));\n" +
        "}\n";

    private static final String MIP_SRC =
        "#version 430 core\n" +
        "layout(local_size_x = 8, local_size_y = 8, local_size_z = 1) in;\n" +
        "layout(rg32f, binding = 0) uniform writeonly image2DArray dstMip;\n" +
        "uniform sampler2DArray srcFlat;\n" +
        "uniform int srcLod;\n" +
        "uniform int layerBase;\n" +
        "uniform ivec2 dstSize;\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= dstSize.x || g.y >= dstSize.y) return;\n" +
        "    int layer = layerBase + int(gl_GlobalInvocationID.z);\n" +
        "    ivec2 s = g * 2;\n" +
        "    vec2 a = texelFetch(srcFlat, ivec3(s,               layer), srcLod).rg;\n" +
        "    vec2 b = texelFetch(srcFlat, ivec3(s + ivec2(1, 0), layer), srcLod).rg;\n" +
        "    vec2 c = texelFetch(srcFlat, ivec3(s + ivec2(0, 1), layer), srcLod).rg;\n" +
        "    vec2 d = texelFetch(srcFlat, ivec3(s + ivec2(1, 1), layer), srcLod).rg;\n" +
        "    float mn = min(min(a.x, b.x), min(c.x, d.x));\n" +
        "    float mx = max(max(a.y, b.y), max(c.y, d.y));\n" +
        "    imageStore(dstMip, ivec3(g, layer), vec4(mn, mx, 0.0, 0.0));\n" +
        "}\n";

    private PointShadowPyramid()
    {}

    public static int getGlTextureId(int tier)
    {
        return texId[tier];
    }

    public static void markDirty(int block)
    {
        if (block >= 0 && block < PointDepthAtlas.blockCount())
        {
            dirtyMask |= 1L << block;
        }
    }

    public static boolean isDirty(int block)
    {
        return (dirtyMask & (1L << block)) != 0L;
    }

    public static void clearBit(int block)
    {
        dirtyMask &= ~(1L << block);
    }

    public static void clearAll()
    {
        dirtyMask = 0L;
    }

    public static void flushDirty()
    {
        if (dirtyMask == 0L)
        {
            return;
        }
        long mask = dirtyMask;
        dirtyMask = 0L;
        int depthTex = PointDepthAtlas.getGlTextureId();
        if (depthTex == 0)
        {
            return;
        }
        ensurePrograms();
        if (progCube == 0 || progMip == 0)
        {
            return;
        }
        ensureCapacities(mask);

        ShadowBakeProbe probe = ShadowEngine.bakeProbe();
        if (probe != null)
        {
            probe.counter("pyr.pt", Long.bitCount(mask));
        }

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) - GL13.GL_TEXTURE0;
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevArr = GL11.glGetInteger(GL30.GL_TEXTURE_BINDING_2D_ARRAY);
        int prevImgName = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_NAME, 0);
        int prevImgLevel = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LEVEL, 0);
        int prevImgLayered = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LAYERED, 0);
        int prevImgLayer = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LAYER, 0);
        int prevImgAccess = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_ACCESS, 0);
        int prevImgFormat = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_FORMAT, 0);

        GL42.glMemoryBarrier(GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT);

        GlStateManager._glUseProgram(progCube);
        GL20.glUniform1i(uCubeSrc, unit);
        GlStateManager._bindTexture(depthTex);
        for (int t = 0; t < 3; t++)
        {
            int base = PointDepthAtlas.tierFaceSizePx(t) / 2;
            int start = PointDepthAtlas.tierStartBlock(t);
            int end = start + Math.min(PointDepthAtlas.tierBlockCount(t), capBlocks[t]);
            boolean bound = false;
            for (int b = start; b < end; b++)
            {
                if ((mask & (1L << b)) == 0L)
                {
                    continue;
                }
                if (!bound)
                {
                    GL42.glBindImageTexture(0, texId[t], 0, true, 0, GL15.GL_WRITE_ONLY, GL30.GL_RG32F);
                    GL20.glUniform2i(uCubeDstSize, base, base);
                    bound = true;
                }
                GL20.glUniform1i(uCubeSlot, b - start);
                GL20.glUniform2i(uCubeBlockOrigin, PointDepthAtlas.blockPixelX(b), PointDepthAtlas.blockPixelY(b));
                GL43.glDispatchCompute((base + 7) / 8, (base + 7) / 8, 6);
            }
        }
        GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);

        GlStateManager._glUseProgram(progMip);
        GL20.glUniform1i(uMipSrc, unit);
        for (int t = 0; t < 3; t++)
        {
            int start = PointDepthAtlas.tierStartBlock(t);
            int end = start + Math.min(PointDepthAtlas.tierBlockCount(t), capBlocks[t]);
            long tierBits = 0L;
            for (int b = start; b < end; b++)
            {
                tierBits |= mask & (1L << b);
            }
            if (tierBits == 0L)
            {
                continue;
            }
            int base = PointDepthAtlas.tierFaceSizePx(t) / 2;
            GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, texId[t]);
            for (int lod = 1; lod < levels[t]; lod++)
            {
                int dstW = base >> lod;
                GL20.glUniform1i(uMipSrcLod, lod - 1);
                GL42.glBindImageTexture(0, texId[t], lod, true, 0, GL15.GL_WRITE_ONLY, GL30.GL_RG32F);
                GL20.glUniform2i(uMipDstSize, dstW, dstW);
                for (int b = start; b < end; b++)
                {
                    if ((mask & (1L << b)) == 0L)
                    {
                        continue;
                    }
                    GL20.glUniform1i(uMipLayerBase, (b - start) * 6);
                    GL43.glDispatchCompute((dstW + 7) / 8, (dstW + 7) / 8, 6);
                }
                GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);
            }
        }

        GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, prevArr);
        GlStateManager._bindTexture(prevTex);
        GlStateManager._glUseProgram(prevProgram);
        if (prevImgName == 0)
        {
            GL42.glBindImageTexture(0, 0, 0, false, 0, GL15.GL_READ_ONLY, GL30.GL_R32F);
        }
        else
        {
            GL42.glBindImageTexture(0, prevImgName, prevImgLevel, prevImgLayered != 0, prevImgLayer, prevImgAccess, prevImgFormat);
        }
    }

    static int allocatedBlocks(int t)
    {
        return capBlocks[t];
    }

    static boolean readyForReuse(int tier, int local)
    {
        return capBlocks[tier] > local && texId[tier] != 0 && progCube != 0 && progMip != 0;
    }

    static boolean inert()
    {
        return programsAttempted && (progCube == 0 || progMip == 0);
    }

    static long allocatedBytes()
    {
        long total = 0;
        for (int t = 0; t < 3; t++)
        {
            if (capBlocks[t] > 0)
            {
                int base = PointDepthAtlas.tierFaceSizePx(t) / 2;
                total += ShadowAllocLog.mipChainBytes(base, levels[t], 8L) * capBlocks[t] * 6L;
            }
        }
        return total;
    }

    private static final int[] growRetryDelay = new int[3];

    private static void ensurePrograms()
    {
        if (programsAttempted)
        {
            return;
        }
        programsAttempted = true;
        progCube = buildProgram(CUBE_SRC, "cube");
        progMip = buildProgram(MIP_SRC, "mip");
        if (progCube != 0)
        {
            uCubeSrc = GL20.glGetUniformLocation(progCube, "srcAtlas");
            uCubeSlot = GL20.glGetUniformLocation(progCube, "slot");
            uCubeDstSize = GL20.glGetUniformLocation(progCube, "dstSize");
            uCubeBlockOrigin = GL20.glGetUniformLocation(progCube, "blockOrigin");
        }
        if (progMip != 0)
        {
            uMipSrc = GL20.glGetUniformLocation(progMip, "srcFlat");
            uMipSrcLod = GL20.glGetUniformLocation(progMip, "srcLod");
            uMipLayerBase = GL20.glGetUniformLocation(progMip, "layerBase");
            uMipDstSize = GL20.glGetUniformLocation(progMip, "dstSize");
        }
    }

    private static void ensureCapacities(long mask)
    {
        int prevArr = GL11.glGetInteger(GL30.GL_TEXTURE_BINDING_2D_ARRAY);
        for (int t = 0; t < 3; t++)
        {
            int start = PointDepthAtlas.tierStartBlock(t);
            int needed = 0;
            for (int b = start + PointDepthAtlas.tierBlockCount(t) - 1; b >= start; b--)
            {
                if ((mask & (1L << b)) != 0L)
                {
                    needed = b - start + 1;
                    break;
                }
            }
            if (needed > capBlocks[t] || (needed > 0 && texId[t] == 0))
            {
                if (growRetryDelay[t] > 0)
                {
                    growRetryDelay[t]--;
                }
                else
                {
                    ensureTier(t, Math.max(needed, ShadowVramBudget.approvedPointBlocks(t)));
                }
            }
        }
        GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, prevArr);
    }

    private static void ensureTier(int t, int targetBlocks)
    {
        targetBlocks = Math.min(targetBlocks, PointDepthAtlas.tierBlockCount(t));
        if (targetBlocks <= capBlocks[t] && texId[t] != 0)
        {
            return;
        }
        int face = PointDepthAtlas.tierFaceSizePx(t);
        int base = face / 2;
        int lv = Integer.numberOfTrailingZeros(Integer.highestOneBit(face));
        int newTex = GL11.glGenTextures();
        GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, newTex);
        GL43.glTexStorage3D(GL30.GL_TEXTURE_2D_ARRAY, lv, GL30.GL_RG32F, base, base, targetBlocks * 6);
        if (GL11.glGetTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL42.GL_TEXTURE_IMMUTABLE_FORMAT) != GL11.GL_TRUE)
        {
            GL11.glDeleteTextures(newTex);
            growRetryDelay[t] = 600;
            System.err.println("[irl-core] PointShadowPyramid: t" + t + " glTexStorage3D "
                + base + "^2 x" + (targetBlocks * 6) + " failed (VRAM?); keeping "
                + capBlocks[t] + " blocks, retry in " + growRetryDelay[t] + " flushes");
            return;
        }
        ShadowAllocLog.log("point-pyr t" + t + " " + base + "^2 x" + (targetBlocks * 6)
                + "/" + (PointDepthAtlas.tierBlockCount(t) * 6) + " rg32f",
            ShadowAllocLog.mipChainBytes(base, lv, 8L) * targetBlocks * 6L);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL12.GL_TEXTURE_MAX_LEVEL, lv - 1);
        if (texId[t] != 0 && capBlocks[t] > 0)
        {
            GL42.glMemoryBarrier(GL42.GL_ALL_BARRIER_BITS);
            for (int lod = 0; lod < lv; lod++)
            {
                int w = Math.max(1, base >> lod);
                GL43.glCopyImageSubData(texId[t], GL30.GL_TEXTURE_2D_ARRAY, lod, 0, 0, 0,
                    newTex, GL30.GL_TEXTURE_2D_ARRAY, lod, 0, 0, 0, w, w, capBlocks[t] * 6);
            }
        }
        if (texId[t] != 0)
        {
            GL11.glDeleteTextures(texId[t]);
        }
        texId[t] = newTex;
        levels[t] = lv;
        capBlocks[t] = targetBlocks;
    }

    private static int buildProgram(String src, String tag)
    {
        int shader = GL20.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL20.glShaderSource(shader, src);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] PointShadowPyramid " + tag + " compute compile failed: " + GL20.glGetShaderInfoLog(shader));
            GL20.glDeleteShader(shader);
            return 0;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, shader);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(shader);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] PointShadowPyramid " + tag + " compute link failed: " + GL20.glGetProgramInfoLog(prog));
            GL20.glDeleteProgram(prog);
            return 0;
        }
        return prog;
    }

    public static void delete()
    {
        ShadowBaker.invalidateOverlays();
        for (int t = 0; t < 3; t++)
        {
            if (texId[t] != 0)
            {
                GL11.glDeleteTextures(texId[t]);
                texId[t] = 0;
            }
            levels[t] = 0;
            capBlocks[t] = 0;
            growRetryDelay[t] = 0;
        }
        clearAll();
    }
}
