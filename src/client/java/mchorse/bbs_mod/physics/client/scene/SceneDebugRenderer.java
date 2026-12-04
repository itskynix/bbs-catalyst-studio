package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import mchorse.bbs_mod.physics.client.collision.CollisionWireframe;
import mchorse.bbs_mod.physics.client.collision.JointWireframe;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SceneDebugRenderer
{
    private static final Vector3f POSITION = new Vector3f();
    private static final Quaternionf ROTATION = new Quaternionf();

    private static final int IMPULSE_NOW = 0xffff9500;
    private static final int IMPULSE_ELSEWHERE = 0x59ff9500;

    private static final Vector3f CENTER = new Vector3f();
    private static final Vector3f ARROW = new Vector3f();
    private static final Vector3f RADIUS = new Vector3f();

    private SceneDebugRenderer()
    {}

    public static void render(FilmScene scene, WorldRenderContext context)
    {
        Camera camera = context.camera();

        if (camera == null || context.matrixStack() == null)
        {
            return;
        }

        MatrixStack stack = context.matrixStack();
        float transition = context./*$ wtd*/tickCounter().getTickDelta(true)/**/;

        double x = scene.getOriginX() - camera.getPos().x;
        double y = scene.getOriginY() - camera.getPos().y;
        double z = scene.getOriginZ() - camera.getPos().z;

        for (SceneBody body : scene.getBodies())
        {
            if (!body.isKnown())
            {
                continue;
            }

            body.getPosition(transition, POSITION);
            body.getRotation(transition, ROTATION);

            stack.push();
            stack.translate(x + POSITION.x, y + POSITION.y, z + POSITION.z);
            stack.multiply(ROTATION);

            for (SceneBody.Shape shape : body.getShapes())
            {
                Vector3f offset = shape.offset();

                stack.push();
                stack.translate(offset.x, offset.y, offset.z);
                stack.multiply(shape.rotation());

                CollisionWireframe.draw(stack, shape.kind(), shape.half(), shape.surface(), body.red, body.green, body.blue, 1F);

                stack.pop();
            }

            stack.pop();
        }

        drawImpulses(scene, stack, camera);
        DeathImpactRenderer.draw(scene, stack, camera);
    }

    private static void drawImpulses(FilmScene scene, MatrixStack stack, Camera camera)
    {
        Film film = scene.getFilm();

        if (film == null)
        {
            return;
        }

        for (Replay replay : film.replays.getList())
        {
            if (!replay.enabled.get())
            {
                continue;
            }

            int local = replay.getTick(scene.getFilmTick());

            for (ImpulseActionClip clip : replay.actions.getClips(ImpulseActionClip.class))
            {
                if (!clip.enabled.get())
                {
                    continue;
                }

                Point point = clip.point.get();
                float radius = Math.max(mchorse.bbs_mod.physics.client.clips.ImpulseRadiusHandle.displayedRadius(clip), 0.05F);
                int color = clip.isInside(local) ? IMPULSE_NOW : IMPULSE_ELSEWHERE;

                stack.push();
                stack.translate(
                    point.x - camera.getPos().x,
                    point.y - camera.getPos().y,
                    point.z - camera.getPos().z);

                CENTER.zero();

                if (clip.radial.get())
                {
                    JointWireframe.draw(stack, CENTER, null, color);
                }
                else
                {
                    Point direction = clip.direction.get();

                    ARROW.set((float) direction.x, (float) direction.y, (float) direction.z);

                    if (ARROW.lengthSquared() > 1.0e-12F && ARROW.isFinite())
                    {
                        ARROW.normalize().mul(radius);
                    }
                    else
                    {
                        ARROW.zero();
                    }

                    JointWireframe.draw(stack, CENTER, ARROW, color);
                }

                RADIUS.set(radius);
                CollisionWireframe.draw(
                    stack, CollisionKind.SPHERE, RADIUS,
                    ((color >> 16) & 0xFF) / 255F,
                    ((color >> 8) & 0xFF) / 255F,
                    (color & 0xFF) / 255F,
                    ((color >> 24) & 0xFF) / 255F);

                stack.pop();
            }
        }
    }
}
