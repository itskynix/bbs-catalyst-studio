package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.UIFileDialogs;
import mchorse.bbs_mod.utils.DataPath;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class UIFilmPackActions
{
    private static final Executor IO = Executors.newSingleThreadExecutor((task) ->
    {
        Thread thread = new Thread(task, "BBS Film Pack");

        thread.setDaemon(true);

        return thread;
    });

    static void exportPack(UIContext context, Film film)
    {
        if (context == null || film == null)
        {
            return;
        }

        String name = new DataPath(film.getId()).getLast();

        UIFileDialogs.pickFolder(UIKeys.FILM_PACK_EXPORT, null, (folder) ->
        {
            context.notifyInfo(UIKeys.FILM_PACK_WORKING);
            IO.execute(() ->
            {
                try
                {
                    FilmPackReport.ExportPlan plan = FilmPackReport.plan(film);
                    Path result = FilmPackArchive.exportPack(folder.toPath(), name, film.toData().asMap(), plan.assets(), plan.omitted());

                    MinecraftClient.getInstance().execute(() ->
                    {
                        context.notifySuccess(UIKeys.FILM_PACK_EXPORTED.format(result.getFileName().toString()));
                        showOmitted(context, plan.omitted());
                    });
                }
                catch (IOException | RuntimeException e)
                {
                    BBSMod.LOGGER.warn("Film Pack export failed for {}", film.getId(), e);
                    MinecraftClient.getInstance().execute(() -> context.notifyError(UIKeys.FILM_PACK_EXPORT_FAILED));
                }
            });
        });
    }

    static void importPack(UIContext context, File films, Consumer<String> onImport)
    {
        if (context == null)
        {
            return;
        }

        if (films == null)
        {
            context.notifyError(UIKeys.FILM_PACK_LOCAL_IMPORT);

            return;
        }

        Path assets = BBSMod.getAssetsFolder().toPath();

        UIFileDialogs.pickFile(UIKeys.FILM_PACK_IMPORT, null, new String[] {"*" + FilmPackArchive.EXTENSION}, UIKeys.FILM_PACK_FILE, (file) ->
        {
            context.notifyInfo(UIKeys.FILM_PACK_WORKING);
            IO.execute(() ->
            {
                try
                {
                    FilmPackArchive.Imported result = FilmPackArchive.importPack(file.toPath(), films.toPath(), assets);

                    MinecraftClient.getInstance().execute(() ->
                    {
                        context.notifySuccess(UIKeys.FILM_PACK_IMPORTED.format(result.name()));
                        showOmitted(context, result.omitted());
                        onImport.accept(result.name());
                    });
                }
                catch (IOException | RuntimeException e)
                {
                    BBSMod.LOGGER.warn("Film Pack import failed for {}", file.getName(), e);
                    MinecraftClient.getInstance().execute(() -> context.notifyError(importError(e)));
                }
            });
        });
    }

    private static IKey importError(Exception error)
    {
        if (error instanceof FilmPackArchive.Failure failure)
        {
            return switch (failure.problem)
            {
                case VERSION -> UIKeys.FILM_PACK_VERSION;
                case CONFLICT -> UIKeys.FILM_PACK_CONFLICT.format(failure.asset);
            };
        }

        return UIKeys.FILM_PACK_IMPORT_FAILED;
    }

    private static void showOmitted(UIContext context, int omitted)
    {
        if (omitted > 0)
        {
            context.notifyInfo(UIKeys.FILM_PACK_OMITTED.format(omitted));
        }
    }
}
