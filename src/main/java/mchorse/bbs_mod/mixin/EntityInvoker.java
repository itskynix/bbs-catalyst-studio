package mchorse.bbs_mod.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface EntityInvoker
{
    @Invoker("setFlag")
    public void bbs$setFlag(int index, boolean value);
}
