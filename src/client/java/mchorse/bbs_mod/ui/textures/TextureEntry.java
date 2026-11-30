package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.StringUtils;

public record TextureEntry(Link link, String name, boolean folder, String caption)
{
    public static TextureEntry of(Link link)
    {
        boolean folder = link.path.endsWith("/");
        String name = StringUtils.fileName(link.path).replace("/", "");

        return new TextureEntry(link, name, folder, name);
    }

    public static TextureEntry source(String source)
    {
        return new TextureEntry(new Link(source, ""), source, true, source);
    }

    public static TextureEntry hit(Link link, Link root)
    {
        String name = StringUtils.fileName(link.path);
        String caption = link.path.startsWith(root.path) ? link.path.substring(root.path.length()) : link.toString();

        return new TextureEntry(link, name, false, caption);
    }

    public TextureEntry withCaption(String caption)
    {
        return new TextureEntry(this.link, this.name, this.folder, caption);
    }

    public static Link folderLink(Link link)
    {
        if (link.path.isEmpty() || link.path.endsWith("/"))
        {
            return link;
        }

        return new Link(link.source, link.path + "/");
    }
}
