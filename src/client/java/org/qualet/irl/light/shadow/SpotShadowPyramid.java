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

public final class SpotShadowPyramid
{
    private static int texId = 0;
    private static int levels = 0;
    private static int program = 0;
    private static int uSrcTex, uSrcLod, uSrcIsDepth, uSrcOrigin, uDstOrigin, uDstSize;
    private static boolean programAttempted = false;
    private static long dirtyMask = 0L;
    private static final long[] dirtyRect = new long[SpotlightDepthAtlas.tileCount()];
    private static final long[] flushRect = new long[SpotlightDepthAtlas.tileCount()];

    private static final String COMPUTE_SRC =
        "#version 430 core\n" +
        "layout(local_size_x = 8, local_size_y = 8) in;\n" +
        "layout(rg32f, binding = 0) uniform writeonly image2D dstMip;\n" +
        "uniform sampler2D srcTex;\n" +
        "uniform int srcLod;\n" +
        "uniform int srcIsDepth;\n" +
        "uniform ivec2 srcOrigin;\n" +
        "uniform ivec2 dstOrigin;\n" +
        "uniform ivec2 dstSize;\n" +
        "void main()\n" +
        "{\n" +
        "    ivec2 g = ivec2(gl_GlobalInvocationID.xy);\n" +
        "    if (g.x >= dstSize.x || g.y >= dstSize.y) return;\n" +
        "    ivec2 s = srcOrigin + g * 2;\n" +
        "    vec2 a, b, c, d;\n" +
        "    if (srcIsDepth == 1)\n" +
        "    {\n" +
        "        a = vec2(texelFetch(srcTex, s,               0).r);\n" +
        "        b = vec2(texelFetch(srcTex, s + ivec2(1, 0), 0).r);\n" +
        "        c = vec2(texelFetch(srcTex, s + ivec2(0, 1), 0).r);\n" +
        "        d = vec2(texelFetch(srcTex, s + ivec2(1, 1), 0).r);\n" +
        "    }\n" +
        "    else\n" +
        "    {\n" +
        "        a = texelFetch(srcTex, s,               srcLod).rg;\n" +
        "        b = texelFetch(srcTex, s + ivec2(1, 0), srcLod).rg;\n" +
        "        c = texelFetch(srcTex, s + ivec2(0, 1), srcLod).rg;\n" +
        "        d = texelFetch(srcTex, s + ivec2(1, 1), srcLod).rg;\n" +
        "    }\n" +
        "    float mn = min(min(a.x, b.x), min(c.x, d.x));\n" +
        "    float mx = max(max(a.y, b.y), max(c.y, d.y));\n" +
        "    imageStore(dstMip, dstOrigin + g, vec4(mn, mx, 0.0, 0.0));\n" +
        "}\n";

    private SpotShadowPyramid()
    {}

    public static int getGlTextureId()
    {
        return texId;
    }

    static boolean readyForReuse() { return texId != 0 && program != 0; }

    public static void markDirty(int tile)
    {
        if (tile >= 0 && tile < SpotlightDepthAtlas.tileCount())
        {
            dirtyMask |= 1L << tile;
            dirtyRect[tile] = ShadowRect.FULL;
        }
    }

    public static void markDirtyRect(int tile, long rect)
    {
        if (tile < 0 || tile >= SpotlightDepthAtlas.tileCount())
        {
            return;
        }
        dirtyRect[tile] = (dirtyMask & (1L << tile)) != 0 ? ShadowRect.union(dirtyRect[tile], rect) : rect;
        dirtyMask |= 1L << tile;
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
        if (texId == 0 || program == 0)
        {
            return;
        }

        ShadowBakeProbe probe = ShadowEngine.bakeProbe();
        if (probe != null)
        {
            probe.counter("pyr.sp", Long.bitCount(mask));
        }
        long pxAct = 0, pxL0 = 0;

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

        GlStateManager._glUseProgram(program);
        GL20.glUniform1i(uSrcTex, unit);

        GlStateManager._bindTexture(depthTex);
        GL20.glUniform1i(uSrcIsDepth, 1);
        GL20.glUniform1i(uSrcLod, 0);
        bindDstLevel(0);
        for (int tile = 0; tile < SpotlightDepthAtlas.tileCount(); tile++)
        {
            if ((mask & (1L << tile)) == 0L)
            {
                continue;
            }
            int pixX = SpotlightDepthAtlas.tilePixelX(tile);
            int pixY = SpotlightDepthAtlas.tilePixelY(tile);
            int sz = SpotlightDepthAtlas.tileSizePx(tile);
            long r = flushRect[tile];
            int rx0 = r == ShadowRect.FULL ? 0 : ShadowRect.x0(r) & ~1;
            int ry0 = r == ShadowRect.FULL ? 0 : ShadowRect.y0(r) & ~1;
            int rx1 = r == ShadowRect.FULL ? sz : Math.min(sz, (ShadowRect.x1(r) + 1) & ~1);
            int ry1 = r == ShadowRect.FULL ? sz : Math.min(sz, (ShadowRect.y1(r) + 1) & ~1);
            GL20.glUniform2i(uSrcOrigin, pixX + rx0, pixY + ry0);
            long a0 = (long) ((rx1 - rx0) >> 1) * ((ry1 - ry0) >> 1);
            pxL0 += a0;
            pxAct += a0;
            dispatchRect((pixX >> 1) + (rx0 >> 1), (pixY >> 1) + (ry0 >> 1), (rx1 - rx0) >> 1, (ry1 - ry0) >> 1);
        }
        GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);

