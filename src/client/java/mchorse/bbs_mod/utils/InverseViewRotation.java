package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class InverseViewRotation
{
    //? if >=1.21 {
    /*private static Matrix3f override;
    *///?}

    public static Matrix3f get()
    {
        //? if >=1.21 {
        /*if (override != null)
        {
            return new Matrix3f(override);
        }

        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();

        return new Matrix3f().rotation(camera.getRotation());
        *///?} else {
        return new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        //?}
    }

    public static Matrix4f stackView()
    {
        return new Matrix4f(RenderSystem.getModelViewMatrix());
    }

    public static Matrix3f forStack()
    {
        Matrix4f mv = RenderSystem.getModelViewMatrix();
        float d = Math.abs(mv.m00() - 1F) + Math.abs(mv.m11() - 1F) + Math.abs(mv.m22() - 1F)
            + Math.abs(mv.m01()) + Math.abs(mv.m02()) + Math.abs(mv.m10()) + Math.abs(mv.m12()) + Math.abs(mv.m20()) + Math.abs(mv.m21());

        if (d < 0.0001F)
        {
            return get();
        }

        Matrix3f rotation = new Matrix3f();

        mv.get3x3(rotation);

        return rotation.invert();
    }

    public static Matrix3f getOverride()
    {
        //? if >=1.21 {
        /*return override == null ? null : new Matrix3f(override);
        *///?} else {
        return new Matrix3f(RenderSystem.getInverseViewRotationMatrix());
        //?}
    }

    public static void setOverride(Matrix3f matrix)
    {
        //? if >=1.21 {
        /*override = matrix == null ? null : new Matrix3f(matrix);
        *///?} else {
        if (matrix != null)
        {
            RenderSystem.setInverseViewRotationMatrix(matrix);
        }
        //?}
    }
}
