package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ActorEyeClip extends EntityClip
{
    public static final int PERSPECTIVE_FIRST = 0;
    public static final int PERSPECTIVE_BACK = 1;
    public static final int PERSPECTIVE_FRONT = 2;

    public final ValueString bone = new ValueString("bone", "head");
    public final ValuePoint angle = new ValuePoint("angle", new Point(0, 0, 0));
    public final ValueFloat fov = new ValueFloat("fov", 70F, 1F, 170F);
    public final ValueFloat damping = new ValueFloat("damping", 0F, 0F, 1F);

    public final ValueBoolean hideHead = new ValueBoolean("hide_head", true);
    public final ValueBoolean hands = new ValueBoolean("hands", true);
    public final ValuePoint handOffset = new ValuePoint("hand_offset", new Point(0, 0, 0));
    public final ValueFloat handPitch = new ValueFloat("hand_pitch", 0F, -90F, 90F);
    public final ValueFloat handYaw = new ValueFloat("hand_yaw", 0F, -90F, 90F);

    public final ValueBoolean outHud = new ValueBoolean("out_hud", true);
    public final ValueBoolean outCrosshair = new ValueBoolean("out_crosshair", true);
    public final ValueBoolean outPovActions = new ValueBoolean("out_pov_actions", true);
    public final ValueBoolean outScreenEffects = new ValueBoolean("out_screen_effects", true);
    public final ValueBoolean outCursor = new ValueBoolean("out_cursor", true);
    public final ValueBoolean outCameraShake = new ValueBoolean("out_camera_shake", true);
    public final ValueFloat hudScale = new ValueFloat("hud_scale", 1F, 0.25F, 2F);

    public final ValueBoolean headAttach = new ValueBoolean("head_attach", false);
    public final ValueBoolean headLook = new ValueBoolean("head_look", true);
    public final ValueBoolean hardcoreLook = new ValueBoolean("hardcore_look", false);
    public final ValueBoolean blockOutline = new ValueBoolean("block_outline", true);

    public final ValueInt perspective = new ValueInt("perspective", PERSPECTIVE_FIRST, PERSPECTIVE_FIRST, PERSPECTIVE_FRONT);

    public final KeyframeChannel<Double> channelX = new KeyframeChannel<>("eye_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> channelY = new KeyframeChannel<>("eye_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> channelZ = new KeyframeChannel<>("eye_z", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> channelRoll = new KeyframeChannel<>("eye_roll", KeyframeFactories.DOUBLE);

    public ActorEyeClip()
    {
        super();

        this.offset.set(new Point(0, 0.25, 0));

        this.add(this.bone);
        this.add(this.angle);
        this.add(this.fov);
        this.add(this.damping);
        this.add(this.hideHead);
        this.add(this.hands);
        this.add(this.handOffset);
        this.add(this.handPitch);
        this.add(this.handYaw);
        this.add(this.outHud);
        this.add(this.outCrosshair);
        this.add(this.outPovActions);
        this.add(this.outScreenEffects);
        this.add(this.outCursor);
        this.add(this.outCameraShake);
        this.add(this.hudScale);
        this.add(this.headAttach);
        this.add(this.headLook);
        this.add(this.hardcoreLook);
        this.add(this.blockOutline);
        this.add(this.perspective);
        this.add(this.channelX);
        this.add(this.channelY);
        this.add(this.channelZ);
        this.add(this.channelRoll);
    }

    private static double keyed(KeyframeChannel<Double> channel, float tick)
    {
        return channel.isEmpty() ? 0D : channel.interpolate(tick, 0D);
    }

    public Point offsetAt(float tick)
    {
        Point offset = this.offset.get();

        return new Point(offset.x + keyed(this.channelX, tick), offset.y + keyed(this.channelY, tick), offset.z + keyed(this.channelZ, tick));
    }

    public Point angleAt(float tick)
    {
        Point angle = this.angle.get();

        return new Point(angle.x, angle.y, angle.z + keyed(this.channelRoll, tick));
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        if (data.isMap() && data.asMap().has(this.bone.getId()) && !data.asMap().has(this.headAttach.getId()))
        {
            this.headAttach.set(true);
        }
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {}

    @Override
    protected Clip create()
    {
        return new ActorEyeClip();
    }
}
