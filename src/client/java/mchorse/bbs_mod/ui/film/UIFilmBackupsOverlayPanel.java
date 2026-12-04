package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.manager.BackupInfo;
import mchorse.bbs_mod.utils.repos.IRepository;

import java.util.ArrayList;
import java.util.List;

public class UIFilmBackupsOverlayPanel extends UIOverlayPanel
{
    private final UIFilmPanel panel;
    private final UIFilmOverlayPanel films;
    private final String id;

    private final List<BackupInfo> infos = new ArrayList<>();

    public UIStringList list;
    public UIButton openCopy;
    public UIButton revert;
    public UIButton take;

    public UIFilmBackupsOverlayPanel(UIFilmPanel panel, UIFilmOverlayPanel films, String id)
    {
        super(UIKeys.FILM_BACKUPS_TITLE);

        this.panel = panel;
        this.films = films;
        this.id = id;

        this.list = new UIStringList((l) -> this.updateButtons());
        this.list.background();
        this.list.emptyState(UIKeys.FILM_BACKUPS_EMPTY);

        this.openCopy = new UIButton(UIKeys.FILM_BACKUPS_OPEN_COPY, (b) -> this.openCopy());
        this.revert = new UIButton(UIKeys.FILM_BACKUPS_REVERT, (b) -> this.revert());
        this.take = new UIButton(UIKeys.FILM_BACKUPS_TAKE, (b) -> FilmBackups.take(this.panel, this.id, this::refresh));

        UIElement buttons = UI.row(4, this.openCopy, this.revert, this.take);

        this.list.relative(this.content).xy(6, 6).w(1F, -12).h(1F, -38);
        buttons.relative(this.content).x(6).y(1F, -26).w(1F, -12).h(20);

        this.content.add(this.list, buttons);
        this.refresh();
    }

    private void refresh()
    {
        this.repository().requestBackupList(this.id, (infos) ->
        {
            this.infos.clear();
            this.infos.addAll(infos);
            this.list.clear();

            for (BackupInfo info : infos)
            {
                this.list.add(FilmBackups.describe(info));
            }

            this.list.setIndex(infos.isEmpty() ? -1 : 0);
            this.updateButtons();
        });
    }

    private BackupInfo selected()
    {
        int index = this.list.getIndex();

        return index >= 0 && index < this.infos.size() ? this.infos.get(index) : null;
    }

    private void updateButtons()
    {
        BackupInfo info = this.selected();
        boolean usable = info != null && info.readable;

        this.openCopy.setEnabled(usable && this.films != null);
        this.revert.setEnabled(usable);
    }

    @SuppressWarnings("unchecked")
    private IRepository<Film> repository()
    {
        return (IRepository<Film>) this.panel.getType().getRepository();
    }

    private void openCopy()
    {
        BackupInfo info = this.selected();
        UIContext context = this.getContext();

        if (info == null || this.films == null)
        {
            return;
        }

        this.repository().load(info.key, (backup) ->
        {
            if (backup == null)
            {
                context.notifyError(UIKeys.FILM_BACKUPS_ERROR);

                return;
            }

            String folder = this.id.substring(0, this.id.lastIndexOf('/') + 1);
            String name = this.id.substring(this.id.lastIndexOf('/') + 1);
            UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(UIKeys.FILM_BACKUPS_RESTORE, UIKeys.FILM_BACKUPS_DESCRIPTION, (value) ->
            {
                if (value.trim().isEmpty())
                {
                    context.notifyError(UIKeys.PANELS_MODALS_EMPTY);

                    return;
                }

                this.films.restoreAsCopy(context, folder + value.trim(), backup.toData().asMap());
            });

            prompt.text.filename();
            prompt.text.setText(name + "_" + FilmBackups.stamp(info.time));
            this.close();
            UIOverlay.addOverlay(context, prompt);
        });
    }

    private void revert()
    {
        BackupInfo info = this.selected();
        UIContext context = this.getContext();

        if (info == null)
        {
            return;
        }

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(UIKeys.FILM_BACKUPS_REVERT, UIKeys.FILM_BACKUPS_REVERT_DESCRIPTION, (yes) ->
        {
            if (yes)
            {
                FilmBackups.revert(this.panel, this.id, info, context);
            }
        });

        this.close();
        UIOverlay.addOverlay(context, confirm);
    }
}
