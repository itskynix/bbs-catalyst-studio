package mchorse.bbs_mod.forms.entities;

import java.util.List;

public class EmoteState
{
    public static final String GESTURE = "gesture";
    public static final String STYLE = "rest_style";

    public boolean live;
    public String gesture = "";
    public String style = "";

    private List<EmoteLayer> gestures = List.of();
    private List<EmoteLayer> styles = List.of();

    public static boolean is(String id)
    {
        return GESTURE.equals(id) || STYLE.equals(id);
    }

    public void set(List<EmoteLayer> gestures, List<EmoteLayer> styles)
    {
        this.gestures = gestures;
        this.styles = styles;
    }

    public List<EmoteLayer> getGestures(float transition)
    {
        return this.gestures;
    }

    public List<EmoteLayer> getStyles(float transition)
    {
        return this.styles;
    }
}
