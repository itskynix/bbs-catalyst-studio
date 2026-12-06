package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.cubic.animation.ActionsConfig;
import mchorse.bbs_mod.cubic.constraints.BoneConstraintsIO;
import mchorse.bbs_mod.cubic.constraints.JitterControl;
import mchorse.bbs_mod.settings.values.core.ValueJitterControl;
import mchorse.bbs_mod.cubic.ik.BoneIKIO;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.cubic.physics.BonePhysicsIO;
import mchorse.bbs_mod.cubic.physics.WindControl;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.utils.ValueBones;
import mchorse.bbs_mod.forms.forms.utils.ValueMaterials;
import mchorse.bbs_mod.forms.values.ValueActionsConfig;
import mchorse.bbs_mod.forms.values.ValueShapeKeys;
import mchorse.bbs_mod.obj.shapes.ShapeKeys;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.core.ValueLinks;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueWindControl;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

public class ModelForm extends Form implements IPosedForm, ILatticeForm
{
    public static final Icon ICON = Icons.POSE;

    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueLinks materialTextures = new ValueLinks("material_textures");
    public final ValueString model = new ValueString("model", "");
    public final ValueString damagedModel = new ValueString("damaged_model", "");
    public final ValueBoolean damaged = new ValueBoolean("damaged", false);

    public final ValueBoolean vehicleIk = new ValueBoolean("vehicle_ik", false);
    public final ValueFloat wheelRadius = new ValueFloat("wheel_radius", 0.45F, 0.05F, 4F);
    public final ValueFloat suspensionStrength = new ValueFloat("suspension_strength", 1F, 0F, 4F);
    public final ValueFloat steeringMultiplier = new ValueFloat("steering_multiplier", 1F, 0F, 4F);
    public final ValueBoolean invertWheelRoll = new ValueBoolean("invert_wheel_roll", false);
    public final ValueString boneBody = new ValueString("vehicle_bone_body", "");
    public final ValueString boneSteering = new ValueString("vehicle_bone_steering", "");
    public final ValueString boneWheelFL = new ValueString("vehicle_bone_wheel_fl", "");
    public final ValueString boneWheelFR = new ValueString("vehicle_bone_wheel_fr", "");
    public final ValueString boneWheelRL = new ValueString("vehicle_bone_wheel_rl", "");
    public final ValueString boneWheelRR = new ValueString("vehicle_bone_wheel_rr", "");
    public final ValueVehicleParts vehicleParts = new ValueVehicleParts("vehicle_parts");
    public final ValueFloat seatHeight = new ValueFloat("vehicle_seat_height", 0F, -2F, 2F);
    public final ValueFloat stepHeight = new ValueFloat("vehicle_step_height", 0.6F, 0F, 1.25F);
    public final ValueBoolean pitchFromReplay = new ValueBoolean("vehicle_replay_pitch", false);
    public final ValueBoolean groundSettle = new ValueBoolean("vehicle_ground", true);
    public final ValueBoolean driverCamera = new ValueBoolean("vehicle_driver_camera", false);
    public final ValueFloat driverCameraX = new ValueFloat("vehicle_driver_camera_x", 0F, -16F, 16F);
    public final ValueFloat driverCameraY = new ValueFloat("vehicle_driver_camera_y", 1.2F, -4F, 16F);
    public final ValueFloat driverCameraZ = new ValueFloat("vehicle_driver_camera_z", 0F, -16F, 16F);
    public final ValueFloat driverCameraYaw = new ValueFloat("vehicle_driver_camera_yaw", 0F, -180F, 180F);
    public final ValueFloat driverCameraPitch = new ValueFloat("vehicle_driver_camera_pitch", 0F, -90F, 90F);
    public static final String[] SEATS = {"fl", "fr", "rl", "rr"};
    public final ValueBoolean seatsCustom = new ValueBoolean("vehicle_seats_custom", false);
    public final ValueBoolean[] seatEnabled = new ValueBoolean[SEATS.length];
    public final ValueFloat[] seatX = new ValueFloat[SEATS.length];
    public final ValueFloat[] seatY = new ValueFloat[SEATS.length];
    public final ValueFloat[] seatZ = new ValueFloat[SEATS.length];
    public final ValueBoolean driverHud = new ValueBoolean("vehicle_driver_hud", true);
    public final ValueBoolean passengerHud = new ValueBoolean("vehicle_passenger_hud", true);

