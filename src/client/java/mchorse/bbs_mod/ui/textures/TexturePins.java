package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.resources.Link;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TexturePins
{
    public static boolean canPin(Link link)
    {
        return link != null && !link.source.isEmpty() && !link.path.isEmpty();
    }

    public static List<Link> getPins()
    {
        return Collections.unmodifiableList(BBSSettings.texturePins.get());
    }

    public static boolean isPinned(Link link)
    {
        return link != null && BBSSettings.texturePins.get().contains(link);
    }

    public static void pin(Link link)
    {
        if (!canPin(link) || isPinned(link))
        {
            return;
        }

        List<Link> pins = new ArrayList<>(BBSSettings.texturePins.get());

        pins.add(link);
        BBSSettings.texturePins.set(pins);
    }

    public static void unpin(Link link)
    {
        List<Link> pins = new ArrayList<>(BBSSettings.texturePins.get());

        if (pins.remove(link))
        {
            BBSSettings.texturePins.set(pins);
        }
    }

    public static void toggle(Link link)
    {
        if (isPinned(link))
        {
            unpin(link);
        }
        else
        {
            pin(link);
        }
    }

    public static void toggle(List<Link> links)
    {
        boolean unpin = arePinned(links);

        for (Link link : links)
        {
            if (unpin)
            {
                unpin(link);
            }
            else
            {
                pin(link);
            }
        }
    }

    public static boolean arePinned(List<Link> links)
    {
        if (links.isEmpty())
        {
            return false;
        }

        for (Link link : links)
        {
            if (!isPinned(link))
            {
                return false;
            }
        }

        return true;
    }

    public static void follow(Link from, Link to)
    {
        if (from == null)
        {
            return;
        }

        boolean folder = from.path.endsWith("/");
        Link target = to == null || !folder ? to : TextureEntry.folderLink(to);
        List<Link> pins = new ArrayList<>(BBSSettings.texturePins.get());
        boolean changed = false;

        for (int i = pins.size() - 1; i >= 0; i--)
        {
            Link pin = pins.get(i);
            boolean under = folder && pin.source.equals(from.source) && pin.path.startsWith(from.path);

            if (!pin.equals(from) && !under)
            {
                continue;
            }

            if (target == null)
            {
                pins.remove(i);
            }
            else
            {
                pins.set(i, under ? new Link(target.source, target.path + pin.path.substring(from.path.length())) : target);
            }

            changed = true;
        }

        if (changed)
        {
            BBSSettings.texturePins.set(pins);
        }
    }

    public static void shift(Link link, int delta)
    {
        List<Link> pins = new ArrayList<>(BBSSettings.texturePins.get());
        int index = pins.indexOf(link);
        int to = index + delta;

        if (index == -1 || to < 0 || to >= pins.size())
        {
            return;
        }

        pins.add(to, pins.remove(index));
        BBSSettings.texturePins.set(pins);
    }
}
