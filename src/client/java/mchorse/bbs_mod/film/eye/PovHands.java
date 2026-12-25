package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.renderer.ItemPredicateDonor;
import mchorse.bbs_mod.cubic.animation.ArmBend;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.PovBodyParts;
import mchorse.bbs_mod.film.replays.PovRig;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayItemUse;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.ReplayPov;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.RestChannel;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.mixin.client.PovHeldItemRendererAccessor;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.UseAction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.function.DoubleUnaryOperator;

public final class PovHands
{
    private static final float PI = (float) Math.PI;

    private static final float ITEM_X = 0.56F;
    private static final float ITEM_Y = -0.52F;
    private static final float ARM_X = 0.64F;
    private static final float ARM_Y = -0.6F;
    private static final float HAND_Z = -0.72F;

    private static final int SWAY_TICKS = 16;
    private static final float SWAY = 0.1F;
    static final float LOWERED = 1.5F;

    private PovHands()
    {}

    public static Replay findReplay(String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        if (mchorse.bbs_mod.recap.RecapScene.isActive())
        {
            return mchorse.bbs_mod.recap.RecapClips.PLAYER.equals(id) ? mchorse.bbs_mod.recap.RecapScene.povReplay() : null;
        }

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);
        Replay replay = panel == null ? null : find(panel.getData(), id);

        if (replay != null)
        {
            return replay;
        }

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            replay = find(controller.film, id);

