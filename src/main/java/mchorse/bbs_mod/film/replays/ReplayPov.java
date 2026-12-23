package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueForm;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class ReplayPov extends ValueGroup
{
    public final Page hotbar = new Page("hotbar");
    public final Page hands = new Page("hands");
    public final Page vision = new Page("vision");

    public final Clips actions = new Clips("actions", BBSMod.getFactoryPovActionClips());

    public final ValueForm handForm = new ValueForm("hand_form");
    public final PovRig rig = new PovRig("rig");
    public final PovBodyParts bodyParts = new PovBodyParts("body_parts");
    public final ValueBoolean hardcoreLook = new ValueBoolean("hardcore_look", false);
    public final ValueBoolean cameraShake = new ValueBoolean("camera_shake", true);

    public final ValueInt guiHeight = new ValueInt("gui_height", 0);

    public final KeyframeChannel<Boolean> hudVisible = this.hotbar.add("hud_visible", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Boolean> statusBars = this.hotbar.add("status_bars", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Boolean> crosshair = this.hotbar.add("crosshair", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Integer> gameMode = this.hotbar.add("game_mode", KeyframeFactories.INTEGER);
    public final KeyframeChannel<Integer> guiScale = this.hotbar.add("gui_scale", KeyframeFactories.INTEGER);

    public final KeyframeChannel<mchorse.bbs_mod.film.pov.PovSlotSet> inventorySlots = this.hotbar.add("inventory_slots", KeyframeFactories.POV_SLOTS);

    public final KeyframeChannel<Boolean> cursorVisible = this.hotbar.add("cursor_visible", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Double> cursorX = this.hotbar.add("cursor_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> cursorY = this.hotbar.add("cursor_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<ItemStack> cursorItem = this.hotbar.add("cursor_item", KeyframeFactories.ITEM_STACK);

    public final KeyframeChannel<Double> health = this.hotbar.add("health", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> maxHealth = this.hotbar.add("max_health", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> absorption = this.hotbar.add("absorption", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Boolean> hardcore = this.hotbar.add("hardcore", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Double> armor = this.hotbar.add("armor", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> hunger = this.hotbar.add("hunger", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> saturation = this.hotbar.add("saturation", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> air = this.hotbar.add("air", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> mountHealth = this.hotbar.add("mount_health", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> experience = this.hotbar.add("experience", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Integer> experienceLevel = this.hotbar.add("experience_level", KeyframeFactories.INTEGER);

    public final KeyframeChannel<Boolean> jumpBar = this.hotbar.add("jump_bar", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Double> jumpStrength = this.hotbar.add("jump_strength", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Boolean> jumpCooldown = this.hotbar.add("jump_cooldown", KeyframeFactories.BOOLEAN);

    public final KeyframeChannel<Double> attackCharge = this.hotbar.add("attack_charge", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Boolean> attackReady = this.hotbar.add("attack_ready", KeyframeFactories.BOOLEAN);

    public final List<KeyframeChannel<Double>> cooldowns = new ArrayList<>();

    public final KeyframeChannel<Boolean> rightHandVisible = this.hands.add("right_hand_visible", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Boolean> leftHandVisible = this.hands.add("left_hand_visible", KeyframeFactories.BOOLEAN);

    public final KeyframeChannel<Double> rightSwing = this.hands.add("right_swing", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> leftSwing = this.hands.add("left_swing", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> mainEquip = this.hands.add("main_equip", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> offhandEquip = this.hands.add("offhand_equip", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Boolean> riptide = this.hands.add("riptide", KeyframeFactories.BOOLEAN);

    public final KeyframeChannel<Double> bobPhase = this.hands.add("bob_phase", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> bobStrength = this.hands.add("bob_strength", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> renderPitch = this.hands.add("render_pitch", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> renderYaw = this.hands.add("render_yaw", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> eyePitch = this.vision.add("eye_pitch", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> eyeYaw = this.vision.add("eye_yaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> eyeRoll = this.vision.add("eye_roll", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> eyeOffsetX = this.vision.add("eye_offset_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> eyeOffsetY = this.vision.add("eye_offset_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> eyeOffsetZ = this.vision.add("eye_offset_z", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> fov = this.vision.add("fov", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> fovMultiplier = this.vision.add("fov_multiplier", KeyframeFactories.DOUBLE);

    public ReplayPov(String id)
    {
        super(id);

        for (int i = 0; i < ReplayKeyframes.HOTBAR_SIZE; i++)
        {
            this.cooldowns.add(this.hotbar.add("cooldown_" + i, KeyframeFactories.DOUBLE));
        }

        this.cooldowns.add(this.hotbar.add("cooldown_offhand", KeyframeFactories.DOUBLE));

        this.add(this.hotbar);
        this.add(this.hands);
        this.add(this.vision);
        this.add(this.actions);
        this.add(this.handForm);
        this.add(this.rig);
        this.add(this.bodyParts);
        this.add(this.hardcoreLook);
        this.add(this.cameraShake);
        this.add(this.guiHeight);
    }

    public static boolean supports(Replay replay)
    {
        if (replay == null || !(replay.form.get() instanceof ModelForm form))
        {
            return false;
        }

        String model = form.model.get();

        if (model.startsWith("player/") || model.startsWith("emoticons/"))
        {
            return true;
        }

        return modelSupport != null && modelSupport.test(model);
    }

    public static java.util.function.Predicate<String> modelSupport;

    public List<KeyframeChannel<?>> getChannels()
    {
        List<KeyframeChannel<?>> channels = new ArrayList<>();

        channels.addAll(this.hotbar.getChannels());
        channels.addAll(this.hands.getChannels());
        channels.addAll(this.vision.getChannels());

        for (String bone : PovRig.BONES)
        {
            channels.add(this.rig.getBone(bone).animation);
        }

        return channels;
    }

    public void shift(float tick)
    {
        for (KeyframeChannel<?> channel : this.getChannels())
        {
            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                keyframe.setTick(keyframe.getTick() + tick);
            }
        }

        this.actions.shift(tick);
    }

    public static class Page extends ValueGroup
    {
        public Page(String id)
        {
            super(id);
        }

        private <T> KeyframeChannel<T> add(String id, IKeyframeFactory<T> factory)
        {
            KeyframeChannel<T> channel = new KeyframeChannel<>(id, factory);

            this.add(channel);

            return channel;
        }

        public List<KeyframeChannel<?>> getChannels()
        {
            List<KeyframeChannel<?>> channels = new ArrayList<>();

            for (BaseValue value : this.getAll())
            {
                if (value instanceof KeyframeChannel<?> channel)
                {
                    channels.add(channel);
                }
            }

            return channels;
        }
    }
}
