package mchorse.bbs_mod.camera.controller;

import mchorse.bbs_mod.camera.Camera;

public interface ICameraController
{
    public void setup(Camera camera, float transition);

    public default int getPriority()
    {
        return 0;
    }

    public default void update()
    {}
}