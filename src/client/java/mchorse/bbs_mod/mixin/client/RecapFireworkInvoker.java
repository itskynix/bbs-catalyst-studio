package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(FireworkRocketEntity.class)
public interface RecapFireworkInvoker
{
    @Invoker("wasShotByEntity")
    boolean bbs$wasShotByEntity();
}
