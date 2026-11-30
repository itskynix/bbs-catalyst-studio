package mchorse.bbs_mod.ui.dashboard.menu;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.settings.ui.UIValueFactory;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;

/** The two volumes of the interface music, edited with the very fields the settings use. */
public class UIMusicVolumeMenu extends UIContextMenu
{
    private static final int WIDTH = 190;
    private static final int HEIGHT = 72;

    private final int right;
    private final int top;

    public UIMusicVolumeMenu(int right, int top)
    {
        super();

        this.right = right;
        this.top = top;

        this.volume(BBSSettings.studioMusicVolume, "bbs.config.personalization.studio_music_volume", 6);
        this.volume(BBSSettings.welcomeMusicVolume, "bbs.config.personalization.welcome_music_volume", 38);
    }

    private void volume(ValueFloat value, String key, int y)
    {
        UILabel label = new UILabel(L10n.lang(key));
        UIElement field = UIValueFactory.floatUI(value, null);

        label.relative(this).x(6).y(y).w(1F, -12).h(10);
        field.relative(this).x(6).y(y + 12).w(1F, -12).h(16);
        this.add(label, field);
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        this.set(this.right - WIDTH, this.top, WIDTH, HEIGHT).bounds(context.menu.overlay, 5);
    }
}
