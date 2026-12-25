package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.cubic.jem.CemVariables;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.AABB;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3f;

public interface IEntity
{
    public void setWorld(World world);

    public World getWorld();

    public Form getForm();

    public void setForm(Form form);

    public ItemStack getEquipmentStack(EquipmentSlot slot);

    public void setEquipmentStack(EquipmentSlot slot, ItemStack stack);

    public ItemStack getHotbarStack(int slot);

    public void setHotbarStack(int slot, ItemStack stack);

    public default boolean isMainHandInHotbar()
    {
        return false;
    }

    public int getSelectedSlot();

    public boolean isSneaking();

    public void setSneaking(boolean sneaking);

    public boolean isSprinting();

    public void setSprinting(boolean sprinting);

    public boolean isOnGround();

    public void setOnGround(boolean ground);

    public boolean isSwimming();

    public void setSwimming(boolean swimming);

    public boolean isRiding();

    public void setRiding(boolean riding);

    public default RestPose getRest()
    {
        return null;
    }

    public default HandHold getHold()
    {
        return null;
    }

    public default EmoteState getEmotes()
    {
        return null;
    }

    public default Climb getClimb()
    {
        return null;
    }

    public default Vector3f getRestEyes(float transition)
    {
        RestPose rest = this.getRest();
        float bodyYaw = Lerps.lerp(this.getPrevBodyYaw(), this.getBodyYaw(), transition);

        if (rest != null && rest.isActive())
        {
            return rest.getEyes(transition, bodyYaw);
        }

        Climb climb = this.getClimb();

        return climb == null ? null : climb.getEyes(transition, bodyYaw, (float) this.getEyeHeight());
    }

    public default float getRestRoll(float transition)
    {
        RestPose rest = this.getRest();

        return rest == null ? 0F : rest.getViewRoll(transition);
    }

    public default void snapRest()
    {
        RestPose rest = this.getRest();

        if (rest != null && !rest.live)
        {
            rest.snap();
        }
    }

    public boolean isFlying();

    public void setFlying(boolean flying);

    public void swingArm();

    public float getHandSwingProgress(float tickDelta);

    public int getAge();

    public default boolean isStandIn()
    {
        return false;
    }

    public default CemVariables getCemVariables()
    {
        return null;
    }

    public void setAge(int ticks);

    public float getFallDistance();

    public void setFallDistance(float fallDistance);

    public int getHurtTimer();

    public void setHurtTimer(int hurtTimer);

    public default int getId()
    {
        return 0;
    }

    public default int getDeathTime()
    {
        return 0;
    }

    public default void setDeathTime(int deathTime)
    {}

    public default boolean isRidden()
    {
        return false;
    }

    public default boolean isChild()
    {
        return false;
    }

    public static final float FULL_HEALTH = 20F;

    public default float getHealth()
    {
        return FULL_HEALTH;
    }

    public default float getMaxHealth()
    {
        return FULL_HEALTH;
    }

    public default boolean isBurning()
    {
        return false;
    }

    public default boolean isInLava()
    {
        return false;
    }

    public default boolean isClimbing()
    {
        return false;
    }

    public default boolean isCrawling()
    {
        return false;
    }

    public default boolean isSitting()
    {
        return false;
    }

    public default boolean isTamed()
    {
        return false;
    }

    public default boolean isAggressive()
    {
        return false;
    }

    public default boolean isOnShoulder()
    {
        return false;
    }

    public default boolean isRightHanded()
    {
        return true;
    }

    public default boolean isUsingItem()
    {
        return false;
    }

    public default boolean isBlocking()
    {
        return false;
    }

    public default boolean isSwinging()
    {
        return false;
    }

    public default boolean isSwingingOffHand()
    {
        return false;
    }

    public default float getForwardSpeed()
    {
        return 0F;
    }

    public default float getSidewaysSpeed()
    {
        return 0F;
    }

    public double getX();

    public double getPrevX();

    public void setPrevX(double x);

    public double getY();

    public double getPrevY();

    public void setPrevY(double y);

    public double getZ();

    public double getPrevZ();

    public void setPrevZ(double z);

    public void setPosition(double x, double y, double z);

    public double getEyeHeight();

    public Vec3d getVelocity();

    public void setVelocity(float x, float y, float z);

    public float getYaw();

    public float getPrevYaw();

    public void setYaw(float yaw);

    public void setPrevYaw(float prevYaw);

    public float getHeadYaw();

    public float getPrevHeadYaw();

    public void setHeadYaw(float headYaw);

    public void setPrevHeadYaw(float prevHeadYaw);

    public float getPitch();

    public float getPrevPitch();

    public void setPitch(float pitch);

    public void setPrevPitch(float prevPitch);

    public float getBodyYaw();

    public float getPrevBodyYaw();

    public float getPrevPrevBodyYaw();

    public void setBodyYaw(float bodyYaw);

    public void setPrevBodyYaw(float prevBodyYaw);

    public void setPrevPrevBodyYaw(float prevPrevBodyYaw);

    public float[] getExtraVariables();

    public float[] getPrevExtraVariables();

    public AABB getPickingHitbox();

    public void update();

    public default void copy(IEntity entity)
    {
        this.setForm(entity.getForm());

        for (EntityState state : EntityState.values())
        {
            state.set(this, state.get(entity));
        }

        RestPose rest = this.getRest();
        RestPose other = entity.getRest();

        if (rest != null && !rest.live && other != null)
        {
            rest.copy(other);
        }

        this.setFallDistance(entity.getFallDistance());
        this.setHurtTimer(entity.getHurtTimer());

        this.setPrevX(entity.getPrevX());
        this.setPrevY(entity.getPrevY());
        this.setPrevZ(entity.getPrevZ());
        this.setPosition(entity.getX(), entity.getY(), entity.getZ());

        this.setPrevYaw(entity.getPrevYaw());
        this.setPrevHeadYaw(entity.getPrevHeadYaw());
        this.setPrevPitch(entity.getPrevPitch());
        this.setPrevBodyYaw(entity.getPrevBodyYaw());
        this.setPrevPrevBodyYaw(entity.getPrevPrevBodyYaw());

        this.setYaw(entity.getYaw());
        this.setHeadYaw(entity.getHeadYaw());
        this.setPitch(entity.getPitch());
        this.setBodyYaw(entity.getBodyYaw());

        this.setVelocity((float) entity.getVelocity().x, (float) entity.getVelocity().y, (float) entity.getVelocity().z);

        float[] extraVariables = this.getExtraVariables();
        float[] prevExtraVariables = this.getPrevExtraVariables();

        for (int i = 0; i < extraVariables.length; i++)
        {
            extraVariables[i] = entity.getExtraVariables()[i];
            prevExtraVariables[i] = entity.getPrevExtraVariables()[i];
        }
    }

    public LimbAnimator getLimbAnimator();

    public float getLimbPos(float tickDelta);

    public float getLimbSpeed(float tickDelta);

    public float getLeaningPitch(float tickDelta);

    public void setLeaningPitch(float leaningPitch);

    public boolean isTouchingWater();

    public EntityPose getEntityPose();

    public int getRoll();

    public void setRoll(int roll);

    public boolean isFallFlying();

    public void setFallFlying(boolean fallFlying);

    public Vec3d getRotationVec(float transition);

    public Vec3d lerpVelocity(float transition);

    public boolean isUsingRiptide();
}