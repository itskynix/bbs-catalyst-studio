package mchorse.bbs_mod.film.markers;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.colors.Colors;

public class FilmMarker extends ValueGroup
{
    public static final int DEFAULT_COLOR = 0xffcc44;

    public final ValueInt tick = new ValueInt("tick", 0, 0, Integer.MAX_VALUE);
    public final ValueString title = new ValueString("title", "");
    public final ValueBoolean scripted = new ValueBoolean("scripted", false);
    public final ValueInt color = new ValueInt("color", DEFAULT_COLOR).color();

    public FilmMarker(String id)
    {
        super(id);

        this.add(this.tick);
        this.add(this.title);
        this.add(this.scripted);
        this.add(this.color);
    }

    public static int randomBrightColor()
    {
        return Colors.randomBright();
    }
}
