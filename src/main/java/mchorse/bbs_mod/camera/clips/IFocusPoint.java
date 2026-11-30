package mchorse.bbs_mod.camera.clips;

import org.joml.Vector3d;

public interface IFocusPoint
{
    boolean focusPoint(String bone, float transition, Vector3d out);
}
