package mchorse.bbs_mod.camera.controller;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.StopMotionClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;

public abstract class CameraWorkCameraController implements ICameraController
{
    protected CameraClipContext context;
    protected Position position = new Position();

    public CameraWorkCameraController()
    {
        this.context = new CameraClipContext();
    }

    public CameraWorkCameraController setWork(Clips clips)
    {
        this.context.clips = clips;

        return this;
    }

    public CameraClipContext getContext()
    {
        return this.context;
    }

    public Position getPosition()
    {
        return this.position;
    }

    protected void apply(Camera camera, int ticks, float transition)
    {
        if (camera != null)
        {
            this.position.set(camera);
        }

        float time = ticks + transition;
        float held = this.stopMotionEnabled() ? StopMotionClip.quantize(this.context.clips, time, true) : time;
        int heldTicks = ticks;
        float heldTransition = transition;

        if (held != time)
        {
            heldTicks = (int) Math.floor(held);
            heldTransition = held - heldTicks;
        }

        this.context.clipData.clear();
        this.context.setup(heldTicks, heldTransition);

        for (Clip clip : this.context.clips.getClips(heldTicks))
        {
            this.context.apply(clip, this.position);
        }

        this.context.ticks = ticks;
        this.context.transition = transition;

        AudioClientClip.manageSounds(this.context);

        this.applyEditedClipEnd(ticks);

        this.context.currentLayer = 0;

        if (camera != null)
        {
            this.position.apply(camera);
        }
    }

    protected void applyEditedClipEnd(int ticks)
    {}

    protected boolean stopMotionEnabled()
    {
        return true;
    }

    public float stopMotionKey()
    {
        if (!this.stopMotionEnabled() || this.context.clips == null)
        {
            return Float.NaN;
        }

        return StopMotionClip.worldKey(this.context.clips, this.context.ticks + this.context.transition);
    }

    @Override
    public int getPriority()
    {
        return 10;
    }
}