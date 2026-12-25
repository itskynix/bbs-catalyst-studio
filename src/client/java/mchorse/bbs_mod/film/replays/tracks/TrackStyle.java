package mchorse.bbs_mod.film.replays.tracks;

import java.util.Objects;
import mchorse.bbs_mod.l10n.keys.IKey;

import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.HashMap;
import java.util.Map;

public class TrackStyle
{
    private static final Map<String, Integer> COLORS = new HashMap<>();
    private static final Map<String, Icon> ICONS = new HashMap<>();
    private static final Map<String, IKey> LABELS = new HashMap<>();

    public static void registerLabel(String property, IKey label)
    {
        LABELS.put(property, Objects.requireNonNull(label));
    }

    public static IKey label(TrackId id)
    {
        return id.kind() == TrackKind.PROPERTY && LABELS.containsKey(id.subject())
            ? LABELS.get(id.subject()) : IKey.constant(id.label());
    }

    private static final int MODEL_TRACK = 0x9d6cff;

    private static final int HOTBAR_FIRST = Colors.ORANGE;
    private static final int HOTBAR_LAST = 0xe0245e;
    private static final int OFF_HAND = 0xff3a74;
    private static final int ARMOR_HEAD = 0x8fd0ff;
    private static final int ARMOR_CHEST = 0x6fb4f0;
    private static final int ARMOR_LEGS = 0x5698db;
    private static final int ARMOR_FEET = 0x407cc0;

