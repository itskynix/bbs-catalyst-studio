package mchorse.bbs_mod.forms.structure;

import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.ui.UIKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class StructureCut
{
    private static String pendingName;
    private static Consumer<Boolean> pendingCallback;

    public static String nextPath(String filmId)
    {
        String folder = sanitize(filmId) + "/";
        String prefix = StructureManager.assetId(folder);
        List<String> ids = StructureManager.getStructureIds();
        int last = 0;

        for (String id : ids)
        {
            if (!id.startsWith(prefix))
            {
                continue;
            }

            try
            {
                last = Math.max(last, Integer.parseInt(id.substring(prefix.length())));
            }
            catch (NumberFormatException ignored)
            {
            }
        }

        return folder + (last + 1);
    }

    private static String sanitize(String id)
    {
        String path = id.trim().toLowerCase(Locale.ROOT).replace(' ', '_').replaceAll("[^a-z0-9/._-]", "");

        return path.isEmpty() ? "film" : path;
    }

    public static void request(String name, BlockPos min, BlockPos max, Consumer<Boolean> callback)
    {
        pendingName = name;
        pendingCallback = callback;

        ClientNetwork.sendCutStructure(name, min, max);
    }

    public static void onCut(boolean ok, String name)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Consumer<Boolean> callback = pendingCallback;

        StructureManager.invalidate();

        if (mc.player != null)
        {
            mc.player.sendMessage(Text.literal((ok ? UIKeys.STRUCTURE_CUT_DONE : UIKeys.STRUCTURE_CUT_FAILED).format(StructureManager.assetId(name)).get()), true);
        }

        if (ok)
        {
            StructureSelection.clear();
        }

        pendingCallback = null;

        if (callback != null && name.equals(pendingName))
        {
            callback.accept(ok);
        }

        pendingName = null;
    }
}
