package mchorse.bbs_mod.film;

import com.google.gson.JsonParser;
import mchorse.bbs_mod.cubic.IModelInstance;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.animation.Animator;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.Animations;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.geo.GeoAnimationParser;
import mchorse.bbs_mod.cubic.geo.GeoModelParser;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.math.molang.MolangParser;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.item.ItemStack;
import net.minecraft.util.UseAction;

import java.lang.reflect.Proxy;
import java.util.Map;

public class ItemUseTest
{
    private static final String MODEL = "{\"minecraft:geometry\":[{\"description\":{\"texture_width\":64,\"texture_height\":64},\"bones\":["
        + "{\"name\":\"RightArm\",\"pivot\":[-5,22,0]},{\"name\":\"LeftArm\",\"pivot\":[5,22,0]}]}]}";

    private static ItemUsePose.Use main;
    private static ItemUsePose.Use off;

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }

    private static Animation clip(MolangParser parser, String id, String bone, float angle, float length) throws Exception
    {
        return GeoAnimationParser.parse(parser, id, JsonParser.parseString("{\"animation_length\":" + length + ",\"bones\":{\"" + bone + "\":{\"rotation\":[" + angle + ",0,0]}}}").getAsJsonObject());
    }

    private static float arm(Animator animator, IModelInstance instance, Model model, StubEntity entity, String bone, float transition)
    {
        model.resetPose();
        animator.applyActions(entity, instance, transition);

        return Math.abs(model.getGroup(bone).current.rotate.x);
    }

    public static void main(String[] args) throws Exception
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();

        MolangParser parser = new MolangParser();
        Model model = GeoModelParser.parse(JsonParser.parseString(MODEL).getAsJsonObject(), parser);
        Animations animations = new Animations(parser);

        animations.add(clip(parser, "idle", "Nothing", 0F, 1F));
        animations.add(clip(parser, "consume", "RightArm", -80F, 1.6F));
        animations.add(clip(parser, "consume_left", "LeftArm", -80F, 1.6F));
        animations.add(clip(parser, "block", "RightArm", -40F, 1.6F));
        animations.add(clip(parser, "hurt", "LeftArm", -30F, 0.4F));

        IModelInstance instance = (IModelInstance) Proxy.newProxyInstance(ItemUseTest.class.getClassLoader(), new Class[] {IModelInstance.class}, (proxy, method, values) -> switch (method.getName())
        {
            case "getModel" -> model;
            case "getAnimations" -> animations;
            case "getProceduralBones" -> Map.of();
            default -> null;
        });
        StubEntity entity = new StubEntity(null);
        Animator animator = new Animator();

        animator.setup(instance, new ActionsConfig(), false);
        ItemUsePose.setSource((target, mainHand) -> mainHand ? main : off);

        check(animator.getUse(UseAction.DRINK, true) != null && animator.getUse(UseAction.DRINK, false) != null, "drinking uses the consume clip");
        check(animator.getUse(UseAction.SPEAR, true) == null, "missing clips stay missing");
        check(arm(animator, instance, model, entity, "RightArm", 0F) == 0F, "nothing happens without a use");

        float last = 0F;
        float highest = 0F;

        for (int tick = 0; tick < 60; tick++)
        {
            entity.setAge(tick);

            for (float part = 0F; part < 1F; part += 0.1F)
            {
                float elapsed = tick + part - 10F;

                main = elapsed >= 0F && elapsed < 32F ? new ItemUsePose.Use(UseAction.EAT, elapsed, ItemStack.EMPTY, 32F) : null;

                float now = arm(animator, instance, model, entity, "RightArm", part);

                check(Math.abs(now - last) < 4F, "arm jumps at " + (tick + part) + " from " + last + " to " + now);
                highest = Math.max(highest, now);
                last = now;
            }

            animator.update(entity);
        }

        check(highest > 79F && last == 0F, "eating raises the arm and lets it go " + highest + " " + last);

        entity.setAge(200);
        main = new ItemUsePose.Use(UseAction.EAT, 20F, ItemStack.EMPTY, 32F);
        check(arm(animator, instance, model, entity, "RightArm", 0F) > 79F, "seeking into a bite shows it at once");

        main = new ItemUsePose.Use(UseAction.EAT, 1F, ItemStack.EMPTY, 32F);
        animator = new Animator();
        animator.setup(instance, new ActionsConfig(), false);
        check(arm(animator, instance, model, entity, "RightArm", 0F) < 20F, "a bite starts softly");
        main = new ItemUsePose.Use(UseAction.EAT, 25F, ItemStack.EMPTY, 32F);
        check(arm(animator, instance, model, entity, "RightArm", 0F) > 79F, "scrubbing while paused follows the bite");

        main = null;
        off = new ItemUsePose.Use(UseAction.DRINK, 16F, ItemStack.EMPTY, 32F);
        entity.setAge(400);
        check(arm(animator, instance, model, entity, "LeftArm", 0F) > 79F && arm(animator, instance, model, entity, "RightArm", 0F) == 0F, "the other hand uses its own clip");

        off = null;
        entity.setAge(500);
        entity.setHurtTimer(10);

        for (int i = 0; i < 6; i++)
        {
            animator.update(entity);
        }

        check(arm(animator, instance, model, entity, "LeftArm", 0F) > 29F, "being hurt plays its clip");

        for (int i = 0; i < 20; i++)
        {
            entity.setHurtTimer(Math.max(0, 9 - i));
            animator.update(entity);
        }

        check(arm(animator, instance, model, entity, "LeftArm", 0F) == 0F, "the hurt clip ends");
        System.out.println("ItemUseTest passed");
    }
}
