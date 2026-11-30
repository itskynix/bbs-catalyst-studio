package mchorse.bbs_mod.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;

public class ModelViewStack
{
    public static void push()
    {
        //? if >=1.21 {
        /*RenderSystem.getModelViewStack().pushMatrix();
        *///?} else {
        RenderSystem.getModelViewStack().push();
        //?}
    }

    public static void pop()
    {
        //? if >=1.21 {
        /*RenderSystem.getModelViewStack().popMatrix();
        *///?} else {
        RenderSystem.getModelViewStack().pop();
        //?}
    }

    public static void loadIdentity()
    {
        //? if >=1.21 {
        /*RenderSystem.getModelViewStack().identity();
        *///?} else {
        RenderSystem.getModelViewStack().loadIdentity();
        //?}
    }

    public static void multiply(Matrix4f matrix)
    {
        //? if >=1.21 {
        /*RenderSystem.getModelViewStack().mul(matrix);
        *///?} else {
        RenderSystem.getModelViewStack().multiplyPositionMatrix(matrix);
        //?}
    }

    public static Matrix4f top()
    {
        //? if >=1.21 {
        /*return RenderSystem.getModelViewStack();
        *///?} else {
        return RenderSystem.getModelViewStack().peek().getPositionMatrix();
        //?}
    }

    public static void identityTop()
    {
        //? if >=1.21 {
        /*RenderSystem.getModelViewStack().identity();
        *///?} else {
        RenderSystem.getModelViewStack().peek().getPositionMatrix().identity();
        RenderSystem.getModelViewStack().peek().getNormalMatrix().identity();
        //?}
    }
}
