package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.climb.ClimbFrame;
import mchorse.bbs_mod.climb.ClimbPlan;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.RestChannel;
import mchorse.bbs_mod.forms.entities.RestPose;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import org.joml.Vector2d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class ReplayKeyframes extends ValueGroup
{
    public static final String GROUP_POSITION = "position";
    public static final String GROUP_ROTATION = "rotation";
    public static final String GROUP_LEFT_STICK = "lstick";
    public static final String GROUP_RIGHT_STICK = "rstick";
    public static final String GROUP_TRIGGERS = "triggers";
    public static final String GROUP_EXTRA1 = "extra1";
    public static final String GROUP_EXTRA2 = "extra2";

    public static final double GRAVITY_PROBE = 0.0784D;

    public static final int HOTBAR_SIZE = 9;

    public static String hotbarChannelId(int slot)
    {
        return "item_slot_" + slot;
    }

    public static boolean isRest(String id)
    {
        for (RestChannel rest : RestChannel.values())
        {
            if (rest.id.equals(id))
            {
                return true;
            }
        }

        return false;
    }

    public static final String WETNESS = "wetness";

    public static final List<String> CURATED_CHANNELS = buildCuratedChannels();

    private static List<String> buildCuratedChannels()
    {
        List<String> channels = new ArrayList<>(Arrays.asList("x", "y", "z", "pitch", "yaw", "headYaw", "bodyYaw", "look_at_weight", "look_at_x", "look_at_y", "look_at_z"));

        for (EntityState state : EntityState.values())
        {
            channels.add(state.id);
        }

        for (RestChannel rest : RestChannel.values())
        {
            channels.add(rest.id);
        }

        channels.add(HandHold.ID);
        channels.add(WETNESS);
        channels.add(EmoteState.STYLE);
        channels.add(EmoteState.GESTURE);
        channels.add(Climb.ID);
        channels.add(Climb.PROGRESS);
        channels.add(Climb.TIRED);

        channels.addAll(Arrays.asList("item_slot_0", "item_slot_1", "item_slot_2", "item_slot_3", "item_slot_4", "item_slot_5", "item_slot_6", "item_slot_7", "item_slot_8", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "selected_slot", "stick_lx", "stick_ly", "stick_rx", "stick_ry", "trigger_l", "trigger_r", "extra1_x", "extra1_y", "extra2_x", "extra2_y", "damage", "vX", "vY", "vZ"));

        return channels;
    }

    public final KeyframeChannel<String> holding = new KeyframeChannel<>(HandHold.ID, KeyframeFactories.STRING);
    public final KeyframeChannel<Double> wetness = new KeyframeChannel<>(WETNESS, KeyframeFactories.DOUBLE);
    public final KeyframeChannel<String> restStyle = new KeyframeChannel<>(EmoteState.STYLE, KeyframeFactories.STRING);
    public final KeyframeChannel<String> gesture = new KeyframeChannel<>(EmoteState.GESTURE, KeyframeFactories.STRING);
    public final KeyframeChannel<String> climb = new KeyframeChannel<>(Climb.ID, KeyframeFactories.STRING);
    public final KeyframeChannel<Double> climbProgress = new KeyframeChannel<>(Climb.PROGRESS, KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> climbTired = new KeyframeChannel<>(Climb.TIRED, KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> x = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> y = new KeyframeChannel<>("y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> z = new KeyframeChannel<>("z", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> vX = new KeyframeChannel<>("vX", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> vY = new KeyframeChannel<>("vY", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> vZ = new KeyframeChannel<>("vZ", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> yaw = new KeyframeChannel<>("yaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> pitch = new KeyframeChannel<>("pitch", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> headYaw = new KeyframeChannel<>("headYaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> bodyYaw = new KeyframeChannel<>("bodyYaw", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> lookAtWeight = new KeyframeChannel<>("look_at_weight", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> lookAtX = new KeyframeChannel<>("look_at_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> lookAtY = new KeyframeChannel<>("look_at_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> lookAtZ = new KeyframeChannel<>("look_at_z", KeyframeFactories.DOUBLE);

    public final Map<EntityState, KeyframeChannel<Double>> states = new EnumMap<>(EntityState.class);

    public final Map<RestChannel, KeyframeChannel<Double>> rests = new EnumMap<>(RestChannel.class);

    public final KeyframeChannel<Double> sneaking = this.state(EntityState.SNEAKING);
    public final KeyframeChannel<Double> sprinting = this.state(EntityState.SPRINTING);
    public final KeyframeChannel<Double> grounded = this.state(EntityState.GROUNDED);
    public final KeyframeChannel<Double> fall = new KeyframeChannel<>("fall", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> damage = new KeyframeChannel<>("damage", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> leaning = new KeyframeChannel<>("leaning", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> roll = new KeyframeChannel<>("roll", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> stickLeftX = new KeyframeChannel<>("stick_lx", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickLeftY = new KeyframeChannel<>("stick_ly", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickRightX = new KeyframeChannel<>("stick_rx", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickRightY = new KeyframeChannel<>("stick_ry", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> triggerLeft = new KeyframeChannel<>("trigger_l", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> triggerRight = new KeyframeChannel<>("trigger_r", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> extra1X = new KeyframeChannel<>("extra1_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra1Y = new KeyframeChannel<>("extra1_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra2X = new KeyframeChannel<>("extra2_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra2Y = new KeyframeChannel<>("extra2_y", KeyframeFactories.DOUBLE);

    public final List<KeyframeChannel<ItemStack>> hotbar = new ArrayList<>();

    public final KeyframeChannel<ItemStack> offHand = new KeyframeChannel<>("item_off_hand", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorHead = new KeyframeChannel<>("item_head", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorChest = new KeyframeChannel<>("item_chest", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorLegs = new KeyframeChannel<>("item_legs", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorFeet = new KeyframeChannel<>("item_feet", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<Integer> selectedSlot = new KeyframeChannel<>("selected_slot", KeyframeFactories.INTEGER);

    public final Map<Integer, RecordFrame> mtrFrames = new TreeMap<>();

    public ReplayKeyframes(String id)
    {
        super(id);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.vX);
        this.add(this.vY);
        this.add(this.vZ);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.headYaw);
        this.add(this.bodyYaw);
        this.add(this.lookAtWeight);
        this.add(this.lookAtX);
        this.add(this.lookAtY);
        this.add(this.lookAtZ);

        for (EntityState state : EntityState.values())
        {
            this.add(this.state(state));
        }

        for (RestChannel rest : RestChannel.values())
        {
            this.add(this.rest(rest));
        }

        this.add(this.holding);
        this.add(this.wetness);
        this.add(this.restStyle);
        this.add(this.gesture);
        this.add(this.climb);
        this.add(this.climbProgress);
        this.add(this.climbTired);

        this.add(this.fall);
        this.add(this.damage);
        this.add(this.leaning);
        this.add(this.roll);
        this.add(this.stickLeftX);
        this.add(this.stickLeftY);
        this.add(this.stickRightX);
        this.add(this.stickRightY);
        this.add(this.triggerLeft);
        this.add(this.triggerRight);
        this.add(this.extra1X);
        this.add(this.extra1Y);
        this.add(this.extra2X);
        this.add(this.extra2Y);

        for (int i = 0; i < HOTBAR_SIZE; i++)
        {
            KeyframeChannel<ItemStack> slot = new KeyframeChannel<>(hotbarChannelId(i), KeyframeFactories.ITEM_STACK);

            this.hotbar.add(slot);
            this.add(slot);
        }

        this.add(this.offHand);
        this.add(this.armorHead);
        this.add(this.armorChest);
        this.add(this.armorLegs);
        this.add(this.armorFeet);
        this.add(this.selectedSlot);
    }

    public KeyframeChannel<Double> state(EntityState state)
    {
        return this.states.computeIfAbsent(state, (s) -> new KeyframeChannel<>(s.id, KeyframeFactories.DOUBLE));
    }

    public KeyframeChannel<Double> rest(RestChannel rest)
    {
        return this.rests.computeIfAbsent(rest, (r) -> new KeyframeChannel<>(r.id, KeyframeFactories.DOUBLE));
    }

    public List<KeyframeChannel<?>> getChannels()
    {
        ArrayList<KeyframeChannel<?>> channels = new ArrayList<>();

        for (BaseValue baseValue : this.getAll())
        {
            if (baseValue instanceof KeyframeChannel<?> channel)
            {
                channels.add(channel);
            }
        }

        return channels;
    }

    public static final EquipmentSlot[] DRESS_SLOTS = {EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public KeyframeChannel<ItemStack> getEquipmentChannel(EquipmentSlot slot)
    {
        switch (slot)
        {
            case OFFHAND: return this.offHand;
            case HEAD: return this.armorHead;
            case CHEST: return this.armorChest;
            case LEGS: return this.armorLegs;
            case FEET: return this.armorFeet;
        }

        return null;
    }

    public void applyEquipment(float tick, IEntity entity)
    {
        for (int i = 0; i < HOTBAR_SIZE; i++)
        {
            KeyframeChannel<ItemStack> slot = this.hotbar.get(i);

            if (!slot.isEmpty())
            {
                entity.setHotbarStack(i, slot.interpolate(tick, ItemStack.EMPTY));
            }
        }

        if (!entity.isMainHandInHotbar())
        {
            entity.setEquipmentStack(EquipmentSlot.MAINHAND, this.getMainHandStack(tick));
        }

        for (EquipmentSlot slot : DRESS_SLOTS)
        {
            KeyframeChannel<ItemStack> channel = this.getEquipmentChannel(slot);

            if (!channel.isEmpty())
            {
                entity.setEquipmentStack(slot, channel.interpolate(tick, ItemStack.EMPTY));
            }
        }
    }

    public boolean drivesHotbarSlot(int slot)
    {
        return !this.hotbar.get(slot).isEmpty();
    }

    public ListType packEquipment(float tick)
    {
        ListType list = new ListType();

        for (int i = 0; i < HOTBAR_SIZE; i++)
        {
            list.add(KeyframeFactories.ITEM_STACK.toData(this.hotbar.get(i).interpolate(tick, ItemStack.EMPTY)));
        }

        for (EquipmentSlot slot : DRESS_SLOTS)
        {
            list.add(KeyframeFactories.ITEM_STACK.toData(this.getEquipmentChannel(slot).interpolate(tick, ItemStack.EMPTY)));
        }

        return list;
    }

    public static void applyPackedEquipment(IEntity entity, ListType list)
    {
        for (int i = 0; i < HOTBAR_SIZE && i < list.size(); i++)
        {
            entity.setHotbarStack(i, KeyframeFactories.ITEM_STACK.fromData(list.get(i)));
        }

        for (int i = 0; i < DRESS_SLOTS.length; i++)
        {
            int index = HOTBAR_SIZE + i;

            if (index < list.size())
            {
                entity.setEquipmentStack(DRESS_SLOTS[i], KeyframeFactories.ITEM_STACK.fromData(list.get(index)));
            }
        }
    }

    public int getSelectedSlot(float tick)
    {
        return MathUtils.clamp(this.selectedSlot.interpolate(tick), 0, HOTBAR_SIZE - 1);
    }

    public ItemStack getMainHandStack(float tick)
    {
        return this.hotbar.get(this.getSelectedSlot(tick)).interpolate(tick, ItemStack.EMPTY);
    }

    public void compressItemChannels()
    {
        for (KeyframeChannel<ItemStack> slot : this.hotbar)
        {
            slot.dropRepeats();
        }

        for (EquipmentSlot slot : DRESS_SLOTS)
        {
            this.getEquipmentChannel(slot).dropRepeats();
        }

        for (KeyframeChannel<Double> channel : this.rests.values())
        {
            channel.dropFlats();
        }

        this.holding.dropRepeats();
        this.restStyle.dropRepeats();
        this.gesture.dropRepeats();
        this.climb.dropRepeats();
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

        if (!this.mtrFrames.isEmpty())
        {
            int offset = Math.round(tick);
            Map<Integer, RecordFrame> shifted = new TreeMap<>();

            for (Map.Entry<Integer, RecordFrame> entry : this.mtrFrames.entrySet())
            {
                shifted.put(entry.getKey() + offset, entry.getValue());
            }

            this.mtrFrames.clear();
            this.mtrFrames.putAll(shifted);
        }
    }

    public void copyOver(ReplayKeyframes keyframes, int tick)
    {
        for (KeyframeChannel<?> channel : this.getChannels())
        {
            BaseValue keyframe = keyframes.get(channel.getId());

            if (keyframe instanceof KeyframeChannel<?> keyframeChannel)
            {
                channel.copyOver(keyframeChannel, tick);
            }
        }

        this.endRest(keyframes, tick);

        if (!keyframes.mtrFrames.isEmpty())
        {
            for (Map.Entry<Integer, RecordFrame> entry : keyframes.mtrFrames.entrySet())
            {
                RecordFrame frame = entry.getValue();

                if (frame != null && frame.isMtrRiding)
                {
                    this.mtrFrames.put(entry.getKey() + tick, frame.copy());
                }
            }
        }
    }

    private void endRest(ReplayKeyframes keyframes, int tick)
    {
        if (keyframes.x.isEmpty())
        {
            return;
        }

        for (RestChannel rest : RestChannel.values())
        {
            if (!keyframes.rest(rest).isEmpty() || this.rest(rest).isEmpty())
            {
                continue;
            }

            KeyframeChannel<Double> none = new KeyframeChannel<>(rest.id, KeyframeFactories.DOUBLE);

            none.insert(keyframes.x.getKeyframes().get(0).getTick(), 0D);
            this.rest(rest).copyOver(none, tick);
        }

        this.endText(keyframes, keyframes.holding, this.holding, tick);
        this.endText(keyframes, keyframes.restStyle, this.restStyle, tick);
        this.endText(keyframes, keyframes.gesture, this.gesture, tick);
        this.endText(keyframes, keyframes.climb, this.climb, tick);
    }

    private void endText(ReplayKeyframes keyframes, KeyframeChannel<String> recorded, KeyframeChannel<String> channel, int tick)
    {
        if (!recorded.isEmpty() || channel.isEmpty())
        {
            return;
        }

        KeyframeChannel<String> none = new KeyframeChannel<>(channel.getId(), KeyframeFactories.STRING);

        none.insert(keyframes.x.getKeyframes().get(0).getTick(), "");
        channel.copyOver(none, tick);
    }

    private void recordRest(int tick, RestPose pose)
    {
        for (RestChannel rest : RestChannel.values())
        {
            KeyframeChannel<Double> channel = this.rest(rest);
            double value = pose == null ? 0D : pose.get(rest);

            if (channel.isEmpty())
            {
                if (value == 0D)
                {
                    continue;
                }

                if (this.x.getKeyframes().size() > 1)
                {
                    channel.insert(tick - 1, 0D);
                }
            }

            channel.insert(tick, value);
        }
    }

    private void recordText(KeyframeChannel<String> channel, int tick, String id)
    {
        if (!channel.isEmpty() || !id.isEmpty())
        {
            channel.insert(tick, id);
        }
    }

    private void applyClimb(float tick, float step, IEntity entity, boolean position, boolean rotation)
    {
        ClimbPlan plan = this.climb.isEmpty() ? null : ClimbPlan.parse(this.climb.interpolate(tick, ""));

        if (plan == null)
        {
            return;
        }

        ClimbFrame frame = plan.frame(Climb.progress(this.climb, this.climbProgress, tick));
        ClimbFrame before = plan.equals(ClimbPlan.parse(this.climb.interpolate(tick - step, ""))) ? plan.frame(Climb.progress(this.climb, this.climbProgress, tick - step)) : frame;

        if (position)
        {
            Vector3d place = frame.position();
            Vector3d from = before.position();

            entity.setVelocity(0F, 0F, 0F);
            entity.setPosition(place.x, place.y, place.z);
            entity.setPrevX(from.x);
            entity.setPrevY(from.y);
            entity.setPrevZ(from.z);
        }

        if (rotation)
        {
            entity.setBodyYaw(frame.yaw());
            entity.setPrevBodyYaw(before.yaw());
        }
    }

    private void applyRest(float tick, float step, RestPose pose)
    {
        if (pose == null || pose.live)
        {
            return;
        }

        for (RestChannel rest : RestChannel.values())
        {
            KeyframeChannel<Double> channel = this.rest(rest);

            if (channel.isEmpty())
            {
                pose.set(rest, 0F);
                pose.setPrevious(rest, 0F);

                continue;
            }

            Vector2d value = this.getPrev(channel.findSegment(tick), channel.interpolate(tick - step), tick);

            pose.set(rest, (float) value.x);
            pose.setPrevious(rest, (float) value.y);
        }
    }

    public void recordMtrFrame(int tick, RecordFrame frame)
    {
        if (frame != null && frame.isMtrRiding)
        {
            this.mtrFrames.put(tick, frame.copy());
        }
        else
        {
            this.mtrFrames.remove(tick);
        }
    }

    public RecordFrame getMtrFrame(int tick)
    {
        return this.mtrFrames.get(tick);
    }

    public RecordFrame getInterpolatedMtrFrame(float tick)
    {
        if (this.mtrFrames.isEmpty())
        {
            return null;
        }

        int tick0 = (int) Math.floor(tick);
        float partial = tick - tick0;
        RecordFrame frame0 = this.mtrFrames.get(tick0);

        if (frame0 == null || !frame0.isMtrRiding || partial <= 0F)
        {
            return frame0;
        }

        RecordFrame frame1 = this.mtrFrames.get(tick0 + 1);

        if (frame1 == null || !frame1.isMtrRiding || frame1.mtrVehicleId != frame0.mtrVehicleId || frame1.mtrCarNumber != frame0.mtrCarNumber)
        {
            return frame0;
        }

        RecordFrame interpolated = new RecordFrame();

        interpolated.isMtrRiding = true;
        interpolated.mtrVehicleId = frame0.mtrVehicleId;
        interpolated.mtrCarNumber = frame0.mtrCarNumber;
        interpolated.mtrLocalX = Lerps.lerp(frame0.mtrLocalX, frame1.mtrLocalX, partial);
        interpolated.mtrLocalY = Lerps.lerp(frame0.mtrLocalY, frame1.mtrLocalY, partial);
        interpolated.mtrLocalZ = Lerps.lerp(frame0.mtrLocalZ, frame1.mtrLocalZ, partial);
        interpolated.mtrLocalYaw = (float) Lerps.lerpYaw(frame0.mtrLocalYaw, frame1.mtrLocalYaw, partial);
        interpolated.mtrLocalPitch = Lerps.lerp(frame0.mtrLocalPitch, frame1.mtrLocalPitch, partial);

        if (!Double.isNaN(frame0.mtrRailProgress) && !Double.isNaN(frame1.mtrRailProgress))
        {
            interpolated.mtrRailProgress = Lerps.lerp(frame0.mtrRailProgress, frame1.mtrRailProgress, partial);
            interpolated.mtrSpeed = Lerps.lerp(frame0.mtrSpeed, frame1.mtrSpeed, partial);
        }
        else if (!Double.isNaN(frame0.mtrRailProgress))
        {
            interpolated.mtrRailProgress = frame0.mtrRailProgress + frame0.mtrSpeed * partial;
            interpolated.mtrSpeed = frame0.mtrSpeed;
        }

        return interpolated;
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        super.copy(group);

        if (group instanceof ReplayKeyframes other)
        {
            this.mtrFrames.clear();

            for (Map.Entry<Integer, RecordFrame> entry : other.mtrFrames.entrySet())
            {
                RecordFrame frame = entry.getValue();

                if (frame != null && frame.isMtrRiding)
                {
                    this.mtrFrames.put(entry.getKey(), frame.copy());
                }
            }
        }
    }

    @Override
    public BaseType toData()
    {
        BaseType base = super.toData();

        if (base instanceof MapType data && !this.mtrFrames.isEmpty())
        {
            MapType mtrMap = new MapType();

            for (Map.Entry<Integer, RecordFrame> entry : this.mtrFrames.entrySet())
            {
                RecordFrame frame = entry.getValue();

                if (frame != null && frame.isMtrRiding)
                {
                    mtrMap.put(String.valueOf(entry.getKey()), frame.toMapData());
                }
            }

            if (!mtrMap.isEmpty())
            {
                data.put(RecordFrame.NBT_MTR_RIDE, mtrMap);
            }
        }

        return base;
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        this.mtrFrames.clear();

        if (data instanceof MapType map && map.has(RecordFrame.NBT_MTR_RIDE))
        {
            MapType mtrMap = map.getMap(RecordFrame.NBT_MTR_RIDE);

            if (mtrMap != null)
            {
                for (String key : mtrMap.keys())
                {
                    try
                    {
                        int frameTick = Integer.parseInt(key);
                        MapType frameData = mtrMap.getMap(key);
                        RecordFrame frame = new RecordFrame();

                        frame.fromMapData(frameData);

                        if (frame.isMtrRiding)
                        {
                            this.mtrFrames.put(frameTick, frame);
                        }
                    }
                    catch (NumberFormatException ignored)
                    {}
                }
            }
        }
    }

    public void toNbt(NbtCompound root)
    {
        if (root == null || this.mtrFrames.isEmpty())
        {
            return;
        }

        NbtCompound framesTag = new NbtCompound();

        for (Map.Entry<Integer, RecordFrame> entry : this.mtrFrames.entrySet())
        {
            RecordFrame frame = entry.getValue();

            if (frame != null && frame.isMtrRiding)
            {
                framesTag.put(String.valueOf(entry.getKey()), frame.toNbt());
            }
        }

        if (!framesTag.isEmpty())
        {
            root.put(RecordFrame.NBT_MTR_RIDE, framesTag);
        }
    }

    public void fromNbt(NbtCompound root)
    {
        this.mtrFrames.clear();

        if (root == null || !root.contains(RecordFrame.NBT_MTR_RIDE, NbtElement.COMPOUND_TYPE))
        {
            return;
        }

        NbtCompound framesTag = root.getCompound(RecordFrame.NBT_MTR_RIDE);

        for (String key : framesTag.getKeys())
        {
            try
            {
                int frameTick = Integer.parseInt(key);
                NbtCompound frameCompound = framesTag.getCompound(key);
                RecordFrame frame = new RecordFrame();

                frame.fromNbt(frameCompound);

                if (frame.isMtrRiding)
                {
                    this.mtrFrames.put(frameTick, frame);
                }
            }
            catch (NumberFormatException ignored)
            {}
        }
    }

    public void record(int tick, IEntity entity, List<String> groups)
    {
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || groups.contains(GROUP_POSITION);
        boolean rotation = empty || groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || groups.contains(GROUP_EXTRA2);

        if (position)
        {
            this.x.insert(tick, entity.getX());
            this.y.insert(tick, entity.getY());
            this.z.insert(tick, entity.getZ());

            this.vX.insert(tick, entity.getVelocity().x);
            this.vY.insert(tick, entity.getVelocity().y);
            this.vZ.insert(tick, entity.getVelocity().z);

            this.fall.insert(tick, (double) entity.getFallDistance());
        }

        for (EntityState state : EntityState.values())
        {
            this.state(state).insert(tick, state.get(entity) ? 1D : 0D);
        }

        this.recordRest(tick, entity.getRest());

        HandHold hold = entity.getHold();
        EmoteState emotes = entity.getEmotes();

        this.recordText(this.holding, tick, hold == null ? "" : hold.recorded);
        this.recordText(this.restStyle, tick, emotes == null ? "" : emotes.style);
        this.recordText(this.gesture, tick, emotes == null ? "" : emotes.gesture);

        Climb climb = entity.getClimb();

        this.recordText(this.climb, tick, climb == null ? "" : climb.recorded);

        if (climb != null && !climb.recorded.isEmpty())
        {
            this.climbProgress.insert(tick, climb.recordedProgress);
            this.climbTired.insert(tick, climb.recordedTired);
        }

        this.damage.insert(tick, (double) entity.getHurtTimer());
        this.leaning.insert(tick, (double) entity.getLeaningPitch(1F));
        this.roll.insert(tick, (double) entity.getRoll());

        if (rotation)
        {
            this.yaw.insert(tick, (double) entity.getYaw());
            this.pitch.insert(tick, (double) entity.getPitch());
            this.headYaw.insert(tick, (double) entity.getHeadYaw());
            this.bodyYaw.insert(tick, (double) entity.getBodyYaw());
        }

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            this.stickLeftX.insert(tick, (double) sticks[0]);
            this.stickLeftY.insert(tick, (double) sticks[1]);
        }

        if (rightStick)
        {
            this.stickRightX.insert(tick, (double) sticks[2]);
            this.stickRightY.insert(tick, (double) sticks[3]);
        }

        if (triggers)
        {
            this.triggerLeft.insert(tick, (double) sticks[4]);
            this.triggerRight.insert(tick, (double) sticks[5]);
        }

        if (extra1)
        {
            this.extra1X.insert(tick, (double) sticks[6]);
            this.extra1Y.insert(tick, (double) sticks[7]);
        }

        if (extra2)
        {
            this.extra2X.insert(tick, (double) sticks[8]);
            this.extra2Y.insert(tick, (double) sticks[9]);
        }

        if (empty)
        {
            for (int i = 0; i < HOTBAR_SIZE; i++)
            {
                this.hotbar.get(i).insert(tick, entity.getHotbarStack(i).copy());
            }

            this.offHand.insert(tick, entity.getEquipmentStack(EquipmentSlot.OFFHAND).copy());
            this.armorHead.insert(tick, entity.getEquipmentStack(EquipmentSlot.HEAD).copy());
            this.armorChest.insert(tick, entity.getEquipmentStack(EquipmentSlot.CHEST).copy());
            this.armorLegs.insert(tick, entity.getEquipmentStack(EquipmentSlot.LEGS).copy());
            this.armorFeet.insert(tick, entity.getEquipmentStack(EquipmentSlot.FEET).copy());
            this.selectedSlot.insert(tick, entity.getSelectedSlot());
        }
    }

    public void apply(int tick, IEntity entity)
    {
        this.apply(tick, entity, null);
    }

    public void apply(float tick, IEntity entity)
    {
        this.apply(tick, entity, null);
    }

    public void apply(int tick, IEntity entity, List<String> groups)
    {
        this.apply((float) tick, entity, groups);
    }

    public void apply(float tick, IEntity entity, List<String> groups)
    {
        this.apply(tick, 1F, entity, groups);
    }

    public void apply(float tick, float step, IEntity entity, List<String> groups)
    {
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || !groups.contains(GROUP_POSITION);
        boolean rotation = empty || !groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || !groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || !groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || !groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || !groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || !groups.contains(GROUP_EXTRA2);

        if (position)
        {
            entity.setVelocity(this.vX.interpolate(tick).floatValue(), this.vY.interpolate(tick).floatValue(), this.vZ.interpolate(tick).floatValue());
            entity.setFallDistance(this.fall.interpolate(tick).floatValue());

            KeyframeSegment<Double> x = this.x.findSegment(tick);
            Vector2d xx = this.getPrev(x, this.x.interpolate(tick - step), tick);
            KeyframeSegment<Double> y = this.y.findSegment(tick);
            Vector2d yy = this.getPrev(y, this.y.interpolate(tick - step), tick);
            KeyframeSegment<Double> z = this.z.findSegment(tick);
            Vector2d zz = this.getPrev(z, this.z.interpolate(tick - step), tick);

            entity.setPosition(xx.x, yy.x, zz.x);
            entity.setPrevX(xx.y);
            entity.setPrevY(yy.y);
            entity.setPrevZ(zz.y);
        }

        if (rotation)
        {
            KeyframeSegment<Double> yaw = this.yaw.findSegment(tick);
            Vector2d yyaw = this.getPrev(yaw, this.yaw.interpolate(tick - step), tick);
            KeyframeSegment<Double> pitch = this.pitch.findSegment(tick);
            Vector2d ppitch = this.getPrev(pitch, this.pitch.interpolate(tick - step), tick);
            KeyframeSegment<Double> headYaw = this.headYaw.findSegment(tick);
            Vector2d hheadYaw = this.getPrev(headYaw, this.headYaw.interpolate(tick - step), tick);
            KeyframeSegment<Double> bodyYaw = this.bodyYaw.findSegment(tick);
            Vector2d bbodyYaw = this.getPrev(bodyYaw, this.bodyYaw.interpolate(tick - step), tick);

            entity.setYaw((float) yyaw.x);
            entity.setPitch((float) ppitch.x);
            entity.setHeadYaw((float) hheadYaw.x);
            entity.setBodyYaw((float) bbodyYaw.x);

            entity.setPrevYaw((float) yyaw.y);
            entity.setPrevPitch((float) ppitch.y);
            entity.setPrevHeadYaw((float) hheadYaw.y);
            entity.setPrevBodyYaw((float) bbodyYaw.y);
        }

        this.applyClimb(tick, step, entity, position, rotation);

        for (EntityState state : EntityState.values())
        {
            state.set(entity, EntityState.isOn(this.state(state).interpolate(tick)));
        }

        this.applyRest(tick, step, entity.getRest());

        entity.setHurtTimer(this.damage.interpolate(tick).intValue());
        entity.setLeaningPitch(this.leaning.interpolate(tick).floatValue());
        entity.setRoll(this.roll.interpolate(tick).intValue());

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            sticks[0] = this.stickLeftX.interpolate(tick).floatValue();
            sticks[1] = this.stickLeftY.interpolate(tick).floatValue();
        }

        if (rightStick)
        {
            sticks[2] = this.stickRightX.interpolate(tick).floatValue();
            sticks[3] = this.stickRightY.interpolate(tick).floatValue();
        }

        if (triggers)
        {
            sticks[4] = this.triggerLeft.interpolate(tick).floatValue();
            sticks[5] = this.triggerRight.interpolate(tick).floatValue();
        }

        if (extra1)
        {
            sticks[6] = this.extra1X.interpolate(tick).floatValue();
            sticks[7] = this.extra1Y.interpolate(tick).floatValue();
        }

        if (extra2)
        {
            sticks[8] = this.extra2X.interpolate(tick).floatValue();
            sticks[9] = this.extra2Y.interpolate(tick).floatValue();
        }

        this.applyEquipment(tick, entity);
    }

    private Vector2d getPrev(KeyframeSegment<Double> frame, double prev, float tick)
    {
        if (frame == null)
        {
            return new Vector2d(prev, prev);
        }

        IInterp interp = frame.a.getInterpolation().getInterp();
        Double interpolated = frame.createInterpolated();

        if (interp == Interpolations.CONST || interp == Interpolations.STEP)
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        if (frame.preA != frame.a && frame.a.getTick() == tick - frame.timeOffset && (frame.preA.getInterpolation().getInterp() == Interpolations.CONST || frame.preA.getInterpolation().getInterp() == Interpolations.STEP))
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        return new Vector2d(interpolated == null ? prev : interpolated, prev);
    }
}
