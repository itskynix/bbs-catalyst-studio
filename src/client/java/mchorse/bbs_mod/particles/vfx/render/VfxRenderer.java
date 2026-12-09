package mchorse.bbs_mod.particles.vfx.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.runtime.VfxEmitterState;
import mchorse.bbs_mod.particles.vfx.runtime.VfxNoise;
import mchorse.bbs_mod.particles.vfx.runtime.VfxRunner;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.render.WorldRenderer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Supplier;

public final class VfxRenderer
{
    private static final Link DEFAULT_PARTICLE_TEX = Link.assets("textures/default_particles.png");
    private static NativeImageBackedTexture whiteTexture;
    private static NativeImageBackedTexture softDotTexture;

    private static final Vector3f CAM_RIGHT = new Vector3f();
    private static final Vector3f CAM_UP = new Vector3f();
    private static final Vector3f CAM_LOOK = new Vector3f();
    private static final Vector3f TEMP_A = new Vector3f();
    private static final Vector3f TEMP_B = new Vector3f();
    private static final Vector3f TEMP_C = new Vector3f();
    private static final Vector3f TEMP_D = new Vector3f();
    private static final Vector3f TEMP_VEL = new Vector3f();
    private static final Vector3f TEMP_ROT = new Vector3f();

    private VfxRenderer()
    {}

    private static int getSoftDotTextureId()
    {
        if (softDotTexture == null)
        {
            int size = 32;

            softDotTexture = new NativeImageBackedTexture(size, size, false);

            NativeImage image = softDotTexture.getImage();
            float center = (size - 1) / 2F;

            for (int y = 0; y < size; y++)
            {
                for (int x = 0; x < size; x++)
                {
                    float distance = (float) Math.sqrt((x - center) * (x - center) + (y - center) * (y - center)) / (size / 2F);
                    float fall = Math.max(0F, Math.min(1F, 1F - distance));
                    int alpha = Math.round(fall * fall * (3F - 2F * fall) * 255F);

                    image.setColor(x, y, (alpha << 24) | 0xFFFFFF);
                }
            }

            softDotTexture.upload();
            softDotTexture.setFilter(true, false);
        }

        return softDotTexture.getGlId();
    }

    private static int getWhiteTextureId()
    {
        if (whiteTexture == null)
        {
            whiteTexture = new NativeImageBackedTexture(4, 4, false);
            NativeImage image = whiteTexture.getImage();

            for (int y = 0; y < 4; y++)
            {
                for (int x = 0; x < 4; x++)
                {
                    image.setColor(x, y, -1);
                }
            }

            whiteTexture.upload();
        }

        return whiteTexture.getGlId();
    }

