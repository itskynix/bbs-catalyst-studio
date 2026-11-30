package mchorse.bbs_mod.mixin.client;

import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(World.class)
public interface RecapWorldWeatherAccessor
{
    @Accessor("rainGradient")
    float bbs$getRainGradient();

    @Accessor("thunderGradient")
    float bbs$getThunderGradient();
}