            if (replay != null)
            {
                return replay;
            }
        }

        return null;
    }

    private static Replay find(Film film, String id)
    {
        if (film == null)
        {
            return null;
        }

        for (Replay replay : film.replays.getList())
        {
            if (replay.getId().equals(id))
            {
                return replay;
            }
        }

        return null;
    }

    public static Form handForm(Replay replay, IEntity entity)
    {
        Form hand = replay == null ? null : replay.pov.handForm.get();

        return hand != null ? hand : entity.getForm();
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider.Immediate consumers, int light, Replay replay, IEntity entity, float tick, float transition, Map<String, Matrix4f> frames)
    {
        Form form = handForm(replay, entity);

        if (form == null)
        {
            return;
        }

        ReplayPov pov = replay == null ? null : replay.pov;
        ModelFormRenderer model = FormUtilsClient.getRenderer(form) instanceof ModelFormRenderer renderer ? renderer : null;
        float swing = entity.getHandSwingProgress(transition);
        boolean offSwing = entity.isSwingingOffHand();

        matrices.push();

        if (pov != null)
        {
            float[] bob = bob(replay, entity, tick, transition);

            if (pov.cameraShake.get() || !pov.bobStrength.isEmpty())
            {
                applyBob(matrices, bob[0], bob[1]);
            }

            KeyframeChannel<Double> look = replay.keyframes.headYaw.isEmpty() ? replay.keyframes.yaw : replay.keyframes.headYaw;
            double pitch = pov.renderPitch.isEmpty() ? sway((t) -> value(replay.keyframes.pitch, (float) t, 0D), tick) * SWAY : value(pov.renderPitch, tick, 0D);
            double yaw = pov.renderYaw.isEmpty() ? sway((t) -> value(look, (float) t, 0D), tick) * SWAY : value(pov.renderYaw, tick, 0D);

            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) pitch));
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees((float) yaw));
        }

        if (spyglassTicks(replay, entity, tick) >= 0F)
        {
            matrices.pop();
            consumers.draw();

            return;
        }

        boolean invisible = replay != null && PovActions.hasEffect(PovActions.active(replay, tick), "minecraft:invisibility");
        boolean mainRight = isMainArmRight(entity);
        boolean swingingRight = mainRight != offSwing;

        Side right = sideOf(true, mainRight, replay, entity, pov, tick, swingingRight ? swing : 0F, invisible, frames == null ? PovGrip.of(entity, transition, true) : null);
        Side left = sideOf(false, !mainRight, replay, entity, pov, tick, swingingRight ? 0F : swing, invisible, frames == null ? PovGrip.of(entity, transition, false) : null);

        Side main = right.mainHand ? right : left;
        Side other = right.mainHand ? left : right;

        if (main.visible && isMap(main.stack) && (other.stack == null || other.stack.isEmpty()))
        {
            renderMapInBothHands(matrices, consumers, light, replay, entity, model, main, right, left, tick, transition, frames);
        }
        else
        {
            renderSide(matrices, consumers, light, replay, entity, model, right, tick, transition, frames);
            renderSide(matrices, consumers, light, replay, entity, model, left, tick, transition, frames);
        }

        matrices.pop();
        consumers.draw();
    }

    public static float sway(DoubleUnaryOperator angle, float tick)
    {
        int now = (int) Math.floor(tick);
        double last = angle.applyAsDouble(now - SWAY_TICKS);
        double behind = 0D;
        double before = 0D;

        for (int t = now - SWAY_TICKS + 1; t <= now + 1; t++)
        {
            double value = angle.applyAsDouble(t);

            before = behind;
            behind = (behind + MathHelper.wrapDegrees(value - last)) * 0.5D;
            last = value;
        }

        return (float) MathHelper.lerp(tick - now, before, behind);
    }

    private record Side(boolean right, boolean mainHand, ItemStack stack, boolean visible, float swing, float equip, boolean invisible, PovGrip grip)
    {}

    private static boolean isMap(ItemStack stack)
    {
        return stack != null && stack.isOf(Items.FILLED_MAP);
    }

    private static boolean isCharged(ItemStack stack)
    {
        return stack != null && stack.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(stack);
    }

    public static ItemUsePose.Use useOf(Replay replay, IEntity entity, boolean mainHand, float tick)
    {
        ItemUsePose.Use use = replay == null ? null : ReplayItemUse.compute(replay, tick, mainHand);

        return use != null || entity == null ? use : ItemUsePose.get(entity, mainHand);
    }

    public static float spyglassTicks(Replay replay, IEntity entity, float tick)
    {
        for (int i = 0; i < 2; i++)
        {
            ItemUsePose.Use use = useOf(replay, entity, i == 0, tick);

            if (use != null && use.action() == UseAction.SPYGLASS)
            {
                return Math.max(0F, use.elapsed());
            }
        }

        return -1F;
    }

    private static boolean showsHand(Replay replay, IEntity entity, boolean mainHand, float tick)
    {
        ItemStack main = heldItem(replay, entity, true, tick);
        ItemStack other = heldItem(replay, entity, false, tick);
        boolean ranged = main != null && (main.isOf(Items.BOW) || main.isOf(Items.CROSSBOW))
            || other != null && (other.isOf(Items.BOW) || other.isOf(Items.CROSSBOW));

        if (!ranged)
        {
            return true;
        }

        for (int i = 0; i < 2; i++)
        {
            boolean active = i == 0;
            ItemUsePose.Use use = useOf(replay, entity, active, tick);

            if (use == null || use.action() == UseAction.NONE)
            {
                continue;
            }

            if (use.action() == UseAction.BOW || use.action() == UseAction.CROSSBOW)
            {
                return mainHand == active;
            }

            return mainHand || !active || !isCharged(other);
        }

        return mainHand || !isCharged(main);
    }

    private static Side sideOf(boolean right, boolean mainHand, Replay replay, IEntity entity, ReplayPov pov, float tick, float swing, boolean invisible, PovGrip grip)
    {
        ItemStack stack = heldItem(replay, entity, mainHand, tick);
        boolean holding = stack != null && !stack.isEmpty();
        boolean defaultVisible = (mainHand || holding) && showsHand(replay, entity, mainHand, tick);
        KeyframeChannel<Boolean> visibility = pov == null ? null : (right ? pov.rightHandVisible : pov.leftHandVisible);
        boolean visible = flag(visibility, tick, defaultVisible || grip != null);
        float handSwing = pov == null ? swing : swingAt(right ? pov.rightSwing : pov.leftSwing, tick, swing);
        float equip = pov == null ? 0F : (float) value(mainHand ? pov.mainEquip : pov.offhandEquip, tick, 0D);

        return new Side(right, mainHand, stack, visible, handSwing, defaultVisible || grip == null ? equip : LOWERED, invisible, grip);
    }

    static boolean isMainArmRight(IEntity entity)
    {
        if (entity instanceof MCEntity)
        {
            return entity.isRightHanded();
        }

        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc != null && mc.options != null && mc.options.getMainArm() != null)
        {
            return mc.options.getMainArm().getValue() == Arm.RIGHT;
        }

        return entity == null || entity.isRightHanded();
    }

    private static float swingAt(KeyframeChannel<Double> channel, float tick, float fallback)
    {
        if (channel.isEmpty())
        {
            return fallback;
        }

        KeyframeSegment<Double> segment = channel.find(tick);

        if (segment == null || segment.a == null)
        {
            return fallback;
        }

        float a = segment.a.getValue().floatValue();

        if (segment.b == null || segment.b == segment.a)
        {
            return a;
        }

        float b = segment.b.getValue().floatValue();

        if (b >= a)
        {
            return a + (b - a) * segment.x;
        }

        float value = a + (b + 1F - a) * segment.x;

        return value >= 1F ? value - 1F : value;
    }

    private static void renderSide(MatrixStack matrices, VertexConsumerProvider consumers, int light, Replay replay, IEntity entity, ModelFormRenderer model, Side side, float tick, float transition, Map<String, Matrix4f> frames)
    {
        PovRig rig = replay == null ? null : replay.pov.rig;
        String armId = side.right ? PovRig.RIGHT_ARM : PovRig.LEFT_ARM;
        PovRig.Bone arm = rig == null ? null : rig.getBone(armId);

        if (!side.visible || (arm != null && !arm.visible.get()))
        {
            return;
        }

        ItemStack stack = side.stack;
        boolean holding = stack != null && !stack.isEmpty();

        if (holding && side.grip != null)
        {
            float lowered = side.equip + side.grip.weight() * LOWERED;

            renderSide(matrices, consumers, light, replay, entity, model, new Side(side.right, side.mainHand, stack, true, side.swing, lowered, side.invisible, null), tick, transition, frames);
            renderSide(matrices, consumers, light, replay, entity, model, new Side(side.right, side.mainHand, ItemStack.EMPTY, true, 0F, LOWERED, side.invisible, side.grip), tick, transition, frames);

            return;
        }

        float f = side.right ? 1F : -1F;
        float hx = f * (holding ? ITEM_X : ARM_X);
        float hy = holding ? ITEM_Y : ARM_Y;

        matrices.push();

        matrices.translate(hx, hy, HAND_Z);
        bone(matrices, arm, armId, frames, tick);
        matrices.translate(-hx, -hy, -HAND_Z);
        renderParts(matrices, light, replay, entity, armId, transition);

        if (isMap(stack))
        {
            renderEnd(matrices, light, replay, entity, rig, side.right, transition, frames, tick);
            renderMapInOneHand(matrices, consumers, light, entity, model, rig, side, tick, frames);
        }
        else if (holding)
        {
            ItemUsePose.Use use = useOf(replay, entity, side.mainHand, tick);

            if (use != null && use.action() != UseAction.NONE)
            {
                PovGrip raised = PovUse.grip(entity, model, use, side.mainHand, side.right);

                if (raised != null)
                {
                    if (!side.invisible)
                    {
                        matrices.push();
                        renderArmHoldingItem(matrices, light, entity, model, rig, new Side(side.right, side.mainHand, stack, true, 0F, LOWERED, false, PovUse.place(raised, matrices)), null);
                        matrices.pop();
                    }

                    PovUse.carry(raised, matrices, use, f, side.equip);
                }

                applyUse(matrices, use, f, side.equip);
                renderEnd(matrices, light, replay, entity, rig, side.right, transition, frames, tick);
            }
            else if (isRiptide(replay, entity, tick))
            {
                applyEquipOffset(matrices, f, side.equip);
                matrices.translate(f * -0.4F, 0.8F, 0.3F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 65F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * -85F));
                renderEnd(matrices, light, replay, entity, rig, side.right, transition, frames, tick);
            }
            else
            {
                float root = (float) Math.sqrt(side.swing);

                matrices.translate(f * -0.4F * Math.sin(root * PI), 0.2F * Math.sin(root * PI * 2F), -0.2F * Math.sin(side.swing * PI));
                applyEquipOffset(matrices, f, side.equip);
                renderEnd(matrices, light, replay, entity, rig, side.right, transition, frames, tick);
                applySwingOffset(matrices, f, side.swing);

                if (side.mainHand && side.swing < 0.001F && isCharged(stack))
                {
                    matrices.translate(f * -0.641864F, 0F, 0F);
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 10F));
                }
            }

            String itemId = PovRig.itemOf(side.right);
            PovRig.Bone item = rig == null ? null : rig.getBone(itemId);

            matrices.push();
            bone(matrices, item, itemId, frames, tick);

            if (item == null || item.visible.get())
            {
                MinecraftClient mc = MinecraftClient.getInstance();
                LivingEntity holder = use != null && use.action() != UseAction.NONE ? ItemPredicateDonor.get(stack, use) : null;

                mc.getItemRenderer().renderItem(holder, stack, side.right ? ModelTransformationMode.FIRST_PERSON_RIGHT_HAND : ModelTransformationMode.FIRST_PERSON_LEFT_HAND,
                    !side.right, matrices, consumers, mc.world, light, OverlayTexture.DEFAULT_UV, 0);
            }

            renderParts(matrices, light, replay, entity, itemId, transition);
            matrices.pop();
        }
        else if (model != null && !side.invisible)
        {
            float root = (float) Math.sqrt(side.swing);
            float push = -0.3F * (float) Math.sin(root * PI);
            float lift = 0.4F * (float) Math.sin(root * PI * 2F);
            float reach = -0.4F * (float) Math.sin(side.swing * PI);

            matrices.push();
            matrices.translate(f * (push + ARM_X), lift + ARM_Y - side.equip * 0.6F, reach + HAND_Z);
            renderEnd(matrices, light, replay, entity, rig, side.right, transition, frames, tick);
            matrices.pop();

            renderArmHoldingItem(matrices, light, entity, model, rig, side, frames);
        }

        matrices.pop();
    }

    private static boolean isRiptide(Replay replay, IEntity entity, float tick)
    {
        if (replay != null && !replay.pov.riptide.isEmpty())
        {
            return replay.pov.riptide.interpolate(tick, false);
        }

        return entity instanceof MCEntity mc && mc.getMcEntity() instanceof LivingEntity living && living.isUsingRiptide();
    }

    private static void renderArmHoldingItem(MatrixStack matrices, int light, IEntity entity, ModelFormRenderer model, PovRig rig, Side side, Map<String, Matrix4f> frames)
    {
        armFrame(matrices, side.right, side.swing, side.equip);
        renderArm(matrices, light, entity, model, rig, side.right, frames, side.grip == null ? null : side.grip.apply(matrices, model));
    }

    static void armFrame(MatrixStack matrices, boolean right, float swing, float equip)
    {
        float f = right ? 1F : -1F;
        float root = (float) Math.sqrt(swing);
        float push = -0.3F * (float) Math.sin(root * PI);
        float lift = 0.4F * (float) Math.sin(root * PI * 2F);
        float reach = -0.4F * (float) Math.sin(swing * PI);

        matrices.translate(f * (push + ARM_X), lift + ARM_Y - equip * 0.6F, reach + HAND_Z);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * 45F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * (float) Math.sin(root * PI) * 70F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * (float) Math.sin(swing * swing * PI) * -20F));
        matrices.translate(f * -1F, 3.6F, 3.5F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 120F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(200F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * -135F));
        matrices.translate(f * 5.6F, 0F, 0F);
    }

    private static void renderArm(MatrixStack matrices, int light, IEntity entity, ModelFormRenderer model, PovRig rig, boolean right, Map<String, Matrix4f> frames, ArmBend bend)
    {
        Hand hand = right ? Hand.MAIN_HAND : Hand.OFF_HAND;
        String armorId = PovRig.armorOf(right);
        PovRig.Bone armor = rig == null ? null : rig.getBone(armorId);

        model.renderFirstPersonHand(matrices, light, hand, bend);

        if (frames != null)
        {
            frames.put(armorId, new Matrix4f(matrices.peek().getPositionMatrix()));
            frames.put(parentFrame(armorId), new Matrix4f(matrices.peek().getPositionMatrix()));
        }

        if (armor == null || armor.visible.get())
        {
            model.renderFirstPersonArmor(entity, matrices, light, hand, armor == null ? null : armor.transform.get());
        }
    }

    private static void renderMap(MatrixStack matrices, VertexConsumerProvider consumers, int light, PovRig rig, boolean right, ItemStack stack, float tick, Map<String, Matrix4f> frames)
    {
        String itemId = PovRig.itemOf(right);
        PovRig.Bone item = rig == null ? null : rig.getBone(itemId);

        bone(matrices, item, itemId, frames, tick);

        if ((item == null || item.visible.get()) && MinecraftClient.getInstance().getEntityRenderDispatcher().getHeldItemRenderer() instanceof PovHeldItemRendererAccessor held)
        {
            held.bbs$renderFirstPersonMap(matrices, consumers, light, stack);
        }
    }

    private static void renderMapInOneHand(MatrixStack matrices, VertexConsumerProvider consumers, int light, IEntity entity, ModelFormRenderer model, PovRig rig, Side side, float tick, Map<String, Matrix4f> frames)
    {
        float f = side.right ? 1F : -1F;
        float root = (float) Math.sqrt(side.swing);
        float turn = (float) Math.sin(root * PI);

        matrices.translate(f * 0.125F, -0.125F, 0F);

        if (model != null && !side.invisible)
        {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * 10F));
            renderArmHoldingItem(matrices, light, entity, model, rig, side, frames);
            matrices.pop();
        }

        matrices.push();
        matrices.translate(f * 0.51F, -0.08F + side.equip * -1.2F, -0.75F);
        matrices.translate(f * -0.5F * turn, 0.4F * (float) Math.sin(root * PI * 2F) - 0.3F * turn, -0.3F * (float) Math.sin(side.swing * PI));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(turn * -45F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * turn * -30F));
        renderMap(matrices, consumers, light, rig, side.right, side.stack, tick, frames);
        matrices.pop();
    }

    private static float mapAngle(float pitch)
    {
        float angle = MathHelper.clamp(1F - pitch / 45F + 0.1F, 0F, 1F);

        return -MathHelper.cos(angle * PI) * 0.5F + 0.5F;
    }

    private static void renderMapInBothHands(MatrixStack matrices, VertexConsumerProvider consumers, int light, Replay replay, IEntity entity, ModelFormRenderer model, Side main, Side right, Side left, float tick, float transition, Map<String, Matrix4f> frames)
    {
        PovRig rig = replay == null ? null : replay.pov.rig;
        float root = (float) Math.sqrt(main.swing);
        float pitch = replay == null || replay.keyframes.pitch.isEmpty()
            ? MathHelper.lerp(transition, entity.getPrevPitch(), entity.getPitch())
            : (float) value(replay.keyframes.pitch, tick, 0D);
        float angle = mapAngle(pitch);

        matrices.push();
        matrices.translate(0F, 0.1F * (float) Math.sin(main.swing * PI), -0.4F * (float) Math.sin(root * PI));
        matrices.translate(0F, 0.04F + main.equip * -1.2F + angle * -0.5F, -0.72F);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle * -85F));

        if (model != null && !main.invisible)
        {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90F));
            renderMapArm(matrices, light, replay, entity, model, rig, right, tick, transition, frames);
            renderMapArm(matrices, light, replay, entity, model, rig, left, tick, transition, frames);
            matrices.pop();
        }

        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.sin(root * PI) * 20F));
        matrices.scale(2F, 2F, 2F);
        renderMap(matrices, consumers, light, rig, main.right, main.stack, tick, frames);
        matrices.pop();
    }

    private static void renderMapArm(MatrixStack matrices, int light, Replay replay, IEntity entity, ModelFormRenderer model, PovRig rig, Side side, float tick, float transition, Map<String, Matrix4f> frames)
    {
        String armId = side.right ? PovRig.RIGHT_ARM : PovRig.LEFT_ARM;
        PovRig.Bone arm = rig == null ? null : rig.getBone(armId);
        KeyframeChannel<Boolean> visibility = replay == null ? null : side.right ? replay.pov.rightHandVisible : replay.pov.leftHandVisible;
        float f = side.right ? 1F : -1F;

        if (!flag(visibility, tick, true) || arm != null && !arm.visible.get())
        {
            return;
        }

        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(92F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(45F));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * -41F));
        matrices.translate(f * 0.3F, -1.1F, 0.45F);
        bone(matrices, arm, armId, frames, tick);
        renderParts(matrices, light, replay, entity, armId, transition);
        renderArm(matrices, light, entity, model, rig, side.right, frames, null);
        matrices.pop();
    }

    private static void applyEquipOffset(MatrixStack matrices, float f, float equip)
    {
        matrices.translate(f * ITEM_X, ITEM_Y - equip * 0.6F, HAND_Z);
    }

    private static void applySwingOffset(MatrixStack matrices, float f, float swing)
    {
        float turn = (float) Math.sin(swing * swing * PI);
        float tip = (float) Math.sin(Math.sqrt(swing) * PI);

        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * (45F + turn * -20F)));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * tip * -20F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tip * -80F));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * -45F));
    }

    static void applyUse(MatrixStack matrices, ItemUsePose.Use use, float f, float equip)
    {
        float elapsed = Math.max(0F, use.elapsed());
        float window = Math.max(1F, use.window());

        switch (use.action())
        {
            case EAT, DRINK ->
            {
                float left = Math.max(0F, window - elapsed);
                float g = left / window;

                if (g < 0.8F)
                {
                    matrices.translate(0F, Math.abs(Math.cos(left / 4F * PI) * 0.1F), 0F);
                }

                float h = 1F - (float) Math.pow(g, 27D);

                matrices.translate(h * 0.6F * f, h * -0.5F, 0F);
                matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * h * 90F));
                matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(h * 10F));
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * h * 30F));
                applyEquipOffset(matrices, f, equip);
            }
            case BOW -> drawn(matrices, f, equip, elapsed, 20F, -0.2785682F, 0.18344387F, 0.15731531F, -13.935F, 35.3F, 0.04F);
            case CROSSBOW -> drawn(matrices, f, equip, elapsed, window, -0.4785682F, -0.094387F, 0.05731531F, -11.935F, 65.3F, 0.04F);
            case BRUSH ->
            {
                float whole = (float) Math.floor(elapsed);
                float left = Math.floorMod((int) -whole, 10) - (elapsed - whole) + 1F;
                float angle = -15F + 75F * (float) Math.cos((1F - left / 10F) * 2F * PI);

                applyEquipOffset(matrices, f, equip);

                if (f > 0F)
                {
                    matrices.translate(-0.25F, 0.22F, 0.35F);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80F));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90F));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
                }
                else
                {
                    matrices.translate(0.1F, 0.83F, 0.35F);
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-80F));
                    matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-90F));
                    matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(angle));
                    matrices.translate(-0.3F, 0.22F, 0.35F);
                }
            }
            case SPEAR -> drawn(matrices, f, equip, elapsed, 10F, -0.5F, 0.7F, 0.1F, -55F, 35.3F, 0.2F);
            default -> applyEquipOffset(matrices, f, equip);
        }
    }

    private static void drawn(MatrixStack matrices, float f, float equip, float elapsed, float full, float x, float y, float z, float pitch, float yaw, float pull)
    {
        applyEquipOffset(matrices, f, equip);
        matrices.translate(f * x, y, z);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(f * yaw));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(f * -9.785F));

        float charge = elapsed / full;

        if (full == 20F)
        {
            charge = (charge * charge + charge * 2F) / 3F;
        }

        charge = Math.min(charge, 1F);

        if (charge > 0.1F)
        {
            float tremble = (float) Math.sin((elapsed - 0.1F) * 1.3F) * (charge - 0.1F);

            matrices.translate(0F, tremble * 0.004F, 0F);
        }

        matrices.translate(0F, 0F, charge * pull);
        matrices.scale(1F, 1F, 1F + charge * 0.2F);
        matrices.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(f * 45F));
    }

    private static void renderEnd(MatrixStack matrices, int light, Replay replay, IEntity entity, PovRig rig, boolean right, float transition, Map<String, Matrix4f> frames, float tick)
    {
        String endId = PovRig.endOf(right);

        matrices.push();
        bone(matrices, rig == null ? null : rig.getBone(endId), endId, frames, tick);
        renderParts(matrices, light, replay, entity, endId, transition);
        matrices.pop();
    }

    public static String parentFrame(String id)
    {
        return id + "#parent";
    }

    private static void bone(MatrixStack matrices, PovRig.Bone bone, String id, Map<String, Matrix4f> frames, float tick)
    {
        if (frames != null)
        {
            frames.put(parentFrame(id), new Matrix4f(matrices.peek().getPositionMatrix()));
        }

        if (bone != null)
        {
            MatrixStackUtils.applyTransform(matrices, bone.transform.get());

            if (!bone.animation.isEmpty())
            {
                MatrixStackUtils.applyTransform(matrices, bone.animation.interpolate(tick));
            }
        }

        if (frames != null)
        {
            frames.put(id, new Matrix4f(matrices.peek().getPositionMatrix()));
        }
    }

    private static void renderParts(MatrixStack matrices, int light, Replay replay, IEntity entity, String bone, float transition)
    {
        if (replay == null)
        {
            return;
        }

        for (PovBodyParts.Part part : replay.pov.bodyParts.getAllTyped())
        {
            Form form = part.form.get();

            if (form == null || !part.enabled.get() || !part.bone.get().equals(bone))
            {
                continue;
            }

            matrices.push();
            MatrixStackUtils.applyTransform(matrices, part.transform.get());
            FormUtilsClient.render(form, new FormRenderingContext().set(FormRenderType.ITEM_FP, entity, matrices, light, OverlayTexture.DEFAULT_UV, transition));
            matrices.pop();
        }
    }

    static ItemStack heldItem(Replay replay, IEntity entity, boolean mainHand, float tick)
    {
        if (replay != null)
        {
            ReplayKeyframes keyframes = replay.keyframes;

            if (!mainHand && !keyframes.offHand.isEmpty())
            {
                return keyframes.offHand.interpolate(tick);
            }

            if (mainHand && !keyframes.selectedSlot.isEmpty())
            {
                int slot = keyframes.selectedSlot.interpolate(tick);

                if (slot >= 0 && slot < keyframes.hotbar.size() && !keyframes.hotbar.get(slot).isEmpty())
                {
                    return keyframes.hotbar.get(slot).interpolate(tick);
                }
            }
        }

        return entity.getEquipmentStack(mainHand ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
    }

    public static float[] bob(Replay replay, IEntity entity, float tick, float transition)
    {
        ReplayPov pov = replay == null ? null : replay.pov;
        float[] step = defaultBob(replay, entity, tick, transition);
        float phase = pov != null && !pov.bobPhase.isEmpty() ? pov.bobPhase.interpolate(tick, (double) step[0]).floatValue() : step[0];

        if (isAnchored(entity))
        {
            step[1] = 0F;
        }

        float strength = pov != null && !pov.bobStrength.isEmpty() ? pov.bobStrength.interpolate(tick, (double) step[1]).floatValue() : step[1];

        return new float[] {phase, strength};
    }

    private static boolean isAnchored(IEntity entity)
    {
        Form form = entity == null ? null : entity.getForm();

        return form != null && form.anchor.get().hasTarget();
    }

    private static float[] defaultBob(Replay replay, IEntity entity, float tick, float transition)
    {
        if (replay != null && (!replay.keyframes.x.isEmpty() || !replay.keyframes.z.isEmpty()))
        {
            ReplayKeyframes kf = replay.keyframes;
            KeyframeChannel<Double> swimmingChannel = kf.state(EntityState.SWIMMING);
            KeyframeChannel<Double> ridingChannel = kf.state(EntityState.RIDING);
            KeyframeChannel<Double> flyingChannel = kf.state(EntityState.FLYING);
            KeyframeChannel<Double> glidingChannel = kf.state(EntityState.GLIDING);
            KeyframeChannel<Double> sittingChannel = kf.rest(RestChannel.SITTING);
            int full = Math.max(0, (int) Math.floor(tick));
            float frac = Math.max(0F, tick - full);
            double prevX = kf.x.interpolate(0F, 0D);
            double prevZ = kf.z.interpolate(0F, 0D);
            float speed = 0F;
            float prevSpeed = 0F;
            float stride = 0F;
            float prevStride = 0F;

            for (int t = 1; t <= full + 1; t++)
            {
                prevSpeed = speed;
                prevStride = stride;

                double curX = kf.x.interpolate((float) t, prevX);
                double curZ = kf.z.interpolate((float) t, prevZ);
                float dist = (float) Math.hypot(curX - prevX, curZ - prevZ);

                prevX = curX;
                prevZ = curZ;

                if (dist > 4F)
                {
                    dist = 0F;
                }

                speed += dist * 0.6F;

                boolean grounded = kf.grounded.isEmpty() || EntityState.isOn(kf.grounded.interpolate((float) t, 1D));
                boolean swimming = !swimmingChannel.isEmpty() && EntityState.isOn(swimmingChannel.interpolate((float) t, 0D));
                boolean riding = !ridingChannel.isEmpty() && EntityState.isOn(ridingChannel.interpolate((float) t, 0D));
                boolean flying = !flyingChannel.isEmpty() && EntityState.isOn(flyingChannel.interpolate((float) t, 0D));
                boolean gliding = !glidingChannel.isEmpty() && EntityState.isOn(glidingChannel.interpolate((float) t, 0D));
                float upright = sittingChannel.isEmpty() ? 1F : 1F - MathHelper.clamp(sittingChannel.interpolate((float) t, 0D).floatValue(), 0F, 1F);
                float step = grounded && !swimming && !riding && !flying && !gliding ? Math.min(0.1F, dist) * upright : 0F;

                stride += (step - stride) * 0.4F;
            }

            return new float[]
            {
                -(prevSpeed + (speed - prevSpeed) * frac),
                prevStride + (stride - prevStride) * frac
            };
        }

        if (entity instanceof MCEntity mc && mc.getMcEntity() != null)
        {
            Entity raw = mc.getMcEntity();
            float speed = MathHelper.lerp(transition, raw.prevHorizontalSpeed, raw.horizontalSpeed);
            float stride;

            if (raw instanceof PlayerEntity player)
            {
                stride = MathHelper.lerp(transition, player.prevStrideDistance, player.strideDistance);
            }
            else
            {
                stride = raw.isOnGround() && !raw.isSwimming() && !raw.hasVehicle()
                    ? Math.min(0.1F, entity.getLimbSpeed(transition) * 0.25F)
                    : 0F;
            }

            return new float[] {-speed, stride};
        }

        if (entity != null)
        {
            boolean grounded = entity.isOnGround() && !entity.isSwimming() && !entity.isRiding() && !entity.isFallFlying();
            float phase = -entity.getLimbPos(transition) * 0.15F;
            float strength = grounded ? Math.min(0.1F, entity.getLimbSpeed(transition) * 0.25F) : 0F;

            return new float[] {phase, strength};
        }

        return new float[] {0F, 0F};
    }

    private static void applyBob(MatrixStack matrices, double phase, double strength)
    {
        if (strength == 0D)
        {
            return;
        }

        float p = (float) (phase * Math.PI);
        float g = (float) strength;

        matrices.translate(Math.sin(p) * g * 0.5F, -Math.abs(Math.cos(p) * g), 0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((float) Math.sin(p) * g * 3F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((float) Math.abs(Math.cos(p - 0.2F) * g) * 5F));
    }

    private static double value(KeyframeChannel<Double> channel, float tick, double fallback)
    {
        return channel.isEmpty() ? fallback : channel.interpolate(tick, fallback);
    }

    private static boolean flag(KeyframeChannel<Boolean> channel, float tick, boolean fallback)
    {
        return channel == null || channel.isEmpty() ? fallback : channel.interpolate(tick, fallback);
    }
}
