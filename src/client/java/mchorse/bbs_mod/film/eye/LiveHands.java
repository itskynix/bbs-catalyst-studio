package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.IrisHandPass;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.morphing.Morph;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.joml.Vector3f;

public final class LiveHands
{
    private static final Vector3f SHOULDER = new Vector3f(-6F / 16F, 2F / 16F, 0F);
    private static final Vector3f PALM = new Vector3f(-6F / 16F, 11F / 16F, 0F);

    private LiveHands()
    {}

    public static float lowered(AbstractClientPlayerEntity player, float transition, Hand hand, ItemStack stack)
    {
        PovGrip grip = stack.isEmpty() ? null : grip(player, transition, hand);

        return grip == null ? 0F : grip.weight() * PovHands.LOWERED;
    }

    public static boolean render(AbstractClientPlayerEntity player, float transition, Hand hand, float swing, ItemStack stack, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light)
    {
        PovGrip grip = IrisHandPass.isTranslucent() || player.isInvisible() ? null : grip(player, transition, hand);

        if (grip == null)
        {
            return false;
        }

        boolean idle = hand == Hand.MAIN_HAND && stack.isEmpty();
        Form form = form(player);

        matrices.push();
        PovHands.armFrame(matrices, grip.right(), idle ? swing : 0F, idle ? equip : PovHands.LOWERED);

        if (form == null)
        {
            renderSkin(player, grip, matrices, consumers, light);
        }
        else if (FormUtilsClient.getRenderer(form) instanceof ModelFormRenderer model)
        {
            Hand side = grip.right() ? Hand.MAIN_HAND : Hand.OFF_HAND;

            model.renderFirstPersonHand(matrices, light, side, grip.apply(matrices, model));
            model.renderFirstPersonArmor(entity(player), matrices, light, side, null);
        }

        matrices.pop();

        return stack.isEmpty();
    }

    private static void renderSkin(AbstractClientPlayerEntity player, PovGrip grip, MatrixStack matrices, VertexConsumerProvider consumers, int light)
    {
        if (!(MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerEntityRenderer renderer))
        {
            return;
        }

        float side = grip.right() ? 1F : -1F;

        grip.move(matrices, new Vector3f(SHOULDER).mul(side, 1F, 1F), new Vector3f(PALM).mul(side, 1F, 1F));

        if (grip.right())
        {
            renderer.renderRightArm(matrices, consumers, light, player);
        }
        else
        {
            renderer.renderLeftArm(matrices, consumers, light, player);
        }
    }

    private static PovGrip grip(AbstractClientPlayerEntity player, float transition, Hand hand)
    {
        if (player != MinecraftClient.getInstance().player || !BBSSettings.recordingHands.get())
        {
            return null;
        }

        Form form = form(player);

        if (form != null && !(FormUtilsClient.getRenderer(form) instanceof ModelFormRenderer))
        {
            return null;
        }

        return PovGrip.hold(entity(player), transition, (player.getMainArm() == Arm.RIGHT) == (hand == Hand.MAIN_HAND));
    }

    private static Form form(AbstractClientPlayerEntity player)
    {
        Morph morph = Morph.getMorph(player);

        return morph == null ? null : morph.getForm();
    }

    private static IEntity entity(AbstractClientPlayerEntity player)
    {
        Morph morph = Morph.getMorph(player);

        return morph == null ? new MCEntity(player) : morph.entity;
    }
}
