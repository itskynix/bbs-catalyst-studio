package mchorse.bbs_mod.ui.film.shadergraph;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.shadergraph.ValueShaderGraph;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Supplier;

public class UIShaderGraphOverlay extends UIOverlayPanel
{
    private final Supplier<ValueShaderGraph> source;
    private final UIShaderGraphEditor editor;

    public UIShaderGraphOverlay(IKey title, Supplier<ValueShaderGraph> source)
    {
        super(title);

        this.source = source;
        this.editor = new UIShaderGraphEditor(source, () -> {}, null);
        this.editor.relative(this.content).w(1F).h(1F);

        this.icon(Icons.SHADER_GRAPH);
        this.content.w(1F);
        this.content.add(this.editor);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.source.get() == null)
        {
            this.close();

            return;
        }

        this.editor.sync();

        super.render(context);
    }
}
