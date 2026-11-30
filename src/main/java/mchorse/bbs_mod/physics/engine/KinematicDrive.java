package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.enumerate.EActivation;

public final class KinematicDrive
{
    private float deltaTime = PhysicsWorld.TICK;

    public void setDeltaTime(float deltaTime)
    {
        if (!Float.isFinite(deltaTime) || deltaTime <= 0F) throw new IllegalArgumentException("Invalid physics step");
        this.deltaTime = deltaTime;
    }

    private static final float MAX_STEP = 5F;
    private static final double MAX_STEP_SQUARED = MAX_STEP * MAX_STEP;

    private static final float MAX_TURN_DOT = 0.5F;

    private final RVec3 currentPosition = new RVec3();
    private final Quat currentRotation = new Quat();

    public boolean move(BodyInterface bodies, int id, RVec3 target, Quat rotation)
    {
        bodies.getPositionAndRotation(id, this.currentPosition, this.currentRotation);

        double dx = target.xx() - this.currentPosition.xx();
        double dy = target.yy() - this.currentPosition.yy();
        double dz = target.zz() - this.currentPosition.zz();

        boolean cut = dx * dx + dy * dy + dz * dz > MAX_STEP_SQUARED;

        if (!cut)
        {
            float dot = Math.abs(
                this.currentRotation.getX() * rotation.getX()
                + this.currentRotation.getY() * rotation.getY()
                + this.currentRotation.getZ() * rotation.getZ()
                + this.currentRotation.getW() * rotation.getW());

            cut = dot < MAX_TURN_DOT;
        }

        if (cut)
        {
            this.place(bodies, id, target, rotation);
        }
        else
        {
            bodies.moveKinematic(id, target, rotation, this.deltaTime);
        }

        return cut;
    }

    public void place(BodyInterface bodies, int id, RVec3 target, Quat rotation)
    {
        bodies.setPositionAndRotation(id, target, rotation, EActivation.Activate);
        bodies.setLinearAndAngularVelocity(id, PhysicsMath.ZERO, PhysicsMath.ZERO);
    }
}
