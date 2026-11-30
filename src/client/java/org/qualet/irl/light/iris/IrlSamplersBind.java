package org.qualet.irl.light.iris;

import net.irisshaders.iris.gl.IrisRenderSystem;
import net.irisshaders.iris.gl.program.ProgramSamplers;
import org.lwjgl.opengl.GL11;

import org.qualet.irl.light.IrlSamplers;

public final class IrlSamplersBind
{
    private IrlSamplersBind()
    {
    }

    public static void bindAll(ProgramSamplers.Builder builder)
    {
        IrlSamplers.forEach((name, glId, glTarget) -> builder.addDynamicSampler(glId, name));
    }

    public static boolean tryRebind(int boundId, int textureUnit)
    {
        int glTarget = IrlSamplers.glTargetForTexture(boundId);
        if (glTarget == GL11.GL_TEXTURE_2D)
        {
            return false;
        }
        IrisRenderSystem.bindTextureToUnit(glTarget, textureUnit, boundId);
        return true;
    }
}
