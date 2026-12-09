package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.items.UIItemGrid;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.GridLayout;
import mchorse.bbs_mod.ui.utils.cells.CellPainter;
import mchorse.bbs_mod.ui.utils.cells.CellState;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.NaturalOrderComparator;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;

public class UIImportReplaysPanel extends UIConfirmOverlayPanel
{
    private static final int ROW_HEIGHT = 36;
    private static final int ROW_PREVIEW = 32;
    private static final int CELL_SIZE = 84;

    private static boolean lastTracks = true;
    private static boolean lastActions = true;
    private static boolean lastGrid = false;

    private final String currentFilmId;
    private final UIStringList films = new UIStringList((list) ->
    {
        if (!list.isEmpty())
        {
            this.loadFilm(list.get(0));
        }
    });
    private final ReplayRows rows = new ReplayRows(this);
    private final ReplayGrid grid = new ReplayGrid(this);
    private final UIIcon listButton;
    private final UIIcon gridButton;
    private final UIToggle tracks;
    private final UIToggle actions;

    private final List<Replay> shown = new ArrayList<>();
    private List<Replay> picked = new ArrayList<>();
    private int requested;

    public UIImportReplaysPanel(Film current, Importer importer)
    {
        super(UIKeys.SCENE_REPLAYS_IMPORT_TITLE, IKey.EMPTY, null);

        this.currentFilmId = current == null ? "" : current.getId();
        this.message.setVisible(false);
        this.fillsOverlay();

        this.films.background();
        this.films.scroll.scrollItemSize = 16;
        this.films.emptyState(UIKeys.SCENE_REPLAYS_IMPORT_NO_FILMS);

        this.rows.background().multi();
        this.rows.scroll.scrollItemSize = ROW_HEIGHT;
        this.rows.emptyState(UIKeys.SCENE_REPLAYS_IMPORT_PICK_FILM);

        this.grid.background().multi();
        this.grid.setCellSize(CELL_SIZE);

        this.listButton = new UIIcon(Icons.LIST, (b) -> this.setGrid(false));
        this.listButton.tooltip(UIKeys.SCENE_REPLAYS_IMPORT_VIEW_LIST);
        this.listButton.highlight(() -> !lastGrid, Direction.BOTTOM);

        this.gridButton = new UIIcon(Icons.GALLERY, (b) -> this.setGrid(true));
        this.gridButton.tooltip(UIKeys.SCENE_REPLAYS_IMPORT_VIEW_GRID);
        this.gridButton.highlight(() -> lastGrid, Direction.BOTTOM);

        this.tracks = new UIToggle(UIKeys.SCENE_REPLAYS_IMPORT_TRACKS, lastTracks, (b) -> lastTracks = b.getValue());
        this.actions = new UIToggle(UIKeys.SCENE_REPLAYS_IMPORT_ACTIONS, lastActions, (b) -> lastActions = b.getValue());
        this.tracks.tooltip(UIKeys.SCENE_REPLAYS_IMPORT_TRACKS_TOOLTIP);
        this.actions.tooltip(UIKeys.SCENE_REPLAYS_IMPORT_ACTIONS_TOOLTIP);

        UISearchList<String> filmSearch = new UISearchList<>(this.films);

        filmSearch.label(UIKeys.GENERAL_SEARCH);

        UIElement body = new UIElement();

        body.relative(this.content).xy(6, 6).w(1F, -12).h(1F, -40);

        filmSearch.relative(body).x(0).y(0).w(0.4F, -3).h(1F, -46);
        this.listButton.relative(body).x(1F, -38).y(0).w(18).h(16);
        this.gridButton.relative(body).x(1F, -18).y(0).w(18).h(16);
        this.rows.relative(body).x(0.4F, 3).y(20).w(0.6F, -3).h(1F, -66);
        this.grid.relative(body).x(0.4F, 3).y(20).w(0.6F, -3).h(1F, -66);
        this.tracks.relative(body).x(0).y(1F, -42).w(1F).h(20);
        this.actions.relative(body).x(0).y(1F, -20).w(1F).h(20);

        this.confirm.w(1F, -10);
        this.content.add(body);
        body.add(filmSearch, this.listButton, this.gridButton, this.rows, this.grid, this.tracks, this.actions);

        this.applyView();

        this.callback = (ok) ->
        {
            if (!ok || this.picked.isEmpty())
            {
                return;
            }

            List<Integer> indices = new ArrayList<>();

            for (int i = 0; i < this.shown.size(); i++)
            {
                if (this.picked.contains(this.shown.get(i)))
                {
                    indices.add(i);
                }
            }

            if (!indices.isEmpty())
            {
                importer.accept(this.sourceFilm, indices, this.tracks.getValue(), this.actions.getValue());
            }
        };

        this.loadFilmList();
    }

    private Film sourceFilm;

    private void setGrid(boolean grid)
    {
        lastGrid = grid;

        this.applyView();
    }