    public static void setup()
    {
        setupColors();
        setupIcons();

        LABELS.put("material_value", UIKeys.FORMS_EDITOR_MODEL_MATERIAL_VALUE);
        LABELS.put("contents", mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.replays.tracks.properties.contents"));
        LABELS.put("openness", mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.replays.tracks.properties.openness"));
        LABELS.put("material_color", UIKeys.FORMS_EDITOR_MODEL_MATERIAL_VALUE_COLOR);

        for (String id : new String[] {"gravity_scale", "damping", "pull_strength", "turbulence"})
        {
            LABELS.put(id, mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.editors.physics_field." + id));
        }

        for (String id : new String[] {"sky_dome", "background_color", "star_density", "star_brightness", "star_size", "star_seed", "streak_factor",
            "nebula_amount", "nebula_color_a", "nebula_color_b", "nebula_scale", "planet_light_yaw", "light_pitch",
            "galaxy_enabled", "galaxy_x", "galaxy_y", "galaxy_z", "galaxy_yaw", "galaxy_size", "galaxy_tilt", "galaxy_rotation_speed", "galaxy_brightness", "galaxy_core_color", "galaxy_arm_color",
            "asteroid_count", "asteroid_radius", "asteroid_speed", "asteroid_size", "asteroid_color"})
        {
            LABELS.put(id, mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.editors.fake_space." + id));
        }
        for (String id : new String[] {"decay_progress", "edge_softness", "depth_inset", "primary_color", "edge_color"})
        {
            LABELS.put(id, mchorse.bbs_mod.l10n.L10n.lang("bbs.ui.forms.editors.decay." + id));
        }

        LABELS.put("occlusionFactor", IKey.constant("occlusion"));
        LABELS.put("aperture", UIKeys.CAMERA_PANELS_DOF_APERTURE);
        LABELS.put("bokeh_intensity", UIKeys.CAMERA_PANELS_DOF_BOKEH_INTENSITY);
        LABELS.put("general_blur", UIKeys.CAMERA_PANELS_DOF_GENERAL_BLUR);
        LABELS.put("waves", UIKeys.FORMS_AUDIO_WAVES);
        LABELS.put("waveIntensity", UIKeys.FORMS_AUDIO_WAVE_INTENSITY);
        LABELS.put("waveColor", UIKeys.FORMS_AUDIO_WAVE_COLOR);
        LABELS.put("waveDistortion", UIKeys.FORMS_AUDIO_WAVE_DISTORTION);
        LABELS.put("jitter", UIKeys.FORMS_EDITORS_MODEL_JITTER);
        LABELS.put("shake_intensity", UIKeys.CAMERA_PANELS_SHAKE_AMOUNT);
        LABELS.put("shake_frequency", UIKeys.CAMERA_PANELS_SHAKE_FREQUENCY);
        LABELS.put("shake_fov", UIKeys.CAMERA_PANELS_SHAKE_FOV_WEIGHT);
        LABELS.put("shake_roll", UIKeys.CAMERA_PANELS_SHAKE_ROLL_WEIGHT);
        LABELS.put("targetActor", UIKeys.FORMS_EDITOR_FRAMEBUFFER_TARGET_ACTOR_NAME);
        LABELS.put("targetType", UIKeys.FORMS_EDITOR_FRAMEBUFFER_TARGET);
        LABELS.put("compound_fx", UIKeys.CAMERA_CLIPS_COMPOUND_FX_TITLE);
        LABELS.put("baseHeight", UIKeys.FORMS_EDITORS_HEIGHT_FOG_BASE_HEIGHT);
        LABELS.put("density", UIKeys.FORMS_EDITORS_HEIGHT_FOG_DENSITY);
        LABELS.put("falloff", UIKeys.FORMS_EDITORS_HEIGHT_FOG_FALLOFF);
        LABELS.put("noise_intensity", UIKeys.FORMS_EDITORS_HEIGHT_FOG_NOISE_INTENSITY);
        LABELS.put("noise_scale", UIKeys.FORMS_EDITORS_HEIGHT_FOG_NOISE_SCALE);
        LABELS.put("wind_speed", UIKeys.FORMS_EDITORS_HEIGHT_FOG_WIND_SPEED);
    }

    public static void register(String property, Icon icon, int color)
    {
        ICONS.put(property, icon);
        COLORS.put(property, color & Colors.RGB);
    }

    private static void setupColors()
    {
        putColors(Colors.RED, "x", "vX", "stick_lx", "stick_rx", "extra1_x", "extra2_x", "user1", "user5", "frequency", "offset_x");
        putColors(Colors.GREEN, "y", "vY", "stick_ly", "stick_ry", "trigger_l", "trigger_r", "extra1_y", "extra2_y", "user3", "count", "offset_y", "transform");
        putColors(Colors.BLUE, "z", "vZ", "user4", "offset_z");
        putColors(Colors.YELLOW, "yaw", "lighting");
        putColors(Colors.CYAN, "pitch");
        putColors(Colors.MAGENTA, "bodyYaw", "actions", "settings");
        putColors(Colors.ORANGE, "pose_overlay", "user2", "user6");

        setupItemColors();

        COLORS.put("visible", Colors.WHITE & Colors.RGB);
        COLORS.put("pose", Colors.RED);
        COLORS.put("physics_targets", Colors.MAGENTA);
        COLORS.put("transform_overlay", 0xaaff00);
        COLORS.put("slice_pose", 0x8a6cff);
        COLORS.put("color", Colors.INACTIVE);
        COLORS.put("color_overlay", 0xc46aff);
        COLORS.put("culling", 0x8899bb);
        putColors(0xe59a5c, "sitting", "sit_lean", "sit_legs");
        putColors(0x7f9cf0, "lying", "lying_side");
        COLORS.put(HandHold.ID, 0x5fc9a8);
        putColors(0xc7a25a, Climb.ID, Climb.PROGRESS, Climb.TIRED);
        COLORS.put(ReplayKeyframes.WETNESS, 0x3f7fb8);
        COLORS.put(EmoteState.STYLE, 0xe59a5c);
        COLORS.put(EmoteState.GESTURE, 0xe06f9b);
        putColors(0xd9b23f, "smoothness", "metallic", "sss", "pixel_emission", "relief");
        COLORS.put("shape_keys", Colors.PINK);
        COLORS.put("focus_distance", 0x54a0ff);
        COLORS.put("aperture", 0x2ecc71);
        COLORS.put("bokeh_intensity", 0xf1c40f);
        COLORS.put("general_blur", 0x9b59b6);
        COLORS.put("has_cape", 0xe84118);
        COLORS.put("cape_texture", 0xc23616);
        COLORS.put("model", MODEL_TRACK);

        COLORS.put("volume", 0xffc825);
        COLORS.put("radius", 0x2ecc71);
        COLORS.put("pan", 0x9b59b6);
        COLORS.put("offset", 0x3498db);
        COLORS.put("occlusionFactor", 0xe67e22);
        COLORS.put("waves", 0x7fd4ff);
        COLORS.put("waveIntensity", 0x5bb8f0);
        COLORS.put("waveColor", 0x9ad7ff);
        COLORS.put("waveDistortion", 0x48a6e0);
        COLORS.put("jitter", 0xff7675);

        COLORS.put("shake_intensity", 0xff5555);
        COLORS.put("shake_frequency", 0xffaa00);
        COLORS.put("shake_fov", 0x55aaff);
        COLORS.put("shake_roll", 0xaa55ff);

        COLORS.put("targetActor", 0x38ada9);
        COLORS.put("targetType", 0x4a69bd);

        COLORS.put("compound_fx", 0x9b59b6);
        COLORS.put("baseHeight", 0x2ecc71);
        COLORS.put("density", 0x3498db);
        COLORS.put("falloff", 0xe67e22);

        COLORS.put("decay_progress", 0xc27a3a);
        COLORS.put("edge_softness", 0xd9b23f);
        COLORS.put("noise_scale", 0x7fb069);
        COLORS.put("depth_inset", 0x8a6d5a);
        COLORS.put("primary_color", 0xb5651d);
        COLORS.put("edge_color", 0xd9a066);
    }

    private static void setupItemColors()
    {
        int last = ReplayKeyframes.HOTBAR_SIZE - 1;

        for (int i = 0; i <= last; i++)
        {
            COLORS.put(ReplayKeyframes.hotbarChannelId(i), Colors.lerp(HOTBAR_FIRST, HOTBAR_LAST, i / (float) last) & Colors.RGB);
        }

        COLORS.put("item_off_hand", OFF_HAND);

        COLORS.put("item_head", ARMOR_HEAD);
        COLORS.put("item_chest", ARMOR_CHEST);
        COLORS.put("item_legs", ARMOR_LEGS);
        COLORS.put("item_feet", ARMOR_FEET);

        COLORS.put("selected_slot", Colors.WHITE & Colors.RGB);
    }


    private static void putColors(int color, String... keys)
    {
        for (String key : keys) COLORS.put(key, color);
    }

    private static void putIcons(Icon icon, String... keys)
    {
        for (String key : keys) ICONS.put(key, icon);
    }

    private static Icon stateIcon(EntityState state)
    {
        return switch (state)
        {
            case SNEAKING -> Icons.ARROW_DOWN;
            case SPRINTING -> Icons.ARROW_RIGHT;
            case GROUNDED -> Icons.SLAB;
            case SWIMMING -> Icons.DROP;
            case RIDING -> Icons.CHICKEN;
            case FLYING -> Icons.HELICOPTER;
            case GLIDING -> Icons.PLANE;
        };
    }

    private static void setupIcons()
    {
        putIcons(Icons.X, "x", "vX", "offsetX", "offset_x", "anchorX");
        putIcons(Icons.Y, "y", "vY", "offsetY", "offset_y", "anchorY");
        putIcons(Icons.Z, "z", "vZ", "offset_z");

        putIcons(Icons.VERTICAL, "yaw", "pitch", "scattering_pitch");
        putIcons(Icons.HORIZONTAL, "headYaw", "bodyYaw", "scattering_yaw", "max");
        ICONS.put("rotation", Icons.ORBIT);

        ICONS.put("aperture", Icons.FULLSCREEN);
        ICONS.put("bokeh_intensity", Icons.SPARKLES);
        ICONS.put("general_blur", Icons.VISIBLE);

        for (EntityState state : EntityState.values())
        {
            ICONS.put(state.id, stateIcon(state));
        }

        putIcons(Icons.SLAB, "sitting", "sit_legs");
        putIcons(Icons.ARC, "sit_lean", "lying", "lying_side");
        ICONS.put(HandHold.ID, Icons.INTERACTIVE_OPENABLES);
        putIcons(Icons.STAIR, Climb.ID, Climb.PROGRESS, Climb.TIRED);
        ICONS.put(ReplayKeyframes.WETNESS, Icons.DROP);
        ICONS.put(EmoteState.STYLE, Icons.POSE);
        ICONS.put(EmoteState.GESTURE, Icons.POSE);
        ICONS.put("damage", Icons.SKULL);
        ICONS.put("velocity", Icons.ARROW_RIGHT);
        ICONS.put("leaning", Icons.ARC);
        ICONS.put("roll", Icons.ORBIT);

        ICONS.put("visible", Icons.VISIBLE);
        ICONS.put("texture", Icons.MATERIAL);
        ICONS.put("model", Icons.POSE);
        ICONS.put("color", Icons.BUCKET);
        ICONS.put("color_overlay", Icons.COLOR);
        ICONS.put("lighting", Icons.LIGHT);
        ICONS.put("culling", Icons.CONVERT);
        putIcons(Icons.MATERIAL, "smoothness", "metallic", "sss", "pixel_emission", "relief");
        ICONS.put("actions", Icons.CONVERT);
        ICONS.put("shape_keys", Icons.SHAPE_KEY);
        ICONS.put("material_value", Icons.SET_MATERIAL_VALUE);
        ICONS.put("material_color", Icons.SET_MATERIAL_VALUE);
        ICONS.put("contents", Icons.BLOCK);
        ICONS.put("openness", Icons.INTERACTIVE_OPENABLES);
        ICONS.put("gravity_scale", Icons.GRAVITY);
        ICONS.put("pull_strength", Icons.PULL_SINGULARITY);
        ICONS.put("turbulence", Icons.TURBULENCE);
        ICONS.put("damping", Icons.DAMPING);
        ICONS.put("streak_factor", Icons.STAR_STREAK);
        ICONS.put("sky_dome", Icons.STAR_FIELD);
        ICONS.put("star_density", Icons.STAR_FIELD);
        ICONS.put("star_brightness", Icons.STAR_FIELD);
        ICONS.put("star_size", Icons.STAR_FIELD);
        ICONS.put("nebula_amount", Icons.NEBULA);
        ICONS.put("nebula_color_a", Icons.NEBULA);
        ICONS.put("nebula_color_b", Icons.NEBULA);
        ICONS.put("nebula_scale", Icons.NEBULA);
        ICONS.put("galaxy_enabled", Icons.GALAXY);
        ICONS.put("galaxy_x", Icons.GALAXY);
        ICONS.put("galaxy_y", Icons.GALAXY);
        ICONS.put("galaxy_z", Icons.GALAXY);
        ICONS.put("galaxy_yaw", Icons.GALAXY);
        ICONS.put("galaxy_size", Icons.GALAXY);
        ICONS.put("galaxy_tilt", Icons.GALAXY);
        ICONS.put("asteroid_count", Icons.ASTEROID);
        ICONS.put("asteroid_radius", Icons.ASTEROID);
        ICONS.put("asteroid_speed", Icons.ASTEROID);
        ICONS.put("asteroid_size", Icons.ASTEROID);
        ICONS.put("asteroid_color", Icons.ASTEROID);
        ICONS.put("anchor", Icons.LINK);
        ICONS.put("billboard", Icons.CAMERA);
        ICONS.put("shading", Icons.SUN);
        ICONS.put("crop", Icons.FULLSCREEN);
        ICONS.put("block_state", Icons.BLOCK);
        ICONS.put("item_stack", Icons.SHARD);
        ICONS.put("modelTransform", Icons.SPACE_LOCAL);
        ICONS.put("scale", Icons.SCALE);
        ICONS.put("mobId", Icons.CHICKEN);
        ICONS.put("mobNbt", Icons.CODE);
        ICONS.put("length", Icons.LINE);
        ICONS.put("loop", Icons.REFRESH);
        ICONS.put("jitter", Icons.JITTER);
        ICONS.put("targetActor", Icons.USER);
        ICONS.put("targetType", Icons.CAMERA);
        ICONS.put("compound_fx", Icons.COMPOUND_FX);
        ICONS.put("baseHeight", Icons.MOVE_UP);
        ICONS.put("density", Icons.HEIGHT_FOG);
        ICONS.put("falloff", Icons.FADING);

        ICONS.put("decay_progress", Icons.DECAY);
        ICONS.put("edge_softness", Icons.FILTER);
        ICONS.put("noise_scale", Icons.SCALE);
        ICONS.put("depth_inset", Icons.ARROW_DOWN);
        putIcons(Icons.COLOR, "primary_color", "edge_color");

        ICONS.put("pose", Icons.POSE);
        ICONS.put("transform", Icons.ALL_DIRECTIONS);
        ICONS.put("slice_pose", Icons.CUT);

        ICONS.put("text", Icons.FONT);
        ICONS.put("anchorLines", Icons.LIST);
        putIcons(Icons.FADING, "shadowX", "shadowY");
        ICONS.put("shadowColor", Icons.COLOR);
        ICONS.put("background", Icons.SQUARE);
        ICONS.put("offset", Icons.OUTLINE);

        putIcons(Icons.LEFT_STICK, "stick_lx", "stick_ly");
        putIcons(Icons.RIGHT_STICK, "stick_rx", "stick_ry");
        putIcons(Icons.TRIGGER, "trigger_l", "trigger_r");
        putIcons(Icons.CURVES, "extra1_x", "extra1_y", "extra2_x", "extra2_y");

        setupItemIcons();

        putIcons(Icons.PARTICLE, "user1", "user2", "user3", "user4", "user5", "user6");
        ICONS.put("paused", Icons.TIME);
        ICONS.put("frequency", Icons.STOPWATCH);
        ICONS.put("count", Icons.BUCKET);
        ICONS.put("settings", Icons.GEAR);
        ICONS.put("physics_targets", Icons.PHYSICS);

        ICONS.put("volume", Icons.SOUND);
        ICONS.put("radius", Icons.SPHERE);
        ICONS.put("pan", Icons.HORIZONTAL);
        ICONS.put("occlusionFactor", Icons.FILTER);
        ICONS.put("waves", Icons.SOUND);
        ICONS.put("waveIntensity", Icons.SOUND);
        ICONS.put("waveColor", Icons.SOUND);
        ICONS.put("waveDistortion", Icons.SOUND);

        ICONS.put("shake_intensity", Icons.CAMERA_SHAKE);
        ICONS.put("shake_frequency", Icons.REFRESH);
        ICONS.put("shake_fov", Icons.FULLSCREEN);
        ICONS.put("shake_roll", Icons.ORBIT);
    }

    private static void setupItemIcons()
    {
        for (int i = 0; i < ReplayKeyframes.HOTBAR_SIZE; i++)
        {
            ICONS.put(ReplayKeyframes.hotbarChannelId(i), Icons.HOTBAR);
        }

        ICONS.put("item_off_hand", Icons.LIMB);
        ICONS.put("item_head", Icons.ARMOR_HELMET);
        ICONS.put("item_chest", Icons.ARMOR_CHESTPLATE);
        ICONS.put("item_legs", Icons.ARMOR_LEGGINGS);
        ICONS.put("item_feet", Icons.ARMOR_BOOTS);

        ICONS.put("selected_slot", Icons.POINTER);
        ICONS.put("has_cape", Icons.CAPE);
        ICONS.put("cape_texture", Icons.CAPE);
    }

    public static Icon icon(String key)
    {
        String topLevel = StringUtils.fileName(key);

        if (topLevel.startsWith("pose_overlay")) return ICONS.get("pose");
        if (topLevel.startsWith("transform_overlay")) return ICONS.get("transform");

        return ICONS.getOrDefault(topLevel, Icons.NONE);
    }

    public static int color(String key)
    {
        String topLevel = StringUtils.fileName(key);

        if (topLevel.startsWith("pose_overlay")) return COLORS.get("pose_overlay");
        if (topLevel.startsWith("transform_overlay")) return COLORS.get("transform_overlay");
        if (COLORS.containsKey(topLevel)) return COLORS.get(topLevel);

        return Colors.BLUE;
    }

}
