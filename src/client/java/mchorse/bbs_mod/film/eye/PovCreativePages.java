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
            //? if >=1.21 {
            return (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroupImpl fabric ? fabric.fabric_getPage() : 0) == page;
            //?} else {
            /*return (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroup fabric ? fabric.getPage() : 0) == page;
            *///?}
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
                //? if >=1.21 {
                if (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroupImpl fabric)
                //?} else {
                /*if (group instanceof net.fabricmc.fabric.impl.itemgroup.FabricItemGroup fabric)
                *///?}
                {
                    //? if >=1.21 {
                    pages = Math.max(pages, fabric.fabric_getPage() + 1);
                    //?} else {
                    /*pages = Math.max(pages, fabric.getPage() + 1);
                    *///?}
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
            //? if >=1.21 {
            return screen instanceof net.fabricmc.fabric.api.client.itemgroup.v1.FabricCreativeInventoryScreen fabric ? fabric.getCurrentPage() : 0;
            //?} else {
            /*return screen instanceof net.fabricmc.fabric.impl.client.itemgroup.CreativeGuiExtensions fabric ? fabric.fabric_currentPage() : 0;
            *///?}
        }
        catch (LinkageError e)
        {
            return 0;
        }
    }
}