    {
        for (int i = 0; i < SEATS.length; i++)
        {
            float side = i % 2 == 0 ? 0.4F : -0.4F;
            float row = i < 2 ? 0.2F : -0.7F;

            this.seatEnabled[i] = new ValueBoolean("vehicle_seat_" + SEATS[i], true);
            this.seatX[i] = new ValueFloat("vehicle_seat_" + SEATS[i] + "_x", side, -16F, 16F);
            this.seatY[i] = new ValueFloat("vehicle_seat_" + SEATS[i] + "_y", 0.5F, -4F, 16F);
            this.seatZ[i] = new ValueFloat("vehicle_seat_" + SEATS[i] + "_z", row, -16F, 16F);
        }
    }

    public final ValueLattice.Points latticePoints = new ValueLattice.Points("lattice_points");
    public final ValueLattice.Bulge latticeBulge = new ValueLattice.Bulge("lattice_bulge");
    public final ValueLattice.Center latticeCenter = new ValueLattice.Center("lattice_center");
    public final ValueLattice lattice = new ValueLattice("lattice", this.latticePoints, this.latticeBulge, this.latticeCenter);

    @Override
    public ValueLattice getLattice()
    {
        return this.lattice;
    }
    public final ValuePose pose = new ValuePose("pose", new Pose());
    public final ValuePose poseOverlay = new ValuePose("pose_overlay", new Pose());
    public final ValueActionsConfig actions = new ValueActionsConfig("actions", new ActionsConfig());
    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueMaterials materials = new ValueMaterials("materials");
    public final ValueShapeKeys shapeKeys = new ValueShapeKeys("shape_keys", new ShapeKeys());
    public final ValueBoolean boneTracks = new ValueBoolean("bone_tracks", true);
    public final ValueBones bones = new ValueBones("bones");

    public final ValueWindControl wind = new ValueWindControl("wind", new WindControl());

    public final ValueJitterControl jitter = new ValueJitterControl("jitter", new JitterControl());

    public final ValueBoolean cemSitting = new ValueBoolean("cem_sitting", false);
    public final ValueBoolean cemTamed = new ValueBoolean("cem_tamed", false);
    public final ValueBoolean cemAggressive = new ValueBoolean("cem_aggressive", false);
    public final ValueBoolean cemOnShoulder = new ValueBoolean("cem_on_shoulder", false);
    public final ValueBoolean cemBurning = new ValueBoolean("cem_burning", false);
    public final ValueBoolean cemInLava = new ValueBoolean("cem_in_lava", false);
    public final ValueBoolean cemClimbing = new ValueBoolean("cem_climbing", false);
    public final ValueBoolean cemCrawling = new ValueBoolean("cem_crawling", false);
    public final ValueFloat cemHealth = new ValueFloat("cem_health", 1F);

    public final ValueBoolean hasCape = new ValueBoolean("has_cape", false);
    public final ValueLink capeTexture = new ValueLink("cape_texture", Link.bbs("textures/default_cape.png"));

    public static final int MATERIAL_OFF = 0;
    public static final int MATERIAL_EMISSIVE = 1;
    public static final int MATERIAL_FILL_VERTICAL = 2;
    public static final int MATERIAL_FILL_HORIZONTAL = 3;
    public static final int MATERIAL_COLOR = 4;

    public final ValueFloat materialValue = new ValueFloat("material_value", 0F, 0F, 1F);
    public final ValueInt materialMode = new ValueInt("material_mode", MATERIAL_OFF, MATERIAL_OFF, MATERIAL_COLOR);
    public final ValueString materialTargetBone = new ValueString("material_target_bone", "");
    public final ValueColor materialColor = new ValueColor("material_color", Color.white());

    public final FormFxValues fx = new FormFxValues(this);

    public final transient Map<String, Link> materialTextureOverrides = new HashMap<>();

    public final transient Map<String, Color> materialColorOverrides = new HashMap<>();
    public final transient Map<String, Color> materialOverlayOverrides = new HashMap<>();
    public final transient Map<String, Float> materialLightingOverrides = new HashMap<>();
    public final transient Map<String, Integer> materialCullingOverrides = new HashMap<>();
    public final transient Map<String, Boolean> materialVisibilityOverrides = new HashMap<>();

    public final transient Map<String, Map<String, Float>> materialPbrOverrides = new HashMap<>();
    public transient int actionResetToken;

    public void restartActions()
    {
        this.actionResetToken += 1;
    }

