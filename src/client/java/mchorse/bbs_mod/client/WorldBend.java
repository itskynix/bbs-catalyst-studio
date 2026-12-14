package mchorse.bbs_mod.client;

import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.utils.sodium.SodiumUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import java.util.ArrayList;
import java.util.List;

public class WorldBend
{
    private static final int SCAN_LIMIT = 16384;

    private static final List<Program> PROGRAMS = new ArrayList<>();
    private static final float[] MATRIX = new float[16];

    private static boolean dirty = true;
    private static boolean active;
    private static boolean restoreChunkCulling;

    public static void markDirty()
    {
        dirty = true;
    }

    public static boolean isActive()
    {
        return active;
    }

    public static void begin(FxOverlay overlay, Camera camera, Matrix4f view, Matrix4f projection)
    {
        if (overlay == null || !bends(overlay) || BBSRendering.isOrthoActive())
        {
            return;
        }

        Vec3d position = camera.getPos();
        float[] params = overlay.params;
        Matrix4d precise = new Matrix4d(projection).mul(new Matrix4d(view));
        Matrix4f forward = new Matrix4f(precise);
        Matrix4f inverse = new Matrix4f(precise.invert());
        float yaw = (float) Math.toRadians(camera.getYaw());
        float axisX = -(float) Math.sin(yaw);
        float axisZ = (float) Math.cos(yaw);
        float originX = 0F;
        float originY = params[16];
        float originZ = 0F;

        if (params[11] > 0.5F)
        {
            axisX = (float) Math.sin(params[15]);
            axisZ = (float) Math.cos(params[15]);
            originX = (float) (params[12] - position.x);
            originY = (float) (params[13] - position.y) + params[16];
            originZ = (float) (params[14] - position.z);
        }

        float viewer = -(originX * axisX + originZ * axisZ);
        double[] side = curve(viewer, params[2], params[8], params[9]);
        double[] up = curve(viewer, params[1], params[8], params[9]);

        enableCullingBypass();
        scan();

        int previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        float frequency = (float) (Math.PI * 2D) / params[5];

        for (Program program : PROGRAMS)
        {
            if (!GL20.glIsProgram(program.id))
            {
                continue;
            }

            GL20.glUseProgram(program.id);
            GL20.glUniform1i(program.enabled, 1);
            GL20.glUniformMatrix4fv(program.inverse, false, inverse.get(MATRIX));
            GL20.glUniformMatrix4fv(program.forward, false, forward.get(MATRIX));
            GL20.glUniform3f(program.origin, originX, originY, originZ);
            GL20.glUniform3f(program.axis, axisX, 0F, axisZ);
            GL20.glUniform4f(program.shape, params[0], params[1], params[2], params[3]);
            GL20.glUniform4f(program.wave, params[4], frequency, params[10] * params[6] * (float) Math.PI, params[7]);
            GL20.glUniform2f(program.range, params[8], params[9]);
            GL20.glUniform4f(program.eye, (float) side[0], (float) side[1], (float) up[0], (float) up[1]);
            GL20.glUniform2f(program.eyeAngle, (float) side[2], (float) up[2]);
            GL20.glUniform2f(program.extra, params[17], params[18]);
        }

        GL20.glUseProgram(previous);
    }

    public static void end()
    {
        if (!active)
        {
            return;
        }

        setEnabled(false);
        disableCullingBypass();
    }

    public static void pause()
    {
        if (active)
        {
            setEnabled(false);
        }
    }

    public static void resume()
    {
        if (active)
        {
            setEnabled(true);
        }
    }

    private static void setEnabled(boolean enabled)
    {
        int previous = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);

        for (Program program : PROGRAMS)
        {
            if (GL20.glIsProgram(program.id))
            {
                GL20.glUseProgram(program.id);
                GL20.glUniform1i(program.enabled, enabled ? 1 : 0);
            }
        }

