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

public final class SpotShadowEvsm
{
    private static int texId = 0;
    private static int tempId = 0;
    private static int scratchId = 0;
    private static int levels = 0;
    private static int progConvert = 0, progBlur = 0, progMip = 0;
    private static int uCvSrc, uCvFar, uCvStep, uCvSrcOrigin, uCvDstOrigin, uCvDstSize;
    private static int uBlSrc, uBlSrcLod, uBlHorizontal, uBlSrcOrigin, uBlDstOrigin, uBlSize, uBlClampMax;
    private static int uMpSrc, uMpSrcLod, uMpSrcOrigin, uMpDstOrigin, uMpDstSize;
    private static boolean programsAttempted = false;
    private static long dirtyMask = 0L;
    private static final long[] dirtyRect = new long[SpotlightDepthAtlas.tileCount()];
    private static final long[] flushRect = new long[SpotlightDepthAtlas.tileCount()];
    private static final float[] tileFar = new float[SpotlightDepthAtlas.tileCount()];

    private static final String COMMON =
        "#version 430 core\n" +
        "layout(local_size_x = 8, local_size_y = 8) in;\n" +
        "layout(rgba32f, binding = 0) uniform writeonly image2D dst;\n";

    private static final String CONVERT_SRC = COMMON +
        "uniform sampler2D srcDepth;\n" +
        "uniform float far;\n" +
        "uniform int srcStep;\n" +
        "uniform ivec2 srcOrigin;\n" +
        "uniform ivec2 dstOrigin;\n" +
        "uniform ivec2 dstSize;\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= dstSize.x || g.y >= dstSize.y) return;\n" +
        "    ivec2 s = srcOrigin + g * srcStep;\n" +
        "    vec4 m = vec4(0.0);\n" +
        "    for (int j = 0; j < srcStep; j++)\n" +
        "    for (int i = 0; i < srcStep; i++)\n" +
        "    {\n" +
        "        float z01 = texelFetch(srcDepth, s + ivec2(i, j), 0).r;\n" +
        "        float ndcZ = z01 * 2.0 - 1.0;\n" +
        "        float dist = (2.0 * far * 0.05) / max((far + 0.05) - ndcZ * (far - 0.05), 1e-6);\n" +
        "        float lz = clamp((dist - 0.05) / (far - 0.05), 0.0, 1.0);\n" +
        "        float wp = exp(42.0 * lz);\n" +
        "        float wn = -exp(-8.0 * lz);\n" +
        "        m += vec4(wp, wp * wp, wn, wn * wn);\n" +
        "    }\n" +
        "    imageStore(dst, dstOrigin + g, m / float(srcStep * srcStep));\n" +
        "}\n";

    private static final String BLUR_SRC = COMMON +
        "uniform sampler2D srcTex;\n" +
        "uniform int srcLod;\n" +
        "uniform int horizontal;\n" +
        "uniform ivec2 srcOrigin;\n" +
        "uniform ivec2 dstOrigin;\n" +
        "uniform ivec2 size;\n" +
        "uniform ivec2 clampMax;\n" +
        "const float W[5] = float[5](0.0625, 0.25, 0.375, 0.25, 0.0625);\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= size.x || g.y >= size.y) return;\n" +
        "    vec4 acc = vec4(0.0);\n" +
        "    for (int k = -2; k <= 2; k++)\n" +
        "    {\n" +
        "        ivec2 o = (horizontal == 1) ? ivec2(g.x + k, g.y) : ivec2(g.x, g.y + k);\n" +
        "        acc += W[k + 2] * texelFetch(srcTex, clamp(srcOrigin + o, ivec2(0), clampMax), srcLod);\n" +
        "    }\n" +
        "    imageStore(dst, dstOrigin + g, acc);\n" +
        "}\n";

    private static final String MIP_SRC = COMMON +
        "uniform sampler2D srcTex;\n" +
        "uniform int srcLod;\n" +
        "uniform ivec2 srcOrigin;\n" +
        "uniform ivec2 dstOrigin;\n" +
        "uniform ivec2 dstSize;\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= dstSize.x || g.y >= dstSize.y) return;\n" +
        "    ivec2 s = srcOrigin + g * 2;\n" +
        "    vec4 m = texelFetch(srcTex, s,               srcLod)\n" +
        "           + texelFetch(srcTex, s + ivec2(1, 0), srcLod)\n" +
        "           + texelFetch(srcTex, s + ivec2(0, 1), srcLod)\n" +
        "           + texelFetch(srcTex, s + ivec2(1, 1), srcLod);\n" +
        "    imageStore(dst, dstOrigin + g, m * 0.25);\n" +
        "}\n";

