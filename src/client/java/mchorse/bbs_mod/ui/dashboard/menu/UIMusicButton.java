package mchorse.bbs_mod.ui.dashboard.menu;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

/**
 * The interface music's button on the menu bar: the left button switches the music off and on, the
 * right one opens its volumes. Both are the settings of the Personalization page themselves, so the
 * two places always say the same.
 */
public class UIMusicButton extends UIIcon
{
    public UIMusicButton()
    {
        super(Icons.SOUND, (b) -> BBSSettings.studioMusicEnabled.set(!BBSSettings.studioMusicEnabled.get()));

        this.tooltip(L10n.lang("bbs.ui.dashboard.music_button"), mchorse.bbs_mod.utils.Direction.BOTTOM);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 1 && this.area.isInside(context))
        {
            context.replaceContextMenu(new UIMusicVolumeMenu(this.area.ex(), this.area.ey() + 1));

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        boolean on = BBSSettings.studioMusicEnabled.get();

        this.iconColor(on ? 0xffffffff : 0x60ffffff);
        super.renderSkin(context);

        if (!on)
        {
            /* A red stroke across the speaker */
            int x = this.area.mx() - 6;
            int y = this.area.my() + 5;

            for (int i = 0; i < 12; i++)
            {
                context.batcher.box(x + i, y - i, x + i + 2, y - i + 1, 0xffff5252);
            }
        }
    }
}
