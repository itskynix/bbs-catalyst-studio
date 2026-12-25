package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.climb.ClimbChannel;
import mchorse.bbs_mod.climb.ClimbFrame;
import mchorse.bbs_mod.cubic.animation.ArmBend;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.film.HandleFinder;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteLayer;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.mixin.client.PovGameRendererAccessor;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;

public record PovGrip(Vector3f point, float weight, boolean right)
{
    private static final Vector3f BASE = new Vector3f(0.46F, -0.72F, 0.12F);
    private static final float SHOULDER_SIDE = 0.35F;
    private static final float SHOULDER_HEIGHT = 1.3F;
    private static final float REACH = 0.95F;
    private static final float INSIDE_REACH = 1.9F;
    private static final float INSIDE_DEPTH = 0.82F;
    private static final float NEAREST = 0.1F;
    private static final float CLIMB_DEPTH = 0.85F;
    private static final float DEPTH_FADE = 0.25F;
    private static final float COVER = 0.8F;
    private static final float STRETCH = 1.7F;

    public static PovGrip hold(IEntity entity, float transition, boolean right)
    {
        PovGrip climb = climb(entity, transition, right);

        if (climb != null)
        {
            return climb;
        }

        HandHold hold = entity.getHold();
        HandHold.Grasp grasp = hold == null ? null : hold.hand(right);
        float weight = grasp == null ? 0F : grasp.getWeight(transition);
        Vector3d handle = weight <= 0F ? null : HandleFinder.find(entity, transition, right);

        if (handle == null)
        {
            return null;
        }

        Vector3d position = HandleFinder.position(entity, transition);
        Vector3f shoulder = HandleFinder.right(entity, transition).mul(right ? SHOULDER_SIDE : -SHOULDER_SIDE).add(0F, SHOULDER_HEIGHT, 0F);

        weight *= HandHold.reach((float) handle.distance(position.x + shoulder.x, position.y + shoulder.y, position.z + shoulder.z) - (grasp.isInside() || grasp.isPush() ? INSIDE_REACH : REACH));

        Vector3f point = view(handle, transition);

        weight *= HandHold.ease((-point.z - NEAREST) / DEPTH_FADE);

        if (grasp.isInside() && point.length() > INSIDE_DEPTH)
        {
            point.normalize(INSIDE_DEPTH);
        }

        return weight <= 0F ? null : new PovGrip(point, weight, right);
    }

    private static PovGrip climb(IEntity entity, float transition, boolean right)
    {
        Climb climb = entity.getClimb();
        ClimbFrame frame = climb == null || climb.getWeight(transition) <= 0F ? null : climb.getFrame(transition);

        if (frame == null)
        {
            return null;
        }

        Vector3f point = view(frame.hand(right), transition);
        float weight = climb.getWeight(transition) * frame.get(ClimbChannel.WEIGHT) * HandHold.ease((frame.get(ClimbChannel.RIGHT_HAND.of(right)) - 0.3F) / 0.55F);

        weight *= HandHold.ease((-point.z - NEAREST) / DEPTH_FADE);

        if (point.length() < CLIMB_DEPTH)
        {
            point.normalize(CLIMB_DEPTH);
        }

        return weight <= 0F ? null : new PovGrip(point, weight, right);
    }

    public static PovGrip of(IEntity entity, float transition, boolean right)
    {
        PovGrip hold = hold(entity, transition, right);

        return hold == null ? gesture(entity, transition, right) : hold;
    }

