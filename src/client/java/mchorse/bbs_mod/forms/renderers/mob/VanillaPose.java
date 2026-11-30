package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

public class VanillaPose
{
    public static LivingEntityRenderer renderer(Entity entity)
    {
        if (MobRenderContext.current() != null || !(entity instanceof LivingEntity))
        {
            return null;
        }

        return MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer renderer ? renderer : null;
    }

    public static void animate(LivingEntityRenderer renderer, LivingEntity living, float transition)
    {
        EntityModel model = renderer.getModel();
        LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;

        model.handSwingProgress = invoker.bbs$getHandSwingProgress(living, transition);
        model.riding = living.hasVehicle();
        model.child = living.isBaby();

        float bodyYaw = MathHelper.lerpAngleDegrees(transition, living.prevBodyYaw, living.bodyYaw);
        float headYaw = MathHelper.lerpAngleDegrees(transition, living.prevHeadYaw, living.headYaw);
        float pitch = MathHelper.lerp(transition, living.prevPitch, living.getPitch());
        float animationProgress = invoker.bbs$getAnimationCounter(living, transition);
        float limbDistance = 0F;
        float limbAngle = 0F;

        if (!living.hasVehicle() && living.isAlive())
        {
            limbDistance = Math.min(living.limbAnimator.getSpeed(transition), 1F);
            limbAngle = living.limbAnimator.getPos(transition) * (living.isBaby() ? 3F : 1F);
        }

        model.animateModel(living, limbAngle, limbDistance, transition);
        model.setAngles(living, limbAngle, limbDistance, animationProgress, headYaw - bodyYaw, pitch);
    }
}
