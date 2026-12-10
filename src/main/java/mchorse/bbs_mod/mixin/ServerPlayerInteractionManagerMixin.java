package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import mchorse.bbs_mod.actions.ChangeCause;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.UUID;

@Mixin(ServerPlayerInteractionManager.class)
public class ServerPlayerInteractionManagerMixin
{
    @Shadow
    protected ServerPlayerEntity player;

    @WrapMethod(method = "update")
    private void bbs$causeUpdate(Operation<Void> original)
    {
        UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call();
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }
}
