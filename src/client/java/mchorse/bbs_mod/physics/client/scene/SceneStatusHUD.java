package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.physics.client.forms.PhysicsKeys;

import java.util.ArrayList;
import java.util.List;

public final class SceneStatusHUD
{
    private SceneStatusHUD() {}

    public static String details(SceneStatus status, FilmScene scene)
    {
        List<String> lines = new ArrayList<>();

        lines.add(PhysicsKeys.HUD_TICK.format(status.filmTick(), status.bodies(), Math.max(0, status.computed()), status.end()).get());

        if (scene != null && scene.getFilm() != null)
        {
            for (var replay : scene.getFilm().replays.getList())
            {
                if (!replay.enabled.get()) continue;
                var clip = mchorse.bbs_mod.physics.ragdoll.DeathReplay.at(replay, Integer.MAX_VALUE);
                if (clip == null || clip.baked.get()) continue;
                var hit = scene.getDeathImpact(clip);
                if (hit == null) continue;
                lines.add(mchorse.bbs_mod.l10n.L10n.lang("bbs_physics.death.debug_part").format(hit.bone()).get());
            }
            boolean hasDeath = scene.getFilm().replays.getList().stream().anyMatch(replay ->
            {
                var clip = mchorse.bbs_mod.physics.ragdoll.DeathReplay.at(replay, Integer.MAX_VALUE);
                return replay.enabled.get() && clip != null && !clip.baked.get();
            });
            if (hasDeath)
            {
                lines.add(mchorse.bbs_mod.l10n.L10n.lang("bbs_physics.death.debug_point").get());
                lines.add(mchorse.bbs_mod.l10n.L10n.lang("bbs_physics.death.debug_arrow").get());
            }
        }

        if (!status.ready())
        {
            lines.add(PhysicsKeys.HUD_NOT_RECORDED.format(status.filmTick()).get());
        }

        if (status.ghosts() > 0)
        {
            lines.add(PhysicsKeys.HUD_GHOSTS.format(status.ghosts()).get());
        }

        if (status.outside() > 0)
        {
            lines.add(PhysicsKeys.HUD_OUTSIDE.format(status.outside()).get());
        }

        if (status.lost() > 0)
        {
            lines.add(PhysicsKeys.HUD_LOST.format(status.lost()).get());
        }

        if (status.full()) lines.add(mchorse.bbs_mod.l10n.L10n.lang("bbs_physics.status.full").get());
        else if (status.waiting()) lines.add(mchorse.bbs_mod.l10n.L10n.lang("bbs_physics.status.waiting").get());
        return String.join("\n", lines);
    }
}
