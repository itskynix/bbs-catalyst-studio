package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class LightingCompat
{
    public static void setupLevel(Vector3f first, Vector3f second, Matrix4f view)
    {
        //? if >=1.21 {
        RenderSystem.setupLevelDiffuseLighting(view.transformDirection(first, new Vector3f()), view.transformDirection(second, new Vector3f()));
        //?} else {
        /*RenderSystem.setupLevelDiffuseLighting(first, second, view);
        *///?}
    }
}
