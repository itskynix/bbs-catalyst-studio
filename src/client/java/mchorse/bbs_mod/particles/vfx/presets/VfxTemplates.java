package mchorse.bbs_mod.particles.vfx.presets;

import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxColorGradient;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxEventRule;
import mchorse.bbs_mod.particles.vfx.data.VfxNamespace;
import mchorse.bbs_mod.particles.vfx.data.VfxParameter;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.data.VfxValue;

public final class VfxTemplates
{
    public enum Category
    {
        ALL("all"),
        NATURE("nature"),
        FIRE("fire"),
        MAGIC("magic");

        public final String id;

        Category(String id)
        {
            this.id = id;
        }
    }

    public enum Template
    {
        EMPTY("empty", Category.ALL),
        FIRE("fire", Category.FIRE),
        SMOKE("smoke", Category.NATURE),
        SPARK_EXPLOSION("spark_explosion", Category.FIRE),
        RAIN("rain", Category.NATURE),
        SNOW("snow", Category.NATURE),
        MAGIC_AURA("magic_aura", Category.MAGIC),
        LASER_BEAM("laser_beam", Category.MAGIC),
        TRAIL_PROJECTILE("trail_projectile", Category.MAGIC);

        public final String id;
        public final Category category;

        Template(String id, Category category)
        {
            this.id = id;
            this.category = category;
        }
    }

    private VfxTemplates()
    {}

    public static VfxSystem create(Template template, String name)
    {
        VfxSystem sys = switch (template)
        {
            case EMPTY -> createEmpty();
            case FIRE -> createFire();
            case SMOKE -> createSmoke();
            case SPARK_EXPLOSION -> createSparkExplosion();
            case RAIN -> createRain();
            case SNOW -> createSnow();
            case MAGIC_AURA -> createMagicAura();
            case LASER_BEAM -> createLaserBeam();
            case TRAIL_PROJECTILE -> createTrailProjectile();
        };

        if (name != null && !name.isEmpty())
        {
            sys.name = name;
        }

        return sys;
    }

    private static VfxSystem createEmpty()
    {
        VfxSystem sys = VfxSystem.createDefault();
        VfxEmitter e = sys.emitters.get(0);

        e.id = "main";
        e.name = "Yayıcı 1";
        e.gravity = -2.0F;
        e.colorOverLife = VfxColorGradient.gradient(
            new VfxColorGradient.Stop(0F, 1F, 1F, 1F, 1F),
            new VfxColorGradient.Stop(1F, 0.7F, 0.9F, 1F, 0F)
        );

        return sys;
    }

    private static VfxSystem createFire()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "fire";
        sys.duration = 4F;
        sys.looping = true;
        sys.maxParticles = 1200;
        sys.parameters.add(new VfxParameter(1, "Şiddet", 1.0F, 0.1F, 5.0F));

        VfxEmitter flame = new VfxEmitter();
        flame.id = "flame";
        flame.name = "Alev Çekirdeği";
        flame.maxParticles = 400;
        flame.spawnRate = VfxValue.param(VfxNamespace.USER_1, 35F, 0F);
        flame.shape = VfxEmitter.Shape.DISC;
        flame.shapeRadius = 0.28F;
        flame.lifetime = VfxValue.range(0.45F, 0.85F);
        flame.initialSpeed = VfxValue.range(1.2F, 2.3F);
        flame.velSpread = 0.25F;
        flame.initialSize = VfxValue.range(0.24F, 0.42F);
        flame.gravity = 1.4F;
        flame.drag = 0.6F;
        flame.turbulenceEnabled = true;
        flame.turbulenceStrength = 1.6F;
        flame.turbulenceFrequency = 2.0F;
        flame.sizeOverLife = VfxValue.presetBell();
        flame.colorOverLife = VfxColorGradient.fire();
        flame.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        VfxEmitter smoke = new VfxEmitter();
        smoke.id = "smoke";
        smoke.name = "Duman";
        smoke.maxParticles = 300;
        smoke.spawnRate = VfxValue.constant(14F);
        smoke.shape = VfxEmitter.Shape.SPHERE;
        smoke.shapeRadius = 0.35F;
        smoke.lifetime = VfxValue.range(1.4F, 2.2F);
        smoke.initialSpeed = VfxValue.range(0.8F, 1.5F);
        smoke.velY = 1.0F;
        smoke.velSpread = 0.3F;
        smoke.initialSize = VfxValue.range(0.35F, 0.55F);
        smoke.gravity = 0.4F;
        smoke.drag = 0.4F;
        smoke.turbulenceEnabled = true;
        smoke.turbulenceStrength = 1.2F;
        smoke.sizeOverLife = VfxValue.curve(0F, 0.5F, 0.6F, 1.4F, 1F, 2.0F);
        smoke.colorOverLife = VfxColorGradient.smoke();
        smoke.blendMode = VfxEmitter.BlendMode.ALPHA;