    private void applyView()
    {
        this.rows.setVisible(!lastGrid);
        this.grid.setVisible(lastGrid);

        if (lastGrid)
        {
            this.grid.selection.setAll(this.picked);
        }
        else
        {
            this.rows.selection.setAll(this.picked);
        }
    }

    private void setPicked(List<Replay> picked)
    {
        this.picked = new ArrayList<>(picked);
    }

    private void loadFilmList()
    {
        ContentType.FILMS.getRepository().requestKeys((keys) -> MinecraftClient.getInstance().execute(() ->
        {
            List<String> ids = new ArrayList<>();

            for (String key : keys)
            {
                if (!key.endsWith("/") && !key.equals(this.currentFilmId))
                {
                    ids.add(key);
                }
            }

            ids.sort((a, b) -> NaturalOrderComparator.compare(true, a, b));

            this.films.clear();
            this.films.add(ids);
            this.films.update();
        }));
    }

    private void loadFilm(String id)
    {
        int ticket = ++this.requested;

        this.sourceFilm = null;
        this.shown.clear();
        this.picked = new ArrayList<>();
        this.rows.setList(new ArrayList<>());
        this.grid.relayout();

        ContentType.FILMS.getRepository().load(id, (data) -> MinecraftClient.getInstance().execute(() ->
        {
            if (ticket != this.requested || !(data instanceof Film film))
            {
                return;
            }

            this.sourceFilm = film;
            this.shown.addAll(film.replays.getList());
            this.rows.setList(new ArrayList<>(this.shown));
            this.setPicked(this.shown);
            this.applyView();
            this.grid.relayout();
        }));
    }

    private static void renderPreview(UIContext context, Replay replay, int x1, int y1, int x2, int y2)
    {
        Form form = replay.form.get();

        if (form == null)
        {
            return;
        }

        context.batcher.clip(x1, y1, x2 - x1, y2 - y1, context);
        FormUtilsClient.renderUI(form, context, x1, y1, x2, y2);
        context.batcher.unclip(context);
    }

    private static String nameOf(List<Replay> all, Replay replay)
    {
        return (all.indexOf(replay) + 1) + ". " + replay.getName();
    }

    @FunctionalInterface
    public interface Importer
    {
        void accept(Film source, List<Integer> indices, boolean tracks, boolean actions);
    }

    private static class ReplayRows extends UIList<Replay>
    {
        private final UIImportReplaysPanel panel;

        public ReplayRows(UIImportReplaysPanel panel)
        {
            super((list) -> panel.setPicked(list), (a, b) -> a == b);

            this.panel = panel;
        }

        @Override
        public void renderListElement(UIContext context, Replay replay, int i, int x, int y, boolean hover, boolean selected)
        {
            int h = this.scroll.scrollItemSize;
            int textY = y + (h - context.batcher.getFont().getHeight()) / 2;

            RowStyle.row(context.batcher, x, y, this.area.w, h, 0, false, hover, selected);

            renderPreview(context, replay, x + 4, y + (h - ROW_PREVIEW) / 2, x + 4 + ROW_PREVIEW, y + (h + ROW_PREVIEW) / 2);

            String name = context.batcher.getFont().limitToWidth(nameOf(this.panel.shown, replay), this.area.w - ROW_PREVIEW - 18);

            context.batcher.textShadow(name, x + ROW_PREVIEW + 12, textY, RowStyle.textColor(hover || selected));
        }
    }

    private static class ReplayGrid extends UIItemGrid<Replay>
    {
        private final UIImportReplaysPanel panel;

        public ReplayGrid(UIImportReplaysPanel panel)
        {
            super((list) -> panel.setPicked(list), (a, b) -> a == b, new GridLayout(0, 6, 3, 6, 6, 1F));

            this.panel = panel;
        }

        @Override
        protected List<Replay> visible()
        {
            return this.panel.shown;
        }

        @Override
        protected String caption(Replay item)
        {
            return nameOf(this.panel.shown, item);
        }

        @Override
        protected boolean showsCaption(UIContext context, Replay item, int cellWidth)
        {
            return CellPainter.captionFits(context, this.caption(item), cellWidth);
        }

        @Override
        protected void renderCell(UIContext context, Replay replay, int x, int y, int w, int h, CellState state)
        {
            context.batcher.clip(x, y, w, h, context);

            CellPainter.marks(context, x, y, w, h, state);

            renderPreview(context, replay, x + 3, y + 3, x + w - 3, y + h - CellPainter.CAPTION_HEIGHT);

            CellPainter.dim(context, x, y, w, h, state);
            CellPainter.caption(context, this.caption(replay), x, y, w, h, state.hover || state.selected);
            CellPainter.bar(context, x, y, w, h, state);

            context.batcher.unclip(context);
        }

        @Override
        protected void renderContent(UIContext context)
        {
            super.renderContent(context);

            if (this.visible().isEmpty())
            {
                String label = UIKeys.SCENE_REPLAYS_IMPORT_PICK_FILM.get();

                context.batcher.textShadow(label, this.area.mx(context.batcher.getFont().getWidth(label)), this.area.my(context.batcher.getFont().getHeight()), Colors.GRAY);
            }
        }
    }
}
