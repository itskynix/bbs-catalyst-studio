package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.physics.engine.FilmPhysics;

import java.util.List;
import java.util.Set;

public final class SceneEdits
{
    private static final Set<String> REPLAY_COSMETIC = Set.of(
        "category", "label", "name_tag",
        "shadow", "shadow_size", "shadow_follow", "shadow_offset",
        "axes_preview", "axes_preview_bone", "fp");

    private static final Set<String> FORM_COSMETIC = Set.of(
        "color", "color_overlay", "render_layer", "lighting", "name", "track_name", "uiScale", "shaderShadow", "additive_color",
        "hitbox", "hitboxWidth", "hitboxHeight", "hitboxSneakMultiplier", "hitboxEyeHeight",
        "hp", "movement_speed", "step_height", "keybind");

    private SceneEdits()
    {}

    public static Film filmOf(BaseValue value)
    {
        for (BaseValue current = value; current != null; current = current.getParent())
        {
            if (current instanceof Film film)
            {
                return film;
            }
        }

        return null;
    }

    public static boolean matters(List<String> path)
    {
        if (path.contains(FilmPhysics.KEY))
        {
            return true;
        }

        int replays = path.indexOf("replays");

        if (replays < 0)
        {
            return false;
        }

        int what = replays + 2;

        if (what >= path.size())
        {
            return true;
        }

        String property = path.get(what);

        if (REPLAY_COSMETIC.contains(property))
        {
            return false;
        }

        String named;

        if (property.equals("form"))
        {
            named = path.get(path.size() - 1);
        }
        else if (property.equals("properties") && what + 1 < path.size())
        {
            named = path.get(what + 1);
        }
        else
        {
            return true;
        }

        int slash = named.lastIndexOf('/');

        return !FORM_COSMETIC.contains(slash < 0 ? named : named.substring(slash + 1));
    }

    static boolean isCosmeticReplayValue(String id)
    {
        return REPLAY_COSMETIC.contains(id);
    }

    static String trackProperty(List<String> path)
    {
        int replays = path.indexOf("replays");
        int what = replays + 2;

        if (replays < 0 || what + 1 >= path.size() || !path.get(what).equals("properties"))
        {
            return null;
        }

        String named = path.get(what + 1);
        int slash = named.lastIndexOf('/');

        return slash < 0 ? named : named.substring(slash + 1);
    }
}
