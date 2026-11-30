package mchorse.bbs_mod.ui.textures;

import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.elements.input.items.ItemDrag;

public interface IFolderTreeHost
{
    public void navigate(Link folder);

    public boolean isCurrentFolder(Link folder);

    public default boolean isCurrentTexture(Link link)
    {
        return false;
    }

    public default void openPinned(Link link)
    {
        this.navigate(TextureEntry.folderLink(link.parent()));
    }

    public default ItemDrag<TextureEntry> getDrag()
    {
        return null;
    }

    public default void release()
    {}
}