        GL20.glUseProgram(previous);
    }

    private static double ramp(double s, double start, double length)
    {
        double t = Math.min(Math.max((s - start) / length, 0D), 1D);

        return t * t * (3D - 2D * t);
    }

    private static double[] curve(double s, double bend, double start, double length)
    {
        if (s <= start || Math.abs(bend) < 0.0001D)
        {
            return new double[] {s, 0D, 0D};
        }

        int steps = WorldBendShader.STEPS;
        double l = Math.min(s - start, length);
        double h = l / steps;
        double x = 0D;
        double y = 0D;

        for (int i = 0; i <= steps; i++)
        {
            double w = i == 0 || i == steps ? 1D : (i % 2 == 1 ? 4D : 2D);
            double a = bend * ramp(start + i * h, start, length);

            x += w * Math.cos(a);
            y += w * Math.sin(a);
        }

        double end = bend * ramp(s, start, length);
        double rest = Math.max(s - start - length, 0D);

        return new double[] {start + x * h / 3D + rest * Math.cos(end), y * h / 3D + rest * Math.sin(end), end};
    }

    private static boolean bends(FxOverlay overlay)
    {
        for (int i = 0; i <= 4; i++)
        {
            if (Math.abs(overlay.params[i]) > 0.0001F)
            {
                return true;
            }
        }

        return Math.abs(overlay.params[7]) > 0.0001F || Math.abs(overlay.params[17]) > 0.0001F || Math.abs(overlay.params[18]) > 0.0001F;
    }

    private static void enableCullingBypass()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        active = true;
        restoreChunkCulling = mc.chunkCullingEnabled;
        mc.chunkCullingEnabled = false;
        mc.worldRenderer.scheduleTerrainUpdate();

        if (BBSRendering.isSodiumLoaded())
        {
            SodiumUtils.disablePointCameraCulling();
        }
    }

    private static void disableCullingBypass()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        active = false;
        mc.chunkCullingEnabled = restoreChunkCulling;
        mc.worldRenderer.scheduleTerrainUpdate();

        if (BBSRendering.isSodiumLoaded())
        {
            SodiumUtils.restorePointCameraCulling();
        }
    }

    private static void scan()
    {
        if (!dirty)
        {
            return;
        }

        dirty = false;
        PROGRAMS.clear();

        for (int id = 1; id < SCAN_LIMIT; id++)
        {
            if (!GL20.glIsProgram(id) || GL20.glGetProgrami(id, GL20.GL_LINK_STATUS) == GL11.GL_FALSE)
            {
                continue;
            }

            int enabled = GL20.glGetUniformLocation(id, WorldBendShader.ENABLED);

            if (enabled >= 0)
            {
                PROGRAMS.add(new Program(id, enabled));
            }
        }
    }

    private static class Program
    {
        private final int id;
        private final int enabled;
        private final int inverse;
        private final int forward;
        private final int origin;
        private final int axis;
        private final int shape;
        private final int wave;
        private final int range;
        private final int eye;
        private final int eyeAngle;
        private final int extra;

        private Program(int id, int enabled)
        {
            this.id = id;
            this.enabled = enabled;
            this.inverse = GL20.glGetUniformLocation(id, WorldBendShader.INVERSE);
            this.forward = GL20.glGetUniformLocation(id, WorldBendShader.FORWARD);
            this.origin = GL20.glGetUniformLocation(id, WorldBendShader.ORIGIN);
            this.axis = GL20.glGetUniformLocation(id, WorldBendShader.AXIS);
            this.shape = GL20.glGetUniformLocation(id, WorldBendShader.SHAPE);
            this.wave = GL20.glGetUniformLocation(id, WorldBendShader.WAVE);
            this.range = GL20.glGetUniformLocation(id, WorldBendShader.RANGE);
            this.eye = GL20.glGetUniformLocation(id, WorldBendShader.EYE);
            this.eyeAngle = GL20.glGetUniformLocation(id, WorldBendShader.EYE_ANGLE);
            this.extra = GL20.glGetUniformLocation(id, WorldBendShader.EXTRA);
        }
    }
}
