package mchorse.bbs_mod.particles.vfx.runtime;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxEventRule;
import mchorse.bbs_mod.particles.vfx.data.VfxNamespace;
import mchorse.bbs_mod.particles.vfx.data.VfxParameter;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.data.VfxValue;
import mchorse.bbs_mod.resources.Link;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix3f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class VfxRunner
{
    private static final float FIXED_STEP = 1.0F / 20.0F;
    private static final int MAX_PREWARM_STEPS = 200;

    public VfxSystem system;
    public final List<VfxEmitterState> states = new ArrayList<>();
    public final VfxEventQueue eventQueue = new VfxEventQueue();
    public final VfxRandom random = new VfxRandom();

    public World world;
    public ModelInstance parentModel;
    public Link textureOverride;

    public final Vector3d worldPos = new Vector3d();
    public final Vector3d prevWorldPos = new Vector3d();
    public final Vector3f systemVelocity = new Vector3f();
    public final Matrix3f worldRotation = new Matrix3f();

    public final float[] userParams = new float[6];
    public float systemAge;
    public int activeSeed;
    public boolean paused;
    public boolean spawnPaused;
    public boolean previewGroundCollision;

    private final float[] tempPos = new float[3];
    private final float[] tempCurl = new float[3];
    private final Vector3f tempVec = new Vector3f();
    private boolean hasPrevPos;
    private boolean anySolo;

    public void setSystem(VfxSystem system, int seedOverride)
    {
        this.setSystem(system, seedOverride, 0F);
    }

    public void setSystem(VfxSystem system, int seedOverride, float startOffset)
    {
        this.system = system;
        this.activeSeed = seedOverride;
        this.states.clear();

        if (this.system != null)
        {
            for (VfxParameter param : this.system.parameters)
            {
                int slot = param.slot - 1;

                if (slot >= 0 && slot < 6)
                {
                    this.userParams[slot] = param.defaultValue;
                }
            }

            for (VfxEmitter emitter : this.system.emitters)
            {
                this.states.add(new VfxEmitterState(emitter));
            }
        }

        this.restart(startOffset);
    }

    public void syncEmittersStructure()
    {
        if (this.system == null)
        {
            this.states.clear();

            return;
        }

        if (this.states.size() != this.system.emitters.size())
        {
            this.setSystem(this.system, this.activeSeed, 0F);

            return;
        }

        for (int i = 0; i < this.system.emitters.size(); i++)
        {
            if (this.states.get(i).emitter != this.system.emitters.get(i))
            {
                this.setSystem(this.system, this.activeSeed, 0F);

                return;
            }
        }
    }

    public void restart()
    {
        this.restart(0F);
    }

    public void restart(float startOffset)
    {
        this.systemAge = 0F;
        this.hasPrevPos = false;
        this.systemVelocity.zero();
        this.eventQueue.clear();

        long baseSeed = this.activeSeed != 0 ? this.activeSeed : (this.system != null && this.system.seed != 0 ? this.system.seed : 48219L);

        this.random.setSeed(baseSeed);

        for (VfxEmitterState state : this.states)
        {
            state.resetLifecycle();
        }

        float prewarm = Math.max(0F, startOffset) + (this.system != null ? Math.max(0F, this.system.warmupTime) : 0F);

        if (prewarm > 0.001F && this.system != null)
        {
            int steps = Math.min(MAX_PREWARM_STEPS, Math.max(1, Math.round(prewarm / FIXED_STEP)));
            float stepDt = prewarm / steps;

            for (int s = 0; s < steps; s++)
            {
                this.stepInternal(stepDt);
            }
        }
    }

    public void step(float dt)
    {
        if (this.paused || this.system == null || dt <= 0F)
        {
            return;
        }

        this.stepInternal(Math.min(0.2F, dt));
    }

    public void stepOnce()
    {
        if (this.system == null)
        {
            return;
        }

        this.stepInternal(FIXED_STEP);
    }

    private void stepInternal(float dt)
    {
        this.syncEmittersStructure();

        if (this.hasPrevPos && dt > 1e-6F)
        {
            this.systemVelocity.set(
                (float) ((this.worldPos.x - this.prevWorldPos.x) / dt),
                (float) ((this.worldPos.y - this.prevWorldPos.y) / dt),
                (float) ((this.worldPos.z - this.prevWorldPos.z) / dt)
            );
        }

        this.prevWorldPos.set(this.worldPos);
        this.hasPrevPos = true;

        this.systemAge += dt;

        if (this.system.looping && this.system.duration > 0F && this.systemAge >= this.system.duration)
        {
            this.systemAge %= this.system.duration;
        }

        this.anySolo = false;

        for (VfxEmitter e : this.system.emitters)
        {
            if (e.solo && e.enabled)
            {
                this.anySolo = true;
                break;
            }
        }

        int systemBudgetRemaining = Math.max(1, this.system.maxParticles);
        this.eventQueue.clear();

        for (VfxEmitterState st : this.states)
        {
            VfxEmitter e = st.emitter;
            int cap = Math.min(Math.max(1, e.maxParticles), this.system.maxParticles);

            st.ensureCapacity(cap, e.trailLength);

            if (!st.initialized)
            {
                st.initialized = true;
            }

            if (!this.isEmitterActive(e))
            {
                continue;
            }

            if (this.spawnPaused)
            {
                continue;
            }

            st.emitterAge += dt;

            if (st.emitterAge < e.delay)
            {
                continue;
            }

            float localAge = st.emitterAge - e.delay;

            if (e.looping && e.duration > 0F && localAge >= e.duration)
            {
                localAge %= e.duration;
                st.emitterAge = e.delay + localAge;

                for (int bi = 0; bi < st.burstCyclesDone.length && bi < e.bursts.size(); bi++)
                {
                    st.burstCyclesDone[bi] = 0;
                    st.burstNextTime[bi] = e.bursts.get(bi).time;
                }
            }

            boolean withinDuration = e.looping || localAge <= e.duration;

            if (e.spawnEnabled && !e.triggeredOnly && withinDuration)
            {
                float rate = Math.max(0F, this.evalValue(e.spawnRate, localAge / Math.max(0.05F, e.duration), st, -1));

                st.spawnAccumulator += rate * dt;

                int toSpawn = (int) st.spawnAccumulator;

                if (toSpawn > 0)
                {
                    st.spawnAccumulator -= toSpawn;
                    toSpawn = Math.min(toSpawn, 250);

                    for (int k = 0; k < toSpawn && this.getTotalParticleCount() < systemBudgetRemaining; k++)
                    {
                        this.spawnParticleDefault(st, true);
                    }
                }

                for (int bi = 0; bi < e.bursts.size() && bi < st.burstCyclesDone.length; bi++)
                {
                    VfxBurst b = e.bursts.get(bi);

                    if (st.burstCyclesDone[bi] < b.cycles && localAge >= st.burstNextTime[bi])
                    {
                        st.burstCyclesDone[bi]++;
                        st.burstNextTime[bi] += Math.max(0.01F, b.interval);

                        if (this.random.nextFloat() <= b.probability)
                        {
                            int count = Math.min(b.count, 500);

                            for (int k = 0; k < count && this.getTotalParticleCount() < systemBudgetRemaining; k++)
                            {
                                this.spawnParticleDefault(st, true);
                            }
                        }
                    }
                }
            }
        }

        for (VfxEmitterState st : this.states)
        {
            if (st.count > 0)
            {
                this.updateEmitterParticles(st, dt);
            }
        }

        if (this.spawnPaused)
        {
            this.eventQueue.clear();
        }

        if (this.eventQueue.size > 0)
        {
            for (int i = 0; i < this.eventQueue.size; i++)
            {
                VfxEmitterState target = this.findStateById(this.eventQueue.targetEmitterId[i]);

                if (target == null || !this.isEmitterActive(target.emitter))
                {
                    continue;
                }

                int cap = Math.min(Math.max(1, target.emitter.maxParticles), this.system.maxParticles);
                target.ensureCapacity(cap, target.emitter.trailLength);

                int n = Math.min(this.eventQueue.count[i], 64);

                for (int k = 0; k < n && this.getTotalParticleCount() < systemBudgetRemaining; k++)
                {
                    this.spawnParticleAt(
                        target,
                        this.eventQueue.x[i],
                        this.eventQueue.y[i],
                        this.eventQueue.z[i],
                        this.eventQueue.vx[i] * this.eventQueue.inheritVel[i],
                        this.eventQueue.vy[i] * this.eventQueue.inheritVel[i],
                        this.eventQueue.vz[i] * this.eventQueue.inheritVel[i],
                        false
                    );
                }
            }

            this.eventQueue.clear();
        }
    }

    public boolean isEmitterActive(VfxEmitter e)
    {
        return e.enabled && (!this.anySolo || e.solo);
    }

    public VfxEmitterState findStateById(String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        for (VfxEmitterState st : this.states)
        {
            if (id.equals(st.emitter.id))
            {
                return st;
            }
        }

        return null;
    }

    public int getTotalParticleCount()
    {
        int total = 0;

        for (VfxEmitterState st : this.states)
        {
            total += st.count;
        }

        return total;
    }

    private void spawnParticleDefault(VfxEmitterState st, boolean allowEvents)
    {
        VfxEmitter e = st.emitter;
        double sx = 0D;
        double sy = 0D;
        double sz = 0D;
        float dirX = e.velX;
        float dirY = e.velY;
        float dirZ = e.velZ;

        if (e.initEnabled)
        {
            switch (e.shape)
            {
                case POINT ->
                {
                }
                case SPHERE ->
                {
                    this.randomUnitVector(this.tempPos);
                    float r = e.shapeSurfaceOnly ? e.shapeRadius : e.shapeRadius * (float) Math.cbrt(this.random.nextFloat());
                    sx = this.tempPos[0] * r;
                    sy = this.tempPos[1] * r;
                    sz = this.tempPos[2] * r;
                }
                case DISC ->
                {
                    float angle = this.random.nextFloat() * (float) (Math.PI * 2.0);
                    float r = e.shapeSurfaceOnly ? e.shapeRadius : e.shapeRadius * (float) Math.sqrt(this.random.nextFloat());
                    sx = Math.cos(angle) * r;
                    sz = Math.sin(angle) * r;
                }
                case BOX ->
                {
                    float hx = e.shapeBoxX * 0.5F;
                    float hy = e.shapeBoxY * 0.5F;
                    float hz = e.shapeBoxZ * 0.5F;
                    sx = this.random.nextSigned() * hx;
                    sy = this.random.nextSigned() * hy;
                    sz = this.random.nextSigned() * hz;

                    if (e.shapeSurfaceOnly)
                    {
                        int face = (int) (this.random.nextFloat() * 6F);

                        switch (face)
                        {
                            case 0 -> sx = -hx;
                            case 1 -> sx = hx;
                            case 2 -> sy = -hy;
                            case 3 -> sy = hy;
                            case 4 -> sz = -hz;
                            default -> sz = hz;
                        }
                    }
                }
                case CONE ->
                {
                    float halfRad = (float) Math.toRadians(Math.max(1F, Math.min(89F, e.shapeAngle)));
                    float phi = this.random.nextFloat() * (float) (Math.PI * 2.0);
                    float cosTheta = 1F - this.random.nextFloat() * (1F - (float) Math.cos(halfRad));
                    float sinTheta = (float) Math.sqrt(Math.max(0F, 1F - cosTheta * cosTheta));
                    float baseR = this.random.nextFloat() * e.shapeRadius;
                    sx = Math.cos(phi) * baseR;
                    sz = Math.sin(phi) * baseR;
                    dirX = (float) Math.cos(phi) * sinTheta;
                    dirY = cosTheta;
                    dirZ = (float) Math.sin(phi) * sinTheta;
                }
                case MODEL_SURFACE ->
                {
                    VfxModelSampler.sample(this.parentModel, e.modelBone, e.modelSampleMode, this.random, this.tempPos);
                    sx = this.tempPos[0];
                    sy = this.tempPos[1];
                    sz = this.tempPos[2];
                }
            }
        }

        if (!e.localSpace)
        {
            this.tempVec.set((float) sx, (float) sy, (float) sz);
            this.worldRotation.transform(this.tempVec);
            sx = this.worldPos.x + this.tempVec.x;
            sy = this.worldPos.y + this.tempVec.y;
            sz = this.worldPos.z + this.tempVec.z;
        }

        float speed = e.initEnabled ? this.evalValue(e.initialSpeed, 0F, st, -1) : 0F;
        float dl = (float) Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);

        if (dl > 1e-5F)
        {
            dirX /= dl;
            dirY /= dl;
            dirZ /= dl;
        }
        else
        {
            dirX = 0F;
            dirY = 1F;
            dirZ = 0F;
        }

        if (e.velSpread > 0F)
        {
            dirX += this.random.nextGaussianApprox() * e.velSpread;
            dirY += this.random.nextGaussianApprox() * e.velSpread;
            dirZ += this.random.nextGaussianApprox() * e.velSpread;
            dl = (float) Math.sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ);

            if (dl > 1e-5F)
            {
                dirX /= dl;
                dirY /= dl;
                dirZ /= dl;
            }
        }

        float vx = dirX * speed;
        float vy = dirY * speed;
        float vz = dirZ * speed;

        if (!e.localSpace)
        {
            this.tempVec.set(vx, vy, vz);
            this.worldRotation.transform(this.tempVec);
            vx = this.tempVec.x + this.systemVelocity.x * e.inheritBoneVelocity;
            vy = this.tempVec.y + this.systemVelocity.y * e.inheritBoneVelocity;
            vz = this.tempVec.z + this.systemVelocity.z * e.inheritBoneVelocity;
        }

        this.spawnParticleAt(st, sx, sy, sz, vx, vy, vz, allowEvents);
    }

    private void spawnParticleAt(VfxEmitterState st, double sx, double sy, double sz, float vx, float vy, float vz, boolean allowEvents)
    {
        int idx = st.allocateParticle();

        if (idx < 0)
        {
            return;
        }

        VfxEmitter e = st.emitter;
        float emNorm = Math.min(1F, st.emitterAge / Math.max(0.05F, e.duration));

        st.posX[idx] = sx;
        st.posY[idx] = sy;
        st.posZ[idx] = sz;
        st.prevX[idx] = sx;
        st.prevY[idx] = sy;
        st.prevZ[idx] = sz;

        st.velX[idx] = vx;
        st.velY[idx] = vy;
        st.velZ[idx] = vz;

        st.age[idx] = 0F;
        st.lifetime[idx] = Math.max(0.04F, e.initEnabled ? this.evalValue(e.lifetime, emNorm, st, idx) : 1F);
        st.rand1[idx] = this.random.nextFloat();
        st.rand2[idx] = this.random.nextFloat();

        float sz0 = e.initEnabled ? Math.max(0.002F, this.evalValue(e.initialSize, emNorm, st, idx)) : 0.18F;
        st.initSize[idx] = sz0;
        st.size[idx] = sz0;

        float r0 = e.initEnabled ? this.evalValue(e.initialRotation, emNorm, st, idx) : 0F;
        st.rot[idx] = r0;
        st.prevRot[idx] = r0;
        st.angVel[idx] = e.initEnabled ? this.evalValue(e.angularVelocity, emNorm, st, idx) : 0F;

        if (e.initEnabled)
        {
            e.initialColor.sampleInto(0F, st.rand1[idx], st.initR, st.initG, st.initB, st.initA, idx);
        }
        else
        {
            st.initR[idx] = 1F;
            st.initG[idx] = 1F;
            st.initB[idx] = 1F;
            st.initA[idx] = 1F;
        }

        st.r[idx] = st.initR[idx];
        st.g[idx] = st.initG[idx];
        st.b[idx] = st.initB[idx];
        st.a[idx] = st.initA[idx];
        st.flipbookFrame[idx] = e.flipbookEnabled && e.flipbookRandomStart
            ? (int) (st.rand2[idx] * Math.max(1, e.flipbookCols * e.flipbookRows))
            : 0;

        if (e.renderMode == VfxEmitter.RenderMode.TRAIL)
        {
            st.pushTrailPoint(idx, sx, sy, sz);
        }

        if (allowEvents && e.eventsEnabled && !e.events.isEmpty())
        {
            this.pushMatchingEvents(e, VfxEventRule.Trigger.ON_SPAWN, sx, sy, sz, vx, vy, vz);
        }
    }

    private void updateEmitterParticles(VfxEmitterState st, float dt)
    {
        VfxEmitter e = st.emitter;
        float dragFactor = e.updateEnabled && e.drag > 0F ? Math.max(0F, 1F - e.drag * dt) : 1F;
        int totalFlipFrames = Math.max(1, e.flipbookCols * e.flipbookRows);

        for (int i = 0; i < st.count; i++)
        {
            st.prevX[i] = st.posX[i];
            st.prevY[i] = st.posY[i];
            st.prevZ[i] = st.posZ[i];
            st.prevRot[i] = st.rot[i];

            st.age[i] += dt;

            if (st.age[i] >= st.lifetime[i])
            {
                if (e.eventsEnabled && !e.events.isEmpty())
                {
                    this.pushMatchingEvents(e, VfxEventRule.Trigger.ON_DEATH, st.posX[i], st.posY[i], st.posZ[i], st.velX[i], st.velY[i], st.velZ[i]);
                }

                st.swapRemove(i);
                i--;
                continue;
            }

            float normAge = Math.max(0F, Math.min(1F, st.age[i] / st.lifetime[i]));

            if (e.updateEnabled)
            {
                st.velX[i] += e.windX * dt;
                st.velY[i] += (e.gravity + e.windY) * dt;
                st.velZ[i] += e.windZ * dt;

                if (e.turbulenceEnabled && e.turbulenceStrength != 0F)
                {
                    float freq = e.turbulenceFrequency;

                    VfxNoise.curlNoise(
                        (float) st.posX[i] * freq,
                        (float) st.posY[i] * freq,
                        (float) st.posZ[i] * freq,
                        this.systemAge * e.turbulenceScrollSpeed,
                        this.tempCurl
                    );

                    st.velX[i] += this.tempCurl[0] * e.turbulenceStrength * dt;
                    st.velY[i] += this.tempCurl[1] * e.turbulenceStrength * dt;
                    st.velZ[i] += this.tempCurl[2] * e.turbulenceStrength * dt;
                }

                if (e.vortexEnabled)
                {
                    float dx = e.attractorX - (float) (e.localSpace ? st.posX[i] : st.posX[i] - this.worldPos.x);
                    float dy = e.attractorY - (float) (e.localSpace ? st.posY[i] : st.posY[i] - this.worldPos.y);
                    float dz = e.attractorZ - (float) (e.localSpace ? st.posZ[i] : st.posZ[i] - this.worldPos.z);
                    float distSq = dx * dx + dy * dy + dz * dz + 0.05F;
                    float invDist = 1.0F / (float) Math.sqrt(distSq);

                    st.velX[i] += (dx * invDist * e.vortexPull + (-dz * invDist) * e.vortexStrength) * dt;
                    st.velY[i] += (dy * invDist * e.vortexPull) * dt;
                    st.velZ[i] += (dz * invDist * e.vortexPull + (dx * invDist) * e.vortexStrength) * dt;
                }

                if (dragFactor != 1F)
                {
                    st.velX[i] *= dragFactor;
                    st.velY[i] *= dragFactor;
                    st.velZ[i] *= dragFactor;
                }
            }

            double stepX = st.velX[i] * dt;
            double stepY = st.velY[i] * dt;
            double stepZ = st.velZ[i] * dt;
            boolean collided = false;

            if (e.updateEnabled && e.collisionEnabled && (Math.abs(stepX) <= 10.0 && Math.abs(stepY) <= 10.0 && Math.abs(stepZ) <= 10.0))
            {
                if (this.world != null && !e.localSpace)
                {
                    float r = e.collisionRadius;
                    double px = st.posX[i];
                    double py = st.posY[i];
                    double pz = st.posZ[i];
                    Box box = new Box(px - r, py - r, pz - r, px + r, py + r, pz + r);
                    Vec3d adj = Entity.adjustMovementForCollisions(null, new Vec3d(stepX, stepY, stepZ), box, this.world, Collections.emptyList());

                    if (Math.abs(adj.x - stepX) > 1e-5 || Math.abs(adj.y - stepY) > 1e-5 || Math.abs(adj.z - stepZ) > 1e-5)
                    {
                        collided = true;

                        if (Math.abs(adj.x - stepX) > 1e-5) st.velX[i] = -st.velX[i] * e.collisionBounce;
                        if (Math.abs(adj.y - stepY) > 1e-5) st.velY[i] = -st.velY[i] * e.collisionBounce;
                        if (Math.abs(adj.z - stepZ) > 1e-5) st.velZ[i] = -st.velZ[i] * e.collisionBounce;

                        float fric = Math.max(0F, 1F - e.collisionFriction);
                        st.velX[i] *= fric;
                        st.velZ[i] *= fric;
                        stepX = adj.x;
                        stepY = adj.y;
                        stepZ = adj.z;
                    }
                }
                else if (this.previewGroundCollision)
                {
                    double nextY = st.posY[i] + stepY;
                    double floorY = e.collisionRadius;

                    if (nextY <= floorY && st.velY[i] < 0F)
                    {
                        collided = true;
                        stepY = floorY - st.posY[i];
                        st.velY[i] = -st.velY[i] * e.collisionBounce;
                        float fric = Math.max(0F, 1F - e.collisionFriction);
                        st.velX[i] *= fric;
                        st.velZ[i] *= fric;
                    }
                }
            }

            st.posX[i] += stepX;
            st.posY[i] += stepY;
            st.posZ[i] += stepZ;

            if (collided)
            {
                if (e.eventsEnabled && !e.events.isEmpty())
                {
                    this.pushMatchingEvents(e, VfxEventRule.Trigger.ON_COLLISION, st.posX[i], st.posY[i], st.posZ[i], st.velX[i], st.velY[i], st.velZ[i]);
                }

                if (e.collisionKill)
                {
                    st.swapRemove(i);
                    i--;
                    continue;
                }

                st.age[i] += st.lifetime[i] * Math.max(0F, e.collisionLifetimeLoss);
            }

            st.rot[i] += st.angVel[i] * dt;

            if (e.updateEnabled)
            {
                if (e.rotationOverLifeEnabled)
                {
                    st.rot[i] += this.evalValue(e.rotationOverLife, normAge, st, i) * dt;
                }

                if (e.sizeOverLifeEnabled)
                {
                    st.size[i] = Math.max(0.001F, st.initSize[i] * this.evalValue(e.sizeOverLife, normAge, st, i));
                }

                if (e.colorOverLifeEnabled)
                {
                    e.colorOverLife.sampleInto(normAge, st.rand1[i], st.r, st.g, st.b, st.a, i);
                    st.r[i] *= st.initR[i];
                    st.g[i] *= st.initG[i];
                    st.b[i] *= st.initB[i];
                    st.a[i] *= st.initA[i];
                }
            }

            if (e.flipbookEnabled && totalFlipFrames > 1)
            {
                int frame = (int) (st.age[i] * e.flipbookFps);

                if (e.flipbookRandomStart)
                {
                    frame += (int) (st.rand2[i] * totalFlipFrames);
                }

                st.flipbookFrame[i] = e.flipbookLoop ? (frame % totalFlipFrames) : Math.min(totalFlipFrames - 1, frame);
            }

            if (e.renderMode == VfxEmitter.RenderMode.TRAIL)
            {
                st.pushTrailPoint(i, st.posX[i], st.posY[i], st.posZ[i]);
            }
        }
    }

    private void pushMatchingEvents(VfxEmitter e, VfxEventRule.Trigger trigger, double x, double y, double z, float vx, float vy, float vz)
    {
        for (VfxEventRule rule : e.events)
        {
            if (rule.enabled && rule.trigger == trigger && !rule.targetEmitterId.equals(e.id))
            {
                if (rule.probability >= 1F || this.random.nextFloat() <= rule.probability)
                {
                    this.eventQueue.push(rule.targetEmitterId, x, y, z, vx, vy, vz, rule.spawnCount, rule.inheritVelocity);
                }
            }
        }
    }

    private float evalValue(VfxValue value, float normT, VfxEmitterState st, int particleIdx)
    {
        float rand = particleIdx >= 0 ? st.rand1[particleIdx] : this.random.nextFloat();
        float paramVal = 0F;

        if (value.mode == VfxValue.Mode.PARAM)
        {
            paramVal = this.resolveNamespace(value.parameter, st, particleIdx);
        }

        return value.evaluate(normT, rand, paramVal);
    }

    public float resolveNamespace(VfxNamespace ns, VfxEmitterState st, int idx)
    {
        if (ns.isUserParam())
        {
            return this.userParams[ns.getUserSlot() - 1];
        }

        return switch (ns)
        {
            case PARTICLE_NORMALIZED_AGE -> idx >= 0 && st.lifetime[idx] > 0F ? st.age[idx] / st.lifetime[idx] : 0F;
            case PARTICLE_AGE -> idx >= 0 ? st.age[idx] : 0F;
            case PARTICLE_SPEED -> idx >= 0 ? (float) Math.sqrt(st.velX[idx] * st.velX[idx] + st.velY[idx] * st.velY[idx] + st.velZ[idx] * st.velZ[idx]) : 0F;
            case PARTICLE_RANDOM -> idx >= 0 ? st.rand1[idx] : this.random.nextFloat();
            case EMITTER_AGE -> st.emitterAge;
            case EMITTER_NORMALIZED_AGE -> Math.min(1F, st.emitterAge / Math.max(0.05F, st.emitter.duration));
            case SYSTEM_AGE -> this.systemAge;
            case SYSTEM_SPEED -> this.systemVelocity.length();
            default -> 0F;
        };
    }

    private void randomUnitVector(float[] out3)
    {
        float z = this.random.nextSigned();
        float phi = this.random.nextFloat() * (float) (Math.PI * 2.0);
        float r = (float) Math.sqrt(Math.max(0F, 1F - z * z));

        out3[0] = r * (float) Math.cos(phi);
        out3[1] = z;
        out3[2] = r * (float) Math.sin(phi);
    }
}
