package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.forms.entities.IEntity;
import net.minecraft.util.math.Vec3d;

public final class ActorState
{
    private double x;
    private double y;
    private double z;
    private double prevX;
    private double prevY;
    private double prevZ;

    private float yaw;
    private float pitch;
    private float headYaw;
    private float bodyYaw;
    private float prevYaw;
    private float prevPitch;
    private float prevHeadYaw;
    private float prevBodyYaw;

    private float velocityX;
    private float velocityY;
    private float velocityZ;
    private float fallDistance;
    private int deathTime;
    private int hurtTime;

    public void capture(IEntity entity)
    {
        this.x = entity.getX();
        this.y = entity.getY();
        this.z = entity.getZ();
        this.prevX = entity.getPrevX();
        this.prevY = entity.getPrevY();
        this.prevZ = entity.getPrevZ();

        this.yaw = entity.getYaw();
        this.pitch = entity.getPitch();
        this.headYaw = entity.getHeadYaw();
        this.bodyYaw = entity.getBodyYaw();
        this.prevYaw = entity.getPrevYaw();
        this.prevPitch = entity.getPrevPitch();
        this.prevHeadYaw = entity.getPrevHeadYaw();
        this.prevBodyYaw = entity.getPrevBodyYaw();

        Vec3d velocity = entity.getVelocity();

        this.velocityX = (float) velocity.x;
        this.velocityY = (float) velocity.y;
        this.velocityZ = (float) velocity.z;
        this.fallDistance = entity.getFallDistance();
        this.deathTime = entity.getDeathTime();
        this.hurtTime = entity.getHurtTimer();
    }

    public void restore(IEntity entity)
    {
        entity.setPosition(this.x, this.y, this.z);
        entity.setPrevX(this.prevX);
        entity.setPrevY(this.prevY);
        entity.setPrevZ(this.prevZ);

        entity.setYaw(this.yaw);
        entity.setPitch(this.pitch);
        entity.setHeadYaw(this.headYaw);
        entity.setBodyYaw(this.bodyYaw);
        entity.setPrevYaw(this.prevYaw);
        entity.setPrevPitch(this.prevPitch);
        entity.setPrevHeadYaw(this.prevHeadYaw);
        entity.setPrevBodyYaw(this.prevBodyYaw);

        entity.setVelocity(this.velocityX, this.velocityY, this.velocityZ);
        entity.setFallDistance(this.fallDistance);
        entity.setDeathTime(this.deathTime);
        entity.setHurtTimer(this.hurtTime);
    }
}
