package mchorse.bbs_mod.physics.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import mchorse.bbs_mod.physics.ragdoll.DeathReplay;

@Mixin(value = BaseFilmController.class, remap = false)
public class DeathActorMixin
{
    @Inject(method = "claimActor", at = @At("RETURN"), cancellable = true)
    private void bbs_physics$keepBody(Replay replay, IEntity entity, CallbackInfoReturnable<Boolean> cir)
    {
        BaseFilmController controller = (BaseFilmController) (Object) this;
        var death = DeathReplay.at(replay, Integer.MAX_VALUE);
        if (death == null) return;
        if (!death.baked.get() && (mchorse.bbs_mod.physics.BBSPhysicsSettings.enabled == null
            || !mchorse.bbs_mod.physics.BBSPhysicsSettings.enabled.get())) return;
        var actors = controller.getActors();
        Integer id = actors == null ? null : actors.get(replay.getId());
        if (id != null) BBSModClient.getFilms().markActorDrawn(id);
        int sinceHit = replay.getTick(controller.getTick()) - death.tick.get();
        if (sinceHit >= 0 && sinceHit < 10)
            entity.setHurtTimer(Math.max(entity.getHurtTimer(), 10 - sinceHit));
        entity.setDeathTime(0);
        cir.setReturnValue(true);
    }
}
