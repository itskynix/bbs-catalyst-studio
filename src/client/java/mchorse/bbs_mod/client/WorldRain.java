package mchorse.bbs_mod.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer;
import mchorse.bbs_mod.ui.film.PostFxRenderer;
import mchorse.bbs_mod.utils.Bufs;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.Heightmap;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class WorldRain
{
    private static final int NEAR_COUNT = 4200;
    private static final int FAR_COUNT = 9000;
    private static final int SPLASH_COUNT = 700;
    private static final int ROOF_COUNT = 90;
    private static final float SPLASH_AREA = 28F;
    private static final float SPLASH_PERIOD = 0.32F;
    private static final float ROOF_DISTANCE = 30F;
    private static final float THINNEST = 1.25F;

    private static final float FORM_PAD = 0.5F;
    private static final float DRIP_START = 0.55F;
    private static final float DRIP_REACH = 24F;
    private static final int DRIPS = 14;
    private static final int[][] FACES = {{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};

    private static final float STREAK = 0F;
    private static final float RING = 0.5F;
    private static final float DOT = 1F;

    private static final Vector4f LOOK_ROW = new Vector4f();
    private static final Vector3f LOOK = new Vector3f(0F, 0F, -1F);

    private static FxOverlay current;
    private static boolean active;
    private static boolean failed;
    private static int vertices;

    public static boolean isActive()
    {
        return active;
    }

    public static FxOverlay getRain()
    {
        return active ? current : null;
    }

    public static float random(int a, int b, int c)
    {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA77 ^ c * 0xC2B2AE3D;

        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        h *= 0x297A2D39;
        h ^= h >>> 15;

        return (h >>> 8) / 16777216F;
    }

    public static double wrap(double value, double size)
    {
        return value - Math.floor(value / size + 0.5D) * size;
    }

    public static void render(FxOverlay rain)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        active = rain != null && !failed && mc.world != null;
        current = rain;

        RainPuddleShader.hide(active && rain.params[13] > 0F && rain.params[14] > 0F);

        if (active && BBSRendering.isIrisShadersEnabled())
        {
            renderWetness(rain);
        }

        if (!active || rain.params[0] <= 0F || rain.params[10] <= 0F || BBSRendering.isGreenScreen() || BBSRendering.isOrthoActive())
        {
            return;
        }

        ShaderProgram program = BBSShaders.getRainProgram();
        Framebuffer main = mc.getFramebuffer();

        if (program == null || main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        try
        {
            int scene = PostFxRenderer.copyScene(main);
            int depth = PostFxRenderer.getWorldDepth(main);
            Vec3d camera = mc.gameRenderer.getCamera().getPos();
            Matrix4f projection = PostProcessFormRenderer.getProjection();
            float pixel = 2F / (Math.abs(projection.m11()) * main.textureHeight);

            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
            GlStateManager._viewport(0, 0, main.textureWidth, main.textureHeight);

            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);

            if (BBSRendering.isIrisShadersEnabled())
            {
                RenderSystem.disableDepthTest();
            }
            else
            {
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
            }

            RenderSystem.setShader(() -> program);
            RenderSystem.setShaderTexture(0, scene);
            RenderSystem.setShaderTexture(1, depth < 0 ? scene : depth);

            GlUniform matrix = program.getUniform("ViewProjection");

            if (matrix != null)
            {
                matrix.set(new Matrix4f(projection).mul(PostProcessFormRenderer.getView()));
            }

            set(program, "Settings", rain.params[9], mc.gameRenderer.getFarPlaneDistance(), depth < 0 ? 0F : 1F, 0F);

            BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

            PostProcessFormRenderer.getView().getRow(2, LOOK_ROW);
            LOOK.set(LOOK_ROW.x, LOOK_ROW.y, LOOK_ROW.z).negate();

            vertices = 0;

            streaks(builder, mc.world, camera, rain, pixel, 0, NEAR_COUNT, 28F, 20F, 0.4F, 1F);
            streaks(builder, mc.world, camera, rain, pixel, 1, FAR_COUNT, 90F, 40F, 11F, 1.6F);

            if (rain.params[11] > 0F)
            {
                splashes(builder, mc.world, camera, rain, pixel);
                roofs(builder, camera, rain, pixel);
            }

            drips(builder, camera, rain, pixel);

            if (vertices == 0)
            {
                quad(builder, new Vector3f(), new Vector3f(), new Vector3f(), new Vector3f(), STREAK, 0F);
            }

            blend(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            Bufs.draw(builder);
        }
        catch (Throwable e)
        {
            failed = true;
            active = false;

            System.err.println("[BBS] The rain clip failed and is switched off for this session:");
            e.printStackTrace();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    public static void renderWetness(FxOverlay rain)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        ShaderProgram ground = BBSShaders.getWetGroundProgram();
        ShaderProgram form = BBSShaders.getWetFormProgram();
        Framebuffer main = mc.getFramebuffer();

        if (rain == null || failed || mc.world == null || ground == null || form == null || main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        if (BBSRendering.isGreenScreen() || BBSRendering.isOrthoActive())
        {
            return;
        }

        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        try
        {
            int depth = PostFxRenderer.getWorldDepth(main);

            if (depth < 0)
            {
                return;
            }

            Vec3d camera = mc.gameRenderer.getCamera().getPos();
            Matrix4f toScreen = new Matrix4f(PostProcessFormRenderer.getProjection()).mul(PostProcessFormRenderer.getView());
            int heights = RainGround.update(mc.world, camera);

            RenderSystem.disableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);

            if (rain.params[13] > 0.001F)
            {
                prepare(ground, main, toScreen, camera, rain, depth, heights);
                set(ground, "Wet", rain.params[13], rain.params[14], rain.params[15], rain.params[0]);

                BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

                blend(GL11.GL_ONE, GL11.GL_ZERO);
                quad(builder, new Vector3f(-1F, -1F, 0F), new Vector3f(1F, -1F, 0F), new Vector3f(1F, 1F, 0F), new Vector3f(-1F, 1F, 0F), 1F, 1F);
                Bufs.draw(builder);
            }

            boolean ready = false;

            for (RainShelters.Wet wet : RainShelters.getWet())
            {
                if (wet.amount <= 0.02F)
                {
                    continue;
                }

                if (!ready)
                {
                    prepare(form, main, toScreen, camera, rain, depth, heights);

                    ready = true;
                }

                shine(form, wet, camera);
            }
        }
        catch (Throwable e)
        {
            failed = true;
            active = false;

            System.err.println("[BBS] The wet surfaces of the rain clip failed and are switched off for this session:");
            e.printStackTrace();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, previousDraw);

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }

    private static void prepare(ShaderProgram program, Framebuffer main, Matrix4f toScreen, Vec3d camera, FxOverlay rain, int depth, int heights)
    {
        int scene = PostFxRenderer.copyScene(main);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        GlStateManager._viewport(0, 0, main.textureWidth, main.textureHeight);

        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, scene);
        RenderSystem.setShaderTexture(1, depth);
        RenderSystem.setShaderTexture(2, heights);

        set(program, "WorldToScreen", toScreen);
        set(program, "ScreenToWorld", new Matrix4f(toScreen).invert());
        set(program, "Eye", (float) (camera.x - Math.floor(camera.x / 1024D) * 1024D), (float) camera.y, (float) (camera.z - Math.floor(camera.z / 1024D) * 1024D), rain.params[12]);
        set(program, "Map", (float) (camera.x - RainGround.getOriginX()), (float) (camera.z - RainGround.getOriginZ()), MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), rain.params[9]);
    }

    private static void blend(int source, int target)
    {
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(source, target, GL11.GL_ZERO, GL11.GL_ONE);
    }

    private static void shine(ShaderProgram program, RainShelters.Wet wet, Vec3d camera)
    {
        Matrix4f matrix = wet.getMatrix(camera);
        Vector3f low = wet.getShape().getMin();
        Vector3f high = wet.getShape().getMax();
        Matrix4f inverse = new Matrix4f(matrix).invert();

        if (!inverse.isFinite())
        {
            return;
        }

        set(program, "WorldToForm", inverse);
        set(program, "Low", low.x, low.y, low.z, wet.amount);
        set(program, "High", high.x, high.y, high.z, wet.hollow ? 1F : 0F);

        float pad = FORM_PAD / Math.max(matrix.getScale(new Vector3f()).x, 0.01F);
        Vector3f[] corners = new Vector3f[8];

        for (int i = 0; i < 8; i++)
        {
            corners[i] = matrix.transformPosition(new Vector3f(
                (i & 1) == 0 ? low.x - pad : high.x + pad,
                (i & 2) == 0 ? low.y - pad : high.y + pad,
                (i & 4) == 0 ? low.z - pad : high.z + pad
            ));
        }

        boolean mirrored = matrix.determinant3x3() < 0F;
        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        for (int[] face : FACES)
        {
            quad(builder, corners[face[0]], corners[face[mirrored ? 3 : 1]], corners[face[2]], corners[face[mirrored ? 1 : 3]], 1F, 1F);
        }

        blend(GL11.GL_ONE, GL11.GL_ONE);
        Bufs.draw(builder);
    }

    private static void drips(BufferBuilder builder, Vec3d camera, FxOverlay rain, float pixel)
    {
        for (RainShelters.Wet wet : RainShelters.getWet())
        {
            if (wet.amount < DRIP_START || wet.hollow)
            {
                continue;
            }

            Matrix4f matrix = wet.getMatrix(camera);
            Vector3f low = wet.getShape().getMin();
            Vector3f high = wet.getShape().getMax();
            float tall = high.y - low.y;
            int count = Math.round((wet.amount - DRIP_START) / (1F - DRIP_START) * DRIPS);

            for (int i = 0; i < count; i++)
            {
                float cycle = rain.params[12] / (1.1F + random(i, 31, 1) * 1.3F) + random(i, 31, 2);
                int slot = (int) Math.floor(cycle);
                float age = (cycle - slot) * 1.6F;

                if (age >= 1F)
                {
                    continue;
                }

                float angle = random(i, slot, 33) * (float) Math.PI * 2F;
                float start = low.y + tall * (0.3F + random(i, slot, 34) * 0.25F);
                Vector3f point = matrix.transformPosition(new Vector3f(
                    (low.x + high.x) * 0.5F + (float) Math.cos(angle) * (high.x - low.x) * 0.3F,
                    start + (low.y - start) * age * age,
                    (low.z + high.z) * 0.5F + (float) Math.sin(angle) * (high.z - low.z) * 0.3F
                ));
                float distance = point.length();

                if (distance > DRIP_REACH || distance < 0.2F)
                {
                    continue;
                }

                float thick = Math.max(0.012F, distance * pixel * THINNEST);
                Vector3f side = new Vector3f(point.z, 0F, -point.x).normalize(thick * 0.5F);
                float length = 0.03F + age * 0.07F;

                quad(builder, new Vector3f(point).sub(side), new Vector3f(point).add(side),
                    new Vector3f(point).add(side).add(0F, length, 0F), new Vector3f(point).sub(side).add(0F, length, 0F), STREAK, rain.params[10] * 0.9F);
            }
        }
    }

    private static void set(ShaderProgram program, String name, Matrix4f value)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(value);
        }
    }

    private static void set(ShaderProgram program, String name, float... values)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(values);
        }
    }

    private static void streaks(BufferBuilder builder, ClientWorld world, Vec3d camera, FxOverlay rain, float pixel, int layer, int base, float area, float height, float nearest, float scale)
    {
        float[] p = rain.params;
        int count = Math.round(base * p[0]);
        float radius = area * 0.5F;
        Vector3f fall = new Vector3f(p[4], -p[5], p[6]).normalize();
        Vector3f bottom = new Vector3f();
        Vector3f top = new Vector3f();
        Vector3f side = new Vector3f();
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();
        Vector3f d = new Vector3f();

        for (int i = 0; i < count; i++)
        {
            float pace = 0.85F + random(i, layer, 1) * 0.3F;
            double total = random(i, layer, 2) * height - p[1] * pace - camera.y;
            int tile = (int) Math.floor(total / height + 0.5D);
            float y = (float) (total - tile * (double) height);
            float x = (float) wrap(random(i, tile, layer * 8 + 3) * area + p[2] - camera.x, area);
            float z = (float) wrap(random(i, tile, layer * 8 + 4) * area + p[3] - camera.z, area);
            float distance = (float) Math.sqrt(x * x + z * z);

            if (distance >= radius)
            {
                continue;
            }

            float length = p[7] * scale * (0.7F + random(i, layer, 5) * 0.6F);

            bottom.set(x, y, z);
            top.set(fall).mul(-length).add(bottom);

            if (bottom.dot(LOOK) < 0F && top.dot(LOOK) < 0F)
            {
                continue;
            }

            float eye = bottom.length();
            float alpha = p[10] * (1F - smooth(radius * 0.75F, radius, distance)) * (1F - smooth(height * 0.38F, height * 0.5F, Math.abs(y)));

            alpha *= layer == 0 ? smooth(nearest, nearest * 3F, eye) : smooth(nearest, nearest + 5F, distance);

            if (alpha <= 0.004F)
            {
                continue;
            }

            double worldX = camera.x + x;
            double worldZ = camera.z + z;
            float ground = (float) (world.getTopY(Heightmap.Type.MOTION_BLOCKING, (int) Math.floor(worldX), (int) Math.floor(worldZ)) - camera.y);

            if (top.y <= ground)
            {
                continue;
            }

            if (bottom.y < ground)
            {
                bottom.lerp(top, (ground - bottom.y) / (top.y - bottom.y));
            }

            if (layer == 0 && RainShelters.crosses(camera, bottom, top))
            {
                continue;
            }

            float real = p[8] * scale;
            float width = Math.max(real, eye * pixel * THINNEST);

            alpha *= (float) Math.sqrt(real / width);
            side.set(fall).cross(bottom);

            if (side.lengthSquared() < 1.0E-8F)
            {
                continue;
            }

            side.normalize(width * 0.5F);
            quad(builder, a.set(bottom).sub(side), b.set(bottom).add(side), c.set(top).add(side), d.set(top).sub(side), STREAK, alpha);
        }
    }

    private static void splashes(BufferBuilder builder, ClientWorld world, Vec3d camera, FxOverlay rain, float pixel)
    {
        float[] p = rain.params;
        int count = Math.round(SPLASH_COUNT * p[0] * p[11]);
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int i = 0; i < count; i++)
        {
            float cycle = p[12] / SPLASH_PERIOD + random(i, 7, 11);
            int slot = (int) Math.floor(cycle);
            float x = (float) wrap(random(i, slot, 12) * SPLASH_AREA - camera.x, SPLASH_AREA);
            float z = (float) wrap(random(i, slot, 13) * SPLASH_AREA - camera.z, SPLASH_AREA);
            double worldX = camera.x + x;
            double worldZ = camera.z + z;
            int blockX = (int) Math.floor(worldX);
            int blockZ = (int) Math.floor(worldZ);
            int ground = world.getTopY(Heightmap.Type.MOTION_BLOCKING, blockX, blockZ);

            pos.set(blockX, ground - 1, blockZ);

            BlockState state = world.getBlockState(pos);
            VoxelShape shape = state.getOutlineShape(world, pos);
            double top = shape.isEmpty() ? ground : ground - 1 + shape.getMax(Direction.Axis.Y);

            if (Math.abs(top - camera.y) > SPLASH_AREA || RainShelters.covers(worldX, top + 0.1D, worldZ))
            {
                continue;
            }

            splash(builder, new Vector3f(x, (float) (top - camera.y) + 0.015F, z), cycle - slot, i, slot, p[10], SPLASH_AREA * 0.5F, pixel);
        }
    }

    private static void roofs(BufferBuilder builder, Vec3d camera, FxOverlay rain, float pixel)
    {
        float[] p = rain.params;
        int count = Math.round(ROOF_COUNT * p[0] * p[11]);

        for (int i = 0; i < count; i++)
        {
            float cycle = p[12] / SPLASH_PERIOD + random(i, 17, 21);
            int slot = (int) Math.floor(cycle);
            int index = i;

            RainShelters.roof(camera, random(i, slot, 22), random(i, slot, 23), (point) ->
                splash(builder, point, cycle - slot, index, slot, p[10], ROOF_DISTANCE, pixel));
        }
    }

    private static void splash(BufferBuilder builder, Vector3f at, float age, int i, int slot, float opacity, float reach, float pixel)
    {
        float distance = at.length();
        float alpha = opacity * (1F - age) * (1F - smooth(reach * 0.7F, reach, distance));

        if (alpha <= 0.004F)
        {
            return;
        }

        float size = (0.02F + age * 0.09F) * (0.7F + random(i, slot, 14) * 0.6F);

        if (size > distance * pixel)
        {
            quad(builder,
                new Vector3f(at).add(-size, 0F, -size), new Vector3f(at).add(size, 0F, -size),
                new Vector3f(at).add(size, 0F, size), new Vector3f(at).add(-size, 0F, size), RING, alpha * 0.8F);
        }

        Vector3f right = new Vector3f(at.z, 0F, -at.x);

        if (right.lengthSquared() < 1.0E-8F)
        {
            return;
        }

        float real = 0.012F;
        float dot = Math.max(real, distance * pixel * THINNEST);

        right.normalize(dot * 0.5F);
        alpha *= (float) Math.sqrt(real / dot);

        for (int j = 0; j < 3; j++)
        {
            float angle = (j + random(i, slot, 15 + j)) * 2.0943952F;
            float out = age * (0.06F + random(i, slot, 18 + j) * 0.1F);
            float up = age * (1F - age) * 4F * (0.05F + random(i, slot, 24 + j) * 0.12F);
            Vector3f center = new Vector3f(at).add((float) Math.cos(angle) * out, up + dot * 0.5F, (float) Math.sin(angle) * out);

            quad(builder,
                new Vector3f(center).sub(right).add(0F, -dot * 0.5F, 0F), new Vector3f(center).add(right).add(0F, -dot * 0.5F, 0F),
                new Vector3f(center).add(right).add(0F, dot * 0.5F, 0F), new Vector3f(center).sub(right).add(0F, dot * 0.5F, 0F), DOT, alpha);
        }
    }

    private static float smooth(float from, float to, float value)
    {
        float t = Math.min(Math.max((value - from) / (to - from), 0F), 1F);

        return t * t * (3F - 2F * t);
    }

    private static void quad(BufferBuilder builder, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float kind, float alpha)
    {
        builder.vertex(a.x, a.y, a.z).texture(0F, 0F).color(kind, 0F, 0F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(b.x, b.y, b.z).texture(1F, 0F).color(kind, 0F, 0F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(c.x, c.y, c.z).texture(1F, 1F).color(kind, 0F, 0F, alpha)/*$ nx*/.next()/**/;
        builder.vertex(d.x, d.y, d.z).texture(0F, 1F).color(kind, 0F, 0F, alpha)/*$ nx*/.next()/**/;

        vertices += 4;
    }
}
