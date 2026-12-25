package mchorse.bbs_mod.mixin.client.iris;

import mchorse.bbs_mod.client.RainPuddleShader;
import mchorse.bbs_mod.client.WorldBend;
import mchorse.bbs_mod.client.WorldBendShader;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.shader.ShaderWorkarounds", remap = false)
public class WorldBendSourceIrisMixin
{
    @ModifyVariable(method = "safeShaderSource", at = @At("HEAD"), argsOnly = true, remap = false)
    private static CharSequence bbs$bendVertexSource(CharSequence source, int shader)
    {
        if (GL20.glGetShaderi(shader, GL20.GL_SHADER_TYPE) != GL20.GL_VERTEX_SHADER)
        {
            return RainPuddleShader.patch(source.toString());
        }

        WorldBend.markDirty();

        return WorldBendShader.patchVertex(source.toString());
    }
}