        VfxEmitter embers = new VfxEmitter();
        embers.id = "embers";
        embers.name = "Közler";
        embers.maxParticles = 200;
        embers.spawnRate = VfxValue.constant(18F);
        embers.shape = VfxEmitter.Shape.DISC;
        embers.shapeRadius = 0.35F;
        embers.lifetime = VfxValue.range(0.9F, 1.8F);
        embers.initialSpeed = VfxValue.range(1.8F, 3.6F);
        embers.velSpread = 0.5F;
        embers.initialSize = VfxValue.range(0.05F, 0.09F);
        embers.gravity = 0.8F;
        embers.turbulenceEnabled = true;
        embers.turbulenceStrength = 3.2F;
        embers.turbulenceFrequency = 2.5F;
        embers.sizeOverLife = VfxValue.presetLinearDown();
        embers.colorOverLife = VfxColorGradient.fire();
        embers.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        sys.emitters.add(flame);
        sys.emitters.add(smoke);
        sys.emitters.add(embers);

        return sys;
    }

    private static VfxSystem createSmoke()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "smoke";
        sys.duration = 4F;
        sys.looping = true;

        VfxEmitter smoke = new VfxEmitter();
        smoke.id = "smoke";
        smoke.name = "Duman Sütunu";
        smoke.spawnRate = VfxValue.constant(22F);
        smoke.shape = VfxEmitter.Shape.DISC;
        smoke.shapeRadius = 0.4F;
        smoke.lifetime = VfxValue.range(1.8F, 2.8F);
        smoke.initialSpeed = VfxValue.range(0.9F, 1.6F);
        smoke.velSpread = 0.25F;
        smoke.initialSize = VfxValue.range(0.32F, 0.55F);
        smoke.gravity = 0.2F;
        smoke.drag = 0.35F;
        smoke.windX = 0.4F;
        smoke.turbulenceEnabled = true;
        smoke.turbulenceStrength = 1.4F;
        smoke.turbulenceFrequency = 1.2F;
        smoke.sizeOverLife = VfxValue.curve(0F, 0.4F, 0.5F, 1.3F, 1F, 2.2F);
        smoke.colorOverLife = VfxColorGradient.smoke();
        smoke.blendMode = VfxEmitter.BlendMode.ALPHA;

        sys.emitters.add(smoke);

        return sys;
    }

    private static VfxSystem createSparkExplosion()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "spark_explosion";
        sys.duration = 3.0F;
        sys.looping = true;
        sys.parameters.add(new VfxParameter(1, "Şiddet", 1.0F, 0.2F, 5.0F));

        VfxEmitter sparks = new VfxEmitter();
        sparks.id = "sparks";
        sparks.name = "Kıvılcımlar";
        sparks.duration = 2.5F;
        sparks.maxParticles = 600;
        sparks.spawnRate = VfxValue.constant(0F);
        sparks.bursts.add(new VfxBurst(0.05F, 75, 1, 1.0F, 1.0F));
        sparks.shape = VfxEmitter.Shape.SPHERE;
        sparks.shapeRadius = 0.25F;
        sparks.lifetime = VfxValue.range(0.7F, 1.4F);
        sparks.initialSpeed = VfxValue.range(4.0F, 8.0F);
        sparks.velY = 0.65F;
        sparks.velSpread = 1.0F;
        sparks.initialSize = VfxValue.range(0.10F, 0.16F);
        sparks.gravity = -9.8F;
        sparks.drag = 0.3F;
        sparks.turbulenceEnabled = true;
        sparks.turbulenceStrength = 0.6F;
        sparks.sizeOverLife = VfxValue.presetLinearDown();
        sparks.colorOverLife = VfxColorGradient.fire();
        sparks.collisionEnabled = true;
        sparks.collisionBounce = 0.55F;
        sparks.collisionFriction = 0.2F;
        sparks.collisionLifetimeLoss = 0.15F;
        sparks.facingMode = VfxEmitter.FacingMode.VELOCITY_STRETCHED;
        sparks.velocityStretch = 0.22F;
        sparks.blendMode = VfxEmitter.BlendMode.ADDITIVE;
        sparks.events.add(new VfxEventRule(VfxEventRule.Trigger.ON_COLLISION, "impact_smoke", 2, 0.2F, 0.5F));

        VfxEmitter flash = new VfxEmitter();
        flash.id = "core_flash";
        flash.name = "Alev Çekirdeği";
        flash.duration = 2.5F;
        flash.spawnRate = VfxValue.constant(0F);
        flash.bursts.add(new VfxBurst(0.05F, 18, 1, 1.0F, 1.0F));
        flash.shape = VfxEmitter.Shape.SPHERE;
        flash.shapeRadius = 0.2F;
        flash.lifetime = VfxValue.range(0.25F, 0.45F);
        flash.initialSpeed = VfxValue.range(0.5F, 1.4F);
        flash.velSpread = 1.0F;
        flash.initialSize = VfxValue.range(0.45F, 0.75F);
        flash.gravity = 0F;
        flash.sizeOverLife = VfxValue.presetBell();
        flash.colorOverLife = VfxColorGradient.fire();
        flash.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        VfxEmitter impactSmoke = new VfxEmitter();
        impactSmoke.id = "impact_smoke";
        impactSmoke.name = "Duman Bulutu";
        impactSmoke.triggeredOnly = true;
        impactSmoke.maxParticles = 300;
        impactSmoke.lifetime = VfxValue.range(0.5F, 1.0F);
        impactSmoke.initialSpeed = VfxValue.range(0.2F, 0.6F);
        impactSmoke.initialSize = VfxValue.range(0.18F, 0.30F);
        impactSmoke.gravity = 0.8F;
        impactSmoke.drag = 1.2F;
        impactSmoke.sizeOverLife = VfxValue.presetLinearUp();
        impactSmoke.colorOverLife = VfxColorGradient.smoke();
        impactSmoke.blendMode = VfxEmitter.BlendMode.ALPHA;

        sys.emitters.add(sparks);
        sys.emitters.add(flash);
        sys.emitters.add(impactSmoke);

        return sys;
    }

    private static VfxSystem createRain()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "rain";
        sys.duration = 4F;
        sys.looping = true;

        VfxEmitter rain = new VfxEmitter();
        rain.id = "rain";
        rain.name = "Yağmur Damlaları";
        rain.maxParticles = 1200;
        rain.spawnRate = VfxValue.constant(160F);
        rain.shape = VfxEmitter.Shape.BOX;
        rain.shapeBoxX = 6F;
        rain.shapeBoxY = 0.2F;
        rain.shapeBoxZ = 6F;
        rain.lifetime = VfxValue.range(0.8F, 1.2F);
        rain.initialSpeed = VfxValue.range(9.0F, 12.0F);
        rain.velX = 0.08F;
        rain.velY = -1.0F;
        rain.velZ = 0F;
        rain.velSpread = 0.03F;
        rain.initialSize = VfxValue.constant(0.06F);
        rain.gravity = -14.0F;
        rain.drag = 0F;
        rain.sizeOverLifeEnabled = false;
        rain.colorOverLife = VfxColorGradient.solid(0.55F, 0.82F, 1.0F, 0.72F);
        rain.collisionEnabled = true;
        rain.collisionKill = true;
        rain.facingMode = VfxEmitter.FacingMode.VELOCITY_STRETCHED;
        rain.velocityStretch = 0.35F;
        rain.blendMode = VfxEmitter.BlendMode.ALPHA;
        rain.events.add(new VfxEventRule(VfxEventRule.Trigger.ON_COLLISION, "splash", 2, 0.0F, 0.4F));

        VfxEmitter splash = new VfxEmitter();
        splash.id = "splash";
        splash.name = "Sıçrama";
        splash.triggeredOnly = true;
        splash.maxParticles = 400;
        splash.lifetime = VfxValue.range(0.18F, 0.32F);
        splash.initialSpeed = VfxValue.range(0.8F, 1.6F);
        splash.initialSize = VfxValue.constant(0.08F);
        splash.gravity = -6.0F;
        splash.colorOverLife = VfxColorGradient.electric();
        splash.blendMode = VfxEmitter.BlendMode.ALPHA;

        sys.emitters.add(rain);
        sys.emitters.add(splash);

        return sys;
    }

    private static VfxSystem createSnow()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "snow";
        sys.duration = 5F;
        sys.looping = true;

        VfxEmitter snow = new VfxEmitter();
        snow.id = "snow";
        snow.name = "Kar Taneleri";
        snow.maxParticles = 800;
        snow.spawnRate = VfxValue.constant(55F);
        snow.shape = VfxEmitter.Shape.BOX;
        snow.shapeBoxX = 6F;
        snow.shapeBoxY = 0.3F;
        snow.shapeBoxZ = 6F;
        snow.lifetime = VfxValue.range(2.5F, 4.0F);
        snow.initialSpeed = VfxValue.range(0.6F, 1.2F);
        snow.velY = -1.0F;
        snow.velSpread = 0.15F;
        snow.initialSize = VfxValue.range(0.08F, 0.15F);
        snow.gravity = -0.7F;
        snow.drag = 0.5F;
        snow.windX = 0.5F;
        snow.turbulenceEnabled = true;
        snow.turbulenceStrength = 1.6F;
        snow.turbulenceFrequency = 0.9F;
        snow.sizeOverLife = VfxValue.presetBell();
        snow.colorOverLife = VfxColorGradient.gradient(
            new VfxColorGradient.Stop(0F, 0.92F, 0.97F, 1F, 0F),
            new VfxColorGradient.Stop(0.2F, 0.96F, 0.99F, 1F, 0.9F),
            new VfxColorGradient.Stop(0.85F, 0.92F, 0.97F, 1F, 0.85F),
            new VfxColorGradient.Stop(1F, 0.90F, 0.96F, 1F, 0F)
        );

        sys.emitters.add(snow);

        return sys;
    }

    private static VfxSystem createMagicAura()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "magic_aura";
        sys.duration = 4F;
        sys.looping = true;
        sys.parameters.add(new VfxParameter(1, "Enerji Gücü", 1.0F, 0.1F, 4.0F));

        VfxEmitter aura = new VfxEmitter();
        aura.id = "aura";
        aura.name = "Enerji Halkası";
        aura.maxParticles = 600;
        aura.spawnRate = VfxValue.param(VfxNamespace.USER_1, 45F, 0F);
        aura.shape = VfxEmitter.Shape.DISC;
        aura.shapeRadius = 0.9F;
        aura.shapeSurfaceOnly = true;
        aura.lifetime = VfxValue.range(1.0F, 1.8F);
        aura.initialSpeed = VfxValue.range(0.4F, 0.9F);
        aura.velY = 1.0F;
        aura.velSpread = 0.15F;
        aura.initialSize = VfxValue.range(0.10F, 0.22F);
        aura.gravity = 0.3F;
        aura.drag = 0.2F;
        aura.vortexEnabled = true;
        aura.vortexStrength = 4.5F;
        aura.vortexPull = 1.2F;
        aura.attractorY = 1.2F;
        aura.sizeOverLife = VfxValue.presetBell();
        aura.colorOverLife = VfxColorGradient.magic();
        aura.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        sys.emitters.add(aura);

        return sys;
    }

    private static VfxSystem createLaserBeam()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "laser_beam";
        sys.duration = 3F;
        sys.looping = true;

        VfxEmitter beam = new VfxEmitter();
        beam.id = "beam";
        beam.name = "Enerji Işını";
        beam.localSpace = true;
        beam.spawnRate = VfxValue.constant(10F);
        beam.shape = VfxEmitter.Shape.POINT;
        beam.lifetime = VfxValue.constant(0.35F);
        beam.initialSpeed = VfxValue.constant(0F);
        beam.initialSize = VfxValue.constant(0.18F);
        beam.gravity = 0F;
        beam.sizeOverLife = VfxValue.presetBell();
        beam.colorOverLife = VfxColorGradient.electric();
        beam.renderMode = VfxEmitter.RenderMode.LINE;
        beam.lineTargetX = 0F;
        beam.lineTargetY = 0F;
        beam.lineTargetZ = 4.5F;
        beam.lineWidth = 0.12F;
        beam.lineSegments = 12;
        beam.lineNoise = 0.14F;
        beam.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        sys.emitters.add(beam);

        return sys;
    }

    private static VfxSystem createTrailProjectile()
    {
        VfxSystem sys = new VfxSystem();

        sys.name = "trail_projectile";
        sys.duration = 3F;
        sys.looping = true;

        VfxEmitter orb = new VfxEmitter();
        orb.id = "orb_trail";
        orb.name = "İzli Mermiler";
        orb.maxParticles = 150;
        orb.spawnRate = VfxValue.constant(6F);
        orb.shape = VfxEmitter.Shape.SPHERE;
        orb.shapeRadius = 0.15F;
        orb.lifetime = VfxValue.range(0.9F, 1.4F);
        orb.initialSpeed = VfxValue.range(4.5F, 6.5F);
        orb.velX = 0.5F;
        orb.velY = 0.7F;
        orb.velZ = 0.2F;
        orb.velSpread = 0.65F;
        orb.initialSize = VfxValue.constant(0.16F);
        orb.gravity = -4.5F;
        orb.turbulenceEnabled = true;
        orb.turbulenceStrength = 2.5F;
        orb.sizeOverLife = VfxValue.presetLinearDown();
        orb.colorOverLife = VfxColorGradient.electric();
        orb.renderMode = VfxEmitter.RenderMode.TRAIL;
        orb.trailLength = 16;
        orb.trailWidth = 0.14F;
        orb.trailWidthCurve = VfxValue.presetLinearDown();
        orb.blendMode = VfxEmitter.BlendMode.ADDITIVE;
        orb.events.add(new VfxEventRule(VfxEventRule.Trigger.ON_DEATH, "end_sparks", 8, 0.35F, 1.0F));

        VfxEmitter endSparks = new VfxEmitter();
        endSparks.id = "end_sparks";
        endSparks.name = "Bitiş Kıvılcımları";
        endSparks.triggeredOnly = true;
        endSparks.maxParticles = 300;
        endSparks.lifetime = VfxValue.range(0.35F, 0.7F);
        endSparks.initialSpeed = VfxValue.range(1.5F, 3.0F);
        endSparks.initialSize = VfxValue.constant(0.09F);
        endSparks.gravity = -8.0F;
        endSparks.colorOverLife = VfxColorGradient.electric();
        endSparks.blendMode = VfxEmitter.BlendMode.ADDITIVE;

        sys.emitters.add(orb);
        sys.emitters.add(endSparks);

        return sys;
    }
}
