package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;

import java.util.ArrayList;
import java.util.List;

public class VfxEmitter
{
    public enum Shape
    {
        POINT("point"),
        SPHERE("sphere"),
        CONE("cone"),
        BOX("box"),
        DISC("disc"),
        MODEL_SURFACE("model_surface");

        public final String id;

        Shape(String id)
        {
            this.id = id;
        }

        public static Shape fromId(String id)
        {
            if (id != null)
            {
                for (Shape s : values())
                {
                    if (s.id.equalsIgnoreCase(id))
                    {
                        return s;
                    }
                }
            }

            return POINT;
        }
    }

    public enum ModelSampleMode
    {
        BONE_VOLUME("bone_volume"),
        FULL_SURFACE("full_surface"),
        EDGES("edges");

        public final String id;

        ModelSampleMode(String id)
        {
            this.id = id;
        }

        public static ModelSampleMode fromId(String id)
        {
            if (id != null)
            {
                for (ModelSampleMode m : values())
                {
                    if (m.id.equalsIgnoreCase(id))
                    {
                        return m;
                    }
                }
            }

            return BONE_VOLUME;
        }
    }

    public enum RenderMode
    {
        SPRITE("sprite"),
        TRAIL("trail"),
        LINE("line"),
        MODEL("model");

        public final String id;

        RenderMode(String id)
        {
            this.id = id;
        }

        public static RenderMode fromId(String id)
        {
            if (id != null)
            {
                for (RenderMode r : values())
                {
                    if (r.id.equalsIgnoreCase(id))
                    {
                        return r;
                    }
                }
            }

            return SPRITE;
        }
    }

    public enum BlendMode
    {
        ALPHA("alpha"),
        ADDITIVE("additive"),
        MULTIPLY("multiply");

        public final String id;

        BlendMode(String id)
        {
            this.id = id;
        }

        public static BlendMode fromId(String id)
        {
            if (id != null)
            {
                for (BlendMode b : values())
                {
                    if (b.id.equalsIgnoreCase(id))
                    {
                        return b;
                    }
                }
            }

            return ALPHA;
        }
    }

    public enum FacingMode
    {
        CAMERA("camera"),
        VELOCITY_STRETCHED("velocity_stretched"),
        HORIZONTAL("horizontal"),
        AXIS_Y("axis_y");

        public final String id;

        FacingMode(String id)
        {
            this.id = id;
        }

        public static FacingMode fromId(String id)
        {
            if (id != null)
            {
                for (FacingMode f : values())
                {
                    if (f.id.equalsIgnoreCase(id))
                    {
                        return f;
                    }
                }
            }

            return CAMERA;
        }
    }

    public String id = "emitter_1";
    public String name = "Yayıcı 1";
    public boolean enabled = true;
    public boolean solo = false;
    public boolean localSpace = false;
    public float delay = 0F;
    public float duration = 3F;
    public boolean looping = true;
    public int maxParticles = 500;

    public boolean spawnEnabled = true;
    public boolean triggeredOnly = false;
    public VfxValue spawnRate = VfxValue.constant(20F);
    public final List<VfxBurst> bursts = new ArrayList<>();

    public boolean initEnabled = true;
    public Shape shape = Shape.POINT;
    public float shapeRadius = 0.5F;
    public float shapeAngle = 25F;
    public float shapeBoxX = 1F;
    public float shapeBoxY = 1F;
    public float shapeBoxZ = 1F;
    public boolean shapeSurfaceOnly = false;
    public String modelBone = "";
    public ModelSampleMode modelSampleMode = ModelSampleMode.BONE_VOLUME;
    public float inheritBoneVelocity = 0F;
    public VfxValue lifetime = VfxValue.range(0.8F, 1.4F);
    public VfxValue initialSpeed = VfxValue.range(1.5F, 3.0F);
    public float velX = 0F;
    public float velY = 1F;
    public float velZ = 0F;
    public float velSpread = 0.2F;
    public VfxValue initialSize = VfxValue.constant(0.18F);
    public VfxValue initialRotation = VfxValue.range(0F, 360F);
    public VfxValue angularVelocity = VfxValue.constant(0F);
    public VfxColorGradient initialColor = VfxColorGradient.solid(1F, 1F, 1F, 1F);

