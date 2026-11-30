package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapDress;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The skin and cape Recap Studio gives a recorded player, for the one draw of it. */
@Mixin(AbstractClientPlayerEntity.class)
public class RecapSkinMixin
{
    @Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true)
    private void bbs$recapSkin(CallbackInfoReturnable<SkinTextures> info)
    {
        SkinTextures skin = RecapDress.skinFor((AbstractClientPlayerEntity) (Object) this);

        if (skin != null)
        {
            info.setReturnValue(skin);
        }
    }

    @Inject(method = "isSpectator", at = @At("HEAD"), cancellable = true)
    private void bbs$recapSpectator(CallbackInfoReturnable<Boolean> info)
    {
        if (mchorse.bbs_mod.recap.RecapScene.isLendingActor((AbstractClientPlayerEntity) (Object) this))
        {
            info.setReturnValue(mchorse.bbs_mod.recap.RecapScene.isRecordedSpectator());
        }
    }
}