    private static PovGrip gesture(IEntity entity, float transition, boolean right)
    {
        EmoteState emotes = entity.getEmotes();
        List<EmoteLayer> layers = emotes == null ? List.of() : emotes.getGestures(transition);

        if (layers.isEmpty() || ItemUsePose.get(entity, true) != null || ItemUsePose.get(entity, false) != null)
        {
            return null;
        }

        Vector3f point = null;
        float weight = 0F;

        for (EmoteLayer layer : layers)
        {
            Vector3f place = place(layer.emote(), layer.time(), right);

            if (place == null || layer.weight() <= 0F)
            {
                continue;
            }

            place.x *= right ? 1F : -1F;
            float part = layer.part(layers, (emote) -> place(emote, 0F, right) != null);

            point = point == null ? place : point.lerp(place, part);
            weight += (1F - weight) * part;
        }

        return point == null ? null : new PovGrip(point, weight, right);
    }

    private static Vector3f place(Emote emote, float time, boolean right)
    {
        if (!(right ? emote.usesRightArm() : emote.usesLeftArm()) && emote != Emote.STRETCH)
        {
            return null;
        }

        return switch (emote)
        {
            case ARMS_CROSSED, WALL_LEAN -> right ? new Vector3f(-0.2F, -0.3F, -0.62F) : new Vector3f(-0.16F, -0.38F, -0.58F);
            case HANDS_ON_HIPS -> right ? new Vector3f(0.75F, -0.95F, -0.35F) : null;
            case THINKING -> right ? new Vector3f(0.1F, -0.33F, -0.45F) : new Vector3f(0F, -0.52F, -0.55F);
            case WAVE -> new Vector3f(0.42F + 0.1F * (float) Math.sin(time * Math.PI * 2D / 11D), 0F, -0.72F);
            case SHRUG -> new Vector3f(0.56F, -0.42F + 0.2F * bump(time, 0F, 8F, 24F, 34F), -0.75F);
            case CLAP -> new Vector3f(0.05F + 0.1F * (1F - (float) Math.sin(time * Math.PI * 2D / 7D)), -0.24F, -0.65F);
            case POINT -> new Vector3f(0.16F, -0.16F, -0.95F);
            case COVER_FACE -> new Vector3f(0.1F, 0.11F, -0.34F);
            case STRETCH ->
            {
                float up = bump(time, 0F, 14F, 36F, 48F);
                float mouth = right ? HandHold.ease((time - 38F) / 10F) : 0F;

                yield new Vector3f(0.62F, -0.9F + 1.2F * up, -0.62F).lerp(new Vector3f(0.05F, -0.26F, -0.4F), mouth);
            }
            case DISMISS -> new Vector3f(0.22F, -0.27F, -0.55F).lerp(new Vector3f(0.6F, -0.05F, -0.75F), HandHold.ease((time - 6F) / 7F));
            case TALK -> right
                ? new Vector3f(0.36F + 0.09F * wave(time, 37F), -0.4F + 0.07F * wave(time, 23F), -0.72F)
                : new Vector3f(0.36F + 0.08F * wave(time - 6F, 53F), -0.46F + 0.06F * wave(time - 9F, 29F), -0.7F);
            case BECKON -> new Vector3f(0.3F, -0.3F, -0.85F).lerp(new Vector3f(0.28F, -0.1F, -0.6F), 0.5F - 0.5F * (float) Math.cos(time * Math.PI * 2D / 15D));
            case HALT -> new Vector3f(0.28F, -0.08F, -0.9F);
            case SALUTE -> right ? new Vector3f(0.3F, 0.12F, -0.42F) : null;
            case WHISPER -> new Vector3f(0.26F, -0.24F, -0.4F);
            case SCOUT -> new Vector3f(0.16F, 0.22F, -0.42F);
            case CHECK_WATCH -> new Vector3f(0.06F, -0.28F, -0.6F).lerp(new Vector3f(0.4F, -0.9F, -0.5F), 1F - bump(time, 0F, 10F, 40F, 54F));
            case CHEER -> new Vector3f(0.5F, 0.02F + 0.14F * wave(time, 13F), -0.75F);
            case CRY -> right ? new Vector3f(0.12F + 0.05F * wave(time, 27F), -0.05F, -0.36F) : null;
            case FACEPALM -> new Vector3f(0.05F, 0.02F, -0.34F);
            case SHIVER -> right ? new Vector3f(-0.2F + 0.01F * wave(time, 3.4F), -0.36F, -0.6F) : new Vector3f(-0.16F + 0.01F * wave(time, 3.4F), -0.44F, -0.56F);
            case PLEAD -> new Vector3f(0.05F, -0.3F + 0.03F * wave(time, 20F), -0.66F);
            case DANCE -> new Vector3f(0.48F, -0.3F + (right ? 0.18F : -0.18F) * wave(time, 24F), -0.78F);
            default -> null;
        };
    }

