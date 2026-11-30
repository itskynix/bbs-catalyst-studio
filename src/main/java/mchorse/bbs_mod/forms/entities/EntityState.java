package mchorse.bbs_mod.forms.entities;

import net.minecraft.entity.EntityPose;

import java.util.function.BiConsumer;
import java.util.function.Predicate;

public enum EntityState
{
    SNEAKING("sneaking", IEntity::isSneaking, IEntity::setSneaking),
    SPRINTING("sprinting", IEntity::isSprinting, IEntity::setSprinting),
    GROUNDED("grounded", IEntity::isOnGround, IEntity::setOnGround),
    SWIMMING("swimming", IEntity::isSwimming, IEntity::setSwimming),
    RIDING("riding", IEntity::isRiding, IEntity::setRiding),
    FLYING("flying", IEntity::isFlying, IEntity::setFlying),
    GLIDING("gliding", IEntity::isFallFlying, IEntity::setFallFlying);

    public static final int FALL_FLYING_FLAG = 7;

    public final String id;

    private final Predicate<IEntity> getter;
    private final BiConsumer<IEntity, Boolean> setter;

    private EntityState(String id, Predicate<IEntity> getter, BiConsumer<IEntity, Boolean> setter)
    {
        this.id = id;
        this.getter = getter;
        this.setter = setter;
    }

    public boolean get(IEntity entity)
    {
        return this.getter.test(entity);
    }

    public void set(IEntity entity, boolean value)
    {
        this.setter.accept(entity, value);
    }

    public static boolean isOn(double value)
    {
        return value > 0D;
    }

    public static EntityPose pose(IEntity entity)
    {
        return pose(entity.isFallFlying(), entity.isSwimming(), entity.isSneaking());
    }

    public static EntityPose pose(boolean gliding, boolean swimming, boolean sneaking)
    {
        if (gliding)
        {
            return EntityPose.FALL_FLYING;
        }
        else if (swimming)
        {
            return EntityPose.SWIMMING;
        }
        else if (sneaking)
        {
            return EntityPose.CROUCHING;
        }

        return EntityPose.STANDING;
    }
}
