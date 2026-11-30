package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.misc.ActorEyeClientClip;
import mchorse.bbs_mod.camera.controller.CameraWorkCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;

public final class ActorEyeState
{
    private static final double NEAR = 0.75D;

    public record Report(IEntity entity, ActorEyeClientClip clip, Replay replay, double x, double y, double z, float tick, boolean firstPerson, long frame, long order)
    {}

    private static final Report[] RECENT = new Report[8];
    private static int next;
    private static long frame;
    private static long order;

    private ActorEyeState()
    {}

    public static void beginFrame()
    {
        frame += 1;
    }

    public static void clear()
    {
        Arrays.fill(RECENT, null);
    }

    public static void report(IEntity entity, ActorEyeClientClip clip, Replay replay, double x, double y, double z, float tick, boolean firstPerson)
    {
        RECENT[next] = new Report(entity, clip, replay, x, y, z, tick, firstPerson, frame, order++);
        next = (next + 1) % RECENT.length;
    }

    public static Report current(Vec3d camera)
    {
        return find(camera, 0);
    }

    public static Report beforeCamera()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return mc.gameRenderer == null ? null : find(mc.gameRenderer.getCamera().getPos(), 1);
    }

    private static Report find(Vec3d camera, int framesBack)
    {
        Object current = BBSModClient.getCameraController().getCurrent();

        if (!(current instanceof CameraWorkCameraController) && current != mchorse.bbs_mod.recap.RecapScene.INSTANCE)
        {
            return null;
        }

        Report best = null;

        for (Report report : RECENT)
        {
            if (report == null || report.frame() < frame - framesBack)
            {
                continue;
            }

            double dx = report.x() - camera.x;
            double dy = report.y() - camera.y;
            double dz = report.z() - camera.z;

            if (dx * dx + dy * dy + dz * dz <= NEAR * NEAR && (best == null || report.order() > best.order()))
            {
                best = report;
            }
        }

        return best;
    }

    public static Report current()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return mc.gameRenderer == null ? null : current(mc.gameRenderer.getCamera().getPos());
    }

    public static boolean hidesBody(IEntity entity)
    {
        if (BBSRendering.isIrisShadowPass())
        {
            return false;
        }

        Report report = current();

        return report != null && report.entity() == entity && report.firstPerson() && report.clip().hideHead.get();
    }
}
