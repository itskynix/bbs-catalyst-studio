package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;

import java.util.function.Consumer;

public class UIFilmOverlayPanel extends UIDataOverlayPanel<Film>
{
    public UIFilmOverlayPanel(IKey title, UIDataDashboardPanel<Film> panel, Consumer<String> callback)
    {
        super(title, panel, callback);

        UIIcon backups = new UIIcon(Icons.REFRESH, (button) -> this.openBackups())
        {
            @Override
            public boolean isEnabled()
            {
                DataPath selected = UIFilmOverlayPanel.this.namesList.getCurrentFirst();

                return super.isEnabled() && selected != null && !selected.folder;
            }
        };
        backups.tooltip(UIKeys.FILM_BACKUPS_TITLE);
        this.icons.add(backups);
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
        super.dupeData(name);

        Film film = this.panel.getData();

        if (film != null)
        {
            film.stampCreationTimeNow();
            this.panel.save();
        }
    }
}
