package mchorse.bbs_mod.ui.utils;

import org.joml.Matrix4f;

public interface IWorldTransformProvider
{
    boolean getWorldMatrix(Matrix4f out);
}
