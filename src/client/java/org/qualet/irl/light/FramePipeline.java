package org.qualet.irl.light;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.qualet.irl.light.shadow.ShadowBaker;

import java.util.function.BooleanSupplier;

public final class FramePipeline
{
    @FunctionalInterface
    public interface LightSource
    {
        void collect(ClientWorld world, Vec3d cameraPos, float tickDelta);
    }

    private static boolean dormant;

    private static boolean flushPending;

    private FramePipeline()
    {}

    public static void frame(float tickDelta, BooleanSupplier shadersDisabled, LightSource source, Runnable onDormant)
    {
        if (shadersDisabled.getAsBoolean())
        {
            LightRegistry.clear();
            flushPending = false;

            if (!dormant)
            {
                dormant = true;
                LightBuffer.uploadEmpty();
                ClusterGridBuffer.uploadEmpty();
                ShadowBaker.onShadersDisabled();
                onDormant.run();
            }

            return;
        }

        if (flushPending)
        {
            LightRegistry.clear();
            flushPending = false;
        }

        dormant = false;

        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld world = mc.world;
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d cameraPos = camera != null ? camera.getPos() : Vec3d.ZERO;
        Vec3d cameraForward = camera != null ? Vec3d.fromPolar(camera.getPitch(), camera.getYaw()) : null;

        source.collect(world, cameraPos, tickDelta);

        LightRegistry.prioritize(cameraPos.x, cameraPos.y, cameraPos.z);

        if (world != null && camera != null)
        {
            mc.getEntityRenderDispatcher().configure(world, camera, mc.getCameraEntity());
        }
        ShadowBaker.bake(world, cameraPos, cameraForward, tickDelta);

        flushPending = true;
    }

    public static void uploadIfPending()
    {
        if (!flushPending)
        {
            return;
        }
        flushPending = false;

        MinecraftClient mc = MinecraftClient.getInstance();
        Camera camera = mc.gameRenderer.getCamera();
        Vec3d p = camera != null ? camera.getPos() : Vec3d.ZERO;
        LightRegistry.flush(p.x, p.y, p.z);
    }

    public static void onGbufferMatricesCaptured(Matrix4f modelView, Matrix4f projection)
    {
        if (!ClusterGridBuffer.isEnabled())
        {
            ClusterGridBuffer.uploadEmpty();
            return;
        }

        if (!ClusterGridBuffer.hasFreshSnapshot())
        {
            return;
        }

        ClusterGridBuffer.buildAndUpload(modelView, projection);
    }
}
