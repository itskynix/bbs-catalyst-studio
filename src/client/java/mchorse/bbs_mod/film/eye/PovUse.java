package mchorse.bbs_mod.film.eye;

import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Hand;
import net.minecraft.util.UseAction;
import org.joml.Vector3f;

public final class PovUse
{
    private static final Vector3f ITEM_CENTER = new Vector3f(1.13F / 16F, 3.2F / 16F, 1.13F / 16F);
    private static final Vector3f HELD = new Vector3f(-0.02F, 0.15F, -0.02F);
    private static final float RAISE = 6F;
    private static final float LOWER = 4F;
    private static final Vector3f MOUTH = new Vector3f(0.12F, -0.42F, -0.76F);
    private static final float FOLLOW = 0.5F;

    private PovUse()
    {}

    public static boolean isRaised(UseAction action)
    {
        return action == UseAction.EAT || action == UseAction.DRINK || action == UseAction.TOOT_HORN;
    }

    public static PovGrip grip(IEntity entity, ModelFormRenderer model, ItemUsePose.Use use, boolean mainHand, boolean right)
    {
        if (model == null || use == null || !isRaised(use.action()))
        {
            return null;
        }

        Vector3f palm = model.getUsePalm(entity, use, right ? Hand.MAIN_HAND : Hand.OFF_HAND, mainHand);

        if (palm == null)
        {
            return null;
        }

        float weight = HandHold.ease(use.elapsed() / RAISE);

        if (use.action() != UseAction.TOOT_HORN)
        {
            weight *= HandHold.ease((use.window() - use.elapsed()) / LOWER);
        }

        return weight <= 0F ? null : new PovGrip(seen(palm, right), weight, right);
    }

    public static Vector3f seen(Vector3f palm, boolean right)
    {
        Vector3f place = new Vector3f(MOUTH).mul(right ? 1F : -1F, 1F, 1F).lerp(palm, FOLLOW);

        return new Vector3f(place.x, place.y, MOUTH.z);
    }

    public static PovGrip place(PovGrip grip, MatrixStack matrices)
    {
        return new PovGrip(matrices.peek().getPositionMatrix().transformPosition(new Vector3f(grip.point())), grip.weight(), grip.right());
    }

    public static void carry(PovGrip grip, MatrixStack matrices, ItemUsePose.Use use, float side, float equip)
    {
        MatrixStack item = new MatrixStack();

        PovHands.applyUse(item, use, side, equip);

        Vector3f center = item.peek().getPositionMatrix().transformPosition(new Vector3f(ITEM_CENTER).mul(side, 1F, 1F));
        Vector3f offset = new Vector3f(HELD).mul(side, 1F, 1F).add(grip.point()).sub(center).mul(grip.weight());

        matrices.translate(offset.x, offset.y, offset.z);
    }
}
