package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.cubic.animation.ItemUsePose.Use;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;

public class VanillaArmPoses
{
    public enum Pose
    {
        EMPTY, ITEM, BLOCK, BOW_AND_ARROW, THROW_SPEAR, CROSSBOW_CHARGE, CROSSBOW_HOLD, SPYGLASS, TOOT_HORN, BRUSH;

        public boolean isTwoHanded()
        {
            return this == BOW_AND_ARROW || this == CROSSBOW_CHARGE || this == CROSSBOW_HOLD;
        }
    }

    public static void apply(VanillaBone right, VanillaBone left, float headPitch, float headYaw, ItemStack main, ItemStack off, Use mainUse, Use offUse, boolean sneaking, boolean swinging)
    {
        Pose rightPose = poseOf(main, mainUse, swinging);
        Pose leftPose = poseOf(off, offUse, swinging);

        if (rightPose.isTwoHanded())
        {
            leftPose = off == null || off.isEmpty() ? Pose.EMPTY : Pose.ITEM;
        }

        boolean strict = mainUse != null || offUse != null || rightPose.isTwoHanded() || leftPose.isTwoHanded();

        if (mainUse != null || offUse != null)
        {
            boolean mainActive = mainUse != null;

            position(mainActive ? rightPose : leftPose, mainActive, right, left, headPitch, headYaw, sneaking, mainActive ? mainUse : offUse, strict);
        }
        else if (leftPose.isTwoHanded())
        {
            position(leftPose, false, right, left, headPitch, headYaw, sneaking, null, strict);
            position(rightPose, true, right, left, headPitch, headYaw, sneaking, null, strict);
        }
        else
        {
            position(rightPose, true, right, left, headPitch, headYaw, sneaking, null, strict);
            position(leftPose, false, right, left, headPitch, headYaw, sneaking, null, strict);
        }
    }

    private static Pose poseOf(ItemStack stack, Use use, boolean swinging)
    {
        if (stack == null || stack.isEmpty())
        {
            return Pose.EMPTY;
        }

        if (use != null)
        {
            switch (use.action())
            {
                case BLOCK: return Pose.BLOCK;
                case BOW: return Pose.BOW_AND_ARROW;
                case SPEAR: return Pose.THROW_SPEAR;
                case CROSSBOW: return Pose.CROSSBOW_CHARGE;
                case SPYGLASS: return Pose.SPYGLASS;
                case TOOT_HORN: return Pose.TOOT_HORN;
                case BRUSH: return Pose.BRUSH;
                default: break;
            }
        }
        else if (!swinging && stack.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(stack))
        {
            return Pose.CROSSBOW_HOLD;
        }

        return Pose.ITEM;
    }

    private static void position(Pose pose, boolean rightSide, VanillaBone right, VanillaBone left, float headPitch, float headYaw, boolean sneaking, Use use, boolean strict)
    {
        VanillaBone arm = rightSide ? right : left;

        switch (pose)
        {
            case EMPTY:
                if (strict)
                {
                    arm.yaw(0F);
                }

                break;
            case ITEM:
                arm.pitch(arm.pitch() * 0.5F - 0.31415927F);

                if (strict)
                {
                    arm.yaw(0F);
                }

                break;
            case BLOCK:
                arm.pitch(arm.pitch() * 0.5F - 0.9424779F + MathHelper.clamp(headPitch, -1.3962634F, 0.43633232F));
                arm.yaw((rightSide ? -30F : 30F) * 0.017453292F + MathHelper.clamp(headYaw, -0.5235988F, 0.5235988F));

                break;
            case THROW_SPEAR:
                arm.pitch(arm.pitch() * 0.5F - 3.1415927F);
                arm.yaw(0F);

                break;
            case BOW_AND_ARROW:
                right.yaw(-0.1F + headYaw - (rightSide ? 0F : 0.4F));
                left.yaw(0.1F + headYaw + (rightSide ? 0.4F : 0F));
                right.pitch(-1.5707964F + headPitch);
                left.pitch(-1.5707964F + headPitch);

                break;
            case CROSSBOW_CHARGE:
                charge(right, left, rightSide, use);

                break;
            case CROSSBOW_HOLD:
                hold(right, left, rightSide, headPitch, headYaw);

                break;
            case BRUSH:
                arm.pitch(arm.pitch() * 0.5F - 0.62831855F);
                arm.yaw(0F);

                break;
            case SPYGLASS:
                arm.pitch(MathHelper.clamp(headPitch - 1.9198622F - (sneaking ? 0.2617994F : 0F), -2.4F, 3.3F));
                arm.yaw(headYaw + (rightSide ? -0.2617994F : 0.2617994F));

                break;
            case TOOT_HORN:
                arm.pitch(MathHelper.clamp(headPitch, -1.2F, 1.2F) - 1.4835298F);
                arm.yaw(headYaw + (rightSide ? -0.5235988F : 0.5235988F));

                break;
        }
    }

    private static void hold(VanillaBone right, VanillaBone left, boolean rightSide, float headPitch, float headYaw)
    {
        VanillaBone holding = rightSide ? right : left;
        VanillaBone other = rightSide ? left : right;

        holding.yaw((rightSide ? -0.3F : 0.3F) + headYaw);
        other.yaw((rightSide ? 0.6F : -0.6F) + headYaw);
        holding.pitch(-1.5707964F + headPitch + 0.1F);
        other.pitch(-1.5F + headPitch);
    }

    private static void charge(VanillaBone right, VanillaBone left, boolean rightSide, Use use)
    {
        VanillaBone charging = rightSide ? right : left;
        VanillaBone other = rightSide ? left : right;

        charging.yaw(rightSide ? -0.8F : 0.8F);
        charging.pitch(-0.97079635F);
        other.pitch(charging.pitch());

        float pullTime = use == null ? 25F : Math.max(1, VersionCompat.getPullTime(use.stack(), null));
        float used = MathHelper.clamp(use == null ? 0F : use.elapsed(), 0F, pullTime);
        float progress = used / pullTime;

        other.yaw(MathHelper.lerp(progress, 0.4F, 0.85F) * (rightSide ? 1F : -1F));
        other.pitch(MathHelper.lerp(progress, other.pitch(), -1.5707964F));
    }
}
