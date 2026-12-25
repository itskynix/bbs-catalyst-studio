package mchorse.bbs_mod.mixin.client.sodium;

import mchorse.bbs_mod.client.RainPuddleShader;
import mchorse.bbs_mod.client.WorldBend;
import mchorse.bbs_mod.client.WorldBendShader;
import org.lwjgl.opengl.GL20;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
//? if >=1.21
/*@Mixin(targets = "net.caffeinemc.mods.sodium.client.gl.shader.ShaderWorkarounds", remap = false)*/
//? if <1.21
@Mixin(targets = "me.jellysquid.mods.sodium.client.gl.shader.ShaderWorkarounds", remap = false)
public class WorldBendSourceSodiumMixin
{
    @ModifyVariable(method = "safeShaderSource", at = @At("HEAD"), argsOnly = true, remap = false)
    private static CharSequence bbs$bendVertexSource(CharSequence source, int shader)
    {
        int type = GL20.glGetShaderi(shader, GL20.GL_SHADER_TYPE);

        if (type == GL20.GL_VERTEX_SHADER)
        {
            WorldBend.markDirty();

            return WorldBendShader.patchVertex(source.toString());
        }

        if (type == GL20.GL_FRAGMENT_SHADER)
        {
            return WorldBendShader.patchFragment(RainPuddleShader.patch(source.toString()));
        }

        return source;
    }
}