    private SpotShadowEvsm()
    {}

    public static int getGlTextureId()
    {
        return texId;
    }

    static boolean readyForReuse() { return texId != 0 && progConvert != 0 && progBlur != 0 && progMip != 0; }

    public static void markDirty(int tile, float range)
    {
        if (tile >= 0 && tile < SpotlightDepthAtlas.tileCount())
        {
            dirtyMask |= 1L << tile;
            dirtyRect[tile] = ShadowRect.FULL;
            tileFar[tile] = Math.max(range, 0.1f);
        }
    }

    public static void markDirtyRect(int tile, long rect, float range)
    {
        if (tile < 0 || tile >= SpotlightDepthAtlas.tileCount())
        {
            return;
        }
        dirtyRect[tile] = (dirtyMask & (1L << tile)) != 0 ? ShadowRect.union(dirtyRect[tile], rect) : rect;
        dirtyMask |= 1L << tile;
        tileFar[tile] = Math.max(range, 0.1f);
    }

    public static void flushDirty()
    {
        if (dirtyMask == 0L)
        {
            return;
        }
        long mask = dirtyMask;
        dirtyMask = 0L;
        System.arraycopy(dirtyRect, 0, flushRect, 0, dirtyRect.length);
        int depthTex = SpotlightDepthAtlas.getGlTextureId();
        if (depthTex == 0)
        {
            return;
        }
        ensureResources();
        if (texId == 0 || progConvert == 0 || progBlur == 0 || progMip == 0)
        {
            return;
        }

        ShadowBakeProbe probe = ShadowEngine.bakeProbe();
        if (probe != null)
        {
            probe.counter("evsm.sp", Long.bitCount(mask));
        }
        long pxAct = 0, pxCore = 0, pxIdeal = 0;

        int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE) - GL13.GL_TEXTURE0;
        int prevImgName = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_NAME, 0);
        int prevImgLevel = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LEVEL, 0);
        int prevImgLayered = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LAYERED, 0);
        int prevImgLayer = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_LAYER, 0);
        int prevImgAccess = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_ACCESS, 0);
        int prevImgFormat = GL30.glGetIntegeri(GL42.GL_IMAGE_BINDING_FORMAT, 0);

        GL42.glMemoryBarrier(GL42.GL_SHADER_IMAGE_ACCESS_BARRIER_BIT);

        int shift = SpotlightDepthAtlas.evsmShift();
        for (int tile = 0; tile < SpotlightDepthAtlas.tileCount(); tile++)
        {
            if ((mask & (1L << tile)) == 0L)
            {
                continue;
            }
            int pixX = SpotlightDepthAtlas.tilePixelX(tile);
            int pixY = SpotlightDepthAtlas.tilePixelY(tile);
            int ts = SpotlightDepthAtlas.tileSizePx(tile);
            if (ts >> shift == 0)
            {
                continue;
            }

            long r = flushRect[tile];
            int cx0, cy0, cx1, cy1;
            int region0 = ts >> shift;
            if (r == ShadowRect.FULL)
            {
                cx0 = 0; cy0 = 0; cx1 = region0; cy1 = region0;
            }
            else
            {
                int step = 1 << shift;
                cx0 = Math.min(region0 - 1, ShadowRect.x0(r) / step);
                cy0 = Math.min(region0 - 1, ShadowRect.y0(r) / step);
                cx1 = Math.min(region0, (ShadowRect.x1(r) + step - 1) / step);
                cy1 = Math.min(region0, (ShadowRect.y1(r) + step - 1) / step);
            }
            int ix0 = cx0, iy0 = cy0, ix1 = cx1, iy1 = cy1;

            for (int lod = 0; lod < levels; lod++)
            {
                int region = ts >> (lod + shift);
                if (region == 0)
                {
                    break;
                }
                int wx0 = Math.max(0, cx0 - 2), wy0 = Math.max(0, cy0 - 2);
                int wx1 = Math.min(region, cx1 + 2), wy1 = Math.min(region, cy1 + 2);
                int sx0 = Math.max(0, wx0 - 2), sy0 = Math.max(0, wy0 - 2);
                int sx1 = Math.min(region, wx1 + 2), sy1 = Math.min(region, wy1 + 2);
                int sW = sx1 - sx0, sH = sy1 - sy0;
                int wW = wx1 - wx0, wH = wy1 - wy0;
                int regOrigX = pixX >> (lod + shift), regOrigY = pixY >> (lod + shift);

                pxAct += (long) sW * sH * 2L + (long) wW * wH;
                pxCore += (long) (cx1 - cx0) * (cy1 - cy0) * 3L;
                pxIdeal += (long) (ix1 - ix0) * (iy1 - iy0) * 3L;

                if (lod == 0)
                {
                    GlStateManager._glUseProgram(progConvert);
                    GL20.glUniform1i(uCvSrc, unit);
                    GL20.glUniform1f(uCvFar, tileFar[tile]);
                    GL20.glUniform1i(uCvStep, 1 << shift);
                    GlStateManager._bindTexture(depthTex);
                    GL42.glBindImageTexture(0, scratchId, 0, false, 0, GL15.GL_WRITE_ONLY, GL30.GL_RGBA32F);
                    GL20.glUniform2i(uCvSrcOrigin, pixX + (sx0 << shift), pixY + (sy0 << shift));
                    GL20.glUniform2i(uCvDstOrigin, 0, 0);
                    GL20.glUniform2i(uCvDstSize, sW, sH);
                }
                else
                {
                    GlStateManager._glUseProgram(progMip);
                    GL20.glUniform1i(uMpSrc, unit);
                    GlStateManager._bindTexture(texId);
                    GL20.glUniform1i(uMpSrcLod, lod - 1);
                    GL42.glBindImageTexture(0, scratchId, 0, false, 0, GL15.GL_WRITE_ONLY, GL30.GL_RGBA32F);
                    GL20.glUniform2i(uMpSrcOrigin, (regOrigX << 1) + (sx0 << 1), (regOrigY << 1) + (sy0 << 1));
                    GL20.glUniform2i(uMpDstOrigin, 0, 0);
                    GL20.glUniform2i(uMpDstSize, sW, sH);
                }
                GL43.glDispatchCompute((sW + 7) / 8, (sH + 7) / 8, 1);
                GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);

                GlStateManager._glUseProgram(progBlur);
                GL20.glUniform1i(uBlSrc, unit);
                GL20.glUniform1i(uBlSrcLod, 0);
                GL20.glUniform2i(uBlClampMax, sW - 1, sH - 1);
                GlStateManager._bindTexture(scratchId);
                GL42.glBindImageTexture(0, tempId, 0, false, 0, GL15.GL_WRITE_ONLY, GL30.GL_RGBA32F);
                GL20.glUniform1i(uBlHorizontal, 1);
                GL20.glUniform2i(uBlSrcOrigin, 0, 0);
                GL20.glUniform2i(uBlDstOrigin, 0, 0);
                GL20.glUniform2i(uBlSize, sW, sH);
                GL43.glDispatchCompute((sW + 7) / 8, (sH + 7) / 8, 1);
                GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);

                GlStateManager._bindTexture(tempId);
                GL42.glBindImageTexture(0, texId, lod, false, 0, GL15.GL_WRITE_ONLY, GL30.GL_RGBA32F);
                GL20.glUniform1i(uBlHorizontal, 0);
                GL20.glUniform2i(uBlSrcOrigin, wx0 - sx0, wy0 - sy0);
                GL20.glUniform2i(uBlDstOrigin, regOrigX + wx0, regOrigY + wy0);
                GL20.glUniform2i(uBlSize, wW, wH);
                GL43.glDispatchCompute((wW + 7) / 8, (wH + 7) / 8, 1);
                GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);

                cx0 = wx0 >> 1;
                cy0 = wy0 >> 1;
                cx1 = (wx1 + 1) >> 1;
                cy1 = (wy1 + 1) >> 1;
                ix0 = ix0 >> 1;
                iy0 = iy0 >> 1;
                ix1 = (ix1 + 1) >> 1;
                iy1 = (iy1 + 1) >> 1;
            }
        }
        if (probe != null)
        {
            probe.counter("evsm.pxact", (int) pxAct);
            probe.counter("evsm.pxcore", (int) pxCore);
            probe.counter("evsm.pxideal", (int) pxIdeal);
        }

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

    private static void ensureResources()
    {
        if (!programsAttempted)
        {
            programsAttempted = true;
            progConvert = buildProgram(CONVERT_SRC, "convert");
            progBlur = buildProgram(BLUR_SRC, "blur");
            progMip = buildProgram(MIP_SRC, "mip");
            if (progConvert != 0)
            {
                uCvSrc = GL20.glGetUniformLocation(progConvert, "srcDepth");
                uCvFar = GL20.glGetUniformLocation(progConvert, "far");
                uCvStep = GL20.glGetUniformLocation(progConvert, "srcStep");
                uCvSrcOrigin = GL20.glGetUniformLocation(progConvert, "srcOrigin");
                uCvDstOrigin = GL20.glGetUniformLocation(progConvert, "dstOrigin");
                uCvDstSize = GL20.glGetUniformLocation(progConvert, "dstSize");
            }
            if (progBlur != 0)
            {
                uBlSrc = GL20.glGetUniformLocation(progBlur, "srcTex");
                uBlSrcLod = GL20.glGetUniformLocation(progBlur, "srcLod");
                uBlHorizontal = GL20.glGetUniformLocation(progBlur, "horizontal");
                uBlSrcOrigin = GL20.glGetUniformLocation(progBlur, "srcOrigin");
                uBlDstOrigin = GL20.glGetUniformLocation(progBlur, "dstOrigin");
                uBlSize = GL20.glGetUniformLocation(progBlur, "size");
                uBlClampMax = GL20.glGetUniformLocation(progBlur, "clampMax");
            }
            if (progMip != 0)
            {
                uMpSrc = GL20.glGetUniformLocation(progMip, "srcTex");
                uMpSrcLod = GL20.glGetUniformLocation(progMip, "srcLod");
                uMpSrcOrigin = GL20.glGetUniformLocation(progMip, "srcOrigin");
                uMpDstOrigin = GL20.glGetUniformLocation(progMip, "dstOrigin");
                uMpDstSize = GL20.glGetUniformLocation(progMip, "dstSize");
            }
        }
        if (progConvert == 0 || progBlur == 0 || progMip == 0 || texId != 0)
        {
            return;
        }

        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int shift = SpotlightDepthAtlas.evsmShift();
        levels = Math.max(1,
            Integer.numberOfTrailingZeros(Integer.highestOneBit(SpotlightDepthAtlas.getTileSize())) - shift + 1);

        texId = GlStateManager._genTexture();
        GlStateManager._bindTexture(texId);
        GL42.glTexStorage2D(GL11.GL_TEXTURE_2D, levels, GL30.GL_RGBA32F,
            SpotlightDepthAtlas.getAtlasWidth() >> shift, SpotlightDepthAtlas.getAtlasHeight() >> shift);
        ShadowAllocLog.log("spot-evsm " + (SpotlightDepthAtlas.getAtlasWidth() >> shift) + "x"
                + (SpotlightDepthAtlas.getAtlasHeight() >> shift) + " rgba32f",
            ShadowAllocLog.mipChainBytes(SpotlightDepthAtlas.getAtlasWidth() >> shift,
                SpotlightDepthAtlas.getAtlasHeight() >> shift, levels, 16L));
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);

        int side = Math.max(1, SpotlightDepthAtlas.getTileSize() >> shift);
        tempId = allocScratch(side);
        scratchId = allocScratch(side);

        GlStateManager._bindTexture(prevTex);
    }

    private static int allocScratch(int side)
    {
        int id = GlStateManager._genTexture();
        GlStateManager._bindTexture(id);
        GL42.glTexStorage2D(GL11.GL_TEXTURE_2D, 1, GL30.GL_RGBA32F, side, side);
        ShadowAllocLog.log("spot-evsm scratch " + side + "^2 rgba32f", (long) side * side * 16L);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        return id;
    }

    private static int buildProgram(String src, String tag)
    {
        int shader = GL20.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL20.glShaderSource(shader, src);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] SpotShadowEvsm " + tag + " compute compile failed: " + GL20.glGetShaderInfoLog(shader));
            GL20.glDeleteShader(shader);
            return 0;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, shader);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(shader);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] SpotShadowEvsm " + tag + " compute link failed: " + GL20.glGetProgramInfoLog(prog));
            GL20.glDeleteProgram(prog);
            return 0;
        }
        return prog;
    }

    static long allocatedBytes()
    {
        long total = 0;
        int shift = SpotlightDepthAtlas.evsmShift();
        if (texId != 0)
        {
            total += ShadowAllocLog.mipChainBytes(SpotlightDepthAtlas.getAtlasWidth() >> shift,
                SpotlightDepthAtlas.getAtlasHeight() >> shift, levels, 16L);
        }
        long side = Math.max(1, SpotlightDepthAtlas.getTileSize() >> shift);
        if (tempId != 0)
        {
            total += side * side * 16L;
        }
        if (scratchId != 0)
        {
            total += side * side * 16L;
        }
        return total;
    }

    public static void delete()
    {
        ShadowBaker.invalidateOverlays();
        if (texId != 0)
        {
            GlStateManager._deleteTexture(texId);
            texId = 0;
        }
        if (tempId != 0)
        {
            GlStateManager._deleteTexture(tempId);
            tempId = 0;
        }
        if (scratchId != 0)
        {
            GlStateManager._deleteTexture(scratchId);
            scratchId = 0;
        }
        levels = 0;
        dirtyMask = 0L;
    }
}
