package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.vehicle.BoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BoatEntity.class)
public interface RecapBoatAccessor
{
    @Accessor("paddlePhases")
    float[] bbs$getPaddlePhases();
}
