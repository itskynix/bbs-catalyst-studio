package mchorse.bbs_mod.camera.controller;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.utils.clips.Clips;

public class CatalystSceneCameraController extends CameraWorkCameraController
{
    private int tick;
    private float partialTick;

    private boolean active;

    public CatalystSceneCameraController()
    {
        super();
    }

    public void setTick(int tick)
    {
        this.tick = tick;
    }

    public void setPartialTick(float partialTick)
    {
        this.partialTick = partialTick;
    }

    public void setFilmCamera(Clips clips)
    {
        this.context.clips = clips;
        this.active = (clips != null);
    }

    @Override
    public void setup(Camera camera, float transition)
    {
        if (!this.active || this.context.clips == null)
        {
            return;
        }

        this.apply(camera, this.tick, this.partialTick);
    }

    @Override
    public int getPriority()
    {
        return 11;
    }
}
