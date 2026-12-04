package org.qualet.irl.light.shadow;

import mchorse.bbs_mod.utils.ModelViewStack;
import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.VertexBuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.render.block.BlockRenderManager;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.List;

public final class ShadowRenderer
{
    private static final float NEAR = 0.05f;

    private static final Vector3f UP_Y = new Vector3f(0f, 1f, 0f);
    private static final Vector3f UP_Z = new Vector3f(0f, 0f, 1f);

    private static boolean inPass = false;
    private static boolean passStateSaved = false;

    private static int savedFbo;
    private static final int[] savedViewport = new int[4];
    private static boolean savedScissorEnabled;
    private static final int[] savedScissorBox = new int[4];
    private static boolean savedCullEnabled;
    private static int savedCullFace;
    private static int savedFrontFace;
    private static Matrix4f savedProj;
    private static VertexSorter savedSorter;
    private static boolean savedMaskR, savedMaskG, savedMaskB, savedMaskA;

    private static final Matrix4f currentView = new Matrix4f();
    private static final Matrix4f currentProj = new Matrix4f();

    private static double currentOriginX, currentOriginY, currentOriginZ;

    public static double currentOriginX() { return currentOriginX; }
    public static double currentOriginY() { return currentOriginY; }
    public static double currentOriginZ() { return currentOriginZ; }

    private static final Matrix4f spotProj = new Matrix4f();
    private static float spotProjFov = Float.NaN;
    private static float spotProjFar = Float.NaN;
    private static final Matrix4f pointProj = new Matrix4f();
    private static float pointProjFar = Float.NaN;
    private static final MatrixStack scratch = new MatrixStack();

    private static final ImmediateOccluderBatch casterBatch = new ImmediateOccluderBatch();

    private static long casterFailures;

    public static long casterFailures() { return casterFailures; }

    private ShadowRenderer()
    {}

    public static void beginBake()
    {
        passStateSaved = false;
    }

    public static void beginSpot(int tile,
                                 double lpx, double lpy, double lpz,
                                 float ldx, float ldy, float ldz,
                                 float range, float outerDeg,
                                 boolean toStatic, boolean clear)
    {
        savePassState();

        currentOriginX = Math.round((float) lpx);
        currentOriginY = Math.round((float) lpy);
        currentOriginZ = Math.round((float) lpz);
        float ex = (float) (lpx - currentOriginX);
        float ey = (float) (lpy - currentOriginY);
        float ez = (float) (lpz - currentOriginZ);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, SpotlightDepthAtlas.getFboId(toStatic));
        int px = SpotlightDepthAtlas.tilePixelX(tile);
        int py = SpotlightDepthAtlas.tilePixelY(tile);
        int ts = SpotlightDepthAtlas.tileSizePx(tile);
        GL11.glViewport(px, py, ts, ts);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(px, py, ts, ts);
        if (clear)
        {
            GL11.glClearDepth(1.0);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        }

        float fovDeg = Math.max(outerDeg, 1.0f);
        float far = Math.max(range, NEAR + 0.1f);
        if (fovDeg != spotProjFov || far != spotProjFar)
        {
            spotProj.identity().perspective((float) Math.toRadians(fovDeg), 1.0f, NEAR, far);
            spotProjFov = fovDeg;
            spotProjFar = far;
        }

        Vector3f up = pickStableUp(ldy);
        currentView.identity().lookAt(
            ex, ey, ez,
            ex + ldx, ey + ldy, ez + ldz,
            up.x, up.y, up.z
        );

