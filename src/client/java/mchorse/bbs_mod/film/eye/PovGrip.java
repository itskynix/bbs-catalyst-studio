package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.HandleFinder;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

public record PovGrip(Vector3f point, float weight)
{
    private static final Vector3f BASE = new Vector3f(0.46F, -0.72F, 0.12F);
    private static final float SHOULDER_SIDE = 0.35F;
    private static final float SHOULDER_HEIGHT = 1.3F;
    private static final float REACH = 0.95F;
    private static final float NEAREST = 0.1F;
    private static final float DEPTH_FADE = 0.25F;
    private static final float COVER = 0.8F;
    private static final float STRETCH = 1.7F;

    public static PovGrip of(IEntity entity, float transition)
    {
        HandHold hold = entity.getHold();
        float weight = hold == null ? 0F : hold.getWeight(transition);
        Vector3d handle = weight <= 0F ? null : HandleFinder.find(entity, transition);

        if (handle == null)
        {
            return null;
        }

        Vector3d position = HandleFinder.position(entity, transition);
        float yaw = MathUtils.toRad(-Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition));
        Vector3f shoulder = new Vector3f(-SHOULDER_SIDE, SHOULDER_HEIGHT, 0F).rotateY(yaw);

        weight *= HandHold.reach((float) handle.distance(position.x + shoulder.x, position.y + shoulder.y, position.z + shoulder.z) - REACH);

        Vector3f point = view(handle);

        weight *= HandHold.ease((-point.z - NEAREST) / DEPTH_FADE);

        return weight <= 0F ? null : new PovGrip(point, weight);
    }

    private static Vector3f view(Vector3d world)
    {
        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        Vector3f offset = new Vector3f((float) (world.x - camera.getPos().x), (float) (world.y - camera.getPos().y), (float) (world.z - camera.getPos().z));
        Vector3f point = new Vector3f(-camera.getDiagonalPlane().dot(offset), camera.getVerticalPlane().dot(offset), -camera.getHorizontalPlane().dot(offset));
        double fov = BBSModClient.getCameraController().getFOV();
        float scale = (float) (Math.tan(Math.toRadians(ActorEyeHands.HAND_FOV) * 0.5D) / Math.tan(Math.toRadians(MathUtils.clamp(fov, 1D, 170D)) * 0.5D));

        point.rotateZ(MathUtils.toRad(BBSModClient.getCameraController().getRoll()));

        return point.mul(scale, scale, 1F);
    }

    public void apply(MatrixStack matrices, ModelFormRenderer model)
    {
        Vector3f[] arm = model.getFirstPersonArm(Hand.MAIN_HAND);

        if (arm == null)
        {
            return;
        }

        Matrix4f matrix = matrices.peek().getPositionMatrix();

        move(matrix, matrices.peek().getNormalMatrix(), arm[0], arm[1], this.point, this.weight);
    }

    public static void move(Matrix4f matrix, Matrix3f normal, Vector3f shoulder, Vector3f palm, Vector3f point, float weight)
    {
        Vector3f from = matrix.transformPosition(new Vector3f(palm));
        Vector3f direction = new Vector3f(from).sub(matrix.transformPosition(new Vector3f(shoulder)));
        float length = direction.length();
        Vector3f wanted = new Vector3f(point).sub(BASE).normalize();
        Quaternionf rotation = new Quaternionf().slerp(new Quaternionf().rotationTo(direction.normalize(), wanted), weight);
        Vector3f to = new Vector3f(from).lerp(point, weight);
        float stretch = 1F + (MathUtils.clamp(point.distance(BASE) * COVER / length, 1F, STRETCH) - 1F) * weight;
        Vector3f along = new Vector3f(palm).sub(shoulder).normalize();
        Quaternionf upright = new Quaternionf().rotationTo(new Vector3f(0F, 1F, 0F), along);

        matrix.mulLocal(new Matrix4f().translation(to).rotate(rotation).translate(-from.x, -from.y, -from.z))
            .translate(palm)
            .rotate(upright)
            .scale(1F, stretch, 1F)
            .rotate(upright.conjugate())
            .translate(-palm.x, -palm.y, -palm.z);
        normal.mulLocal(new Matrix3f().rotation(rotation));
    }
}
