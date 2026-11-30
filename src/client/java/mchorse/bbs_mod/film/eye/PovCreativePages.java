package mchorse.bbs_mod.film.eye;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;

public final class PovCreativePages
{
    private PovCreativePages()
    {}

    public static boolean isOnPage(ItemGroup group, int page)
    {
        if (group.getType() != ItemGroup.Type.CATEGORY)
        {
            return true;
        }

        try
        {
            return (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroup fabric ? fabric.getPage() : 0) == page;
        }
        catch (LinkageError e)
        {
            return page == 0;
        }
    }

    public static int pageCount()
    {
        int pages = 1;

        for (ItemGroup group : ItemGroups.getGroupsToDisplay())
        {
            try
            {
                if (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroup fabric)
                {
                    pages = Math.max(pages, fabric.getPage() + 1);
                }
            }
            catch (LinkageError e)
            {
                return 1;
            }
        }

        return pages;
    }

    public static int currentPage(Screen screen)
    {
        try
        {
            return screen instanceof net.fabricmc.fabric.impl.client.itemgroup.CreativeGuiExtensions fabric ? fabric.fabric_currentPage() : 0;
        }
        catch (LinkageError e)
        {
            return 0;
        }
    }
}
