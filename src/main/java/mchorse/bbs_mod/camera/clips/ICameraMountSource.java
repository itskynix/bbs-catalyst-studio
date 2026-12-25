package mchorse.bbs_mod.camera.clips;

import mchorse.bbs_mod.forms.entities.IEntity;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.Map;

public interface ICameraMountSource
{
    boolean resolve(Map<String, IEntity> entities, String actor, String bone, float transition, Vector3d origin, Matrix3d rotation);
}