        GlStateManager._bindTexture(texId);
        GL20.glUniform1i(uSrcIsDepth, 0);
        for (int lod = 1; lod < levels; lod++)
        {
            GL20.glUniform1i(uSrcLod, lod - 1);
            bindDstLevel(lod);
            for (int tile = 0; tile < SpotlightDepthAtlas.tileCount(); tile++)
            {
                if ((mask & (1L << tile)) == 0L)
                {
                    continue;
                }
                int pixX = SpotlightDepthAtlas.tilePixelX(tile);
                int pixY = SpotlightDepthAtlas.tilePixelY(tile);
                int regionW = SpotlightDepthAtlas.tileSizePx(tile) >> (lod + 1);
                if (regionW == 0)
                {
                    continue;
                }
                long r = flushRect[tile];
                int step = 1 << (lod + 1);
                int ox0 = r == ShadowRect.FULL ? 0 : Math.min(regionW - 1, ShadowRect.x0(r) / step);
                int oy0 = r == ShadowRect.FULL ? 0 : Math.min(regionW - 1, ShadowRect.y0(r) / step);
                int ox1 = r == ShadowRect.FULL ? regionW : Math.min(regionW, (ShadowRect.x1(r) + step - 1) / step);
                int oy1 = r == ShadowRect.FULL ? regionW : Math.min(regionW, (ShadowRect.y1(r) + step - 1) / step);
                GL20.glUniform2i(uSrcOrigin, (pixX >> lod) + (ox0 << 1), (pixY >> lod) + (oy0 << 1));
                pxAct += (long) (ox1 - ox0) * (oy1 - oy0);
                dispatchRect((pixX >> (lod + 1)) + ox0, (pixY >> (lod + 1)) + oy0, ox1 - ox0, oy1 - oy0);
            }
            GL42.glMemoryBarrier(GL42.GL_TEXTURE_FETCH_BARRIER_BIT);
        }
        if (probe != null)
        {
            probe.counter("pyr.pxact", (int) pxAct);
            probe.counter("pyr.pxl0", (int) pxL0);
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

    private static void bindDstLevel(int dstLod)
    {
        GL42.glBindImageTexture(0, texId, dstLod, false, 0, GL15.GL_WRITE_ONLY, GL30.GL_RG32F);
    }

    private static void dispatchRect(int dstOrigX, int dstOrigY, int dstW, int dstH)
    {
        GL20.glUniform2i(uDstOrigin, dstOrigX, dstOrigY);
        GL20.glUniform2i(uDstSize, dstW, dstH);
        GL43.glDispatchCompute((dstW + 7) / 8, (dstH + 7) / 8, 1);
    }

    private static void ensureResources()
    {
        if (!programAttempted)
        {
            programAttempted = true;
            program = buildProgram();
            if (program != 0)
            {
                uSrcTex = GL20.glGetUniformLocation(program, "srcTex");
                uSrcLod = GL20.glGetUniformLocation(program, "srcLod");
                uSrcIsDepth = GL20.glGetUniformLocation(program, "srcIsDepth");
                uSrcOrigin = GL20.glGetUniformLocation(program, "srcOrigin");
                uDstOrigin = GL20.glGetUniformLocation(program, "dstOrigin");
                uDstSize = GL20.glGetUniformLocation(program, "dstSize");
            }
        }
        if (program == 0 || texId != 0)
        {
            return;
        }

        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        texId = GlStateManager._genTexture();
        GlStateManager._bindTexture(texId);
        levels = Integer.numberOfTrailingZeros(Integer.highestOneBit(SpotlightDepthAtlas.getTileSize()));
        GL42.glTexStorage2D(GL11.GL_TEXTURE_2D, levels, GL30.GL_RG32F,
            SpotlightDepthAtlas.getAtlasWidth() / 2, SpotlightDepthAtlas.getAtlasHeight() / 2);
        ShadowAllocLog.log("spot-pyr " + (SpotlightDepthAtlas.getAtlasWidth() / 2) + "x"
                + (SpotlightDepthAtlas.getAtlasHeight() / 2) + " rg32f",
            ShadowAllocLog.mipChainBytes(SpotlightDepthAtlas.getAtlasWidth() / 2,
                SpotlightDepthAtlas.getAtlasHeight() / 2, levels, 8L));
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels - 1);
        GlStateManager._bindTexture(prevTex);
    }

    static long allocatedBytes()
    {
        if (texId == 0)
        {
            return 0;
        }
        return ShadowAllocLog.mipChainBytes(SpotlightDepthAtlas.getAtlasWidth() / 2,
            SpotlightDepthAtlas.getAtlasHeight() / 2, levels, 8L);
    }

    private static int buildProgram()
    {
        int shader = GL20.glCreateShader(GL43.GL_COMPUTE_SHADER);
        GL20.glShaderSource(shader, COMPUTE_SRC);
        GL20.glCompileShader(shader);
        if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] SpotShadowPyramid compute compile failed: " + GL20.glGetShaderInfoLog(shader));
            GL20.glDeleteShader(shader);
            return 0;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, shader);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(shader);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
        {
            System.err.println("[irl-core] SpotShadowPyramid compute link failed: " + GL20.glGetProgramInfoLog(prog));
            GL20.glDeleteProgram(prog);
            return 0;
        }
        return prog;
    }

    public static void delete()
    {
        ShadowBaker.invalidateOverlays();
        if (texId != 0)
        {
            GlStateManager._deleteTexture(texId);
            texId = 0;
        }
        levels = 0;
        dirtyMask = 0L;
    }
}
