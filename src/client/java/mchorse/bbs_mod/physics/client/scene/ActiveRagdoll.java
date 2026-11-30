package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RRayCast;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.RayCastResult;
import com.github.stephengold.joltjni.SpecifiedBroadPhaseLayerFilter;
import com.github.stephengold.joltjni.SpecifiedObjectLayerFilter;
import com.github.stephengold.joltjni.Vec3;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import mchorse.bbs_mod.physics.ragdoll.ActiveKnob;
import mchorse.bbs_mod.physics.ragdoll.ActiveRagdolls;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class ActiveRagdoll
{
    private static final float DT = PhysicsWorld.TICK;

    private static final float IMPACT_FLOOR = 2.5F;
    private static final float IMPACT_SCALE = 8F;
    private static final float RELEASE_SPEED = 1.5F;
    private static final float FALL_SPEED = 3F;
    private static final float BRACE_TIME = 0.5F;
    private static final int BRACE_TICKS = 6;
    private static final float BALANCE_RATE = 6F;
    private static final float MAX_CORRECTION = 8F;
    private static final int SLEEP_AFTER = 10;
    private static final int GET_UP_AFTER = 20;
    private static final float TONE_STEP = 1F / 50F;

    private static SpecifiedBroadPhaseLayerFilter staticBroadPhase;
    private static SpecifiedObjectLayerFilter staticObjects;

    private final float[] knobs = new float[ActiveRagdolls.COUNT];

    private float stun;
    private float down;
    private boolean fallen;
    private int restTicks;
    private int sleepTicks;
    private boolean sleeping;
    private int braceTicks;
    private float braceWeight;
    private boolean hasLast;
    private final Vector3f last = new Vector3f();
    private float landing;

    private boolean on;
    private float strength;
    private int interval = 1;
    private boolean heavy;
    public float authorityScale = 1F;
    public float tone;
    public float toneDamping;
    public float brace;
    private float lean;

    private final Vec3 velocity = new Vec3();
    private final Vec3 write = new Vec3();
    private final Quat rotation = new Quat();
    private final RVec3 position = new RVec3();
    private final RVec3 rayOrigin = new RVec3();
    private final Vec3 rayDirection = new Vec3();
    private final Quaternionf actual = new Quaternionf();
    private final Quaternionf error = new Quaternionf();
    private final Vector3f up = new Vector3f();
    private final Vector3f axis = new Vector3f();
    private final Vector3f now = new Vector3f();

    public boolean isOn()
    {
        return this.on;
    }

    public boolean isSleeping()
    {
        return this.sleeping;
    }

    public boolean isFallen()
    {
        return this.fallen;
    }

    public float getStun()
    {
        return this.stun;
    }

    public float getLean()
    {
        return this.lean;
    }

    public float knob(ActiveKnob knob)
    {
        return this.knobs[knob.ordinal()];
    }

    public boolean begin(Form form, ActiveSceneState scene, BodyInterface bodies, int trunk, boolean free, boolean available, float muscles, float muscleDamping)
    {
        ActiveRagdolls.read(form, this.knobs);

        return this.decide(scene, bodies, trunk, free, available, muscles, muscleDamping);
    }

    public float[] knobs()
    {
        return this.knobs;
    }

    public boolean decide(ActiveSceneState scene, BodyInterface bodies, int trunk, boolean free, boolean available, float muscles, float muscleDamping)
    {
        float override = scene == null ? Float.NaN : scene.strength();

        this.strength = Float.isNaN(override) ? this.knob(ActiveKnob.STRENGTH) : Math.max(0F, Math.min(1F, override));
        this.on = available && this.strength > 0F && trunk >= 0;
        this.authorityScale = 1F;
        this.brace = 0F;

        if (!this.on)
        {
            this.calm();
            this.tone = muscles;
            this.toneDamping = muscleDamping;

            return false;
        }

        ActiveSceneState.Event event = scene == null ? null : scene.now();

        if (event != null)
        {
            this.stun = Math.min(1F, this.stun + event.stagger() * this.knob(ActiveKnob.IMPACT));

            if (event.knockdown())
            {
                this.fall();
            }

            this.wake();
        }

        if (free)
        {
            this.measure(bodies, trunk);
        }
        else
        {
            this.hasLast = false;
        }

        if (this.sleeping)
        {
            this.heavy = false;
        }
        else
        {
            int slot = scene == null ? 0 : scene.take();
            int tick = scene == null ? 0 : scene.getTick();

            this.interval = ActiveSceneState.interval(slot);
            this.heavy = (tick + slot) % this.interval == 0;
        }

        float recovery = this.knob(ActiveKnob.RECOVERY);

        this.stun = Math.max(0F, this.stun - recovery * DT);

        if (this.fallen && this.restTicks >= GET_UP_AFTER && recovery > 0F)
        {
            this.down = Math.max(0F, this.down - recovery * DT);

            if (this.down <= 0F)
            {
                this.fallen = false;
            }
        }

        float knock = Math.max(this.stun, this.fallen ? this.down : 0F);

        this.authorityScale = 1F - this.strength * knock;

        float stiffness = this.knob(ActiveKnob.STIFFNESS);
        float fallAngle = (float) Math.toRadians(this.knob(ActiveKnob.FALL_ANGLE));
        float active = this.fallen ? stiffness * 0.25F : stiffness * (1F - 0.7F * this.stun);

        active += this.knob(ActiveKnob.BALANCE) * 0.3F * Math.min(1F, this.lean / Math.max(0.01F, fallAngle));

        if (this.braceTicks > 0)
        {
            active = Math.max(active, this.knob(ActiveKnob.REFLEX) * this.braceWeight);
            this.brace = this.knob(ActiveKnob.REFLEX) * this.braceWeight * this.strength;
        }

        this.tone = step(mix(muscles, Math.min(1F, active), this.strength));
        this.toneDamping = step(mix(muscleDamping, this.knob(ActiveKnob.DAMPING), this.strength));

        return true;
    }

    public void after(PhysicsWorld physics, BodyInterface bodies, int trunk, Quaternionf target, int[] parts, boolean free)
    {
        if (!this.on || !free || this.sleeping)
        {
            this.remember(bodies, trunk, free);

            return;
        }

        if (this.braceTicks > 0)
        {
            this.braceTicks -= 1;
        }

        if (this.heavy)
        {
            if (target != null)
            {
                this.balance(bodies, trunk, target);
            }

            this.lookForGround(physics, bodies, trunk);
        }

        if (this.landing > 0F)
        {
            this.land(bodies, parts);
        }

        this.remember(bodies, trunk, true);
    }

    public void hit(float speed)
    {
        if (!this.on || !(speed > 0F))
        {
            return;
        }

        this.stun = Math.min(1F, this.stun + this.knob(ActiveKnob.IMPACT) * this.strength * speed / IMPACT_SCALE);
        this.wake();
    }

    public boolean releases(float speed)
    {
        return this.on && this.knob(ActiveKnob.IMPACT) > 0F && speed >= RELEASE_SPEED;
    }

    public void remember(BodyInterface bodies, int trunk, boolean free)
    {
        if (!free || trunk < 0)
        {
            this.hasLast = false;

            return;
        }

        bodies.getLinearVelocity(trunk, this.velocity);
        this.last.set(this.velocity.getX(), this.velocity.getY(), this.velocity.getZ());
        this.hasLast = this.last.isFinite();
    }

    private void measure(BodyInterface bodies, int trunk)
    {
        bodies.getLinearVelocity(trunk, this.velocity);
        this.now.set(this.velocity.getX(), this.velocity.getY(), this.velocity.getZ());

        if (!this.now.isFinite())
        {
            this.hasLast = false;

            return;
        }

        float speed = this.now.length();

        if (this.hasLast)
        {
            float dx = this.now.x - this.last.x;
            float dy = this.now.y - this.last.y;
            float dz = this.now.z - this.last.z;
            float change = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

            if (change > IMPACT_FLOOR)
            {
                this.stun = Math.min(1F, this.stun + this.knob(ActiveKnob.IMPACT) * this.strength * (change - IMPACT_FLOOR) / IMPACT_SCALE);
                this.wake();
            }

            if (this.last.y < -FALL_SPEED && dy > IMPACT_FLOOR)
            {
                this.landing = dy;
            }
        }

        float sleep = this.knob(ActiveKnob.SLEEP_SPEED);

        if (speed < sleep && this.stun < 0.01F && this.braceTicks == 0 && this.landing == 0F)
        {
            this.sleepTicks = Math.min(SLEEP_AFTER, this.sleepTicks + 1);
            this.sleeping = this.sleepTicks >= SLEEP_AFTER;
        }
        else
        {
            this.wake();
        }

        this.restTicks = speed < Math.max(sleep, 0.5F) ? Math.min(GET_UP_AFTER, this.restTicks + 1) : 0;
    }

    private void balance(BodyInterface bodies, int trunk, Quaternionf target)
    {
        float balance = this.knob(ActiveKnob.BALANCE);

        bodies.getRotation(trunk, this.rotation);
        this.actual.set(this.rotation.getX(), this.rotation.getY(), this.rotation.getZ(), this.rotation.getW());

        if (!Float.isFinite(this.actual.w) || !Float.isFinite(target.w))
        {
            return;
        }

        this.error.set(target).conjugate().premul(this.actual).normalize();
        this.up.set(0F, 1F, 0F);
        this.error.transform(this.up);
        this.lean = (float) Math.acos(Math.max(-1F, Math.min(1F, this.up.y)));

        if (this.fallen)
        {
            return;
        }

        if (this.lean > Math.toRadians(this.knob(ActiveKnob.FALL_ANGLE)))
        {
            this.fall();

            return;
        }

        float effective = balance * this.strength * (1F - this.stun);

        if (effective <= 0F)
        {
            return;
        }

        this.axis.set(this.up).cross(0F, 1F, 0F);

        float sine = this.axis.length();
        bodies.getAngularVelocity(trunk, this.velocity);

        float wx = this.velocity.getX();
        float wy = this.velocity.getY();
        float wz = this.velocity.getZ();
        float share = Math.min(1F, 0.35F * this.interval);
        float damping = 1F - Math.min(0.9F, this.knob(ActiveKnob.DAMPING) * 0.25F * effective * this.interval);
        float tx = 0F;
        float tz = 0F;

        if (sine > 1.0e-4F)
        {
            float speed = this.lean * BALANCE_RATE * effective;

            tx = this.axis.x / sine * speed;
            tz = this.axis.z / sine * speed;
        }

        float nx = (wx + (tx - wx) * share) * damping;
        float nz = (wz + (tz - wz) * share) * damping;
        float cx = clamp(nx - wx, MAX_CORRECTION);
        float cz = clamp(nz - wz, MAX_CORRECTION);

        this.write.set(wx + cx, wy, wz + cz);
        bodies.setAngularVelocity(trunk, this.write);
        bodies.activateBody(trunk);
    }

    private void lookForGround(PhysicsWorld physics, BodyInterface bodies, int trunk)
    {
        float reflex = this.knob(ActiveKnob.REFLEX);

        if (reflex <= 0F || !this.hasLast || this.last.y > -FALL_SPEED)
        {
            return;
        }

        float fall = -this.last.y;
        float reach = Math.min(12F, fall * BRACE_TIME + 1F);

        bodies.getPosition(trunk, this.position);
        this.rayOrigin.set(this.position.xx(), this.position.yy(), this.position.zz());
        this.rayDirection.set(0F, -reach, 0F);

        if (staticObjects == null)
        {
            staticBroadPhase = new SpecifiedBroadPhaseLayerFilter(PhysicsLayers.BROAD_PHASE_STATIC);
            staticObjects = new SpecifiedObjectLayerFilter(PhysicsLayers.STATIC);
        }

        try (RRayCast ray = new RRayCast(this.rayOrigin, this.rayDirection); RayCastResult result = new RayCastResult())
        {
            if (!physics.getSystem().getNarrowPhaseQuery().castRay(ray, result, staticBroadPhase, staticObjects))
            {
                return;
            }

            float time = result.getFraction() * reach / Math.max(0.001F, fall);

            if (time < BRACE_TIME)
            {
                this.braceTicks = BRACE_TICKS;
                this.braceWeight = 1F - time / BRACE_TIME;
            }
        }
    }

    private void land(BodyInterface bodies, int[] parts)
    {
        float keep = 1F - this.knob(ActiveKnob.REFLEX) * 0.5F * this.strength;
        float bounce = this.landing * this.knob(ActiveKnob.BOUNCE) * 0.3F * this.strength;

        for (int id : parts)
        {
            bodies.getLinearVelocity(id, this.velocity);

            float x = this.velocity.getX() * keep;
            float y = this.velocity.getY() * keep + bounce;
            float z = this.velocity.getZ() * keep;

            if (Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z))
            {
                this.write.set(x, y, z);
                bodies.setLinearVelocity(id, this.write);
            }
        }

        this.landing = 0F;
        this.braceTicks = 0;
    }

    private void fall()
    {
        this.fallen = true;
        this.down = 1F;
        this.restTicks = 0;
    }

    private void wake()
    {
        this.sleeping = false;
        this.sleepTicks = 0;
    }

    private void calm()
    {
        this.stun = 0F;
        this.down = 0F;
        this.fallen = false;
        this.restTicks = 0;
        this.braceTicks = 0;
        this.braceWeight = 0F;
        this.landing = 0F;
        this.lean = 0F;
        this.hasLast = false;
        this.wake();
    }

    public void remember(RigMemory memory)
    {
        memory.write(this.stun).write(this.down).write(this.fallen).write(this.restTicks).write(this.sleepTicks).write(this.sleeping)
            .write(this.braceTicks).write(this.braceWeight).write(this.hasLast).write(this.last).write(this.landing).write(this.lean);
    }

    public void recall(RigMemory memory)
    {
        this.stun = memory.readFloat();
        this.down = memory.readFloat();
        this.fallen = memory.readBoolean();
        this.restTicks = memory.readInt();
        this.sleepTicks = memory.readInt();
        this.sleeping = memory.readBoolean();
        this.braceTicks = memory.readInt();
        this.braceWeight = memory.readFloat();
        this.hasLast = memory.readBoolean();
        memory.read(this.last);
        this.landing = memory.readFloat();
        this.lean = memory.readFloat();
    }

    private static float mix(float a, float b, float t)
    {
        return a + (b - a) * t;
    }

    private static float step(float value)
    {
        return Math.round(value / TONE_STEP) * TONE_STEP;
    }

    private static float clamp(float value, float limit)
    {
        return Math.max(-limit, Math.min(limit, value));
    }
}