    public boolean updateEnabled = true;
    public float gravity = -9.8F;
    public float drag = 0.1F;
    public float windX = 0F;
    public float windY = 0F;
    public float windZ = 0F;
    public boolean turbulenceEnabled = false;
    public float turbulenceStrength = 0.5F;
    public float turbulenceFrequency = 1.5F;
    public float turbulenceScrollSpeed = 0.5F;
    public boolean vortexEnabled = false;
    public float vortexStrength = 2.0F;
    public float vortexPull = 0.5F;
    public float attractorX = 0F;
    public float attractorY = 0F;
    public float attractorZ = 0F;
    public boolean sizeOverLifeEnabled = true;
    public VfxValue sizeOverLife = VfxValue.presetBell();
    public boolean colorOverLifeEnabled = true;
    public VfxColorGradient colorOverLife = VfxColorGradient.fire();
    public boolean rotationOverLifeEnabled = false;
    public VfxValue rotationOverLife = VfxValue.constant(0F);
    public boolean collisionEnabled = false;
    public float collisionBounce = 0.5F;
    public float collisionFriction = 0.2F;
    public float collisionLifetimeLoss = 0.1F;
    public boolean collisionKill = false;
    public float collisionRadius = 0.08F;

    public boolean renderEnabled = true;
    public RenderMode renderMode = RenderMode.SPRITE;
    public Link texture = null;
    public BlendMode blendMode = BlendMode.ALPHA;
    public FacingMode facingMode = FacingMode.CAMERA;
    public float velocityStretch = 0.18F;
    public boolean lit = false;
    public boolean flipbookEnabled = false;
    public int flipbookCols = 1;
    public int flipbookRows = 1;
    public float flipbookFps = 12F;
    public boolean flipbookLoop = true;
    public boolean flipbookRandomStart = false;
    public int trailLength = 12;
    public float trailWidth = 0.12F;
    public VfxValue trailWidthCurve = VfxValue.presetLinearDown();
    public float lineTargetX = 0F;
    public float lineTargetY = 0F;
    public float lineTargetZ = 4F;
    public float lineWidth = 0.08F;
    public int lineSegments = 8;
    public float lineNoise = 0.15F;
    public String modelId = "";

    public boolean eventsEnabled = true;
    public final List<VfxEventRule> events = new ArrayList<>();

