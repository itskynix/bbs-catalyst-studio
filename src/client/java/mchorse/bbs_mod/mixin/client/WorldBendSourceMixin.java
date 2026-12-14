package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.client.WorldBend;
import mchorse.bbs_mod.client.WorldBendShader;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

@Mixin(GlStateManager.class)
public class WorldBendSourceMixin
{
    @ModifyVariable(method = "glShaderSource", at = @At("HEAD"), argsOnly = true)
    private static List<String> bbs$bendVertexSource(List<String> strings, int shader)
    {
        int type = GL20.glGetShaderi(shader, GL20.GL_SHADER_TYPE);

        if (type == GL20.GL_VERTEX_SHADER)
        {
            WorldBend.markDirty();

            return List.of(WorldBendShader.patchVertex(String.join("", strings)));
        }

        if (type == GL20.GL_FRAGMENT_SHADER)
        {
            return List.of(WorldBendShader.patchFragment(String.join("", strings)));
        }

        return strings;
    }
}
