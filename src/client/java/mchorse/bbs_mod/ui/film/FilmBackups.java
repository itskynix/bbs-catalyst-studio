package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.utils.manager.BackupInfo;
import mchorse.bbs_mod.utils.repos.IRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

public class FilmBackups
{
    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;

    @SuppressWarnings("unchecked")
    private static IRepository<Film> repository(UIFilmPanel panel)
    {
        return (IRepository<Film>) panel.getType().getRepository();
    }

    private static boolean isOpen(UIFilmPanel panel, String id)
    {
        return panel.getData() != null && id.equals(panel.getData().getId());
    }


    public static void take(UIFilmPanel panel, String id, Runnable after)
    {
        UIContext context = panel.getContext();

        if (id == null || context == null)
        {
            return;
        }

        UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(UIKeys.FILM_BACKUPS_TAKE, UIKeys.FILM_BACKUPS_TAKE_DESCRIPTION, (label) ->
        {
            Consumer<MapType> backUp = (data) -> repository(panel).createBackup(id, data, label, (ok) ->
            {
                if (ok)
                {
                    context.notifySuccess(UIKeys.FILM_BACKUPS_TAKEN);
                }
                else
                {
                    context.notifyError(UIKeys.FILM_BACKUPS_TAKE_FAILED);
                }

                if (after != null)
                {
                    after.run();
                }
            });

            if (isOpen(panel, id))
            {
                backUp.accept(panel.getData().toData().asMap());
            }
            else
            {
                repository(panel).load(id, (film) ->
                {
                    if (film == null)
                    {
                        context.notifyError(UIKeys.FILM_BACKUPS_TAKE_FAILED);
                    }
                    else
                    {
                        backUp.accept(film.toData().asMap());
                    }
                });
            }
        });

        UIOverlay.addOverlay(context, prompt);
    }


    public static void revert(UIFilmPanel panel, String id, BackupInfo info, UIContext context)
    {
        repository(panel).load(info.key, (backup) ->
        {
            if (backup == null)
            {
                context.notifyError(UIKeys.FILM_BACKUPS_ERROR);

                return;
            }

            replace(panel, id, backup.toData().asMap());
            context.notifySuccess(UIKeys.FILM_BACKUPS_REVERTED);
        });
    }

    private static void replace(UIFilmPanel panel, String id, MapType data)
    {
        if (isOpen(panel, id) || panel.getData() == null)
        {
            Film film = repository(panel).create(id, data);

            panel.fill(film);
            panel.forceSave();
        }
        else
        {
            repository(panel).save(id, data);
        }
    }


    public static void recover(UIFilmPanel panel, String id)
    {
        UIContext context = panel.getContext();

        if (context == null)
        {
            return;
        }

        repository(panel).requestBackupList(id, (infos) ->
        {
            List<BackupInfo> candidates = new ArrayList<>();

            for (BackupInfo info : infos)
            {
                if (info.readable)
                {
                    candidates.add(info);
                }
            }

            if (infos.isEmpty())
            {
                return;
            }

            tryCandidate(panel, context, id, candidates, 0);
        });
    }

    private static void tryCandidate(UIFilmPanel panel, UIContext context, String id, List<BackupInfo> candidates, int index)
    {
        if (index >= candidates.size())
        {
            context.notifyError(UIKeys.FILM_BACKUPS_RECOVER_NONE.format(id));

            return;
        }

        BackupInfo info = candidates.get(index);

        repository(panel).load(info.key, (backup) ->
        {
            if (backup == null)
            {
                tryCandidate(panel, context, id, candidates, index + 1);

                return;
            }

            UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(
                UIKeys.FILM_BACKUPS_RECOVER_TITLE,
                UIKeys.FILM_BACKUPS_RECOVER_DESCRIPTION.format(id, ago(info.time), date(info.time)),
                (yes) ->
                {
                    if (yes)
                    {
                        Film film = repository(panel).create(id, backup.toData().asMap());

                        panel.fill(film);
                        panel.forceSave();
                        context.notifySuccess(UIKeys.FILM_BACKUPS_RECOVERED);
                    }
                }
            );

            UIOverlay.addOverlay(context, confirm);
        });
    }


    public static String describe(BackupInfo info)
    {
        StringBuilder builder = new StringBuilder();

        if (info.manual)
        {
            builder.append(info.label.isEmpty() ? UIKeys.FILM_BACKUPS_MANUAL.get() : info.label).append(" · ");
        }

        builder.append(date(info.time)).append(" · ").append(ago(info.time));

        if (!info.readable)
        {
            builder.append(" · ").append(UIKeys.FILM_BACKUPS_UNREADABLE.get());
        }
        else if (info.summarized)
        {
            builder.append(" · ").append(UIKeys.FILM_BACKUPS_SUMMARY.format(info.actors, info.clips, duration(info.duration)).get());
        }

        builder.append(" · ").append(size(info.size));

        return builder.toString();
    }

    public static String date(long time)
    {
        return new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(time));
    }

    public static String stamp(long time)
    {
        return new SimpleDateFormat("yyyy_MM_dd_HH_mm").format(new Date(time));
    }

    public static String ago(long time)
    {
        long age = Math.max(0L, System.currentTimeMillis() - time);

        if (age < MINUTE)
        {
            return UIKeys.FILM_BACKUPS_AGO_NOW.get();
        }

        if (age < HOUR)
        {
            return UIKeys.FILM_BACKUPS_AGO_MINUTES.format(age / MINUTE).get();
        }

        if (age < DAY)
        {
            return UIKeys.FILM_BACKUPS_AGO_HOURS.format(age / HOUR).get();
        }

        return UIKeys.FILM_BACKUPS_AGO_DAYS.format(age / DAY).get();
    }

    private static String duration(int ticks)
    {
        int seconds = ticks / 20;

        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    private static String size(long bytes)
    {
        if (bytes < 1024L * 1024L)
        {
            return Math.max(1L, Math.round(bytes / 1024D)) + " KB";
        }

        return String.format("%.1f MB", bytes / (1024D * 1024D));
    }
}