        applyMatrices(spotProj);
    }

    public static void restrictScissorSpot(int tile, int localX, int localY, int w, int h)
    {
        int px = SpotlightDepthAtlas.tilePixelX(tile);
        int py = SpotlightDepthAtlas.tilePixelY(tile);
        GL11.glScissor(px + localX, py + localY, w, h);
    }

    public static void debugFillScissoredDepth()
    {
        GL11.glClearDepth(0.0);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glClearDepth(1.0);
    }

    public static void beginPointFace(int block, int face,
                                      double lpx, double lpy, double lpz,
                                      float radius,
                                      boolean toStatic, boolean clear)
    {
        savePassState();

        currentOriginX = Math.round((float) lpx);
        currentOriginY = Math.round((float) lpy);
        currentOriginZ = Math.round((float) lpz);
        float ex = (float) (lpx - currentOriginX);
        float ey = (float) (lpy - currentOriginY);
        float ez = (float) (lpz - currentOriginZ);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, PointDepthAtlas.getFboId(toStatic));
        int px = PointDepthAtlas.facePixelX(block, face);
        int py = PointDepthAtlas.facePixelY(block, face);
        int ts = PointDepthAtlas.faceSizePx(block);
        GL11.glViewport(px, py, ts, ts);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(px, py, ts, ts);
        if (clear)
        {
            GL11.glClearDepth(1.0);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        }

        float far = Math.max(radius, NEAR + 0.1f);
        if (far != pointProjFar)
        {
            pointProj.identity().perspective((float) Math.toRadians(90.0), 1.0f, NEAR, far);
            pointProjFar = far;
        }

        float dx, dy, dz, ux, uy, uz;
        switch (face)
        {
            case 0:  dx =  1; dy =  0; dz =  0; ux = 0; uy = -1; uz =  0; break;
            case 1:  dx = -1; dy =  0; dz =  0; ux = 0; uy = -1; uz =  0; break;
            case 2:  dx =  0; dy =  1; dz =  0; ux = 0; uy =  0; uz =  1; break;
            case 3:  dx =  0; dy = -1; dz =  0; ux = 0; uy =  0; uz = -1; break;
            case 4:  dx =  0; dy =  0; dz =  1; ux = 0; uy = -1; uz =  0; break;
            default: dx =  0; dy =  0; dz = -1; ux = 0; uy = -1; uz =  0; break;
        }

        currentView.identity().lookAt(
            ex, ey, ez,
            ex + dx, ey + dy, ez + dz,
            ux, uy, uz
        );

        applyMatrices(pointProj);
    }

    public static void beginCasterBatch()
    {
        if (!inPass)
        {
            return;
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        ShadowBakeState.setBaking(true);
    }

    public static void emitCaster(ShadowCasterSource source, Object caster, int casterType, float tickDelta)
    {
        if (caster == null || !inPass)
        {
            return;
        }

        VertexConsumerProvider.Immediate immediate = MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers();
        resetScratch();
        casterBatch.bind(immediate, scratch);
        casterBatch.mark();
        establishLightMatrices(currentView, currentProj);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        try
        {
            source.emitOccluder(caster, casterType, tickDelta, casterBatch);
        }
        catch (Throwable t)
        {
            casterFailures++;
            casterBatch.terminateRun(currentView, currentProj);
        }
    }

    public static void endCasterBatch()
    {
        try
        {
            if (inPass)
            {
                flushCasterImmediate(MinecraftClient.getInstance().getBufferBuilders().getEntityVertexConsumers(), currentView, currentProj);
            }
        }
        finally
        {
            ShadowBakeState.setBaking(false);
        }
    }

    static void flushCasterImmediate(VertexConsumerProvider.Immediate immediate, Matrix4f view, Matrix4f proj)
    {
        establishLightMatrices(view, proj);
        try
        {
            immediate.draw();
        }
        catch (Throwable t)
        {
            casterFailures++;
        }
    }

    static void establishLightMatrices(Matrix4f view, Matrix4f proj)
    {
        RenderSystem.setProjectionMatrix(proj, VertexSorter.BY_DISTANCE);
        ModelViewStack.loadIdentity();
        ModelViewStack.multiply(view);
        RenderSystem.applyModelViewMatrix();
    }

    private static boolean blockRenderErrorLogged = false;
    private static final Random cutoutRandom = Random.create();

    private static final Long2ObjectOpenHashMap<VertexBuffer> blockVboById = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<List<BlockShadowEntry>> blockVboListById = new Long2ObjectOpenHashMap<>();

    private static final class CutoutVbos
    {
        VertexBuffer cutout;
        VertexBuffer cutoutMipped;

        void close()
        {
            if (cutout != null) { try { cutout.close(); } catch (Throwable ignored) {} cutout = null; }
            if (cutoutMipped != null) { try { cutoutMipped.close(); } catch (Throwable ignored) {} cutoutMipped = null; }
        }
    }

    private static final Long2ObjectOpenHashMap<CutoutVbos> cutoutVboById = new Long2ObjectOpenHashMap<>();
    private static final Long2ObjectOpenHashMap<List<BlockShadowEntry>> cutoutVboListById = new Long2ObjectOpenHashMap<>();

    public static void renderBlocksDepth(long id, List<BlockShadowEntry> blocks)
    {
        if (blocks == null || blocks.isEmpty() || !inPass)
        {
            return;
        }

        renderBlocksDepthCutout(id, blocks);

        VertexBuffer vb = blockVboById.get(id);
        boolean sameBlocks = blockVboListById.get(id) == blocks;
        if (!sameBlocks)
        {
            boolean anyShape = false;
            for (int i = 0, n = blocks.size(); i < n; i++)
            {
                BlockShadowEntry e = blocks.get(i);
                if (e != null && e.shape != null)
                {
                    anyShape = true;
                    break;
                }
            }
            if (!anyShape)
            {
                releaseBlockVbo(id);
                blockVboById.put(id, null);
                blockVboListById.put(id, blocks);
                return;
            }
        }
        else if (vb == null)
        {
            return;
        }

        ShadowBakeState.setBaking(true);
        boolean disabledCull = false;
        try
        {
            RenderSystem.disableCull();
            disabledCull = true;
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShader(GameRenderer::getPositionProgram);

            if (!sameBlocks)
            {
                if (vb != null)
                {
                    try { vb.close(); } catch (Throwable ignored) {}
                }
                vb = buildBlockVbo(blocks);
                blockVboById.put(id, vb);
                blockVboListById.put(id, blocks);
            }

            if (vb != null)
            {
                vb.bind();
                vb.draw(currentView, currentProj, RenderSystem.getShader());
                VertexBuffer.unbind();
            }
        }
        catch (Throwable t)
        {
            if (!blockRenderErrorLogged)
            {
                blockRenderErrorLogged = true;
                System.err.println("[irlite] renderBlocksDepth failed: " + t);
                t.printStackTrace();
            }
            releaseBlockVbo(id);
        }
        finally
        {
            if (disabledCull)
            {
                restoreCullState();
            }
            ShadowBakeState.setBaking(false);
        }
    }

    private static VertexBuffer buildBlockVbo(List<BlockShadowEntry> blocks)
    {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf;
        buf = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION);

        QuadBoxConsumer consumer = new QuadBoxConsumer(buf);
        consumer.originX = currentOriginX;
        consumer.originY = currentOriginY;
        consumer.originZ = currentOriginZ;
        for (int i = 0, n = blocks.size(); i < n; i++)
        {
            BlockShadowEntry entry = blocks.get(i);
            if (entry == null || entry.shape == null)
            {
                continue;
            }
            consumer.ox = entry.pos.getX();
            consumer.oy = entry.pos.getY();
            consumer.oz = entry.pos.getZ();
            entry.shape.forEachBox(consumer);
        }

        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        Bufs.upload(vb, buf);
        VertexBuffer.unbind();
        return vb;
    }

    public static void releaseBlockVbo(long id)
    {
        VertexBuffer vb = blockVboById.remove(id);
        if (vb != null)
        {
            try { vb.close(); } catch (Throwable ignored) {}
        }
        blockVboListById.remove(id);
    }

    public static void retainBlockVbos(LongSet liveIds)
    {
        if (!blockVboById.isEmpty())
        {
            ObjectIterator<Long2ObjectMap.Entry<VertexBuffer>> it = blockVboById.long2ObjectEntrySet().iterator();
            while (it.hasNext())
            {
                Long2ObjectMap.Entry<VertexBuffer> me = it.next();
                if (!liveIds.contains(me.getLongKey()))
                {
                    VertexBuffer vb = me.getValue();
                    if (vb != null)
                    {
                        try { vb.close(); } catch (Throwable ignored) {}
                    }
                    blockVboListById.remove(me.getLongKey());
                    it.remove();
                }
            }
        }

        if (!cutoutVboById.isEmpty())
        {
            ObjectIterator<Long2ObjectMap.Entry<CutoutVbos>> it = cutoutVboById.long2ObjectEntrySet().iterator();
            while (it.hasNext())
            {
                Long2ObjectMap.Entry<CutoutVbos> me = it.next();
                if (!liveIds.contains(me.getLongKey()))
                {
                    CutoutVbos v = me.getValue();
                    if (v != null)
                    {
                        v.close();
                    }
                    cutoutVboListById.remove(me.getLongKey());
                    it.remove();
                }
            }
        }
    }

    private static void renderBlocksDepthCutout(long id, List<BlockShadowEntry> blocks)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        if (world == null)
        {
            return;
        }

        BlockRenderManager brm = mc.getBlockRenderManager();
        if (brm == null)
        {
            return;
        }

        CutoutVbos vbos = cutoutVboById.get(id);
        boolean sameBlocks = cutoutVboListById.get(id) == blocks;
        if (!sameBlocks)
        {
            boolean any = false;
            for (int i = 0, n = blocks.size(); i < n; i++)
            {
                BlockShadowEntry e = blocks.get(i);
                if (e != null && e.cutout)
                {
                    any = true;
                    break;
                }
            }
            if (!any)
            {
                releaseCutoutVbos(id);
                cutoutVboById.put(id, null);
                cutoutVboListById.put(id, blocks);
                return;
            }
        }
        else if (vbos == null)
        {
            return;
        }

        if (!sameBlocks)
        {
            if (vbos != null)
            {
                vbos.close();
            }
            ShadowBakeState.setBaking(true);
            try
            {
                vbos = buildCutoutVbos(blocks, world, brm);
            }
            catch (Throwable t)
            {
                if (!blockRenderErrorLogged)
                {
                    blockRenderErrorLogged = true;
                    System.err.println("[irlite] buildCutoutVbos failed: " + t);
                    t.printStackTrace();
                }
                releaseCutoutVbos(id);
                return;
            }
            finally
            {
                ShadowBakeState.setBaking(false);
            }
            cutoutVboById.put(id, vbos);
            cutoutVboListById.put(id, blocks);
        }

        try
        {
            drawCutoutVbo(RenderLayer.getCutout(), vbos.cutout);
            drawCutoutVbo(RenderLayer.getCutoutMipped(), vbos.cutoutMipped);
        }
        catch (Throwable t)
        {
            if (!blockRenderErrorLogged)
            {
                blockRenderErrorLogged = true;
                System.err.println("[irlite] drawCutoutVbo failed: " + t);
                t.printStackTrace();
            }
        }
    }

    private static CutoutVbos buildCutoutVbos(List<BlockShadowEntry> blocks, ClientWorld world, BlockRenderManager brm)
    {
        CutoutVbos out = new CutoutVbos();
        out.cutout = buildCutoutLayerVbo(blocks, world, brm, RenderLayer.getCutout());
        out.cutoutMipped = buildCutoutLayerVbo(blocks, world, brm, RenderLayer.getCutoutMipped());
        return out;
    }

    private static VertexBuffer buildCutoutLayerVbo(List<BlockShadowEntry> blocks, ClientWorld world, BlockRenderManager brm, RenderLayer layer)
    {
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf;
        buf = Bufs.begin(layer.getDrawMode(), layer.getVertexFormat());

        resetScratch();
        MatrixStack stack = scratch;
        for (int i = 0, n = blocks.size(); i < n; i++)
        {
            BlockShadowEntry entry = blocks.get(i);
            if (entry == null || !entry.cutout)
            {
                continue;
            }
            BlockPos p = entry.pos;
            BlockState state = world.getBlockState(p);
            if (state.isAir())
            {
                continue;
            }

            RenderLayer bl;
            try
            {
                bl = RenderLayers.getBlockLayer(state);
            }
            catch (Throwable t)
            {
                continue;
            }
            if (bl != layer)
            {
                continue;
            }

            stack.push();
            stack.translate(p.getX() - currentOriginX, p.getY() - currentOriginY, p.getZ() - currentOriginZ);
            cutoutRandom.setSeed(state.getRenderingSeed(p));
            try
            {
                brm.renderBlock(state, p, world, stack, buf, true, cutoutRandom);
            }
            catch (Throwable t)
            {
            }
            stack.pop();
        }

        var built = buf.endNullable();
        if (built == null)
        {
            return null;
        }
        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(built);
        VertexBuffer.unbind();
        return vb;
    }

    private static void drawCutoutVbo(RenderLayer layer, VertexBuffer vb)
    {
        if (vb == null)
        {
            return;
        }
        layer.startDrawing();
        try
        {
            vb.bind();
            vb.draw(currentView, currentProj, RenderSystem.getShader());
            VertexBuffer.unbind();
        }
        finally
        {
            layer.endDrawing();
        }
    }

    private static void releaseCutoutVbos(long id)
    {
        CutoutVbos v = cutoutVboById.remove(id);
        if (v != null)
        {
            v.close();
        }
        cutoutVboListById.remove(id);
    }

    private static final class QuadBoxConsumer implements net.minecraft.util.shape.VoxelShapes.BoxConsumer
    {
        final BufferBuilder buf;
        int ox, oy, oz;
        double originX, originY, originZ;

        QuadBoxConsumer(BufferBuilder buf)
        {
            this.buf = buf;
        }

        @Override
        public void consume(double minX, double minY, double minZ,
                            double maxX, double maxY, double maxZ)
        {
            float x1 = (float) (ox - originX + minX);
            float y1 = (float) (oy - originY + minY);
            float z1 = (float) (oz - originZ + minZ);
            float x2 = (float) (ox - originX + maxX);
            float y2 = (float) (oy - originY + maxY);
            float z2 = (float) (oz - originZ + maxZ);

            buf.vertex(x1, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x1, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z2)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z2)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x1, y1, z1)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z1)/*$ nx*/.next()/**/;
            buf.vertex(x1, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x2, y1, z2)/*$ nx*/.next()/**/;
            buf.vertex(x2, y2, z2)/*$ nx*/.next()/**/;
            buf.vertex(x1, y2, z2)/*$ nx*/.next()/**/;
        }
    }

    public static void endPass()
    {
        if (!inPass)
        {
            return;
        }

        ModelViewStack.pop();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(savedProj, savedSorter);

        GL11.glColorMask(savedMaskR, savedMaskG, savedMaskB, savedMaskA);
        restoreCullState();

        if (savedScissorEnabled)
        {
            GL11.glScissor(savedScissorBox[0], savedScissorBox[1], savedScissorBox[2], savedScissorBox[3]);
        }
        else
        {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
        GL11.glViewport(savedViewport[0], savedViewport[1], savedViewport[2], savedViewport[3]);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, savedFbo);

        inPass = false;
    }

    private static void savePassState()
    {
        inPass = true;
        if (passStateSaved)
        {
            return;
        }

        savedFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, savedViewport);
        savedScissorEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (savedScissorEnabled)
        {
            GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, savedScissorBox);
        }
        savedProj = RenderSystem.getProjectionMatrix();
        savedSorter = RenderSystem.getVertexSorting();
        savedCullEnabled = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        savedCullFace = GL11.glGetInteger(GL11.GL_CULL_FACE_MODE);
        savedFrontFace = GL11.glGetInteger(GL11.GL_FRONT_FACE);

        try (org.lwjgl.system.MemoryStack stack = org.lwjgl.system.MemoryStack.stackPush())
        {
            java.nio.IntBuffer maskBuf = stack.mallocInt(4);
            GL11.glGetIntegerv(GL11.GL_COLOR_WRITEMASK, maskBuf);
            savedMaskR = maskBuf.get(0) != 0;
            savedMaskG = maskBuf.get(1) != 0;
            savedMaskB = maskBuf.get(2) != 0;
            savedMaskA = maskBuf.get(3) != 0;
        }

        passStateSaved = true;
    }

    private static void restoreCullState()
    {
        GL11.glCullFace(savedCullFace);
        GL11.glFrontFace(savedFrontFace);

        if (savedCullEnabled)
        {
            RenderSystem.enableCull();
        }
        else
        {
            RenderSystem.disableCull();
        }
    }

    private static void applyMatrices(Matrix4f proj)
    {
        GL11.glColorMask(true, true, true, true);

        RenderSystem.setProjectionMatrix(proj, VertexSorter.BY_DISTANCE);
        currentProj.set(proj);

        ModelViewStack.push();
        ModelViewStack.loadIdentity();
        ModelViewStack.multiply(currentView);
        RenderSystem.applyModelViewMatrix();
    }

    private static Vector3f pickStableUp(float dy)
    {
        return Math.abs(dy) > 0.99f ? UP_Z : UP_Y;
    }

    private static void resetScratch()
    {
        while (!scratch.isEmpty())
        {
            scratch.pop();
        }
        scratch.loadIdentity();
    }
}
