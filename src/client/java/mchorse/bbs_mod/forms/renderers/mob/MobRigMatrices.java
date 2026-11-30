package mchorse.bbs_mod.forms.renderers.mob;

import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.mixin.client.LivingEntityRendererInvoker;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.IdentityHashMap;
import java.util.Map;

public class MobRigMatrices
{
    public static void put(MatrixCache cache, Matrix4f baseInverse, String bone, ModelPart part, Matrix4f parent)
    {
        Matrix4f origin = new Matrix4f(baseInverse).mul(parent);

        origin.translate(part.pivotX / 16F, part.pivotY / 16F, part.pivotZ / 16F);

        Matrix4f matrix = new Matrix4f(origin);

        if (part.pitch != 0F || part.yaw != 0F || part.roll != 0F)
        {
            matrix.rotate(new Quaternionf().rotationZYX(part.roll, part.yaw, part.pitch));
        }

        if (part.xScale != 1F || part.yScale != 1F || part.zScale != 1F)
        {
            matrix.scale(part.xScale, part.yScale, part.zScale);
        }

        matrix.scale(-1F, -1F, 1F);
        origin.scale(-1F, -1F, 1F);

        cache.put(bone, matrix, origin);
    }

    public static void evaluate(Entity entity, MobRig rig, Pose pose, Pose poseOverlay, float transition, MatrixCache cache)
    {
        LivingEntityRenderer renderer = VanillaPose.renderer(entity);

        if (rig == null || renderer == null)
        {
            return;
        }

        LivingEntity living = (LivingEntity) entity;
        LivingEntityRendererInvoker invoker = (LivingEntityRendererInvoker) renderer;
        Map<ModelPart, Transform> saved = new IdentityHashMap<>();
        float bodyYaw = MathHelper.lerpAngleDegrees(transition, living.prevBodyYaw, living.bodyYaw);
        float animationProgress = invoker.bbs$getAnimationCounter(living, transition);

        try
        {
            VanillaPose.animate(renderer, living, transition);

            MobPoseApplier.apply(rig, MobPoseApplier.merge(pose, poseOverlay), saved);

            MatrixStack stack = new MatrixStack();

            //? if >=1.21 {
            /*invoker.bbs$setupTransforms(living, stack, animationProgress, bodyYaw, transition, living.getScale());
            *///?} else {
            invoker.bbs$setupTransforms(living, stack, animationProgress, bodyYaw, transition);
            //?}
            stack.scale(-1F, -1F, 1F);
            invoker.bbs$scale(living, stack, transition);
            stack.translate(0F, -1.501F, 0F);

            Matrix4f baseInverse = new Matrix4f();

            for (String root : rig.getRootGroupKeys())
            {
                walk(cache, baseInverse, rig, stack, rig.part(root));
            }
        }
        finally
        {
            MobPoseApplier.restore(saved);
        }
    }

    private static void walk(MatrixCache cache, Matrix4f baseInverse, MobRig rig, MatrixStack stack, ModelPart part)
    {
        if (part == null || !part.visible)
        {
            return;
        }

        Map<String, ModelPart> children = IBBSModelPart.of(part).bbs$children();

        if (part.isEmpty() && children.isEmpty())
        {
            return;
        }

        String bone = rig.name(part);

        if (bone != null)
        {
            put(cache, baseInverse, bone, part, stack.peek().getPositionMatrix());
        }

        stack.push();
        part.rotate(stack);

        for (ModelPart child : children.values())
        {
            walk(cache, baseInverse, rig, stack, child);
        }

        stack.pop();
    }
}
