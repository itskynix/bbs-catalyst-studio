package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.EmoteSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin
{
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V", ordinal = 0, shift = At.Shift.AFTER))
    public void onSetAngles(LivingEntity livingEntity, float f, float g, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int i, CallbackInfo info)
    {
        MobRenderContext context = MobRenderContext.current();

        if (context != null)
        {
            context.applyPose();
        }
        else
        {
            EmoteSession.poseVanilla(livingEntity, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), g);
            ClimbSession.poseVanilla(livingEntity, ((LivingEntityRenderer<?, ?>) (Object) this).getModel(), g);
        }
    }

    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V", ordinal = 0, shift = At.Shift.AFTER))
    public void onRenderResting(LivingEntity livingEntity, float yaw, float tickDelta, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int light, CallbackInfo info)
    {
        SeatSession.transformBody(livingEntity, matrixStack, tickDelta);
        ClimbSession.transformBody(livingEntity, matrixStack, tickDelta);
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V", ordinal = 0), index = 4)
    public float onHeadYaw(Entity entity, float limbAngle, float limbDistance, float age, float yaw, float pitch)
    {
        return ClimbSession.limitHead(entity, SeatSession.getHeadYaw(entity, yaw));
    }

    @ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/model/EntityModel;setAngles(Lnet/minecraft/entity/Entity;FFFFF)V", ordinal = 0), index = 5)
    public float onHeadPitch(Entity entity, float limbAngle, float limbDistance, float age, float yaw, float pitch)
    {
        return SeatSession.getHeadPitch(entity, pitch);
    }

    @Redirect(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;hasVehicle()Z"))
    public boolean onHasVehicle(LivingEntity entity)
    {
        return entity.hasVehicle() || VehicleRide.isSeated(entity) || SeatSession.isSitting(entity) || mchorse.bbs_mod.recap.RecapScene.isRenderingSeatedActor(entity);
    }

    @Inject(method = "render", at = @At("TAIL"))
    public void onRenderEnd(LivingEntity livingEntity, float f, float g, MatrixStack matrixStack, VertexConsumerProvider vertexConsumerProvider, int i, CallbackInfo info)
    {
        MobRenderContext context = MobRenderContext.current();

        if (context != null)
        {
            context.restorePose();
        }
    }
}