    public static void render(VfxRunner runner, Camera camera, VertexFormat format, Supplier<ShaderProgram> program, MatrixStack stack, int overlay, float transition, boolean blend)
    {
        if (runner == null || runner.system == null || camera == null)
        {
            return;
        }

        computeCameraBasis(camera);

        Matrix4f matrix = stack.peek().getPositionMatrix();

        try
        {
            for (VfxEmitterState st : runner.states)
            {
                VfxEmitter e = st.emitter;

                if (!runner.isEmitterActive(e) || !e.renderEnabled)
                {
                    continue;
                }

                if (e.renderMode != VfxEmitter.RenderMode.LINE && st.count <= 0)
                {
                    continue;
                }

                applyBlendState(e.blendMode, blend);
                bindEmitterTexture(runner, e);

                BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, format);

                switch (e.renderMode)
                {
                    case SPRITE -> buildSprites(runner, st, camera, format, builder, matrix, overlay, transition);
                    case TRAIL -> buildTrails(runner, st, camera, format, builder, matrix, overlay, transition);
                    case LINE -> buildLines(runner, st, camera, format, builder, matrix, overlay, transition);
                    case MODEL -> buildModelsOrCubes(runner, st, camera, format, builder, matrix, overlay, transition);
                }

                RenderSystem.setShader(program);
                RenderSystem.disableCull();
                Bufs.draw(builder);
                RenderSystem.enableCull();
            }
        }
        finally
        {
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
        }
    }

    public static void renderUI(VfxRunner runner, MatrixStack stack, float transition)
    {
        if (runner == null || runner.system == null)
        {
            return;
        }

        Matrix4f matrix = stack.peek().getPositionMatrix();

        try
        {
            for (VfxEmitterState st : runner.states)
            {
                VfxEmitter e = st.emitter;

                if (!runner.isEmitterActive(e) || !e.renderEnabled || st.count <= 0)
                {
                    continue;
                }

                applyBlendState(e.blendMode, true);
                bindEmitterTexture(runner, e);

                BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);
                int limit = Math.min(st.count, 32);

                for (int i = 0; i < limit; i++)
                {
                    float px = (float) (Lerps.lerp(st.prevX[i], st.posX[i], transition) - (e.localSpace ? 0D : runner.worldPos.x));
                    float py = (float) (Lerps.lerp(st.prevY[i], st.posY[i], transition) - (e.localSpace ? 0D : runner.worldPos.y));
                    float pz = (float) (Lerps.lerp(st.prevZ[i], st.posZ[i], transition) - (e.localSpace ? 0D : runner.worldPos.z));
                    float hs = Math.max(0.05F, st.size[i] * 0.5F);

                    float u1 = 0F, v1 = 0F, u2 = 1F, v2 = 1F;

                    if (e.renderMode == VfxEmitter.RenderMode.SPRITE && e.flipbookEnabled && (e.flipbookCols > 1 || e.flipbookRows > 1))
                    {
                        int cols = Math.max(1, e.flipbookCols);
                        int rows = Math.max(1, e.flipbookRows);
                        int frame = st.flipbookFrame[i] % (cols * rows);
                        int cx = frame % cols;
                        int cy = frame / cols;

                        u1 = cx / (float) cols;
                        u2 = (cx + 1) / (float) cols;
                        v1 = cy / (float) rows;
                        v2 = (cy + 1) / (float) rows;
                    }

                    writeVertexUI(builder, matrix, px + hs, py - hs, pz, u2, v2, st.r[i], st.g[i], st.b[i], st.a[i]);
                    writeVertexUI(builder, matrix, px + hs, py + hs, pz, u2, v1, st.r[i], st.g[i], st.b[i], st.a[i]);
                    writeVertexUI(builder, matrix, px - hs, py + hs, pz, u1, v1, st.r[i], st.g[i], st.b[i], st.a[i]);
                    writeVertexUI(builder, matrix, px - hs, py + hs, pz, u1, v1, st.r[i], st.g[i], st.b[i], st.a[i]);
                    writeVertexUI(builder, matrix, px - hs, py - hs, pz, u1, v2, st.r[i], st.g[i], st.b[i], st.a[i]);
                    writeVertexUI(builder, matrix, px + hs, py - hs, pz, u2, v2, st.r[i], st.g[i], st.b[i], st.a[i]);
                }

                RenderSystem.setShader(GameRenderer::getPositionTexColorProgram);
                RenderSystem.disableCull();
                Bufs.draw(builder);
                RenderSystem.enableCull();
            }
        }
        finally
        {
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
        }
    }

    private static void applyBlendState(VfxEmitter.BlendMode mode, boolean allowBlend)
    {
        if (!allowBlend)
        {
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);

            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);

        switch (mode)
        {
            case ALPHA -> RenderSystem.defaultBlendFunc();
            case ADDITIVE -> RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
            case MULTIPLY -> RenderSystem.blendFunc(GlStateManager.SrcFactor.DST_COLOR, GlStateManager.DstFactor.ONE_MINUS_SRC_ALPHA);
        }
    }

    private static void bindEmitterTexture(VfxRunner runner, VfxEmitter e)
    {
        if (e.renderMode == VfxEmitter.RenderMode.LINE || e.renderMode == VfxEmitter.RenderMode.MODEL)
        {
            RenderSystem.setShaderTexture(0, getWhiteTextureId());

            return;
        }

        Link texLink = runner.textureOverride != null ? runner.textureOverride : e.texture;

        if (e.renderMode == VfxEmitter.RenderMode.TRAIL && (texLink == null || DEFAULT_PARTICLE_TEX.equals(texLink)))
        {
            RenderSystem.setShaderTexture(0, getWhiteTextureId());

            return;
        }

        if (texLink == null)
        {
            RenderSystem.setShaderTexture(0, getSoftDotTextureId());

            return;
        }

        Texture texture = BBSModClient.getTextures().getTexture(texLink);

        BBSModClient.getTextures().bindTexture(texture);
    }

    private static void computeCameraBasis(Camera camera)
    {
        CAM_LOOK.set(camera.getLookDirection()).normalize();
        CAM_RIGHT.set(0F, 1F, 0F).cross(CAM_LOOK);

        if (CAM_RIGHT.lengthSquared() < 1e-5F)
        {
            CAM_RIGHT.set(1F, 0F, 0F);
        }
        else
        {
            CAM_RIGHT.normalize();
        }

        CAM_UP.set(CAM_LOOK).cross(CAM_RIGHT).normalize();
    }

    private static void resolveWorldPos(VfxRunner runner, VfxEmitter e, double lx, double ly, double lz, Vector3f outWorld)
    {
        if (e.localSpace)
        {
            outWorld.set((float) lx, (float) ly, (float) lz);
            runner.worldRotation.transform(outWorld);
            outWorld.add((float) runner.worldPos.x, (float) runner.worldPos.y, (float) runner.worldPos.z);
        }
        else
        {
            outWorld.set((float) lx, (float) ly, (float) lz);
        }
    }

    private static int sampleLight(VfxRunner runner, VfxEmitter e, float wx, float wy, float wz)
    {
        if (!e.lit || runner.world == null)
        {
            return LightmapTextureManager.pack(15, 15);
        }

        BlockPos pos = new BlockPos((int) Math.floor(wx), (int) Math.floor(wy), (int) Math.floor(wz));

        return WorldRenderer.getLightmapCoordinates(runner.world, pos);
    }

    private static void buildSprites(VfxRunner runner, VfxEmitterState st, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix, int overlay, float transition)
    {
        VfxEmitter e = st.emitter;
        int cols = e.flipbookEnabled ? Math.max(1, e.flipbookCols) : 1;
        int rows = e.flipbookEnabled ? Math.max(1, e.flipbookRows) : 1;
        int totalFrames = cols * rows;

        for (int i = 0; i < st.count; i++)
        {
            double ix = Lerps.lerp(st.prevX[i], st.posX[i], transition);
            double iy = Lerps.lerp(st.prevY[i], st.posY[i], transition);
            double iz = Lerps.lerp(st.prevZ[i], st.posZ[i], transition);

            resolveWorldPos(runner, e, ix, iy, iz, TEMP_A);
            int light = sampleLight(runner, e, TEMP_A.x, TEMP_A.y, TEMP_A.z);

            float cx = TEMP_A.x - (float) camera.position.x;
            float cy = TEMP_A.y - (float) camera.position.y;
            float cz = TEMP_A.z - (float) camera.position.z;

            float hs = st.size[i] * 0.5F;
            float r = st.r[i], g = st.g[i], b = st.b[i], a = st.a[i];

            float u1 = 0F, v1 = 0F, u2 = 1F, v2 = 1F;

            if (totalFrames > 1)
            {
                int frame = Math.floorMod(st.flipbookFrame[i], totalFrames);
                int fx = frame % cols;
                int fy = frame / cols;

                u1 = fx / (float) cols;
                u2 = (fx + 1) / (float) cols;
                v1 = fy / (float) rows;
                v2 = (fy + 1) / (float) rows;
            }

            Vector3f right = TEMP_B;
            Vector3f up = TEMP_C;

            switch (e.facingMode)
            {
                case HORIZONTAL ->
                {
                    right.set(1F, 0F, 0F);
                    up.set(0F, 0F, 1F);
                }
                case AXIS_Y ->
                {
                    right.set(CAM_RIGHT.x, 0F, CAM_RIGHT.z);

                    if (right.lengthSquared() < 1e-5F)
                    {
                        right.set(1F, 0F, 0F);
                    }
                    else
                    {
                        right.normalize();
                    }

                    up.set(0F, 1F, 0F);
                }
                case VELOCITY_STRETCHED ->
                {
                    TEMP_VEL.set(st.velX[i], st.velY[i], st.velZ[i]);

                    if (e.localSpace)
                    {
                        runner.worldRotation.transform(TEMP_VEL);
                    }

                    float speed = TEMP_VEL.length();

                    if (speed > 0.05F)
                    {
                        up.set(TEMP_VEL).div(speed);
                        right.set(up).cross(CAM_LOOK);

                        if (right.lengthSquared() < 1e-5F)
                        {
                            right.set(CAM_RIGHT);
                        }
                        else
                        {
                            right.normalize();
                        }

                        float stretch = 1F + speed * Math.max(0F, e.velocityStretch);

                        up.mul(hs * stretch);
                        right.mul(hs);
                        emitQuad(builder, format, matrix, cx, cy, cz, right, up, u1, v1, u2, v2, r, g, b, a, overlay, light, CAM_LOOK);
                        continue;
                    }
                    else
                    {
                        right.set(CAM_RIGHT);
                        up.set(CAM_UP);
                    }
                }
                default ->
                {
                    right.set(CAM_RIGHT);
                    up.set(CAM_UP);
                }
            }

            float angleRad = MathUtils.toRad(Lerps.lerp(st.prevRot[i], st.rot[i], transition));

            if (Math.abs(angleRad) > 1e-4F)
            {
                float cos = (float) Math.cos(angleRad);
                float sin = (float) Math.sin(angleRad);
                float rx = right.x, ry = right.y, rz = right.z;
                float ux = up.x, uy = up.y, uz = up.z;

                right.set(rx * cos + ux * sin, ry * cos + uy * sin, rz * cos + uz * sin);
                up.set(ux * cos - rx * sin, uy * cos - ry * sin, uz * cos - rz * sin);
            }

            right.mul(hs);
            up.mul(hs);

            emitQuad(builder, format, matrix, cx, cy, cz, right, up, u1, v1, u2, v2, r, g, b, a, overlay, light, CAM_LOOK);
        }
    }

    private static void emitQuad(
        BufferBuilder builder, VertexFormat format, Matrix4f matrix,
        float cx, float cy, float cz, Vector3f right, Vector3f up,
        float u1, float v1, float u2, float v2,
        float r, float g, float b, float a, int overlay, int light, Vector3f normal)
    {
        float x0 = cx - right.x - up.x, y0 = cy - right.y - up.y, z0 = cz - right.z - up.z;
        float x1 = cx + right.x - up.x, y1 = cy + right.y - up.y, z1 = cz + right.z - up.z;
        float x2 = cx + right.x + up.x, y2 = cy + right.y + up.y, z2 = cz + right.z + up.z;
        float x3 = cx - right.x + up.x, y3 = cy - right.y + up.y, z3 = cz - right.z + up.z;

        writeVertex(builder, format, matrix, x1, y1, z1, u2, v2, r, g, b, a, overlay, light, normal);
        writeVertex(builder, format, matrix, x0, y0, z0, u1, v2, r, g, b, a, overlay, light, normal);
        writeVertex(builder, format, matrix, x3, y3, z3, u1, v1, r, g, b, a, overlay, light, normal);
        writeVertex(builder, format, matrix, x3, y3, z3, u1, v1, r, g, b, a, overlay, light, normal);
        writeVertex(builder, format, matrix, x2, y2, z2, u2, v1, r, g, b, a, overlay, light, normal);
        writeVertex(builder, format, matrix, x1, y1, z1, u2, v2, r, g, b, a, overlay, light, normal);
    }

    private static void buildTrails(VfxRunner runner, VfxEmitterState st, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix, int overlay, float transition)
    {
        VfxEmitter e = st.emitter;

        if (st.trailX == null || st.trailCap <= 1)
        {
            return;
        }

        int light = LightmapTextureManager.pack(15, 15);

        for (int i = 0; i < st.count; i++)
        {
            int n = st.trailCount[i];

            if (n < 2)
            {
                continue;
            }

            int base = i * st.trailCap;
            int oldestIdx = (st.trailHead[i] - n + st.trailCap) % st.trailCap;
            float r = st.r[i], g = st.g[i], b = st.b[i], baseA = st.a[i];

            for (int k = 0; k < n - 1; k++)
            {
                int i0 = (oldestIdx + k) % st.trailCap;
                int i1 = (oldestIdx + k + 1) % st.trailCap;

                resolveWorldPos(runner, e, st.trailX[base + i0], st.trailY[base + i0], st.trailZ[base + i0], TEMP_A);
                resolveWorldPos(runner, e, st.trailX[base + i1], st.trailY[base + i1], st.trailZ[base + i1], TEMP_B);

                if (k == n - 2)
                {
                    double ix = Lerps.lerp(st.prevX[i], st.posX[i], transition);
                    double iy = Lerps.lerp(st.prevY[i], st.posY[i], transition);
                    double iz = Lerps.lerp(st.prevZ[i], st.posZ[i], transition);

                    resolveWorldPos(runner, e, ix, iy, iz, TEMP_B);
                }

                float ax = TEMP_A.x - (float) camera.position.x;
                float ay = TEMP_A.y - (float) camera.position.y;
                float az = TEMP_A.z - (float) camera.position.z;
                float bx = TEMP_B.x - (float) camera.position.x;
                float by = TEMP_B.y - (float) camera.position.y;
                float bz = TEMP_B.z - (float) camera.position.z;

                TEMP_VEL.set(bx - ax, by - ay, bz - az);

                if (TEMP_VEL.lengthSquared() < 1e-6F)
                {
                    continue;
                }

                TEMP_C.set(TEMP_VEL).cross(CAM_LOOK);

                if (TEMP_C.lengthSquared() < 1e-6F)
                {
                    TEMP_C.set(CAM_RIGHT);
                }
                else
                {
                    TEMP_C.normalize();
                }

                float t0 = k / (float) (n - 1);
                float t1 = (k + 1) / (float) (n - 1);
                float w0 = e.trailWidth * 0.5F * e.trailWidthCurve.evaluateCurve(1F - t0);
                float w1 = e.trailWidth * 0.5F * e.trailWidthCurve.evaluateCurve(1F - t1);
                float a0 = baseA * t0;
                float a1 = baseA * t1;

                float rx0 = TEMP_C.x * w0, ry0 = TEMP_C.y * w0, rz0 = TEMP_C.z * w0;
                float rx1 = TEMP_C.x * w1, ry1 = TEMP_C.y * w1, rz1 = TEMP_C.z * w1;

                writeVertex(builder, format, matrix, ax - rx0, ay - ry0, az - rz0, t0, 0F, r, g, b, a0, overlay, light, CAM_LOOK);
                writeVertex(builder, format, matrix, ax + rx0, ay + ry0, az + rz0, t0, 1F, r, g, b, a0, overlay, light, CAM_LOOK);
                writeVertex(builder, format, matrix, bx + rx1, by + ry1, bz + rz1, t1, 1F, r, g, b, a1, overlay, light, CAM_LOOK);
                writeVertex(builder, format, matrix, bx + rx1, by + ry1, bz + rz1, t1, 1F, r, g, b, a1, overlay, light, CAM_LOOK);
                writeVertex(builder, format, matrix, bx - rx1, by - ry1, bz - rz1, t1, 0F, r, g, b, a1, overlay, light, CAM_LOOK);
                writeVertex(builder, format, matrix, ax - rx0, ay - ry0, az - rz0, t0, 0F, r, g, b, a0, overlay, light, CAM_LOOK);
            }
        }
    }

    private static void buildLines(VfxRunner runner, VfxEmitterState st, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix, int overlay, float transition)
    {
        VfxEmitter e = st.emitter;
        int segs = Math.max(1, e.lineSegments);
        int light = LightmapTextureManager.pack(15, 15);
        float[] rgba = new float[4];

        e.initialColor.sample(0F, 0F, rgba);

        if (st.count <= 0)
        {
            TEMP_A.set((float) runner.worldPos.x, (float) runner.worldPos.y, (float) runner.worldPos.z);
            TEMP_D.set(e.lineTargetX, e.lineTargetY, e.lineTargetZ);
            runner.worldRotation.transform(TEMP_D);
            TEMP_D.add(TEMP_A);

            emitSegmentedBeam(runner, e, camera, format, builder, matrix, TEMP_A, TEMP_D, segs, e.lineWidth, rgba[0], rgba[1], rgba[2], rgba[3], overlay, light, 0F);

            return;
        }

        for (int i = 0; i < st.count; i++)
        {
            double ix = Lerps.lerp(st.prevX[i], st.posX[i], transition);
            double iy = Lerps.lerp(st.prevY[i], st.posY[i], transition);
            double iz = Lerps.lerp(st.prevZ[i], st.posZ[i], transition);

            resolveWorldPos(runner, e, ix, iy, iz, TEMP_A);
            TEMP_D.set(e.lineTargetX, e.lineTargetY, e.lineTargetZ);
            runner.worldRotation.transform(TEMP_D);
            TEMP_D.add(TEMP_A);

            emitSegmentedBeam(runner, e, camera, format, builder, matrix, TEMP_A, TEMP_D, segs, Math.max(0.01F, st.size[i] * 0.5F), st.r[i], st.g[i], st.b[i], st.a[i], overlay, light, st.rand1[i] * 25F);
        }
    }

    private static void emitSegmentedBeam(
        VfxRunner runner, VfxEmitter e, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix,
        Vector3f startWorld, Vector3f endWorld, int segs, float width,
        float r, float g, float b, float a, int overlay, int light, float seedOffset)
    {
        float halfW = width * 0.5F;
        float prevX = startWorld.x - (float) camera.position.x;
        float prevY = startWorld.y - (float) camera.position.y;
        float prevZ = startWorld.z - (float) camera.position.z;

        for (int s = 1; s <= segs; s++)
        {
            float t = s / (float) segs;
            float nx = Lerps.lerp(startWorld.x, endWorld.x, t) - (float) camera.position.x;
            float ny = Lerps.lerp(startWorld.y, endWorld.y, t) - (float) camera.position.y;
            float nz = Lerps.lerp(startWorld.z, endWorld.z, t) - (float) camera.position.z;

            if (s < segs && e.lineNoise > 0F)
            {
                float env = (float) Math.sin(t * Math.PI);
                float tm = runner.systemAge * 6.0F + seedOffset;

                nx += VfxNoise.noise3D(t * 4F, tm, 1.3F) * e.lineNoise * env;
                ny += VfxNoise.noise3D(t * 4F + 19F, tm, 7.1F) * e.lineNoise * env;
                nz += VfxNoise.noise3D(t * 4F + 41F, tm, 13.7F) * e.lineNoise * env;
            }

            TEMP_VEL.set(nx - prevX, ny - prevY, nz - prevZ);
            TEMP_C.set(TEMP_VEL).cross(CAM_LOOK);

            if (TEMP_C.lengthSquared() < 1e-6F)
            {
                TEMP_C.set(CAM_RIGHT);
            }
            else
            {
                TEMP_C.normalize();
            }

            TEMP_C.mul(halfW);

            float u0 = (s - 1) / (float) segs;

            writeVertex(builder, format, matrix, prevX - TEMP_C.x, prevY - TEMP_C.y, prevZ - TEMP_C.z, u0, 0F, r, g, b, a, overlay, light, CAM_LOOK);
            writeVertex(builder, format, matrix, prevX + TEMP_C.x, prevY + TEMP_C.y, prevZ + TEMP_C.z, u0, 1F, r, g, b, a, overlay, light, CAM_LOOK);
            writeVertex(builder, format, matrix, nx + TEMP_C.x, ny + TEMP_C.y, nz + TEMP_C.z, t, 1F, r, g, b, a, overlay, light, CAM_LOOK);
            writeVertex(builder, format, matrix, nx + TEMP_C.x, ny + TEMP_C.y, nz + TEMP_C.z, t, 1F, r, g, b, a, overlay, light, CAM_LOOK);
            writeVertex(builder, format, matrix, nx - TEMP_C.x, ny - TEMP_C.y, nz - TEMP_C.z, t, 0F, r, g, b, a, overlay, light, CAM_LOOK);
            writeVertex(builder, format, matrix, prevX - TEMP_C.x, prevY - TEMP_C.y, prevZ - TEMP_C.z, u0, 0F, r, g, b, a, overlay, light, CAM_LOOK);

            prevX = nx;
            prevY = ny;
            prevZ = nz;
        }
    }

    private static void buildModelsOrCubes(VfxRunner runner, VfxEmitterState st, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix, int overlay, float transition)
    {
        VfxEmitter e = st.emitter;
        ModelInstance model = (e.modelId != null && !e.modelId.isEmpty()) ? BBSModClient.getModels().getModel(e.modelId) : null;

        if (model == null || !(model.model instanceof Model cubicModel))
        {
            buildCubes(runner, st, camera, format, builder, matrix, overlay, transition);

            return;
        }

        int limit = Math.min(st.count, 128);

        for (int i = 0; i < limit; i++)
        {
            double ix = Lerps.lerp(st.prevX[i], st.posX[i], transition);
            double iy = Lerps.lerp(st.prevY[i], st.posY[i], transition);
            double iz = Lerps.lerp(st.prevZ[i], st.posZ[i], transition);

            resolveWorldPos(runner, e, ix, iy, iz, TEMP_A);
            int light = sampleLight(runner, e, TEMP_A.x, TEMP_A.y, TEMP_A.z);

            float px = TEMP_A.x - (float) camera.position.x;
            float py = TEMP_A.y - (float) camera.position.y;
            float pz = TEMP_A.z - (float) camera.position.z;
            float s = st.size[i];
            float r = st.r[i], g = st.g[i], b = st.b[i], a = st.a[i];
            float angle = MathUtils.toRad(Lerps.lerp(st.prevRot[i], st.rot[i], transition));
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);

            for (ModelGroup group : cubicModel.getAllGroups())
            {
                if (!group.visible)
                {
                    continue;
                }

                for (ModelCube cube : group.cubes)
                {
                    float cx = ((cube.origin.x + cube.size.x * 0.5F + group.initial.translate.x) / 16.0F) * s;
                    float cy = ((cube.origin.y + cube.size.y * 0.5F + group.initial.translate.y) / 16.0F) * s;
                    float cz = ((cube.origin.z + cube.size.z * 0.5F + group.initial.translate.z) / 16.0F) * s;

                    float rcx = px + cx * cos - cz * sin;
                    float rcy = py + cy;
                    float rcz = pz + cx * sin + cz * cos;

                    float hx = Math.max(0.01F, (cube.size.x / 32.0F) * s);
                    float hy = Math.max(0.01F, (cube.size.y / 32.0F) * s);
                    float hz = Math.max(0.01F, (cube.size.z / 32.0F) * s);

                    emitBoxFaces(builder, format, matrix, rcx, rcy, rcz, hx, hy, hz, cos, sin, r, g, b, a, overlay, light);
                }
            }
        }
    }

    private static void buildCubes(VfxRunner runner, VfxEmitterState st, Camera camera, VertexFormat format, BufferBuilder builder, Matrix4f matrix, int overlay, float transition)
    {
        VfxEmitter e = st.emitter;

        for (int i = 0; i < st.count; i++)
        {
            double ix = Lerps.lerp(st.prevX[i], st.posX[i], transition);
            double iy = Lerps.lerp(st.prevY[i], st.posY[i], transition);
            double iz = Lerps.lerp(st.prevZ[i], st.posZ[i], transition);

            resolveWorldPos(runner, e, ix, iy, iz, TEMP_A);
            int light = sampleLight(runner, e, TEMP_A.x, TEMP_A.y, TEMP_A.z);

            float cx = TEMP_A.x - (float) camera.position.x;
            float cy = TEMP_A.y - (float) camera.position.y;
            float cz = TEMP_A.z - (float) camera.position.z;
            float h = st.size[i] * 0.5F;
            float r = st.r[i], g = st.g[i], b = st.b[i], a = st.a[i];

            float angle = MathUtils.toRad(Lerps.lerp(st.prevRot[i], st.rot[i], transition));
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);

            emitBoxFaces(builder, format, matrix, cx, cy, cz, h, h, h, cos, sin, r, g, b, a, overlay, light);
        }
    }

    private static void emitBoxFaces(
        BufferBuilder builder, VertexFormat format, Matrix4f matrix,
        float cx, float cy, float cz, float hx, float hy, float hz, float cos, float sin,
        float r, float g, float b, float a, int overlay, int light)
    {
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin,  0F,  1F,  0F, r, g, b, a, overlay, light);
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin,  0F, -1F,  0F, r * 0.7F, g * 0.7F, b * 0.7F, a, overlay, light);
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin,  1F,  0F,  0F, r * 0.85F, g * 0.85F, b * 0.85F, a, overlay, light);
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin, -1F,  0F,  0F, r * 0.85F, g * 0.85F, b * 0.85F, a, overlay, light);
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin,  0F,  0F,  1F, r * 0.92F, g * 0.92F, b * 0.92F, a, overlay, light);
        emitBoxFace(builder, format, matrix, cx, cy, cz, hx, hy, hz, cos, sin,  0F,  0F, -1F, r * 0.80F, g * 0.80F, b * 0.80F, a, overlay, light);
    }

    private static void emitBoxFace(
        BufferBuilder builder, VertexFormat format, Matrix4f matrix,
        float cx, float cy, float cz, float hx, float hy, float hz, float cos, float sin,
        float nx, float ny, float nz,
        float r, float g, float b, float a, int overlay, int light)
    {
        Vector3f uAxis = TEMP_B;
        Vector3f vAxis = TEMP_C;
        float uScale, vScale, nDist;

        if (Math.abs(ny) > 0.5F)
        {
            uAxis.set(1F, 0F, 0F);
            vAxis.set(0F, 0F, ny > 0F ? 1F : -1F);
            uScale = hx;
            vScale = hz;
            nDist = hy;
        }
        else if (Math.abs(nx) > 0.5F)
        {
            uAxis.set(0F, 0F, nx > 0F ? -1F : 1F);
            vAxis.set(0F, 1F, 0F);
            uScale = hz;
            vScale = hy;
            nDist = hx;
        }
        else
        {
            uAxis.set(nz > 0F ? 1F : -1F, 0F, 0F);
            vAxis.set(0F, 1F, 0F);
            uScale = hx;
            vScale = hy;
            nDist = hz;
        }

        float rux = uAxis.x * cos - uAxis.z * sin, ruz = uAxis.x * sin + uAxis.z * cos;
        float rvx = vAxis.x * cos - vAxis.z * sin, rvz = vAxis.x * sin + vAxis.z * cos;
        float rnx = nx * cos - nz * sin, rnz = nx * sin + nz * cos;

        uAxis.set(rux * uScale, uAxis.y * uScale, ruz * uScale);
        vAxis.set(rvx * vScale, vAxis.y * vScale, rvz * vScale);
        TEMP_D.set(rnx, ny, rnz);

        float fcx = cx + rnx * nDist;
        float fcy = cy + ny * nDist;
        float fcz = cz + rnz * nDist;

        emitQuad(builder, format, matrix, fcx, fcy, fcz, uAxis, vAxis, 0F, 0F, 1F, 1F, r, g, b, a, overlay, light, TEMP_D);
    }

    private static void writeVertex(
        BufferBuilder builder, VertexFormat format, Matrix4f matrix,
        float x, float y, float z, float u, float v,
        float r, float g, float b, float a, int overlay, int light, Vector3f normal)
    {
        if (format == VertexFormats.POSITION_TEXTURE_COLOR_LIGHT)
        {
            builder.vertex(matrix, x, y, z)
                .texture(u, v)
                .color(r, g, b, a)
                .light(light)
        //? if <1.21 {
        /*.next();
        *///?} else {
        ;
        //?}
        }
        else
        {
            builder.vertex(matrix, x, y, z)
                .color(r, g, b, a)
                .texture(u, v)
                .overlay(overlay)
                .light(light)
                .normal(normal.x, normal.y, normal.z)
        //? if <1.21 {
        /*.next();
        *///?} else {
        ;
        //?}
        }
    }

    private static void writeVertexUI(
        BufferBuilder builder, Matrix4f matrix,
        float x, float y, float z, float u, float v,
        float r, float g, float b, float a)
    {
        builder.vertex(matrix, x, y, z)
            .texture(u, v)
            .color(r, g, b, a)
        //? if <1.21 {
        /*.next();
        *///?} else {
        ;
        //?}
    }
}