    private static float wave(float time, float period)
    {
        return (float) Math.sin(time * Math.PI * 2D / period);
    }

    private static float bump(float time, float in, float full, float fade, float out)
    {
        return HandHold.ease((time - in) / (full - in)) * (1F - HandHold.ease((time - fade) / (out - fade)));
    }

    private static Vector3f view(Vector3d world, float transition)
    {
        GameRenderer game = MinecraftClient.getInstance().gameRenderer;
        CameraController controller = BBSModClient.getCameraController();
        boolean controlled = controller.getCurrent() != null;
        Camera camera = game.getCamera();
        Vector3f offset = new Vector3f((float) (world.x - camera.getPos().x), (float) (world.y - camera.getPos().y), (float) (world.z - camera.getPos().z));
        Vector3f point = new Vector3f(-camera.getDiagonalPlane().dot(offset), camera.getVerticalPlane().dot(offset), -camera.getHorizontalPlane().dot(offset));
        double fov = controlled ? controller.getFOV() : ((PovGameRendererAccessor) game).bbs$getFov(camera, transition, true);
        float scale = (float) (Math.tan(Math.toRadians(ActorEyeHands.HAND_FOV) * 0.5D) / Math.tan(Math.toRadians(MathUtils.clamp(fov, 1D, 170D)) * 0.5D));

        point.rotateZ(MathUtils.toRad(controlled ? controller.getRoll() : SeatSession.getViewRoll(transition)));

        return point.mul(scale, scale, 1F);
    }

    public ArmBend apply(MatrixStack matrices, ModelFormRenderer model)
    {
        Hand hand = this.right ? Hand.MAIN_HAND : Hand.OFF_HAND;
        ArmBend bend = BBSSettings.povElbows.get() ? model.getFirstPersonBend(hand) : null;

        if (bend != null)
        {
            bend.place(matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), model.getFirstPersonSlot(hand), this.point, this.base(), this.weight);

            return bend;
        }

        Vector3f[] arm = model.getFirstPersonArm(hand);

        if (arm != null)
        {
            this.move(matrices, arm[0], arm[1]);
        }

        return null;
    }

    public void move(MatrixStack matrices, Vector3f shoulder, Vector3f palm)
    {
        move(matrices.peek().getPositionMatrix(), matrices.peek().getNormalMatrix(), shoulder, palm, this.point, this.base(), this.weight);
    }

    private Vector3f base()
    {
        return this.right ? BASE : new Vector3f(-BASE.x, BASE.y, BASE.z);
    }

    public static void move(Matrix4f matrix, Matrix3f normal, Vector3f shoulder, Vector3f palm, Vector3f point, Vector3f base, float weight)
    {
        Vector3f from = matrix.transformPosition(new Vector3f(palm));
        Vector3f direction = new Vector3f(from).sub(matrix.transformPosition(new Vector3f(shoulder)));
        float length = direction.length();
        Vector3f wanted = new Vector3f(point).sub(base).normalize();
        Quaternionf rotation = new Quaternionf().slerp(new Quaternionf().rotationTo(direction.normalize(), wanted), weight);
        Vector3f to = new Vector3f(from).lerp(point, weight);
        float stretch = 1F + (MathUtils.clamp(point.distance(base) * COVER / length, 1F, STRETCH) - 1F) * weight;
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
