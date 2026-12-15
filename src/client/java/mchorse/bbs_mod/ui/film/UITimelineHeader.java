package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.film.details.UIDetailsTabs;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

public class UITimelineHeader extends UIElement
{
    public static final int HEIGHT = 19;

    private final UIFilmPanel panel;
    private final UIDetailsTabs tabs;

    private int placed = -1;

    public UITimelineHeader(UIFilmPanel panel, UIIcon... icons)
    {
        this.panel = panel;
        this.tabs = new UIDetailsTabs((index) ->
        {
            if (index >= 0 && index < icons.length)
            {
                icons[index].clickItself();
            }
        }).style(BBSSettings.timelineTabStyle);

        this.tabs.addTab(UIKeys.FILM_TIMELINE_CAMERA, Icons.FRUSTUM);
        this.tabs.addTab(UIKeys.FILM_TIMELINE_CHARACTER, Icons.SCENE);
        this.tabs.addTab(UIKeys.FILM_TIMELINE_POV, Icons.LOOKING);
        this.tabs.addTab(UIKeys.FILM_TIMELINE_WORLD, Icons.GLOBE);
        this.tabs.relative(this).x(0).y(0).w(100).h(HEIGHT);
        this.add(this.tabs);
    }

    public UIElement getTabs()
    {
        return this.tabs;
    }

    @Override
    public void render(UIContext context)
    {
        Area a = this.area;
        FontRenderer font = context.batcher.getFont();
        String time = this.panel.getTimelineTime();
        int timeWidth = time.isEmpty() ? 0 : font.getWidth(time) + 12;
        int wanted = Math.max(40, Math.min(this.tabs.preferredWidth(font), a.w - timeWidth));

        if (wanted != this.placed)
        {
            this.placed = wanted;
            this.tabs.w(wanted);
            this.resize();
        }

        this.tabs.setCurrent(this.panel.getTimelineIndex());

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), BBSSettings.deepSurface());

        if (!time.isEmpty())
        {
            context.batcher.text(time, a.ex() - font.getWidth(time) - 6, a.y + (HEIGHT - font.getHeight()) / 2 + 1, Colors.LIGHTEST_GRAY);
        }

        super.render(context);
    }
}
