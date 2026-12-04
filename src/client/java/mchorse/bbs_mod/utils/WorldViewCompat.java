package mchorse.bbs_mod.utils;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import org.joml.Matrix4f;

public class WorldViewCompat
{
    public static Matrix4f view(WorldRenderContext context)
    {
        //? if >=1.21 {
        /*Matrix4f view = new Matrix4f(context.positionMatrix());

        if (context.matrixStack() != null)
        {
            view.mul(context.matrixStack().peek().getPositionMatrix());
        }

        return view;
        *///?} else {
        return context.matrixStack().peek().getPositionMatrix();
        //?}
    }
}
