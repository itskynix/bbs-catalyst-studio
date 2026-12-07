package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.vfx.data.VfxColorGradient;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;

public class UIVfxGradientEditor extends UIElement
{
    private final VfxColorGradient gradient;
    private final Runnable onChange;
    private final UIColor colorPicker;
    private final UIButton deleteStopBtn;
    private int selectedIndex = 0;

    public UIVfxGradientEditor(IKey label, VfxColorGradient gradient, Runnable onChange)
    {
        super();

        this.gradient = gradient;
        this.onChange = onChange;

        if (this.gradient.stops.isEmpty())
        {
            this.gradient.stops.add(new VfxColorGradient.Stop(0F, 1F, 1F, 1F, 1F));
        }

        this.column(4).vertical().stretch();

        UIButton modeBtn = new UIButton(IKey.constant(getModeDisplay(this.gradient.mode)), (b) ->
        {
            b.getContext().replaceContextMenu((menu) ->
            {
                for (VfxColorGradient.Mode m : VfxColorGradient.Mode.values())
                {
                    menu.action(Icons.NONE, IKey.constant(getModeDisplay(m)), this.gradient.mode == m, () ->
                    {
                        this.gradient.mode = m;
                        b.label = IKey.constant(getModeDisplay(m));
                        this.fireChange();
                    });
                }
            });
        });
        modeBtn.w(88);

        this.add(UI.row(4, 0, 20, UI.label(label, 20).labelAnchor(0, 0.5F), modeBtn));

        UIGradientBar bar = new UIGradientBar();
        bar.h(26);
        this.add(bar);

        this.colorPicker = new UIColor((argb) ->
        {
            if (this.selectedIndex >= 0 && this.selectedIndex < this.gradient.stops.size())
            {
                VfxColorGradient.Stop stop = this.gradient.stops.get(this.selectedIndex);

                stop.r = Colors.getR(argb);
                stop.g = Colors.getG(argb);
                stop.b = Colors.getB(argb);
                stop.a = Colors.getA(argb);
                this.fireChange();
            }
        }).withAlpha();

        this.deleteStopBtn = new UIButton(IKey.constant("×"), (b) ->
        {
            if (this.gradient.stops.size() > 1 && this.selectedIndex >= 0 && this.selectedIndex < this.gradient.stops.size())
            {
                this.gradient.stops.remove(this.selectedIndex);
                this.selectedIndex = Math.max(0, Math.min(this.selectedIndex, this.gradient.stops.size() - 1));
                this.syncColorPicker();
                this.fireChange();
            }
        });
        this.deleteStopBtn.w(24);

        this.add(UI.row(4, 0, 20, this.colorPicker, this.deleteStopBtn));

        UIButton fireBtn = new UIButton(IKey.constant("Ateş"), (b) -> this.applyPreset(VfxColorGradient.fire()));
        UIButton smokeBtn = new UIButton(IKey.constant("Duman"), (b) -> this.applyPreset(VfxColorGradient.smoke()));
        UIButton magicBtn = new UIButton(IKey.constant("Büyü"), (b) -> this.applyPreset(VfxColorGradient.magic()));
        UIButton elecBtn = new UIButton(IKey.constant("Mavi"), (b) -> this.applyPreset(VfxColorGradient.electric()));

        this.add(UI.row(3, 0, 18, fireBtn, smokeBtn, magicBtn, elecBtn));

        this.syncColorPicker();
    }

    private static String getModeDisplay(VfxColorGradient.Mode mode)
    {
        return switch (mode)
        {
            case SOLID -> "Tek Renk";
            case GRADIENT -> "Geçiş";
            case RANDOM_CHOICE -> "Rastgele";
        };
    }

    private void applyPreset(VfxColorGradient preset)
    {
        this.gradient.mode = VfxColorGradient.Mode.GRADIENT;
        this.gradient.stops.clear();

        for (VfxColorGradient.Stop s : preset.stops)
        {
            this.gradient.stops.add(s.copy());
        }

        this.selectedIndex = 0;
        this.syncColorPicker();
        this.fireChange();
    }

    private void syncColorPicker()
    {
        if (this.selectedIndex >= 0 && this.selectedIndex < this.gradient.stops.size())
        {
            VfxColorGradient.Stop s = this.gradient.stops.get(this.selectedIndex);
            int argb = new Color(s.r, s.g, s.b, s.a).getARGBColor();

            this.colorPicker.setColor(argb);
        }
    }

