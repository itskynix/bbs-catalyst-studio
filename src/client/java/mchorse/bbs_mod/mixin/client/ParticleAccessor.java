package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.particle.Particle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Particle.class)
public interface ParticleAccessor
{
    @Accessor("alpha")
    public void bbs$setAlpha(float alpha);

    @Accessor("age")
    public void bbs$setAge(int age);

    @Accessor("prevPosX")
    public double bbs$getPrevX();

    @Accessor("prevPosY")
    public double bbs$getPrevY();

    @Accessor("prevPosZ")
    public double bbs$getPrevZ();

    @Accessor("x")
    public double bbs$getX();

    @Accessor("y")
    public double bbs$getY();

    @Accessor("z")
    public double bbs$getZ();
}
