package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSResources;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureAnimation;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.resources.GifFrames;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.utils.resources.PlayerSkins;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class TextureFiles
{
    public static final String COPY_SUFFIX = "_copy";

    public static final int MIN_COMBINE_FRAMES = 2;

    private static final String[] SIDECARS = {".mcmeta", Document.EXTENSION};

    public static File file(Link link)
    {
        return link == null ? null : BBSMod.getProvider().getFile(link);
    }

    public static boolean canModify(Link link)
    {
        File file = file(link);

        return file != null && file.exists();
    }

    public static boolean canDelete(Link link)
    {
        return canModify(link) || PlayerSkins.nickname(link) != null;
    }

    public static boolean isReadOnly(Link folder)
    {
        return folder != null && !folder.source.isEmpty() && !isFolder(folder);
    }

    public static boolean isFolder(Link link)
    {
        File file = file(link);

        return file != null && file.isDirectory();
    }

    public static boolean isTexture(Link link)
    {
        return link.path.endsWith(".png") || GifFrames.isGif(link);
    }

    public static Link rename(Link link, String newName)
    {
        File file = file(link);

        if (file == null || !file.exists() || newName.isEmpty())
        {
            return null;
        }

        File target = new File(file.getParentFile(), newName);

        if (target.exists())
        {
            return null;
        }

        return moveFile(link, file, target);
    }

    private static Link moveFile(Link link, File file, File target)
    {
        try
        {
            Files.move(file.toPath(), target.toPath());
            moveSidecars(file, target);
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return null;
        }

        return moved(link, done(target, link));
    }

    public static Link duplicate(Link link)
    {
        File file = file(link);

        if (file == null || !file.isFile())
        {
            return null;
        }

        File target = uniqueCopy(file);

        try
        {
            Files.copy(file.toPath(), target.toPath());
            copySidecars(file, target);
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return null;
        }

        return done(target, link);
    }

    public static Link move(Link link, Link folder)
    {
        File file = file(link);
        File into = file(folder);

        if (file == null || into == null || !file.exists() || !into.isDirectory())
        {
            return null;
        }

        if (file.isDirectory() && into.toPath().startsWith(file.toPath()))
        {
            return null;
        }

        File target = new File(into, file.getName());

        if (target.exists() || target.equals(file))
        {
            return null;
        }

        return moveFile(link, file, target);
    }

    public static Link copyInto(Link link, Link folder)
    {
        File into = file(folder);

        if (link == null || link.path.endsWith("/") || into == null || !into.isDirectory())
        {
            return null;
        }

        File target = new File(into, StringUtils.fileName(link.path));

        if (target.exists())
        {
            target = uniqueCopy(target);
        }

        try
        {
            copyAsset(link, target);

            for (String extension : SIDECARS)
            {
                copyAsset(new Link(link.source, link.path + extension), sidecar(target, extension));
            }
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return null;
        }

        return done(target, link);
    }

    private static void copyAsset(Link link, File target) throws IOException
    {
        try (InputStream stream = BBSMod.getProvider().getAsset(link))
        {
            Files.copy(stream, target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        catch (java.io.FileNotFoundException | java.util.NoSuchElementException e)
        {}
    }

    public static Link create(Link folder, String name, int width, int height)
    {
        File into = file(folder);

        if (into == null || !into.isDirectory() || name.isEmpty())
        {
            return null;
        }

        File target = new File(into, name.endsWith(".png") ? name : name + ".png");

        if (target.exists())
        {
            return null;
        }

        Pixels pixels = Pixels.fromSize(Math.max(1, width), Math.max(1, height));

        try
        {
            PNGEncoder.writeToFile(pixels, target);
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return null;
        }
        finally
        {
            pixels.delete();
        }

        return done(target, folder);
    }

    public static Link combine(List<Link> frames, Link folder, String name, int frametime)
    {
        File into = file(folder);

        if (into == null || !into.isDirectory() || frames.size() < MIN_COMBINE_FRAMES || name.isEmpty())
        {
            return null;
        }

        File target = new File(into, name.endsWith(".png") ? name : name + ".png");

        if (target.exists())
        {
            return null;
        }

        List<Pixels> pictures = readPictures(frames);

        if (pictures == null)
        {
            return null;
        }

        try
        {
            return writeStrip(target, pictures, Math.max(1, frametime)) ? done(target, null) : null;
        }
        finally
        {
            for (Pixels picture : pictures)
            {
                picture.delete();
            }
        }
    }

    public static String freeName(Link folder, String name)
    {
        File into = file(folder);

        if (into == null || name.isEmpty())
        {
            return name;
        }

        String free = name;

        for (int i = 2; new File(into, free + ".png").exists(); i++)
        {
            free = name + "_" + i;
        }

        return free;
    }

    private static List<Pixels> readPictures(List<Link> frames)
    {
        List<Pixels> pictures = new ArrayList<>();

        for (Link frame : frames)
        {
            try (InputStream stream = BBSMod.getProvider().getAsset(frame))
            {
                pictures.add(Pixels.fromPNGStream(stream));
            }
            catch (Exception e)
            {
                e.printStackTrace();

                for (Pixels picture : pictures)
                {
                    picture.delete();
                }

                return null;
            }
        }

        return pictures;
    }

    private static boolean writeStrip(File target, List<Pixels> pictures, int frametime)
    {
        int w = 1;
        int h = 1;

        for (Pixels picture : pictures)
        {
            w = Math.max(w, picture.width);
            h = Math.max(h, picture.height);
        }

        int stripHeight = h * pictures.size();
        Pixels strip = Pixels.fromSize(w, stripHeight);

        try
        {
            for (int i = 0; i < pictures.size(); i++)
            {
                Pixels picture = pictures.get(i);

                for (int x = 0; x < picture.width; x++)
                {
                    for (int y = 0; y < picture.height; y++)
                    {
                        strip.setColor(x, i * h + y, picture.getColor(x, y));
                    }
                }
            }

            PNGEncoder.writeToFile(strip, target);
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return false;
        }
        finally
        {
            strip.delete();
        }

        TextureAnimation animation = new TextureAnimation();

        animation.frametime = frametime;
        animation.width = w;
        animation.height = h;
        animation.fillDefaultFrames(w, stripHeight);

        if (!animation.write(target, w, stripHeight))
        {
            target.delete();

            return false;
        }

        return true;
    }

    public static boolean delete(Link link)
    {
        String nickname = PlayerSkins.nickname(link);

        if (nickname != null)
        {
            PlayerSkins.forget(nickname);
            TexturePins.follow(link, null);

            return true;
        }

        File file = file(link);

        if (file == null || !file.exists())
        {
            return false;
        }

        try
        {
            if (file.isDirectory())
            {
                try (Stream<java.nio.file.Path> walk = Files.walk(file.toPath()))
                {
                    walk.sorted(Comparator.reverseOrder()).forEach((path) -> path.toFile().delete());
                }
            }
            else
            {
                Files.delete(file.toPath());
                deleteSidecars(file);
            }
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return false;
        }

        BBSResources.markAssetsChanged();
        TexturePins.follow(link, null);

        return true;
    }

    public static Link newFolder(Link parent, String name)
    {
        File into = file(parent);

        if (into == null || !into.isDirectory() || name.isEmpty())
        {
            return null;
        }

        File target = new File(into, name);

        if (!target.mkdirs())
        {
            return null;
        }

        return TextureEntry.folderLink(done(target, parent));
    }

    private static File uniqueCopy(File file)
    {
        String name = file.getName();
        String base = StringUtils.removeExtension(name);
        String extension = name.length() > base.length() ? name.substring(base.length()) : "";
        File target = new File(file.getParentFile(), base + COPY_SUFFIX + extension);

        for (int i = 2; target.exists(); i++)
        {
            target = new File(file.getParentFile(), base + COPY_SUFFIX + i + extension);
        }

        return target;
    }

    private static File sidecar(File file, String extension)
    {
        return new File(file.getParentFile(), file.getName() + extension);
    }

    private static void moveSidecars(File from, File to) throws IOException
    {
        for (String extension : SIDECARS)
        {
            File sidecar = sidecar(from, extension);

            if (sidecar.isFile())
            {
                Files.move(sidecar.toPath(), sidecar(to, extension).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void copySidecars(File from, File to) throws IOException
    {
        for (String extension : SIDECARS)
        {
            File sidecar = sidecar(from, extension);

            if (sidecar.isFile())
            {
                Files.copy(sidecar.toPath(), sidecar(to, extension).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    private static void deleteSidecars(File file) throws IOException
    {
        for (String extension : SIDECARS)
        {
            File sidecar = sidecar(file, extension);

            if (sidecar.isFile())
            {
                Files.delete(sidecar.toPath());
            }
        }
    }

    private static Link moved(Link from, Link to)
    {
        TexturePins.follow(from, to);

        return to;
    }

    private static Link done(File target, Link fallback)
    {
        BBSResources.markAssetsChanged();

        Link link = BBSMod.getProvider().getLink(target);

        return link == null ? fallback : link;
    }
}
