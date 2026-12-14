package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.tooltips.TooltipPlacement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;

final class UIFilmPackReport extends UIElement
{
    private final UILabel status;
    private final UIList<FilmPackReport.Entry> entries;
    private final UIButton export;
    private Film snapshot;
    private int generation;

    UIFilmPackReport()
    {
        UILabel title = UI.label(UIKeys.FILM_PACK_REPORT).color(Colors.WHITE);
        UILabel source = UI.label(UIKeys.FILM_PACK_SAVED).color(Colors.LIGHTER_GRAY);

        this.status = UI.label(UIKeys.PANELS_LOADING);
        this.export = new UIButton(UIKeys.FILM_PACK_EXPORT, (button) -> UIFilmPackActions.exportPack(this.getContext(), this.snapshot));
        this.entries = new UIList<>(null)
        {
            @Override
            protected String elementToString(UIContext context, int index, FilmPackReport.Entry entry)
            {
                IKey label = switch (entry.status())
                {
                    case MISSING -> UIKeys.FILM_PACK_MISSING;
                    case EXTERNAL -> UIKeys.FILM_PACK_EXTERNAL;
                    case PACKABLE -> UIKeys.FILM_PACK_PACKABLE;
                };

                return label.get() + " · " + entry.name();
            }

            @Override
            public void renderTooltip(UIContext context, Area area)
            {
                int index = this.getIndexAtCursor(context);

                if (this.exists(index))
                {
                    String label = this.elementToString(context, index, this.getList().get(index));
                    int width = context.batcher.getFont().getWidth(label);
                    int height = context.batcher.getFont().getHeight();

                    if (width > this.area.w - 12)
                    {
                        Area card = TooltipPlacement.nearMouse(context, width + 6, height + 6, 2, true, 0, Area.SHARED);

                        context.batcher.textCard(label, card.x + 3, card.y + 3);
                    }
                }
            }
        };

        title.relative(this).xy(6, 4).w(1F, -12).h(12);
        source.relative(this).xy(6, 17).w(1F, -12).h(12);
        this.status.relative(this).xy(6, 33).w(1F, -12).h(12);
        this.entries.relative(this).xy(2, 48).w(1F, -4).h(1F, -74);
        this.export.relative(this).x(6).y(1F, -23).w(1F, -12);
        this.add(title, source, this.status, this.entries, this.export);
        this.setVisible(false);
    }

    void show(String id)
    {
        int request = ++this.generation;

        this.snapshot = null;
        this.export.setEnabled(false);
        this.entries.setList(List.of());
        this.entries.scroll.setScroll(0);
        this.status.label = UIKeys.PANELS_LOADING;
        this.setVisible(true);

        FilmPackReport.loadSnapshot(id, (film) ->
        {
            if (request != this.generation)
            {
                return;
            }

            if (film == null)
            {
                this.status.label = UIKeys.FILM_PACK_LOAD_FAILED;

                return;
            }

            try
            {
                List<FilmPackReport.Entry> result = FilmPackReport.scan(film);

                this.status.label = result.isEmpty() ? UIKeys.FILM_PACK_EMPTY : UIKeys.FILM_PACK_COUNT.format(result.size());
                this.entries.setList(result);
                this.snapshot = film;
                this.export.setEnabled(true);
            }
            catch (RuntimeException e)
            {
                BBSMod.LOGGER.warn("Could not scan assets for film {}", id, e);
                this.status.label = UIKeys.FILM_PACK_SCAN_FAILED;
            }
        });
    }

    void reset()
    {
        this.generation++;
        this.snapshot = null;
        this.export.setEnabled(false);
        this.setVisible(false);
        this.entries.setList(List.of());
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0x66080F16);
        context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.primaryColor(Colors.A25));

        super.render(context);
    }
}
