package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class RestPose
{
    public static final float LEAN_FORWARD = 40F;
    public static final float LEAN_BACK = 22F;
    public static final float HIP_REST = 1F / 6F;
    public static final float HIP_SIDE = 1F / 3F;

    private static final float PIXEL = 0.9375F / 16F;
    private static final float HIP = 12F;
    private static final float HIP_TO_EYES = 15.6F;
    private static final float FACE = 4F;
    private static final float PRONE = 2F;
    private static final float EPSILON = 1.0E-4F;
    private static final float HEAD_SITTING = 80F;
    private static final float HEAD_LYING = 45F;
    private static final float HEAD_HOLD = 90F;

    public boolean live;

    private final float[] values = new float[RestChannel.values().length];
    private final float[] previous = new float[RestChannel.values().length];

    public static float leanAngle(float lean)
    {
        return lean >= 0F ? -LEAN_FORWARD * lean : -LEAN_BACK * lean;
    }

    public static float hipHeight(float hip, float rest, float lying, float side)
    {
        float angle = MathUtils.PI * 0.5F * rest;

        return hip * ((float) Math.cos(angle) + (float) Math.sin(angle) * HIP_REST + (HIP_SIDE - HIP_REST) * across(side) * lying);
    }

    public static float across(float side)
    {
        float turn = Math.abs(side);

        return turn <= 1F ? turn : 2F - turn;
    }

    public static float stiffness(float lying, float side)
    {
        return lying * MathUtils.clamp(2F - Math.abs(side), 0F, 1F);
    }

    public static Quaternionf bodyRotation(float lying, float side)
    {
        float angle = MathUtils.PI * 0.5F * lying;

        return new Quaternionf().rotateX(angle).rotateY(-side * angle);
    }

    public static float weight(float sitting, float lying)
    {
        return 1F - (1F - sitting) * (1F - lying);
    }

    public static Quaternionf headTurn(Vector3f front, Vector3f look, float lying)
    {
        float angle = front.angle(look);
        float limit = MathUtils.toRad(Lerps.lerp(HEAD_SITTING, HEAD_LYING, lying));

        if (angle <= limit)
        {
            return new Quaternionf().rotationTo(front, look);
        }

        float hold = MathUtils.toRad(HEAD_HOLD);
        float away = MathUtils.clamp((angle - hold) / (MathUtils.PI - hold), 0F, 1F);
        Vector3f axis = new Vector3f(front).cross(look);

        if (axis.lengthSquared() < EPSILON * EPSILON)
        {
            return new Quaternionf();
        }

        return new Quaternionf().rotationAxis(limit * (1F - away * away * (3F - 2F * away)), axis.normalize());
    }

    public void set(RestChannel channel, float value)
    {
        this.values[channel.ordinal()] = MathUtils.clamp(value, channel.min, channel.max);
    }

    public void setPrevious(RestChannel channel, float value)
    {
        this.previous[channel.ordinal()] = MathUtils.clamp(value, channel.min, channel.max);
    }

    public float get(RestChannel channel)
    {
        return this.values[channel.ordinal()];
    }

    public float get(RestChannel channel, float transition)
    {
        return Lerps.lerp(this.previous[channel.ordinal()], this.values[channel.ordinal()], transition);
    }

    public void snap()
    {
        System.arraycopy(this.values, 0, this.previous, 0, this.values.length);
    }

    public void copy(RestPose pose)
    {
        System.arraycopy(pose.values, 0, this.values, 0, this.values.length);
        System.arraycopy(pose.previous, 0, this.previous, 0, this.previous.length);
    }

    public boolean isActive()
    {
        int sitting = RestChannel.SITTING.ordinal();
        int lying = RestChannel.LYING.ordinal();

        return this.values[sitting] > EPSILON || this.values[lying] > EPSILON
            || this.previous[sitting] > EPSILON || this.previous[lying] > EPSILON;
    }

    public float getViewRoll(float transition)
    {
        return 90F * MathUtils.clamp(this.get(RestChannel.SIDE, transition), -1F, 1F) * this.get(RestChannel.LYING, transition);
    }

    public Vector3f getEyes(float transition, float bodyYaw)
    {
        float sitting = this.get(RestChannel.SITTING, transition);
        float lying = this.get(RestChannel.LYING, transition);
        float side = this.get(RestChannel.SIDE, transition);
        float lean = MathUtils.toRad(leanAngle(this.get(RestChannel.LEAN, transition))) * sitting * (1F - lying);
        Vector3f eyes = new Vector3f(0F, HIP_TO_EYES, 0F).rotateX(lean);
        Vector3f face = new Vector3f(0F, 0F, -FACE * lying);

        bodyRotation(lying, side).transform(eyes);
        eyes.add(bodyRotation(lying, MathUtils.clamp(side, -1F, 1F)).transform(face));
        eyes.y += PRONE * lying * Math.max(Math.abs(side) - 1F, 0F);

        return eyes.add(0F, hipHeight(HIP, weight(sitting, lying), lying, side), 0F)
            .mul(PIXEL)
            .rotateY(MathUtils.PI - MathUtils.toRad(bodyYaw));
    }
}
