package mchorse.bbs_mod.particles.vfx.presets;

import mchorse.bbs_mod.particles.ParticleMaterial;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.components.appearance.ParticleComponentAppearanceBillboard;
import mchorse.bbs_mod.particles.components.appearance.ParticleComponentAppearanceLighting;
import mchorse.bbs_mod.particles.components.appearance.ParticleComponentAppearanceTinting;
import mchorse.bbs_mod.particles.components.expiration.ParticleComponentParticleLifetime;
import mchorse.bbs_mod.particles.components.lifetime.ParticleComponentLifetimeLooping;
import mchorse.bbs_mod.particles.components.lifetime.ParticleComponentLifetimeOnce;
import mchorse.bbs_mod.particles.components.meta.ParticleComponentLocalSpace;
import mchorse.bbs_mod.particles.components.motion.ParticleComponentInitialSpeed;
import mchorse.bbs_mod.particles.components.motion.ParticleComponentInitialSpin;
import mchorse.bbs_mod.particles.components.motion.ParticleComponentMotionCollision;
import mchorse.bbs_mod.particles.components.motion.ParticleComponentMotionDynamic;
import mchorse.bbs_mod.particles.components.rate.ParticleComponentRateInstant;
import mchorse.bbs_mod.particles.components.rate.ParticleComponentRateSteady;
import mchorse.bbs_mod.particles.components.shape.ParticleComponentShapeBox;
import mchorse.bbs_mod.particles.components.shape.ParticleComponentShapeDisc;
import mchorse.bbs_mod.particles.components.shape.ParticleComponentShapeSphere;
import mchorse.bbs_mod.particles.emitter.Particle;
import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxColorGradient;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.data.VfxValue;

public final class LegacyParticleConverter
{
    private LegacyParticleConverter()
    {}

