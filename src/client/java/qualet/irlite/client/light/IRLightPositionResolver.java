package qualet.irlite.client.light;

import mchorse.bbs_mod.utils.InverseViewRotation;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix3fc;
import org.joml.Matrix4f;
import org.joml.Vector3d;

public final class IRLightPositionResolver
{
    private IRLightPositionResolver()
    {}

    public static Vector3d resolve(FormRenderingContext context)
    {
        return resolve(context, new Matrix4f());
    }

    public static Vector3d resolve(FormRenderingContext context, Matrix4f matrix)
    {
        matrix.set((Matrix3fc) InverseViewRotation.get());
        matrix.mul(context.stack.peek().getPositionMatrix());

        net.minecraft.util.math.Vec3d cam = MinecraftClient.getInstance().gameRenderer.getCamera().getPos();

        return new Vector3d(cam.x + matrix.m30(), cam.y + matrix.m31(), cam.z + matrix.m32());
    }
}
