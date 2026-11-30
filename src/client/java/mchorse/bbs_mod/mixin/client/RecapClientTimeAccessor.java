package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientWorld.Properties.class)
public interface RecapClientTimeAccessor
{
    @Accessor("timeOfDay")
    long bbs$getTimeOfDay();
}
