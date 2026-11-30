package qualet.irlite.client.light;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.L10n;
import qualet.irlite.forms.LightForm;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ReplaySelection
{
    public enum Mode { LEGACY, SELECTED, INHERIT }

    public record Selection(String film, Set<String> replays, Mode mode)
    {
        public static final Selection EMPTY = new Selection("", Set.of(), Mode.LEGACY);

        public boolean isEmpty()
        {
            return this.replays.isEmpty();
        }

        public boolean belongsTo(Film film)
        {
            return film != null && this.film.equals(film.getId());
        }
    }

    private ReplaySelection()
    {}

    public static boolean isSelectable(Form root)
    {
        return !(root instanceof LightForm);
    }

    public static Selection decode(String value)
    {
        if (value == null || value.isBlank())
        {
            return Selection.EMPTY;
        }

        try
        {
            JsonObject json = JsonParser.parseString(value).getAsJsonObject();
            Set<String> replays = new LinkedHashSet<>();
            JsonElement list = json.get("replays");

            if (list != null && list.isJsonArray())
            {
                for (JsonElement item : list.getAsJsonArray())
                {
                    String id = item.getAsString();

                    if (!id.isEmpty())
                    {
                        replays.add(id);
                    }
                }
            }

            JsonElement film = json.get("film");

            JsonElement mode = json.get("mode");
            Mode decodedMode = mode == null ? Mode.LEGACY
                : "inherit".equals(mode.getAsString()) ? Mode.INHERIT
                : "selected".equals(mode.getAsString()) ? Mode.SELECTED : Mode.LEGACY;

            return new Selection(film == null ? "" : film.getAsString(), replays, decodedMode);
        }
        catch (RuntimeException e)
        {
            return Selection.EMPTY;
        }
    }

    public static String encode(String film, Collection<String> replays)
    {
        return encode(film, replays, Mode.LEGACY);
    }

    public static String encode(String film, Collection<String> replays, Mode mode)
    {
        JsonObject json = new JsonObject();
        JsonArray array = new JsonArray();

        for (String id : new LinkedHashSet<>(replays))
        {
            if (!id.isEmpty())
            {
                array.add(id);
            }
        }

        json.addProperty("film", film == null ? "" : film);
        json.add("replays", array);

        if (mode != Mode.LEGACY)
        {
            json.addProperty("mode", mode == Mode.INHERIT ? "inherit" : "selected");
        }

        return json.toString();
    }

    public static String describe(Selection selection, Film film)
    {
        if (selection.isEmpty())
        {
            return L10n.lang("irlights.forms.replays.nobody", "nobody").get();
        }

        if (!selection.belongsTo(film))
        {
            return L10n.lang("irlights.forms.replays.other_film", "%s replay(s) of another film").format(selection.replays().size()).get();
        }

        List<Replay> replays = film.replays.getList();
        StringBuilder out = new StringBuilder();
        int missing = 0;

        for (String id : selection.replays())
        {
            int index = -1;

            for (int i = 0; i < replays.size(); i++)
            {
                if (replays.get(i).getId().equals(id))
                {
                    index = i;

                    break;
                }
            }

            if (index < 0)
            {
                missing++;

                continue;
            }

            if (out.length() > 0)
            {
                out.append(", ");
            }

            out.append(index);
        }

        if (missing > 0)
        {
            out.append(out.length() > 0 ? " (+" : "(").append(L10n.lang("irlights.forms.replays.removed", "%s removed").format(missing).get()).append(")");
        }

        return out.toString();
    }
}
