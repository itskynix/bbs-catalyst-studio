package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.vehicle.BoatEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Exposes boat paddle animation phases so recorded boats row smoothly in Recap Studio. */
@Mixin(BoatEntity.class)
public interface RecapBoatAccessor
{
    @Accessor("paddlePhases")
    float[] bbs$getPaddlePhases();
}
