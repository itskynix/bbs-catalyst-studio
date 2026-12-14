package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIDataUtils;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;
import mchorse.bbs_mod.utils.colors.Colors;

import java.io.File;
import java.util.Objects;
import java.util.function.Consumer;

public class UIFilmOverlayPanel extends UIDataOverlayPanel<Film>
{
    private final UIButton open;
    private final UIButton pack;
    private final UIButton more;
    private final UILabel name;
    private final UIFilmPackReport report;
    private UIIcon sceneDuplicate;
    private DataPath observedSelection;

    public UIFilmOverlayPanel(IKey title, UIDataDashboardPanel<Film> panel, Consumer<String> callback)
    {
        super(title, panel, callback);

        this.icon(Icons.FILM);
        this.icons.removeAll();
        this.namesList.openOnSingleClick(false);
        this.names.relative(this.content).xy(8, 6).w(0.43F, -16).h(1F, -13);
        this.names.search.w(1F, -80);
        this.sort.x(1F, -80);

        UIIcon refresh = new UIIcon(Icons.REFRESH, (button) -> this.refresh());
        UIIcon importPack = new UIIcon(Icons.DOWNLOAD, (button) -> this.importPack());

        refresh.tooltip(UIKeys.FILM_MANAGER_REFRESH);
        importPack.tooltip(UIKeys.FILM_PACK_IMPORT);
        this.add.tooltip(UIKeys.GENERAL_ADD);
        refresh.relative(this.names).x(1F, -60).y(0).wh(20, 20);
        importPack.relative(this.names).x(1F, -40).y(0).wh(20, 20);
        this.add.relative(this.names).x(1F, -20).y(0).wh(20, 20);
        this.names.add(refresh, importPack, this.add);

        UIElement details = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int accent = BBSSettings.primaryColor(Colors.A25);
                Area header = new Area(this.area.x, this.area.y, this.area.w, 18);

                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0x3C09131C);
                context.batcher.box(this.area.x, this.area.y, this.area.x + 1, this.area.ey(), accent);
                context.batcher.box(header.x, header.y, header.ex(), header.ey(), 0xDD1E1E1E);
                SlantedShapes.header(context, header, Icons.EDITOR, UIKeys.FILM_MENU_RIGHT_PANEL.get(), header.h);

