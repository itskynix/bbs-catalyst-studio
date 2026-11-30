package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Entity.class)
public interface RecapEntityFlagInvoker
{
    @Invoker("getFlag")
    boolean bbs$getFlag(int index);

    @Invoker("setFlag")
    void bbs$setFlag(int index, boolean value);
}
