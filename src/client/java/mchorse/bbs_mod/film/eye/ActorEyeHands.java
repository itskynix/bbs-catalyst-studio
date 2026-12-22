package mchorse.bbs_mod.film.eye;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.camera.clips.misc.ActorEyeClientClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.client.IrisHandPass;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

public final class ActorEyeHands
{
    private ActorEyeHands()
    {}

    public static final double HAND_FOV = 70D;

    private static final float HAND_DEPTH = 0.125F;

    public static Matrix4f handProjection()
    {
        Matrix4f basic = MinecraftClient.getInstance().gameRenderer.getBasicProjectionMatrix(HAND_FOV);

        return new Matrix4f().scale(1F, 1F, HAND_DEPTH).mul(basic);
    }

    public static boolean render(Camera camera, float tickDelta)
    {
        if (IrisHandPass.isShaderPackInUse() && IrisHandPass.consumeDrawn())
        {
            return true;
        }

        return draw(camera, tickDelta, true);
    }

    public static boolean wantsHands(Camera camera)
    {
        ActorEyeState.Report report = ActorEyeState.current(camera.getPos());

        return report != null && report.firstPerson() && report.clip().hands.get() && report.entity().getForm() != null;
    }

    public static boolean renderIris(float tickDelta)
    {
        Camera camera = MinecraftClient.getInstance().gameRenderer.getCamera();

        if (IrisHandPass.isTranslucent())
        {
            return ActorEyeState.current(camera.getPos()) != null;
        }

        IrisHandPass.markDrawn();

        return draw(camera, tickDelta, false);
    }

    private static boolean draw(Camera camera, float tickDelta, boolean projected)
    {
        ActorEyeState.Report report = ActorEyeState.current(camera.getPos());

        if (report == null)
        {
            return false;
        }

        ActorEyeClientClip clip = report.clip();
        IEntity entity = report.entity();
        Form form = entity.getForm();

        if (!report.firstPerson() || !clip.hands.get() || form == null)
        {
            return true;
        }

        if (report.replay() != null && !report.replay().pov.gameMode.isEmpty() && report.replay().pov.gameMode.interpolate(report.tick(), 0) == 3)
        {
            return true;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorter sorting = RenderSystem.getVertexSorting();
        MatrixStack matrices = new MatrixStack();
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
        int light = mc.world == null ? LightmapTextureManager.MAX_LIGHT_COORDINATE : WorldRenderer.getLightmapCoordinates(mc.world, BlockPos.ofFloored(camera.getPos()));

        if (projected)
        {
            RenderSystem.setProjectionMatrix(handProjection(), VertexSorter.BY_DISTANCE);
        }

        try
        {
            Point offset = clip.handOffset.get();

            matrices.translate(offset.x, offset.y, offset.z);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(clip.handPitch.get()));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(clip.handYaw.get()));

            PovHands.render(matrices, consumers, light, report.replay(), entity, report.tick(), tickDelta, null);
        }
        finally
        {
            RenderSystem.setProjectionMatrix(projection, sorting);
        }

        return true;
    }
}