    public static VfxSystem convert(ParticleScheme legacy)
    {
        if (legacy == null)
        {
            return VfxSystem.createDefault();
        }

        if (legacy.isVfx())
        {
            return legacy.vfxSystem.copy();
        }

        VfxSystem sys = new VfxSystem();
        VfxEmitter e = new VfxEmitter();

        sys.name = legacy.identifier != null && !legacy.identifier.isEmpty() ? legacy.identifier : "converted_vfx";
        e.id = "emitter_1";
        e.name = "Dönüştürülen Yayıcı";

        if (legacy.texture != null)
        {
            e.texture = legacy.texture;
        }

        e.blendMode = VfxEmitter.BlendMode.ALPHA;

        ParticleComponentLocalSpace local = legacy.get(ParticleComponentLocalSpace.class);

        if (local != null)
        {
            e.localSpace = local.position && local.rotation;
        }

        ParticleComponentLifetimeLooping loop = legacy.get(ParticleComponentLifetimeLooping.class);
        ParticleComponentLifetimeOnce once = legacy.get(ParticleComponentLifetimeOnce.class);

        if (loop != null)
        {
            e.looping = true;
            e.duration = Math.max(0.1F, (float) loop.activeTime.get());
        }
        else if (once != null)
        {
            e.looping = false;
            e.duration = Math.max(0.1F, (float) once.activeTime.get());
        }

        sys.duration = e.duration;
        sys.looping = e.looping;

        ParticleComponentRateSteady steady = legacy.get(ParticleComponentRateSteady.class);
        ParticleComponentRateInstant instant = legacy.get(ParticleComponentRateInstant.class);

        if (steady != null)
        {
            float rate = Math.max(0.1F, (float) steady.spawnRate.get());
            int maxP = Math.max(10, Math.min(2000, (int) steady.particles.get()));

            e.spawnRate = VfxValue.constant(rate);
            e.maxParticles = maxP;
        }
        else if (instant != null)
        {
            int count = Math.max(1, Math.min(500, (int) instant.particles.get()));

            e.spawnRate = VfxValue.constant(0F);
            e.bursts.add(new VfxBurst(0F, count, 1, 1F, 1F));
            e.maxParticles = Math.max(count, 200);
        }

        ParticleComponentShapeSphere sphere = legacy.get(ParticleComponentShapeSphere.class);
        ParticleComponentShapeBox box = legacy.get(ParticleComponentShapeBox.class);
        ParticleComponentShapeDisc disc = legacy.get(ParticleComponentShapeDisc.class);

        if (sphere != null)
        {
            e.shape = VfxEmitter.Shape.SPHERE;
            e.shapeRadius = Math.max(0.05F, (float) sphere.radius.get());
            e.shapeSurfaceOnly = sphere.surface;
        }
        else if (box != null)
        {
            e.shape = VfxEmitter.Shape.BOX;
            e.shapeBoxX = Math.max(0.1F, Math.abs((float) box.halfDimensions[0].get()) * 2F);
            e.shapeBoxY = Math.max(0.1F, Math.abs((float) box.halfDimensions[1].get()) * 2F);
            e.shapeBoxZ = Math.max(0.1F, Math.abs((float) box.halfDimensions[2].get()) * 2F);
            e.shapeSurfaceOnly = box.surface;
        }
        else if (disc != null)
        {
            e.shape = VfxEmitter.Shape.DISC;
            e.shapeRadius = Math.max(0.05F, (float) disc.radius.get());
            e.shapeSurfaceOnly = disc.surface;
        }
        else
        {
            e.shape = VfxEmitter.Shape.POINT;
        }

        ParticleComponentParticleLifetime pLife = legacy.get(ParticleComponentParticleLifetime.class);

        if (pLife != null)
        {
            float lt = Math.max(0.1F, (float) pLife.expression.get());

            e.lifetime = VfxValue.constant(lt);
        }

        ParticleComponentInitialSpeed speed = legacy.get(ParticleComponentInitialSpeed.class);

        if (speed != null)
        {
            e.initialSpeed = VfxValue.constant((float) speed.speed.get());

            if (speed.direction != null && speed.direction.length >= 3)
            {
                e.velX = (float) speed.direction[0].get();
                e.velY = (float) speed.direction[1].get();
                e.velZ = (float) speed.direction[2].get();
            }
        }

        ParticleComponentInitialSpin spin = legacy.get(ParticleComponentInitialSpin.class);

        if (spin != null)
        {
            e.initialRotation = VfxValue.constant((float) spin.rotation.get());
            e.angularVelocity = VfxValue.constant((float) spin.rate.get());
        }

        ParticleComponentMotionDynamic dynamic = legacy.get(ParticleComponentMotionDynamic.class);

        if (dynamic != null)
        {
            e.windX = (float) dynamic.motionAcceleration[0].get();
            e.gravity = (float) dynamic.motionAcceleration[1].get();
            e.windZ = (float) dynamic.motionAcceleration[2].get();
            e.drag = Math.max(0F, (float) dynamic.motionDrag.get());
        }

        ParticleComponentMotionCollision collision = legacy.get(ParticleComponentMotionCollision.class);

        if (collision != null)
        {
            e.collisionEnabled = true;
            e.collisionBounce = collision.bounciness;
            e.collisionFriction = collision.collisionDrag;
            e.collisionRadius = Math.max(0.01F, collision.radius);
            e.collisionKill = collision.expireOnImpact;
        }

        ParticleComponentAppearanceBillboard billboard = legacy.get(ParticleComponentAppearanceBillboard.class);

        if (billboard != null)
        {
            float sz = Math.max(0.05F, (float) billboard.sizeW.get() * 2F);

            e.initialSize = VfxValue.constant(sz);
            e.sizeOverLifeEnabled = false;
            e.flipbookEnabled = billboard.flipbook;
            e.flipbookFps = Math.max(1F, billboard.fps);
            e.flipbookLoop = billboard.loop;
        }

        e.lit = legacy.get(ParticleComponentAppearanceLighting.class) != null;

        ParticleComponentAppearanceTinting tinting = legacy.get(ParticleComponentAppearanceTinting.class);

        if (tinting != null && tinting.color != null)
        {
            Particle dummy = new Particle(0, 0F);

            dummy.lifetime = 20;
            dummy.age = 0;
            tinting.color.compute(dummy);
            VfxColorGradient.Stop s0 = new VfxColorGradient.Stop(0F, dummy.r, dummy.g, dummy.b, dummy.a);

            dummy.age = 10;
            tinting.color.compute(dummy);
            VfxColorGradient.Stop s1 = new VfxColorGradient.Stop(0.5F, dummy.r, dummy.g, dummy.b, dummy.a);

            dummy.age = 20;
            tinting.color.compute(dummy);
            VfxColorGradient.Stop s2 = new VfxColorGradient.Stop(1F, dummy.r, dummy.g, dummy.b, dummy.a);

            e.colorOverLife = VfxColorGradient.gradient(s0, s1, s2);
            e.colorOverLifeEnabled = true;
        }
        else
        {
            e.colorOverLifeEnabled = false;
        }

        sys.emitters.add(e);

        return sys;
    }
}
