package mchorse.bbs_mod.settings.ui;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.ui.framework.elements.utils.ViewportBackdrop;

import java.util.List;

public class UIViewportBackdropRow extends UIElement
{
    private static final String[] MODES = {ViewportBackdrop.NONE, ViewportBackdrop.GALAXY, ViewportBackdrop.DAYLIGHT, ViewportBackdrop.AURORA, ViewportBackdrop.CUSTOM};
    private static final int HEIGHT = 74;
    private static final int GAP = 6;
    private static final int LABEL = 14;

    public static class Row implements UISettingsLayout.IValueRow
    {
        @Override
        public List<BaseValue> getValues()
        {
            return List.of(BBSSettings.viewportBackdrop);
        }

        @Override
        public List<UIElement> create(UIElement ui)
        {
            return List.of(UIValueFactory.label(BBSSettings.viewportBackdrop), new UIViewportBackdropRow());
        }
    }

    public UIViewportBackdropRow()
    {
        this.h(HEIGHT);
    }

    private int tile()
    {
        return Math.max(40, Math.min(110, (this.area.w - GAP * (MODES.length - 1)) / MODES.length));
    }

    private int indexAt(UIContext context)
    {
        int tile = this.tile();

        for (int i = 0; i < MODES.length; i++)
        {
            int x = this.area.x + i * (tile + GAP);

            if (context.mouseX >= x && context.mouseX < x + tile && context.mouseY >= this.area.y && context.mouseY < this.area.y + HEIGHT)
            {
                return i;
            }
        }

        return -1;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton != 0 || !this.area.isInside(context))
        {
            return false;
        }

        int index = this.indexAt(context);

        if (index < 0)
        {
            return false;
        }

        String mode = MODES[index];

        if (mode.equals(ViewportBackdrop.CUSTOM))
        {
            String path = ViewportBackdrop.customPath();

            UITexturePicker.open(context, path.isEmpty() ? null : Link.create(path), (link) ->
            {
                if (link != null)
                {
                    BBSSettings.viewportBackdrop.set(ViewportBackdrop.custom(link));
                }
            });
        }
        else
        {
            BBSSettings.viewportBackdrop.set(mode);
        }

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int tile = this.tile();
        String current = ViewportBackdrop.mode();
        int accent = BBSSettings.primaryColor(Colors.A100);
        int hover = this.indexAt(context);
        int picture = HEIGHT - LABEL;

        for (int i = 0; i < MODES.length; i++)
        {
            String mode = MODES[i];
            int x = this.area.x + i * (tile + GAP);
            int y = this.area.y;
            boolean on = mode.equals(current);

            context.batcher.box(x, y, x + tile, y + picture, 0xFF10151C);

            Texture texture = ViewportBackdrop.texture(mode, ViewportBackdrop.customPath());

            if (texture != null)
            {
                float aspect = texture.width / (float) texture.height;
                float tileAspect = tile / (float) picture;
                float fw = tileAspect > aspect ? 1F : tileAspect / aspect;
                float fh = tileAspect > aspect ? aspect / tileAspect : 1F;
                float u1 = (1F - fw) / 2F * texture.width;
                float v1 = (1F - fh) / 2F * texture.height;

                context.batcher.texturedBox(texture, Colors.WHITE, x, y, tile, picture, u1, v1, u1 + fw * texture.width, v1 + fh * texture.height);
            }
            else if (mode.equals(ViewportBackdrop.CUSTOM))
            {
                String plus = "+";

                context.batcher.text(plus, x + (tile - font.getWidth(plus)) / 2F, y + (picture - 8) / 2F, 0xFFAAB6C3, false);
            }

            if (on)
            {
                context.batcher.outline(x, y, x + tile, y + picture, accent, 2);
            }
            else if (hover == i)
            {
                context.batcher.outline(x, y, x + tile, y + picture, 0xFFAAB6C3, 1);
            }

            String name = font.limitToWidth(L10n.lang("bbs.ui.viewport_backdrop." + mode).get(), tile);

            context.batcher.text(name, x + (tile - font.getWidth(name)) / 2F, y + picture + 4, on ? Colors.WHITE : 0xFFAAB6C3, false);
        }

        super.render(context);
    }
}
