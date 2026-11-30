package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Exposes {@code ItemEntity.itemAge} so Recap ghost items spin and bob smoothly at the recorded
 * tick instead of remaining stuck at age 0 and jittering across sub-tick boundaries.
 */
@Mixin(ItemEntity.class)
public interface RecapItemEntityAccessor
{
    @Accessor("itemAge")
    void bbs$setItemAge(int itemAge);
}
