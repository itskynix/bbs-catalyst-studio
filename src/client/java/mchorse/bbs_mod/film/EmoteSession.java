package mchorse.bbs_mod.film;

import mchorse.bbs_mod.cubic.animation.EmoteShape;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteLayer;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class EmoteSession
{
    private static final int START = 1000;
    private static final double MOVING = 0.003D;
    private static final float WAIST = 12F;

    private static final EmoteState STATE = new EmoteState()
    {
        @Override
        public List<EmoteLayer> getGestures(float transition)
        {
            return gestures.isEmpty() ? List.of() : EmoteLayer.sample(gestures, clock + transition, Emote.Kind.GESTURE.blend);
        }

        @Override
        public List<EmoteLayer> getStyles(float transition)
        {
            return styles.isEmpty() ? List.of() : EmoteLayer.sample(styles, clock + transition, Emote.Kind.SITTING.blend);
        }
    };

    private static KeyframeChannel<String> gestures = channel();
    private static KeyframeChannel<String> styles = channel();
    private static ClientPlayerEntity player;
    private static int clock = START;
    private static int started;
    private static BipedEntityModel<?> leaned;

    public static void init()
    {
        STATE.live = true;
        MCEntity.emoteSource = (entity) -> entity == MinecraftClient.getInstance().player ? STATE : null;
    }

    private static KeyframeChannel<String> channel()
    {
        return new KeyframeChannel<>("live", KeyframeFactories.STRING);
    }

    public static String getGesture()
    {
        return STATE.gesture;
    }

    public static void toggle(Emote emote)
    {
        play(emote.id.equals(STATE.gesture) ? "" : emote.id);
    }

    public static void play(String id)
    {
        if (id.equals(STATE.gesture))
        {
            return;
        }

        if (STATE.getGestures(0F).isEmpty())
        {
            gestures = channel();
        }

        gestures.insert(clock, id);
        STATE.gesture = id;
        started = clock;
    }

    public static void style(String id)
    {
        if (id.equals(STATE.style))
        {
            return;
        }

        if (STATE.getStyles(0F).isEmpty())
        {
            styles = channel();
        }

        styles.insert(clock, id);
        STATE.style = id;
    }

    public static void tick(MinecraftClient mc)
    {
        if (mc.player != player || mc.player != null && mc.player.isDead())
        {
            player = mc.player;
            clock = START;
            gestures = channel();
            styles = channel();
            STATE.gesture = "";
            STATE.style = "";

            return;
        }

        if (player == null)
        {
            return;
        }

        clock += 1;

        Emote emote = Emote.get(STATE.gesture);

        if (emote == null)
        {
            return;
        }

        boolean moving = player.getVelocity().horizontalLengthSquared() > MOVING * MOVING;

        if (emote.isOver(clock - started) || emote == Emote.WALL_LEAN && (moving || !player.isOnGround() || SeatSession.isActive()))
        {
            play("");
        }
    }

    public static void poseVanilla(Entity entity, EntityModel<?> model, float transition)
    {
        if (entity != MinecraftClient.getInstance().player || !(model instanceof BipedEntityModel<?> biped))
        {
            straighten(model);

            return;
        }

        straighten(model);

        List<EmoteLayer> layers = new ArrayList<>(STATE.getStyles(transition));

        layers.removeIf((layer) -> layer.emote().kind != Emote.Kind.LYING);
        layers.addAll(STATE.getGestures(transition));

        if (layers.isEmpty())
        {
            return;
        }

        boolean using = player.isUsingItem();
        float swing = (float) Math.sqrt(Math.max(Math.sin(player.getHandSwingProgress(transition) * Math.PI), 0D));

        float bend = 0F;

        for (EmoteLayer layer : layers)
        {
            EmoteShape shape = EmoteShape.of(layer.emote(), layer.time());

            if (shape.aimed)
            {
                aim(biped.rightArm, biped.head, using ? 0F : layer.part(layers, Emote::usesRightArm) * (1F - swing));
            }
            else
            {
                poseArm(biped.rightArm, shape.right, 1F, using ? 0F : layer.part(layers, Emote::usesRightArm) * (1F - swing));
            }

            poseArm(biped.leftArm, shape.left, -1F, using ? 0F : layer.part(layers, Emote::usesLeftArm));

            biped.head.pitch += MathUtils.toRad(shape.nod) * layer.fading();
            biped.head.roll += MathUtils.toRad(shape.tilt) * layer.fading();
            biped.head.yaw -= MathUtils.toRad(shape.turn) * layer.fading();
            bend -= layer.emote().group == Emote.Group.POSE || layer.emote().group == Emote.Group.SCENE ? 0F : MathUtils.toRad(shape.bend) * layer.fading();
        }

        if (layers.stream().anyMatch((layer) -> layer.emote() == Emote.STARFISH))
        {
            float spread = MathUtils.toRad(26F) * layers.stream().filter((layer) -> layer.emote() == Emote.STARFISH).findFirst().get().weight();

            biped.rightLeg.roll += spread;
            biped.leftLeg.roll -= spread;
        }

        if (bend != 0F && !player.hasVehicle() && !SeatSession.isActive())
        {
            lean(biped, bend);
        }

        biped.hat.copyTransform(biped.head);

        if (biped instanceof PlayerEntityModel<?> skin)
        {
            skin.jacket.copyTransform(skin.body);
            skin.rightSleeve.copyTransform(skin.rightArm);
            skin.leftSleeve.copyTransform(skin.leftArm);
            skin.rightPants.copyTransform(skin.rightLeg);
            skin.leftPants.copyTransform(skin.leftLeg);
        }
    }

    private static void lean(BipedEntityModel<?> biped, float angle)
    {
        float rise = WAIST - WAIST * MathHelper.cos(angle);
        float ahead = -WAIST * MathHelper.sin(angle);

        for (ModelPart part : List.of(biped.body, biped.head, biped.rightArm, biped.leftArm))
        {
            part.pivotY += rise;
            part.pivotZ += ahead;
        }

        biped.body.pitch += angle;
        biped.head.pitch += angle;
        biped.rightArm.pitch += angle;
        biped.leftArm.pitch += angle;
        leaned = biped;
    }

    private static void straighten(EntityModel<?> model)
    {
        if (model != leaned || leaned == null)
        {
            return;
        }

        leaned.body.pivotZ = 0F;
        leaned.head.pivotZ = 0F;
        leaned = null;
    }

    private static void aim(ModelPart arm, ModelPart head, float weight)
    {
        arm.pitch = MathHelper.lerp(weight, arm.pitch, head.pitch - MathUtils.PI * 0.5F);
        arm.yaw = MathHelper.lerp(weight, arm.yaw, head.yaw);
        arm.roll = MathHelper.lerp(weight, arm.roll, 0F);
    }

    private static void poseArm(ModelPart arm, EmoteShape.Arm place, float side, float weight)
    {
        if (place == null || weight * place.weight() <= 0F)
        {
            return;
        }

        float amount = weight * place.weight();
        Vector3f direction = new Vector3f(-side * (place.out() - EmoteShape.SHOULDER_SIDE), EmoteShape.SHOULDER_HEIGHT - place.up(), -place.front()).normalize();

        arm.pitch = MathHelper.lerp(amount, arm.pitch, (float) Math.asin(MathUtils.clamp(direction.z, -1F, 1F)));
        arm.yaw = MathHelper.lerp(amount, arm.yaw, 0F);
        arm.roll = MathHelper.lerp(amount, arm.roll, (float) Math.atan2(-direction.x, direction.y));
    }
}