    public VfxEmitter copy()
    {
        VfxEmitter c = new VfxEmitter();

        c.id = this.id;
        c.name = this.name;
        c.enabled = this.enabled;
        c.solo = this.solo;
        c.localSpace = this.localSpace;
        c.delay = this.delay;
        c.duration = this.duration;
        c.looping = this.looping;
        c.maxParticles = this.maxParticles;

        c.spawnEnabled = this.spawnEnabled;
        c.triggeredOnly = this.triggeredOnly;
        c.spawnRate = this.spawnRate.copy();

        for (VfxBurst b : this.bursts)
        {
            c.bursts.add(b.copy());
        }

        c.initEnabled = this.initEnabled;
        c.shape = this.shape;
        c.shapeRadius = this.shapeRadius;
        c.shapeAngle = this.shapeAngle;
        c.shapeBoxX = this.shapeBoxX;
        c.shapeBoxY = this.shapeBoxY;
        c.shapeBoxZ = this.shapeBoxZ;
        c.shapeSurfaceOnly = this.shapeSurfaceOnly;
        c.modelBone = this.modelBone;
        c.modelSampleMode = this.modelSampleMode;
        c.inheritBoneVelocity = this.inheritBoneVelocity;
        c.lifetime = this.lifetime.copy();
        c.initialSpeed = this.initialSpeed.copy();
        c.velX = this.velX;
        c.velY = this.velY;
        c.velZ = this.velZ;
        c.velSpread = this.velSpread;
        c.initialSize = this.initialSize.copy();
        c.initialRotation = this.initialRotation.copy();
        c.angularVelocity = this.angularVelocity.copy();
        c.initialColor = this.initialColor.copy();

        c.updateEnabled = this.updateEnabled;
        c.gravity = this.gravity;
        c.drag = this.drag;
        c.windX = this.windX;
        c.windY = this.windY;
        c.windZ = this.windZ;
        c.turbulenceEnabled = this.turbulenceEnabled;
        c.turbulenceStrength = this.turbulenceStrength;
        c.turbulenceFrequency = this.turbulenceFrequency;
        c.turbulenceScrollSpeed = this.turbulenceScrollSpeed;
        c.vortexEnabled = this.vortexEnabled;
        c.vortexStrength = this.vortexStrength;
        c.vortexPull = this.vortexPull;
        c.attractorX = this.attractorX;
        c.attractorY = this.attractorY;
        c.attractorZ = this.attractorZ;
        c.sizeOverLifeEnabled = this.sizeOverLifeEnabled;
        c.sizeOverLife = this.sizeOverLife.copy();
        c.colorOverLifeEnabled = this.colorOverLifeEnabled;
        c.colorOverLife = this.colorOverLife.copy();
        c.rotationOverLifeEnabled = this.rotationOverLifeEnabled;
        c.rotationOverLife = this.rotationOverLife.copy();
        c.collisionEnabled = this.collisionEnabled;
        c.collisionBounce = this.collisionBounce;
        c.collisionFriction = this.collisionFriction;
        c.collisionLifetimeLoss = this.collisionLifetimeLoss;
        c.collisionKill = this.collisionKill;
        c.collisionRadius = this.collisionRadius;

        c.renderEnabled = this.renderEnabled;
        c.renderMode = this.renderMode;
        c.texture = this.texture;
        c.blendMode = this.blendMode;
        c.facingMode = this.facingMode;
        c.velocityStretch = this.velocityStretch;
        c.lit = this.lit;
        c.flipbookEnabled = this.flipbookEnabled;
        c.flipbookCols = this.flipbookCols;
        c.flipbookRows = this.flipbookRows;
        c.flipbookFps = this.flipbookFps;
        c.flipbookLoop = this.flipbookLoop;
        c.flipbookRandomStart = this.flipbookRandomStart;
        c.trailLength = this.trailLength;
        c.trailWidth = this.trailWidth;
        c.trailWidthCurve = this.trailWidthCurve.copy();
        c.lineTargetX = this.lineTargetX;
        c.lineTargetY = this.lineTargetY;
        c.lineTargetZ = this.lineTargetZ;
        c.lineWidth = this.lineWidth;
        c.lineSegments = this.lineSegments;
        c.lineNoise = this.lineNoise;
        c.modelId = this.modelId;

        c.eventsEnabled = this.eventsEnabled;

        for (VfxEventRule r : this.events)
        {
            c.events.add(r.copy());
        }

        return c;
    }

