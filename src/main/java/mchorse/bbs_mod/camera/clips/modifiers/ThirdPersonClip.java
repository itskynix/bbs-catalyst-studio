package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.ArrayList;
import java.util.List;

public class ThirdPersonClip extends CameraClip
{
    public static class Channel
    {
        public final String id;
        public final double fallback;
        public final KeyframeChannel<Double> channel;

        private Channel(String id, double fallback)
        {
            this.id = id;
            this.fallback = fallback;
            this.channel = new KeyframeChannel<>(id, KeyframeFactories.DOUBLE);
        }

        public double get(float tick)
        {
            return this.channel.isEmpty() ? this.fallback : this.channel.interpolate(tick);
        }
    }

    public final List<Channel> spring = new ArrayList<>();

    public final ValueString selector = new ValueString("selector", "");

    public final ValueString group = new ValueString("group", "");

    public final ValueBoolean followTargetYaw = new ValueBoolean("follow_target_yaw", true);
    public final ValueBoolean positionLag = new ValueBoolean("position_lag", true);
    public final ValueBoolean rotationLag = new ValueBoolean("rotation_lag", true);
    public final ValueBoolean collisionTest = new ValueBoolean("collision_test", true);

    public final ValueBoolean fadeThinObstacles = new ValueBoolean("fade_thin_obstacles", true);

    public final Channel targetX = this.channel("target_x", 0D);
    public final Channel targetY = this.channel("target_y", 1.4D);
    public final Channel targetZ = this.channel("target_z", 0D);

    public final Channel armLength = this.channel("arm_length", 3.5D);
    public final Channel socketX = this.channel("socket_x", 0D);
    public final Channel socketY = this.channel("socket_y", 0D);
    public final Channel socketZ = this.channel("socket_z", 0D);
    public final Channel yaw = this.channel("yaw", 0D);
    public final Channel pitch = this.channel("pitch", 10D);
    public final Channel roll = this.channel("roll", 0D);
    public final Channel fov = this.channel("fov", 70D);
    public final Channel autoAlign = this.channel("auto_align", 1D);

    public final Channel positionLagSpeed = this.channel("position_lag_speed", 8D);
    public final Channel maxLagDistance = this.channel("max_lag_distance", 0D);
    public final Channel rotationLagSpeed = this.channel("rotation_lag_speed", 10D);
    public final Channel probeRadius = this.channel("probe_radius", 0.25D);

    public ThirdPersonClip()
    {
        super();

        this.add(this.selector);
        this.add(this.group);
        this.add(this.followTargetYaw);
        this.add(this.positionLag);
        this.add(this.rotationLag);
        this.add(this.collisionTest);
        this.add(this.fadeThinObstacles);

        for (Channel channel : this.spring)
        {
            this.add(channel.channel);

            if (channel != this.fov)
            {
                channel.channel.insert(0, channel.fallback);
            }
        }
    }

    private Channel channel(String id, double fallback)
    {
        Channel channel = new Channel(id, fallback);

        this.spring.add(channel);

        return channel;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {}

    @Override
    protected Clip create()
    {
        return new ThirdPersonClip();
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        for (Channel channel : this.spring)
        {
            channel.channel.moveX(-offset);
        }
    }
}
