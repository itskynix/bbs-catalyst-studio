package mchorse.bbs_mod.mixin.client.iris;

import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Iris.class)
public interface IrisInvoker
{
    @Invoker(value = "destroyEverything", remap = false)
    public static void bbs$destroyEverything()
    {
        throw new AssertionError();
    }
}