    public MapType toData()
    {
        MapType root = new MapType(false);

        root.putString("id", this.id);
        root.putString("name", this.name);
        root.putBool("enabled", this.enabled);
        root.putBool("solo", this.solo);
        root.putBool("local_space", this.localSpace);
        root.putFloat("delay", this.delay);
        root.putFloat("duration", this.duration);
        root.putBool("looping", this.looping);
        root.putInt("max_particles", this.maxParticles);

        MapType spawn = new MapType(false);

        spawn.putBool("enabled", this.spawnEnabled);
        spawn.putBool("triggered_only", this.triggeredOnly);
        spawn.put("rate", this.spawnRate.toData());

        ListType burstList = new ListType();

        for (VfxBurst b : this.bursts)
        {
            burstList.add(b.toData());
        }

        spawn.put("bursts", burstList);
        root.put("spawn", spawn);

        MapType init = new MapType(false);

        init.putBool("enabled", this.initEnabled);
        init.putString("shape", this.shape.id);
        init.putFloat("shape_radius", this.shapeRadius);
        init.putFloat("shape_angle", this.shapeAngle);
        init.putFloat("shape_box_x", this.shapeBoxX);
        init.putFloat("shape_box_y", this.shapeBoxY);
        init.putFloat("shape_box_z", this.shapeBoxZ);
        init.putBool("shape_surface_only", this.shapeSurfaceOnly);
        init.putString("model_bone", this.modelBone);
        init.putString("model_sample_mode", this.modelSampleMode.id);
        init.putFloat("inherit_bone_velocity", this.inheritBoneVelocity);
        init.put("lifetime", this.lifetime.toData());
        init.put("initial_speed", this.initialSpeed.toData());
        init.putFloat("vel_x", this.velX);
        init.putFloat("vel_y", this.velY);
        init.putFloat("vel_z", this.velZ);
        init.putFloat("vel_spread", this.velSpread);
        init.put("initial_size", this.initialSize.toData());
        init.put("initial_rotation", this.initialRotation.toData());
        init.put("angular_velocity", this.angularVelocity.toData());
        init.put("initial_color", this.initialColor.toData());
        root.put("init", init);

        MapType update = new MapType(false);

        update.putBool("enabled", this.updateEnabled);
        update.putFloat("gravity", this.gravity);
        update.putFloat("drag", this.drag);
        update.putFloat("wind_x", this.windX);
        update.putFloat("wind_y", this.windY);
        update.putFloat("wind_z", this.windZ);
        update.putBool("turbulence_enabled", this.turbulenceEnabled);
        update.putFloat("turbulence_strength", this.turbulenceStrength);
        update.putFloat("turbulence_frequency", this.turbulenceFrequency);
        update.putFloat("turbulence_scroll", this.turbulenceScrollSpeed);
        update.putBool("vortex_enabled", this.vortexEnabled);
        update.putFloat("vortex_strength", this.vortexStrength);
        update.putFloat("vortex_pull", this.vortexPull);
        update.putFloat("attractor_x", this.attractorX);
        update.putFloat("attractor_y", this.attractorY);
        update.putFloat("attractor_z", this.attractorZ);
        update.putBool("size_over_life_enabled", this.sizeOverLifeEnabled);
        update.put("size_over_life", this.sizeOverLife.toData());
        update.putBool("color_over_life_enabled", this.colorOverLifeEnabled);
        update.put("color_over_life", this.colorOverLife.toData());
        update.putBool("rotation_over_life_enabled", this.rotationOverLifeEnabled);
        update.put("rotation_over_life", this.rotationOverLife.toData());
        update.putBool("collision_enabled", this.collisionEnabled);
        update.putFloat("collision_bounce", this.collisionBounce);
        update.putFloat("collision_friction", this.collisionFriction);
        update.putFloat("collision_lifetime_loss", this.collisionLifetimeLoss);
        update.putBool("collision_kill", this.collisionKill);
        update.putFloat("collision_radius", this.collisionRadius);
        root.put("update", update);

        MapType render = new MapType(false);

        render.putBool("enabled", this.renderEnabled);
        render.putString("mode", this.renderMode.id);
        render.putString("texture", this.texture != null ? this.texture.toString() : "");
        render.putString("blend", this.blendMode.id);
        render.putString("facing", this.facingMode.id);
        render.putFloat("velocity_stretch", this.velocityStretch);
        render.putBool("lit", this.lit);
        render.putBool("flipbook_enabled", this.flipbookEnabled);
        render.putInt("flipbook_cols", this.flipbookCols);
        render.putInt("flipbook_rows", this.flipbookRows);
        render.putFloat("flipbook_fps", this.flipbookFps);
        render.putBool("flipbook_loop", this.flipbookLoop);
        render.putBool("flipbook_random_start", this.flipbookRandomStart);
        render.putInt("trail_length", this.trailLength);
        render.putFloat("trail_width", this.trailWidth);
        render.put("trail_width_curve", this.trailWidthCurve.toData());
        render.putFloat("line_target_x", this.lineTargetX);
        render.putFloat("line_target_y", this.lineTargetY);
        render.putFloat("line_target_z", this.lineTargetZ);
        render.putFloat("line_width", this.lineWidth);
        render.putInt("line_segments", this.lineSegments);
        render.putFloat("line_noise", this.lineNoise);
        render.putString("model_id", this.modelId);
        root.put("render", render);

        MapType eventsMap = new MapType(false);

        eventsMap.putBool("enabled", this.eventsEnabled);

        ListType eventList = new ListType();

        for (VfxEventRule rule : this.events)
        {
            eventList.add(rule.toData());
        }

        eventsMap.put("rules", eventList);
        root.put("events", eventsMap);

        return root;
    }

