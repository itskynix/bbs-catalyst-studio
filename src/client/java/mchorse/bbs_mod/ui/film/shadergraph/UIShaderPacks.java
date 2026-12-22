package mchorse.bbs_mod.ui.film.shadergraph;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UILabelListOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.Label;
import mchorse.bbs_mod.utils.iris.ShaderPackDirector;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIShaderPacks
{
    public static IKey label(String pack)
    {
        if (pack == null || pack.isEmpty())
        {
            return UIShaderGraphEditor.key("pack_own");
        }

        return pack.equals(ShaderPackDirector.OFF) ? UIShaderGraphEditor.key("pack_off") : IKey.constant(pack);
    }

    public static void pick(UIContext context, Consumer<String> callback)
    {
        List<Label<String>> list = new ArrayList<>();

        list.add(new Label<>(label(""), ""));
        list.add(new Label<>(label(ShaderPackDirector.OFF), ShaderPackDirector.OFF));

        for (String pack : ShaderPackDirector.getPacks())
        {
            list.add(new Label<>(label(pack), pack));
        }

        UIOverlay.addOverlay(context, new UILabelListOverlayPanel(UIShaderGraphEditor.key("pick_pack"), list, (pack) ->
        {
            if (pack != null)
            {
                callback.accept(pack);
            }
        }), 280, 260);
    }
}
