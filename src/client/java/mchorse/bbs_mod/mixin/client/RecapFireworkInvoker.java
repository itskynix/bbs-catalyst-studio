package mchorse.bbs_mod.mixin.client;

import net.minecraft.entity.projectile.FireworkRocketEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Exposes FireworkRocketEntity#wasShotByEntity so Recap can skip Elytra boost rockets attached
 * to a gliding player without hiding free-flying fireworks.
 */
@Mixin(FireworkRocketEntity.class)
public interface RecapFireworkInvoker
{
    @Invoker("wasShotByEntity")
    boolean bbs$wasShotByEntity();
}
