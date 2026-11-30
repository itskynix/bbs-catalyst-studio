package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.utils.OS;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIFileDialogs
{
    private static final AtomicBoolean OPEN = new AtomicBoolean();

    public static void pickFolder(IKey title, File folder, Consumer<File> callback)
    {
        String titleString = title.get();
        String path = path(folder);

        open(() ->
        {
            if (OS.CURRENT == OS.WINDOWS)
            {
                try
                {
                    return WindowsFolderDialog.pick(titleString, path);
                }
                catch (Throwable t)
                {
                    t.printStackTrace();
                }
            }

            utf8();

            return TinyFileDialogs.tinyfd_selectFolderDialog(titleString, path.isEmpty() ? path : path + File.separator);
        }, callback);
    }

    public static void pickFile(IKey title, File file, String[] patterns, IKey description, Consumer<File> callback)
    {
        String titleString = title.get();
        String descriptionString = description == null ? null : description.get();
        String path = path(file);

        open(() ->
        {
            utf8();

            try (MemoryStack stack = MemoryStack.stackPush())
            {
                PointerBuffer filters = null;

                if (patterns != null && patterns.length > 0)
                {
                    filters = stack.mallocPointer(patterns.length);

                    for (String pattern : patterns)
                    {
                        filters.put(stack.UTF8(pattern));
                    }

                    filters.flip();
                }

                return TinyFileDialogs.tinyfd_openFileDialog(titleString, path, filters, descriptionString, false);
            }
        }, callback);
    }

    private static void utf8()
    {
        TinyFileDialogs.tinyfd_setGlobalInt(TinyFileDialogs.tinyfd_winUtf8, 1);
    }

    private static String path(File file)
    {
        return file == null ? "" : file.getAbsolutePath();
    }

    private static void open(Supplier<String> dialog, Consumer<File> callback)
    {
        if (!OPEN.compareAndSet(false, true))
        {
            return;
        }

        Thread thread = new Thread(() ->
        {
            String picked = null;

            try
            {
                picked = dialog.get();
            }
            catch (Throwable t)
            {
                t.printStackTrace();
            }
            finally
            {
                OPEN.set(false);
            }

            if (picked != null && !picked.isEmpty())
            {
                File file = new File(picked);

                MinecraftClient.getInstance().execute(() -> callback.accept(file));
            }
        }, "BBS file dialog");

        thread.setDaemon(true);
        thread.start();
    }
}