                super.render(context);
            }
        };

        this.name = UI.label(UIKeys.FILM_MANAGER_SELECT).labelAnchor(0F, 0.5F);
        this.open = new UIButton(UIKeys.PANELS_LANDING_OPEN, (button) -> this.openSelected()).primary();
        this.pack = new UIButton(UIKeys.FILM_PACK_REPORT, (button) -> this.showSelectedReport());
        this.more = new UIButton(UIKeys.FILM_MANAGER_MORE, (button) -> this.openMore());
        this.report = new UIFilmPackReport();

        details.relative(this.content).x(0.43F).w(0.57F).h(1F);
        this.name.relative(details).xy(8, 23).w(1F, -16).h(16);
        this.open.relative(details).xy(8, 44).w(0.22F, -5);
        this.pack.relative(details).x(0.22F, 7).y(44).w(0.51F, -7);
        this.more.relative(details).x(0.73F, 4).y(44).w(0.27F, -12);
        this.report.relative(details).xy(8, 70).w(1F, -16).h(1F, -79);
        details.add(this.name, this.open, this.pack, this.more, this.report);
        this.content.add(details);
        this.setSelection(null);
        this.onClose((event) -> this.setSelection(this.namesList.getVisibleSelection()));
    }

    @Override
    public int getMinWidth()
    {
        return 360;
    }

    @Override
    public int getMinHeight()
    {
        return 194;
    }

    void setSceneDuplicate(UIIcon duplicate)
    {
        this.sceneDuplicate = duplicate;
    }

    void openReport(String id)
    {
        this.panel.showInList(id);

        if (this.getContext() != null)
        {
            this.names.filter("", true);
            this.setSelection(this.namesList.getVisibleSelection());
            this.name.label = IKey.raw(new DataPath(id).getLast());
            this.name.tooltip(IKey.raw(id));
            this.report.show(id);
        }
    }

    private void refresh()
    {
        this.report.reset();
        this.panel.requestNames();
    }

    private void importPack()
    {
        UIContext context = this.getContext();
        File root = this.panel.getDataFolder();

        UIFilmPackActions.importPack(context, root, (id) ->
        {
            if (context == this.getContext() && root.equals(this.panel.getDataFolder()))
            {
                UIDataUtils.requestNames(this.panel.getType(), (films) ->
                {
                    this.panel.fillNames(films);
                    this.openReport(id);
                });
            }
        });
    }

    private void setSelection(DataPath selected)
    {
        boolean film = selected != null && !selected.folder;

        this.observedSelection = selected;
        this.name.label = selected == null ? UIKeys.FILM_MANAGER_SELECT : IKey.raw(selected.getLast());
        this.name.removeTooltip();

        if (selected != null)
        {
            this.name.tooltip(IKey.raw(selected.toString()));
        }

        this.open.setEnabled(film);
        this.pack.setEnabled(film);
        this.more.setEnabled(selected != null && !selected.getLast().equals(".."));
        this.report.reset();
    }

    private void openSelected()
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected != null && !selected.folder && this.callback != null)
        {
            this.close();
            this.callback.accept(selected.toString());
        }
    }

    private void showSelectedReport()
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected != null && !selected.folder)
        {
            this.setSelection(selected);
            this.report.show(selected.toString());
        }
    }

    private void openMore()
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected == null || selected.getLast().equals(".."))
        {
            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            if (!selected.folder)
            {
                menu.action(Icons.DUPE, UIKeys.GENERAL_DUPE, () -> this.dupeData(this.dupe));
                menu.action(Icons.REFRESH, UIKeys.FILM_BACKUPS_TITLE, this::openBackups);

                if (this.sceneDuplicate != null && this.sceneDuplicate.isEnabled() && selected.toString().equals(this.panel.getOpenId()))
                {
                    menu.action(Icons.SCENE, UIKeys.FILM_MANAGER_COPY_FRAME, () -> this.sceneDuplicate.callback.accept(this.sceneDuplicate));
                }
            }

            menu.action(Icons.EDIT, UIKeys.GENERAL_RENAME, () -> this.renameData(this.rename));

            File root = this.panel.getDataFolder();

            if (root != null)
            {
                DataPath folder = selected.folder ? selected : selected.getParent();

                menu.action(Icons.FOLDER, UIKeys.PANELS_CONTEXT_OPEN, () -> UIUtils.openFolder(new File(root, folder.toString())));
            }

            menu.action(Icons.REMOVE, UIKeys.GENERAL_REMOVE, () -> this.removeData(this.remove));
        });
    }

    @Override
    public void render(UIContext context)
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (!Objects.equals(selected, this.observedSelection))
        {
            this.setSelection(selected);
        }

        super.render(context);
    }

    private void openBackups()
    {
        DataPath selected = this.namesList.getCurrentFirst();

        if (selected == null || selected.folder || !(this.panel instanceof UIFilmPanel filmPanel))
        {
            return;
        }

        UIOverlay.addOverlay(this.getContext(), new UIFilmBackupsOverlayPanel(filmPanel, this, selected.toString()), 0.6F, 0.6F);
    }

    public void restoreAsCopy(UIContext context, String target, MapType data)
    {
        this.panel.getType().getRepository().requestKeys((names) ->
        {
            if (names.contains(target) || names.stream().anyMatch((entry) -> entry.startsWith(target + "/"))
                || this.namesList.hasInHierarchy(target))
            {
                context.notifyError(UIKeys.FILM_BACKUPS_EXISTS);

                return;
            }

            this.addNewData(context, target, data);
            this.panel.getData().stampCreationTimeNow();
            this.panel.save();
            this.panel.requestNames();
        });
    }

    @Override
    protected void addNewData(UIContext context, MapType data)
    {
        UIAdvancedFilmDialog dialog = new UIAdvancedFilmDialog(
            this.panel,
            data,
            (targetId) ->
            {
                this.addNewData(context, targetId, data);

                Film film = this.panel.getData();

                if (film != null)
                {
                    film.stampCreationTimeNow();
                    this.panel.save();
                    this.panel.requestNames();
                }
            }
        );

        UIOverlay.addOverlay(context, dialog, 640, 400);
    }

    @Override
    protected void dupeData(String name)
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected == null || selected.folder || name.trim().isEmpty() || this.namesList.hasInHierarchy(name))
        {
            return;
        }

        String id = selected.toString();

        if (id.equals(this.panel.getOpenId()))
        {
            super.dupeData(name);

            if (name.equals(this.panel.getOpenId()))
            {
                this.panel.getData().stampCreationTimeNow();
                this.panel.save();
            }

            return;
        }

        UIContext context = this.getContext();

        FilmPackReport.loadSnapshot(id, (film) ->
        {
            if (film == null)
            {
                context.notifyError(UIKeys.PANELS_LOADING_FAILED.format(id));
            }
            else if (this.getContext() == context && !this.namesList.hasInHierarchy(name))
            {
                film.stampCreationTimeNow();
                this.panel.getType().getRepository().save(name, film.toData().asMap());
                this.panel.requestNames();
            }
        });
    }

    @Override
    protected void renameData(String name)
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected == null || selected.folder || name.trim().isEmpty() || this.namesList.hasInHierarchy(name))
        {
            return;
        }

        String id = selected.toString();

        if (id.equals(this.panel.getOpenId()))
        {
            super.renameData(name);
        }
        else
        {
            this.panel.getType().getRepository().rename(id, name);
            this.namesList.removeFile(id);
            this.namesList.addFile(name);
            this.panel.onDataRenamed(id, name);
        }
    }

    @Override
    protected void renameFolder(String name)
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected == null || !selected.folder || selected.getLast().equals("..") || name.trim().isEmpty())
        {
            return;
        }

        String from = selected.toString();

        this.panel.getType().getRepository().renameFolder(from, name, (success) ->
        {
            if (success)
            {
                Film film = this.panel.getData();

                if (film != null && film.getId().startsWith(from + "/"))
                {
                    film.setId(name + film.getId().substring(from.length()));
                }

                this.panel.onDataFolderRenamed(from, name);
                this.panel.requestNames();
            }
        });
    }

    @Override
    protected void removeData()
    {
        DataPath selected = this.namesList.getVisibleSelection();

        if (selected == null || selected.folder)
        {
            return;
        }

        String id = selected.toString();

        if (id.equals(this.panel.getOpenId()))
        {
            super.removeData();
        }
        else
        {
            this.panel.getType().getRepository().delete(id);
            this.namesList.removeFile(id);
            this.panel.onDataRemoved(id);
        }
    }
}
