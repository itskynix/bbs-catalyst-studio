package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIScopeToggle extends UIElement
{
    private final Runnable callback;

    private Boolean chosen;
    private boolean recent = true;

    public UIScopeToggle(Runnable callback)
    {
        this.callback = callback;
    }

    public boolean isRecent(boolean hasRecent)
    {
        this.recent = this.chosen == null ? hasRecent : this.chosen;

        return this.recent;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton != 0 || !this.area.isInside(context))
        {
            return false;
        }

        this.chosen = context.mouseX < this.area.mx();

        UIUtils.playClick();
        this.callback.run();

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        int middle = this.area.mx();

        this.renderSegment(context, L10n.lang("bbs.ui.hub.scope.recent"), this.area.x, middle, this.recent);
        this.renderSegment(context, L10n.lang("bbs.ui.hub.scope.all"), middle, this.area.ex(), !this.recent);

        super.render(context);
    }

    private void renderSegment(UIContext context, IKey label, int from, int to, boolean active)
    {
        FontRenderer font = context.batcher.getFont();
        int primary = Colors.A100 | BBSSettings.primaryColor.get();
        boolean hover = context.mouseX >= from && context.mouseX < to && context.mouseY >= this.area.y && context.mouseY < this.area.ey();
        String text = label.get();

        if (ClassicTheme.on())
        {
            ClassicTheme.tab(context.batcher, new mchorse.bbs_mod.ui.utils.Area(from, this.area.y, to - from, this.area.h), active, hover);
        }
        else if (NostalgiaTheme.on())
        {
            NostalgiaTheme.button(context.batcher, new mchorse.bbs_mod.ui.utils.Area(from, this.area.y, to - from, this.area.h), active, hover);
        }
        else         if (MinecraftTheme.on())
        {
            MinecraftTheme.button(context.batcher, new mchorse.bbs_mod.ui.utils.Area(from, this.area.y, to - from, this.area.h), active, hover);
        }
        else
        {
            context.batcher.box(from, this.area.y, to, this.area.ey(), active ? primary : hover ? 0xf0162230 : 0xf0101722);
            context.batcher.outline(from, this.area.y, to, this.area.ey(), active ? primary : 0xff2a3140);
        }

        context.batcher.text(text, (from + to - font.getWidth(text)) / 2, this.area.my() - font.getHeight() / 2, active || hover ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.6F), false);
    }
}