    public static VfxEmitter fromData(MapType root)
    {
        VfxEmitter e = new VfxEmitter();

        if (root == null)
        {
            return e;
        }

        e.id = root.getString("id", e.id);
        e.name = root.getString("name", e.name);
        e.enabled = root.getBool("enabled", true);
        e.solo = root.getBool("solo", false);
        e.localSpace = root.getBool("local_space", false);
        e.delay = root.getFloat("delay", 0F);
        e.duration = Math.max(0.05F, root.getFloat("duration", 3F));
        e.looping = root.getBool("looping", true);
        e.maxParticles = Math.max(1, root.getInt("max_particles", 500));

        if (root.has("spawn", BaseType.TYPE_MAP))
        {
            MapType spawn = root.getMap("spawn");

            e.spawnEnabled = spawn.getBool("enabled", true);
            e.triggeredOnly = spawn.getBool("triggered_only", false);
            e.spawnRate = VfxValue.fromData(spawn.get("rate"), e.spawnRate);

            if (spawn.has("bursts", BaseType.TYPE_LIST))
            {
                for (BaseType item : spawn.getList("bursts"))
                {
                    if (item.isMap())
                    {
                        e.bursts.add(VfxBurst.fromData(item.asMap()));
                    }
                }
            }
        }

        if (root.has("init", BaseType.TYPE_MAP))
        {
            MapType init = root.getMap("init");

            e.initEnabled = init.getBool("enabled", true);
            e.shape = Shape.fromId(init.getString("shape", "point"));
            e.shapeRadius = init.getFloat("shape_radius", 0.5F);
            e.shapeAngle = init.getFloat("shape_angle", 25F);
            e.shapeBoxX = init.getFloat("shape_box_x", 1F);
            e.shapeBoxY = init.getFloat("shape_box_y", 1F);
            e.shapeBoxZ = init.getFloat("shape_box_z", 1F);
            e.shapeSurfaceOnly = init.getBool("shape_surface_only", false);
            e.modelBone = init.getString("model_bone", "");
            e.modelSampleMode = ModelSampleMode.fromId(init.getString("model_sample_mode", "bone_volume"));
            e.inheritBoneVelocity = init.getFloat("inherit_bone_velocity", 0F);
            e.lifetime = VfxValue.fromData(init.get("lifetime"), e.lifetime);
            e.initialSpeed = VfxValue.fromData(init.get("initial_speed"), e.initialSpeed);
            e.velX = init.getFloat("vel_x", 0F);
            e.velY = init.getFloat("vel_y", 1F);
            e.velZ = init.getFloat("vel_z", 0F);
            e.velSpread = init.getFloat("vel_spread", 0.2F);
            e.initialSize = VfxValue.fromData(init.get("initial_size"), e.initialSize);
            e.initialRotation = VfxValue.fromData(init.get("initial_rotation"), e.initialRotation);
            e.angularVelocity = VfxValue.fromData(init.get("angular_velocity"), e.angularVelocity);

            if (init.has("initial_color", BaseType.TYPE_MAP))
            {
                e.initialColor = VfxColorGradient.fromData(init.getMap("initial_color"), e.initialColor);
            }
        }

        if (root.has("update", BaseType.TYPE_MAP))
        {
            MapType update = root.getMap("update");

            e.updateEnabled = update.getBool("enabled", true);
            e.gravity = update.getFloat("gravity", -9.8F);
            e.drag = Math.max(0F, update.getFloat("drag", 0.1F));
            e.windX = update.getFloat("wind_x", 0F);
            e.windY = update.getFloat("wind_y", 0F);
            e.windZ = update.getFloat("wind_z", 0F);
            e.turbulenceEnabled = update.getBool("turbulence_enabled", false);
            e.turbulenceStrength = update.getFloat("turbulence_strength", 0.5F);
            e.turbulenceFrequency = update.getFloat("turbulence_frequency", 1.5F);
            e.turbulenceScrollSpeed = update.getFloat("turbulence_scroll", 0.5F);
            e.vortexEnabled = update.getBool("vortex_enabled", false);
            e.vortexStrength = update.getFloat("vortex_strength", 2.0F);
            e.vortexPull = update.getFloat("vortex_pull", 0.5F);
            e.attractorX = update.getFloat("attractor_x", 0F);
            e.attractorY = update.getFloat("attractor_y", 0F);
            e.attractorZ = update.getFloat("attractor_z", 0F);
            e.sizeOverLifeEnabled = update.getBool("size_over_life_enabled", true);
            e.sizeOverLife = VfxValue.fromData(update.get("size_over_life"), e.sizeOverLife);
            e.colorOverLifeEnabled = update.getBool("color_over_life_enabled", true);

            if (update.has("color_over_life", BaseType.TYPE_MAP))
            {
                e.colorOverLife = VfxColorGradient.fromData(update.getMap("color_over_life"), e.colorOverLife);
            }

            e.rotationOverLifeEnabled = update.getBool("rotation_over_life_enabled", false);
            e.rotationOverLife = VfxValue.fromData(update.get("rotation_over_life"), e.rotationOverLife);
            e.collisionEnabled = update.getBool("collision_enabled", false);
            e.collisionBounce = update.getFloat("collision_bounce", 0.5F);
            e.collisionFriction = update.getFloat("collision_friction", 0.2F);
            e.collisionLifetimeLoss = update.getFloat("collision_lifetime_loss", 0.1F);
            e.collisionKill = update.getBool("collision_kill", false);
            e.collisionRadius = Math.max(0.01F, update.getFloat("collision_radius", 0.08F));
        }

        if (root.has("render", BaseType.TYPE_MAP))
        {
            MapType render = root.getMap("render");

            e.renderEnabled = render.getBool("enabled", true);
            e.renderMode = RenderMode.fromId(render.getString("mode", "sprite"));

            String tex = render.getString("texture", "");

            e.texture = tex.isEmpty() ? null : Link.create(tex);
            e.blendMode = BlendMode.fromId(render.getString("blend", "alpha"));
            e.facingMode = FacingMode.fromId(render.getString("facing", "camera"));
            e.velocityStretch = render.getFloat("velocity_stretch", 0.18F);
            e.lit = render.getBool("lit", false);
            e.flipbookEnabled = render.getBool("flipbook_enabled", false);

            if (e.texture != null && !e.flipbookEnabled && Link.assets("textures/default_particles.png").equals(e.texture))
            {
                e.texture = null;
            }
            e.flipbookCols = Math.max(1, render.getInt("flipbook_cols", 1));
            e.flipbookRows = Math.max(1, render.getInt("flipbook_rows", 1));
            e.flipbookFps = Math.max(0.1F, render.getFloat("flipbook_fps", 12F));
            e.flipbookLoop = render.getBool("flipbook_loop", true);
            e.flipbookRandomStart = render.getBool("flipbook_random_start", false);
            e.trailLength = Math.max(2, render.getInt("trail_length", 12));
            e.trailWidth = Math.max(0.005F, render.getFloat("trail_width", 0.12F));
            e.trailWidthCurve = VfxValue.fromData(render.get("trail_width_curve"), e.trailWidthCurve);
            e.lineTargetX = render.getFloat("line_target_x", 0F);
            e.lineTargetY = render.getFloat("line_target_y", 0F);
            e.lineTargetZ = render.getFloat("line_target_z", 4F);
            e.lineWidth = Math.max(0.005F, render.getFloat("line_width", 0.08F));
            e.lineSegments = Math.max(1, render.getInt("line_segments", 8));
            e.lineNoise = render.getFloat("line_noise", 0.15F);
            e.modelId = render.getString("model_id", "");
        }

        if (root.has("events", BaseType.TYPE_MAP))
        {
            MapType eventsMap = root.getMap("events");

            e.eventsEnabled = eventsMap.getBool("enabled", true);

            if (eventsMap.has("rules", BaseType.TYPE_LIST))
            {
                for (BaseType item : eventsMap.getList("rules"))
                {
                    if (item.isMap())
                    {
                        e.events.add(VfxEventRule.fromData(item.asMap()));
                    }
                }
            }
        }

        return e;
    }
}
