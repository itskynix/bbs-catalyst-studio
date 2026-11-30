package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ItemEntity.class)
public interface RecapItemEntityAccessor
{
    @Accessor("itemAge")
    void bbs$setItemAge(int itemAge);
}
