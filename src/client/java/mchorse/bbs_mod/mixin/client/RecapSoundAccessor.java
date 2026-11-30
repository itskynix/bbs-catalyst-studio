package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.sound.AbstractSoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSoundInstance.class)
public interface RecapSoundAccessor
{
    @Accessor("volume")
    float bbs$getVolume();

    @Accessor("pitch")
    float bbs$getPitch();
}