    private void fireChange()
    {
        if (this.onChange != null)
        {
            this.onChange.run();
        }
    }

    private class UIGradientBar extends UIElement
    {
        private boolean dragging;
        private final float[] tempRgba = new float[4];

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context))
            {
                return false;
            }

            float nt = MathUtils.clamp((context.mouseX - this.area.x) / (float) Math.max(1, this.area.w), 0F, 1F);
            int hit = -1;
            int bestPx = 9999;

            for (int i = 0; i < gradient.stops.size(); i++)
            {
                int sx = this.area.x + (int) (gradient.stops.get(i).t * this.area.w);
                int dist = Math.abs(context.mouseX - sx);

                if (dist <= 7 && dist < bestPx)
                {
                    bestPx = dist;
                    hit = i;
                }
            }

            if (hit >= 0)
            {
                selectedIndex = hit;
                this.dragging = true;
                syncColorPicker();

                return true;
            }

            if (context.mouseButton == 0)
            {
                gradient.sample(nt, 0F, this.tempRgba);
                VfxColorGradient.Stop added = new VfxColorGradient.Stop(nt, this.tempRgba[0], this.tempRgba[1], this.tempRgba[2], this.tempRgba[3]);

                gradient.stops.add(added);
                gradient.sortStops();
                selectedIndex = gradient.stops.indexOf(added);
                this.dragging = true;
                syncColorPicker();
                fireChange();

                return true;
            }

            return false;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            this.dragging = false;

            return super.subMouseReleased(context);
        }

        @Override
        public void render(UIContext context)
        {
            super.render(context);

            int x = this.area.x;
            int y = this.area.y;
            int w = this.area.w;
            int h = this.area.h - 6;

            if (this.dragging && selectedIndex >= 0 && selectedIndex < gradient.stops.size())
            {
                VfxColorGradient.Stop stop = gradient.stops.get(selectedIndex);

                stop.t = MathUtils.clamp((context.mouseX - x) / (float) Math.max(1, w), 0F, 1F);
                gradient.sortStops();
                selectedIndex = gradient.stops.indexOf(stop);
                fireChange();
            }

            for (int cx = 0; cx < w; cx += 6)
            {
                for (int cy = 0; cy < h; cy += 6)
                {
                    int col = ((cx / 6 + cy / 6) % 2 == 0) ? 0xFF2D2D34 : 0xFF1E1E24;

                    context.batcher.box(x + cx, y + cy, Math.min(x + w, x + cx + 6), Math.min(y + h, y + cy + 6), col);
                }
            }

            int segs = Math.max(8, Math.min(w, 64));

            for (int i = 0; i < segs; i++)
            {
                float t0 = i / (float) segs;
                float t1 = (i + 1) / (float) segs;

                gradient.sample(t0, 0F, this.tempRgba);
                int c0 = new Color(this.tempRgba[0], this.tempRgba[1], this.tempRgba[2], this.tempRgba[3]).getARGBColor();
                gradient.sample(t1, 0F, this.tempRgba);
                int c1 = new Color(this.tempRgba[0], this.tempRgba[1], this.tempRgba[2], this.tempRgba[3]).getARGBColor();

                int sx0 = x + (int) (t0 * w);
                int sx1 = x + (int) (t1 * w) + 1;

                context.batcher.gradientHBox(sx0, y, Math.min(x + w, sx1), y + h, c0, c1);
            }

            context.batcher.outline(x, y, x + w, y + h, 0xFF1E2E3E);

            for (int i = 0; i < gradient.stops.size(); i++)
            {
                VfxColorGradient.Stop s = gradient.stops.get(i);
                int sx = MathUtils.clamp(x + (int) (s.t * w), x + 4, x + w - 4);
                int sy = y + h + 3;
                int sc = new Color(s.r, s.g, s.b, 1F).getARGBColor();
                int border = i == selectedIndex ? 0xFF2BC8D6 : 0xFFFFFFFF;

                context.batcher.box(sx - 4, sy - 4, sx + 4, sy + 4, sc);
                context.batcher.outline(sx - 4, sy - 4, sx + 4, sy + 4, border);
            }
        }
    }
}
