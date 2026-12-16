package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.forms.effects.FormEffects;
import mchorse.bbs_mod.forms.forms.utils.FormIllusionValues;
import mchorse.bbs_mod.utils.VersionCompat;
import java.util.LinkedHashSet;
import java.util.Set;
import mchorse.bbs_mod.api.FormPropertyAliases;

import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.ITickable;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.forms.utils.FormMask;
import mchorse.bbs_mod.forms.states.AnimationState;
import mchorse.bbs_mod.forms.states.AnimationStates;
import mchorse.bbs_mod.forms.states.StatePlayer;
import mchorse.bbs_mod.forms.values.ValueAnchor;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.StableIds;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.settings.values.core.ValueSlicePose;
import mchorse.bbs_mod.utils.pose.SlicePose;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.ui.ValueStringKeys;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;

import java.util.Collections;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public abstract class Form extends ValueGroup
{
    public static final String DISABLED_ALL = "*";

    public final ValueBoolean visible = new ValueBoolean("visible", true);
    public final ValueBoolean pickable = new ValueBoolean("pickable", true);
    public final ValueStringKeys disabledTracks = new ValueStringKeys("disabled_tracks");
    public final ValueString trackName = new ValueString("track_name", "");
    public final ValueFloat lighting = new ValueFloat("lighting", 1F);

    public final ValueColor overlayColor = new ValueColor("color_overlay", new Color(1F, 1F, 1F, 0F));

    public final ValueInt renderLayer = new ValueInt("render_layer", 0);

    public final ValueBoolean renderLast = new ValueBoolean("render_last", false);

    public static final int LAYER_AUTO = 0;
    public static final int LAYER_SOLID = 1;
    public static final int LAYER_CUTOUT = 2;
    public static final int LAYER_TRANSLUCENT = 3;
    public final ValueString name = new ValueString("name", "");
    public final ValueBoolean scripted = new ValueBoolean("scripted", false);
    public final ValueTransform transform = new ValueTransform("transform", new Transform());
    public final ValueTransform transformOverlay = new ValueTransform("transform_overlay", new Transform());
    public final ValueFloat uiScale = new ValueFloat("uiScale", 1F);
    public final ValueAnchor anchor = new ValueAnchor("anchor", new Anchor());
    public final ValueBoolean shaderShadow = new ValueBoolean("shaderShadow", true);
    public final ValueBoolean additiveColor = new ValueBoolean("additive_color", false);

    public final List<ValueTransform> additionalTransforms = new ArrayList<>();
    public final List<ValuePose> additionalOverlays = new ArrayList<>();

    public final ValueBoolean hitbox = new ValueBoolean("hitbox", false);
    public final ValueFloat hitboxWidth = new ValueFloat("hitboxWidth", 0.5F);
    public final ValueFloat hitboxHeight = new ValueFloat("hitboxHeight", 1.8F);
    public final ValueFloat hitboxSneakMultiplier = new ValueFloat("hitboxSneakMultiplier", 0.9F);
    public final ValueFloat hitboxEyeHeight = new ValueFloat("hitboxEyeHeight", 0.9F);

    public final ValueFloat hp = new ValueFloat("hp", 20F);
    public final ValueFloat speed = new ValueFloat("movement_speed", 0.1F);
    public final ValueFloat stepHeight = new ValueFloat("step_height", 0.5F);

    public final ValueInt hotkey = new ValueInt("keybind", 0);

    public final ValueBoolean interactiveOpenables = new ValueBoolean("interactive_openables", false);
    public final ValueFloat openableAngle = new ValueFloat("openable_angle", 90F, 15F, 135F);
    public final ValueBoolean holdOpenAngle = new ValueBoolean("hold_open_angle", false);
    public final ValueFloat openableThreshold = new ValueFloat("openable_threshold", 0.5F, 0.1F, 0.9F);
    public final ValueBoolean autoOpen = new ValueBoolean("auto_open", false);

    public final ValueBoolean locomotionSmoothing = new ValueBoolean("locomotion_smoothing", false);
    public final ValueFloat locomotionTime = new ValueFloat("locomotion_time", 0.3F, 0.05F, 2F);

    public final ValueBoolean hasAi = new ValueBoolean("has_ai", false);
    public final ValueFloat aiIdleMin = new ValueFloat("ai_idle_min", 1F, 0F, 120F);
    public final ValueFloat aiIdleMax = new ValueFloat("ai_idle_max", 4F, 0F, 120F);
    public final ValueFloat aiSpeed = new ValueFloat("ai_speed", 1.6F, 0.3F, 8F);
    public final ValueInt aiSeed = new ValueInt("ai_seed", 0, 0, 9999);
    public final ValueBoolean aiAvoidance = new ValueBoolean("ai_avoidance", true);
    public final ValueBoolean orientToMovement = new ValueBoolean("orient_to_movement", true);
    public final ValueBoolean useControllerDesiredRotation = new ValueBoolean("use_controller_desired_rotation", false);
    public final ValueFloat rotationRate = new ValueFloat("rotation_rate", 360F, 30F, 1080F);

    public static final String[] BEHAVIOUR_IDS = {"interactive_openables", "openable_angle", "openable_threshold", "locomotion_smoothing", "locomotion_time",
        "has_ai", "ai_idle_min", "ai_idle_max", "ai_speed", "ai_seed", "ai_avoidance", "orient_to_movement", "use_controller_desired_rotation", "rotation_rate"};

    public final ValueFloat maskRotationX = new ValueFloat("mask_rotation_x", 0F, -360F, 360F);
    public final ValueFloat maskRotationY = new ValueFloat("mask_rotation_y", 0F, -360F, 360F);
    public final ValueFloat maskRotationZ = new ValueFloat("mask_rotation_z", 0F, -360F, 360F);

    public final ValueFloat maskPosX = new ValueFloat("mask_pos_x", 0F);
    public final ValueFloat maskPosY = new ValueFloat("mask_pos_y", 0F);
    public final ValueFloat maskScaleX = new ValueFloat("mask_scale_x", 1F);
    public final ValueFloat maskScaleY = new ValueFloat("mask_scale_y", 1F);

    public static final String SLICE_POSE = "slice_pose";
    public static final String[] LEGACY_SLICE_IDS = {"slice_pos_x", "slice_pos_y", "slice_pos_z", "slice_pitch", "slice_yaw", "slice_roll", "slice_invert"};

    public final ValueSlicePose slicePose = new ValueSlicePose(SLICE_POSE);

    public final FormIllusionValues illusions;

    public final FormMask mask = new FormMask("mask", this.maskRotationX, this.maskRotationY, this.maskRotationZ, this.maskPosX, this.maskPosY, this.maskScaleX, this.maskScaleY);

    public final BodyPartManager parts = new BodyPartManager("parts");
    public final FormEffects effects = new FormEffects("effects");
    public final AnimationStates states = new AnimationStates("states");

    protected Object renderer;
    protected String cachedID;

    private final List<StatePlayer> statePlayers = new ArrayList<>();

    private int poseVersion;

    public int getPoseVersion()
    {
        this.syncOverlayTracks();
        return this.poseVersion;
    }

    public void bumpPoseVersion()
    {
        this.poseVersion += 1;
    }

    @Override
    public void postNotify(BaseValue value, int flag)
    {
        this.poseVersion += 1;

        super.postNotify(value, flag);
    }

    public Form()
    {
        super("");

        this.disabledTracks.invisible();
        this.trackName.invisible();
        this.name.invisible();
        this.uiScale.invisible();
        this.shaderShadow.invisible();
        this.additiveColor.invisible();

        this.pickable.invisible();
        this.renderLayer.invisible();
        this.renderLast.invisible();

        this.add(this.visible);
        this.add(this.pickable);
        this.add(this.disabledTracks);
        this.add(this.trackName);
        this.add(this.lighting);
        this.add(this.overlayColor);
        this.add(this.renderLayer);
        this.add(this.renderLast);
        this.add(this.name);
        this.scripted.invisible();
        this.add(this.scripted);
        this.add(this.transform);
        this.add(this.transformOverlay);

        this.syncOverlayTracks();

        this.add(this.uiScale);
        this.add(this.anchor);
        this.add(this.shaderShadow);
        this.add(this.additiveColor);

        this.hitbox.invisible();
        this.hitboxWidth.invisible();
        this.hitboxHeight.invisible();
        this.hitboxSneakMultiplier.invisible();
        this.hitboxEyeHeight.invisible();

        this.add(this.hitbox);
        this.add(this.hitboxWidth);
        this.add(this.hitboxHeight);
        this.add(this.hitboxSneakMultiplier);
        this.add(this.hitboxEyeHeight);

        this.hp.invisible();
        this.speed.invisible();
        this.stepHeight.invisible();

        this.add(this.hp);
        this.add(this.speed);
        this.add(this.stepHeight);

        this.hotkey.invisible();

        this.add(this.hotkey);

        for (BaseValue value : new BaseValue[] {this.interactiveOpenables, this.openableAngle, this.openableThreshold, this.holdOpenAngle,
            this.autoOpen, this.locomotionSmoothing, this.locomotionTime,
            this.hasAi, this.aiIdleMin, this.aiIdleMax, this.aiSpeed, this.aiSeed, this.aiAvoidance, this.orientToMovement, this.useControllerDesiredRotation, this.rotationRate})
        {
            value.invisible();
            this.add(value);
        }
        this.add(this.slicePose);
        this.add(this.maskRotationX);
        this.add(this.maskRotationY);
        this.add(this.maskRotationZ);
        this.add(this.maskPosX);
        this.add(this.maskPosY);
        this.add(this.maskScaleX);
        this.add(this.maskScaleY);
        this.add(this.mask);
        this.illusions = new FormIllusionValues(this);

        this.add(this.effects);
        this.add(this.parts);
        this.add(this.states);
    }

    public final void syncOverlayTracks()
    {
        int transforms = BBSSettings.recordingTransformOverlays == null ? 0 : BBSSettings.recordingTransformOverlays.get();
        int poses = this instanceof IPosedForm && super.get("pose") != null && BBSSettings.recordingPoseOverlays != null
            ? BBSSettings.recordingPoseOverlays.get() : 0;
        boolean changed = this.additionalTransforms.size() != transforms || this.additionalOverlays.size() != poses;

        while (this.additionalTransforms.size() > transforms) this.remove(this.additionalTransforms.remove(this.additionalTransforms.size() - 1));
        while (this.additionalOverlays.size() > poses) this.remove(this.additionalOverlays.remove(this.additionalOverlays.size() - 1));
        while (this.additionalTransforms.size() < transforms)
        {
            ValueTransform value = new ValueTransform("transform_overlay" + this.additionalTransforms.size(), new Transform());
            this.additionalTransforms.add(value);
            this.add(value);
        }
        while (this.additionalOverlays.size() < poses)
        {
            ValuePose value = new ValuePose("pose_overlay" + this.additionalOverlays.size(), new Pose());
            this.additionalOverlays.add(value);
            this.add(value);
        }
        if (changed) this.bumpPoseVersion();
    }

    @Override
    public List<BaseValue> getAll()
    {
        this.syncOverlayTracks();
        return super.getAll();
    }

    @Override
    public BaseValue get(String key)
    {
        this.syncOverlayTracks();
        return super.get(key);
    }

    @Override
    public BaseValueBasic getBasic(String key)
    {
        this.syncOverlayTracks();
        return super.getBasic(key);
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.syncOverlayTracks();
        super.copy(group);
    }

    public Object getRenderer()
    {
        return this.renderer;
    }

    public void setRenderer(Object renderer)
    {
        this.renderer = renderer;
    }

    public Form getParentForm()
    {
        BaseValue parentValue = this.getParent();

        while (parentValue != null)
        {
            if (parentValue instanceof Form form)
            {
                return form;
            }

            parentValue = parentValue.getParent();
        }

        return null;
    }

    public boolean findState(int hotkey, IStateFoundCallback callback)
    {
        if (callback == null)
        {
            return false;
        }

        for (AnimationState state : this.states.getAllTyped())
        {
            if (state.keybind.get() == hotkey)
            {
                callback.acceptState(this, state);

                return true;
            }
        }

        return false;
    }

    public void clearStatePlayers()
    {
        this.statePlayers.clear();
    }

    public void playState(AnimationState state)
    {
        if (state != null)
        {
            if (state.looping.get())
            {
                for (StatePlayer statePlayer : this.statePlayers)
                {
                    if (statePlayer.getState() == state)
                    {
                        statePlayer.expire();

                        return;
                    }
                }
            }

            this.statePlayers.add(new StatePlayer(state));
        }
    }

    public void playState(String stateId)
    {
        this.playState(this.states.getById(stateId));
    }

    public void playMain()
    {
        this.clearStatePlayers();
        this.playState(this.states.getMainRandom());
    }

    public void applyStates(float transition)
    {
        if (!this.statePlayers.isEmpty())
        {
            this.poseVersion += 1;
        }

        for (StatePlayer statePlayer : this.statePlayers)
        {
            statePlayer.assignValues(this, transition);
        }
    }

    public void unapplyStates()
    {
        if (!this.statePlayers.isEmpty())
        {
            this.poseVersion += 1;
        }

        for (StatePlayer statePlayer : this.statePlayers)
        {
            statePlayer.resetValues(this);
        }
    }

    public void onMorph(LivingEntity entity)
    {
        float hp = this.hp.get();
        float speed = this.speed.get();
        float stepHeight = this.stepHeight.get();

        if (hp != 20F)
        {
            entity.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(hp);
            entity.setHealth(hp);
        }
        if (speed != 0.1F) entity.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(speed);
        if (stepHeight != 0.5F) VersionCompat.setStepHeight(entity, stepHeight);
    }

    public void onDemorph(LivingEntity entity)
    {
        entity.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(20F);
        entity.setHealth(20F);
        entity.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED).setBaseValue(0.1F);
        VersionCompat.setStepHeight(entity, 0.5F);
    }

    public String getFormId()
    {
        if (this.cachedID == null)
        {
            this.cachedID = BBSMod.getForms().getType(this).toString();
        }

        return this.cachedID;
    }

    public String getFormIdOrName()
    {
        String name = this.name.get();

        return name.isEmpty() ? this.getFormId() : name;
    }

    public Icon getIcon()
    {
        return Icons.GEAR;
    }

    public final String getDisplayName()
    {
        String name = this.name.get();

        if (!name.isEmpty())
        {
            return name;
        }

        return this.getDefaultDisplayName();
    }

    protected String getDefaultDisplayName()
    {
        return this.getFormId();
    }

    public String getTrackName(String property)
    {
        String custom = this.trackName.get();

        if (property.isEmpty())
        {
            return custom;
        }

        TrackId track = TrackId.parse(property);
        String last;

        if (track == null)
        {
            int slash = property.lastIndexOf('/');

            last = slash == -1 ? property : property.substring(slash + 1);
        }
        else
        {
            last = track.label();
        }

        boolean address = StableIds.isStableId(last) || StringUtils.isInteger(last);
        String leaf = address ? "" : last;
        String owner = this.getTrackLabel();

        if (owner.isEmpty())
        {
            return leaf;
        }

        return leaf.isEmpty() ? owner : owner + "/" + leaf;
    }

    public String getTrackLabel()
    {
        String custom = this.trackName.get();

        if (!custom.isEmpty())
        {
            return custom;
        }

        List<String> names = new ArrayList<>();
        Form form = this;

        while (form.getParentForm() != null)
        {
            names.add(form.getDisplayName());

            form = form.getParentForm();
        }

        Collections.reverse(names);

        return String.join("/", names);
    }

    public void update(IEntity entity)
    {
        this.parts.update(entity);

        if (this.renderer instanceof ITickable)
        {
            ((ITickable) this.renderer).tick(entity);
        }

        Iterator<StatePlayer> it = this.statePlayers.iterator();

        while (it.hasNext())
        {
            StatePlayer next = it.next();

            next.update();

            if (next.canBeRemoved())
            {
                it.remove();
            }
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        return value != this.effects || !this.effects.isEmpty();
    }

    @Override
    protected String resolveReadKey(String key)
    {
        return FormPropertyAliases.resolve(key);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.syncOverlayTracks();
        if (data instanceof MapType map)
        {
            if (map.has("bodyParts"))
            {
                MapType bodyParts = map.getMap("bodyParts");

                if (bodyParts.has("parts"))
                {
                    map.remove("bodyParts");
                    map.put("parts", bodyParts.getList("parts"));
                }
            }
        }

        super.fromData(data);

        if (data instanceof MapType map)
        {
            this.readLegacySlice(map);
        }

        Set<String> migratedTracks = new LinkedHashSet<>();
        for (String track : this.disabledTracks.get())
        {
            migratedTracks.add(FormPropertyAliases.resolve(track));
        }
        this.disabledTracks.get().clear();
        this.disabledTracks.get().addAll(migratedTracks);

        if (data instanceof MapType map)
        {
            FormUtils.readOldStateTriggers(this, map);

            if (map.has("animatable") && !map.getBool("animatable", true))
            {
                this.disabledTracks.get().add(DISABLED_ALL);
            }

            if (this.additiveColor.get())
            {
                if (this.get("color") instanceof ValueColor colorValue)
                {
                    Color color = colorValue.get();

                    this.overlayColor.set(new Color(color.r, color.g, color.b, color.a));
                    colorValue.set(Color.white());
                }

                this.additiveColor.set(false);
            }
        }
    }

    public boolean isSlicing()
    {
        SlicePose pose = this.slicePose.get();

        return pose != null && pose.enabled;
    }

    private void readLegacySlice(MapType map)
    {
        if (map.has(SLICE_POSE))
        {
            return;
        }

        boolean legacy = false;

        for (String id : LEGACY_SLICE_IDS)
        {
            legacy |= map.has(id);
        }

        boolean sliceMode = this.mask.mode.get() == FormMask.MODE_SLICE_3D;

        if (!legacy && !sliceMode)
        {
            return;
        }

        SlicePose pose = new SlicePose();

        pose.translate.set(map.getFloat("slice_pos_x", 0F), map.getFloat("slice_pos_y", 0F), map.getFloat("slice_pos_z", 0F));
        pose.rotate.set(
            (float) Math.toRadians(map.getFloat("slice_pitch", 0F)),
            (float) Math.toRadians(map.getFloat("slice_yaw", 0F)),
            (float) Math.toRadians(map.getFloat("slice_roll", 0F))
        );
        pose.invert = map.getBool("slice_invert", false);
        pose.enabled = sliceMode;

        this.slicePose.set(pose);
    }

    @Override
    public BaseType toData()
    {
        this.syncOverlayTracks();
        BaseType data = super.toData();

        if (data instanceof MapType map)
        {
            BBSMod.getForms().appendId(this, map);
        }

        return data;
    }
}