    public transient float gazeX = Float.NaN;
    public transient float gazeY;

    public final transient Map<String, Vector3f> ikTargetOverrides = new HashMap<>();
    public final transient Map<String, Vector3f> poleTargetOverrides = new HashMap<>();
    public final transient Map<String, Float> ikTargetWeights = new HashMap<>();
    public final transient Map<String, Float> poleTargetWeights = new HashMap<>();
    public final transient Map<String, Vector3f> physicsTargetOverrides = new HashMap<>();
    public final transient Map<String, Float> physicsTargetWeights = new HashMap<>();

    public ModelForm()
    {
        super();

        this.add(this.texture);
        this.materialTextures.invisible();
        this.add(this.materialTextures);
        this.add(this.model);
        this.add(this.damagedModel);
        this.add(this.damaged);

        for (BaseValue value : new BaseValue[] {this.vehicleIk, this.wheelRadius, this.suspensionStrength, this.steeringMultiplier, this.invertWheelRoll,
            this.boneBody, this.boneSteering, this.boneWheelFL, this.boneWheelFR, this.boneWheelRL, this.boneWheelRR, this.vehicleParts, this.seatHeight, this.stepHeight, this.pitchFromReplay,
            this.driverCamera, this.driverCameraX, this.driverCameraY, this.driverCameraZ, this.driverCameraYaw, this.driverCameraPitch,
            this.seatsCustom, this.driverHud, this.passengerHud, this.groundSettle})
        {
            value.invisible();
            this.add(value);
        }

        for (int i = 0; i < SEATS.length; i++)
        {
            for (BaseValue value : new BaseValue[] {this.seatEnabled[i], this.seatX[i], this.seatY[i], this.seatZ[i]})
            {
                value.invisible();
                this.add(value);
            }
        }
        this.lattice.invisible();
        this.add(this.lattice);
        this.add(this.latticePoints);
        this.add(this.latticeBulge);
        this.add(this.latticeCenter);
        this.add(this.pose);
        this.add(this.poseOverlay);

        this.syncOverlayTracks();

        this.add(this.actions);
        this.add(this.color);
        this.materials.invisible();
        this.add(this.materials);
        this.add(this.shapeKeys);
        this.boneTracks.invisible();
        this.add(this.boneTracks);

        this.bones.invisible();
        this.add(this.bones);
        this.wind.invisible();
        this.add(this.wind);
        this.add(this.jitter);

        this.add(this.cemSitting);
        this.add(this.cemTamed);
        this.add(this.cemAggressive);
        this.add(this.cemOnShoulder);
        this.add(this.cemBurning);
        this.add(this.cemInLava);
        this.add(this.cemClimbing);
        this.add(this.cemCrawling);
        this.add(this.cemHealth);

        this.add(this.hasCape);
        this.add(this.capeTexture);

        this.materialMode.invisible();
        this.materialTargetBone.invisible();
        this.add(this.materialValue);
        this.add(this.materialMode);
        this.add(this.materialTargetBone);
        this.add(this.materialColor);
    }

    @Override
    public ValuePose getPose()
    {
        return this.pose;
    }

    @Override
    public ValuePose getPoseOverlay()
    {
        return this.poseOverlay;
    }

    @Override
    public boolean hasBoneTracks()
    {
        return this.boneTracks.get();
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        if (data instanceof MapType saved && !saved.has("lattice_points") && saved.has("lattice", BaseType.TYPE_MAP) && saved.getMap("lattice").has("points"))
        {
            this.latticePoints.fromData(saved.getMap("lattice").get("points"));
        }

        if (data instanceof MapType map)
        {
            if (map.has("constraints", BaseType.TYPE_MAP))
            {
                BoneConstraintsIO.read(map.getMap("constraints"), this.bones, false);
            }

            if (map.has("ik", BaseType.TYPE_MAP))
            {
                BoneIKIO.read(map.getMap("ik"), this.bones, false);
            }

            if (map.has("physics", BaseType.TYPE_MAP))
            {
                BonePhysicsIO.read(map.getMap("physics"), this.bones, this.wind, false);
            }
        }

        FormBone head = this.bones.getBone("head");

        if (head != null && BoneIKIO.isFkOnly(head.getId()) && head.hasChain())
        {
            BoneIKIO.clearChain(head);
        }
    }

    @Override
    public String getDefaultDisplayName()
    {
        return this.model.get();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }

}
