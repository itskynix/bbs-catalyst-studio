package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxEventRule;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.runtime.VfxRunner;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.IntConsumer;
import java.util.function.Supplier;

public class UIVfxTimeline extends UIElement
{
    public static final int HEADER = 20;
    public static final int RULER = 16;
    public static final int ROW = 22;
    public static final int NAME_W = 132;
    public static final int[] PALETTE = {0xFF1FC8E3, 0xFFFFB02E, 0xFFA45CFF, 0xFF37D67A, 0xFFFF3D81, 0xFF4C8DFF};

    private final Supplier<VfxSystem> system;
    private final Supplier<VfxRunner> runner;
    private final Supplier<Integer> selected;
    private final IntConsumer onSelect;

    private int scroll;

    public UIVfxTimeline(Supplier<VfxSystem> system, Supplier<VfxRunner> runner, Supplier<Integer> selected, IntConsumer onSelect)
    {
        super();

        this.system = system;
        this.runner = runner;
        this.selected = selected;
        this.onSelect = onSelect;
    }

    private int visibleRows()
    {
        return Math.max(1, (this.area.h - HEADER - RULER) / ROW);
    }

    private float span(VfxSystem system)
    {
        return Math.max(0.1F, system.duration);
    }

    private int trackX()
    {
        return this.area.x + NAME_W;
    }

    private int trackW()
    {
        return Math.max(10, this.area.w - NAME_W - 8);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        VfxSystem system = this.system.get();

        if (system == null || !this.area.isInside(context) || context.mouseButton != 0)
        {
            return false;
        }

        int row = (context.mouseY - this.area.y - HEADER - RULER) / ROW;

        if (context.mouseY >= this.area.y + HEADER + RULER && row >= 0 && row < this.visibleRows())
        {
            int index = row + this.scroll;

            if (index < system.emitters.size())
            {
                this.onSelect.accept(index);

                return true;
            }
        }

        return false;
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        VfxSystem system = this.system.get();

        if (system == null || !this.area.isInside(context))
        {
            return false;
        }

        int max = Math.max(0, system.emitters.size() - this.visibleRows());

        this.scroll = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(context.mouseWheel)));

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        Area a = this.area;
        VfxSystem system = this.system.get();
        FontRenderer font = context.batcher.getFont();

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), BBSSettings.deepSurface());

        Area header = new Area();

        header.set(a.x, a.y, a.w, HEADER);
        context.batcher.box(a.x, a.y, a.ex(), a.y + HEADER, BBSSettings.chromeSurface());
        SlantedShapes.header(context, header, Icons.TIME, UIKeys.VFX_TIMELINE.get(), HEADER);

        if (system == null)
        {
            super.render(context);

            return;
        }

        float span = this.span(system);
        VfxRunner runner = this.runner.get();
        String range = String.format("0 - %.1f sn", span);

        context.batcher.text(range, a.ex() - 8 - font.getWidth(range), a.y + (HEADER - font.getHeight()) / 2 + 1, 0xFF6D8296, false);

        int tx = this.trackX();
        int tw = this.trackW();
        int ry = a.y + HEADER;

        context.batcher.box(a.x, ry, a.ex(), ry + RULER, 0x40000000);
        context.batcher.box(a.x, ry + RULER - 1, a.ex(), ry + RULER, Colors.setA(Colors.WHITE, 0.10F));

        float step = span > 12F ? 2F : (span > 5F ? 1F : 0.5F);

        for (float t = 0F; t <= span + 0.001F; t += step)
        {
            int x = tx + Math.round(t / span * tw);

            context.batcher.box(x, ry + RULER - 5, x + 1, ry + RULER - 1, Colors.setA(Colors.WHITE, 0.30F));
            context.batcher.text(String.format("%.1f", t), x + 3, ry + 3, 0xFF6D8296, false);
        }

        int rows = Math.min(this.visibleRows(), system.emitters.size() - this.scroll);
        int selected = this.selected.get();

        for (int r = 0; r < rows; r++)
        {
            int index = r + this.scroll;
            VfxEmitter e = system.emitters.get(index);
            int y = ry + RULER + r * ROW;
            int color = PALETTE[index % PALETTE.length];
            boolean sel = index == selected;
            int bg = sel ? Colors.setA(color, 0.16F) : (r % 2 == 0 ? Colors.setA(Colors.WHITE, 0.025F) : 0);

            if (bg != 0)
            {
                context.batcher.box(a.x, y, a.ex(), y + ROW, bg);
            }

            if (sel)
            {
                context.batcher.box(a.x, y, a.x + 2, y + ROW, color);
            }

            context.batcher.box(a.x, y + ROW - 1, a.ex(), y + ROW, Colors.setA(Colors.WHITE, 0.05F));

            String name = font.limitToWidth(e.name, NAME_W - 16);

            context.batcher.text(name, a.x + 10, y + (ROW - font.getHeight()) / 2 + 1, e.enabled ? (sel ? 0xFFE6EFF7 : 0xFFB4C4D4) : 0xFF556677);

            float start = Math.max(0F, e.delay);
            float end = e.looping ? span : Math.min(span, start + Math.max(0.05F, e.duration));
            int bx1 = tx + Math.round(start / span * tw);
            int bx2 = Math.max(bx1 + 3, tx + Math.round(end / span * tw));
            int alpha = e.enabled ? 255 : 90;
            int fill = Colors.setA(color, alpha / 255F * (e.triggeredOnly ? 0.35F : 0.85F));

            context.batcher.box(bx1, y + 5, Math.min(bx2, tx + tw), y + ROW - 5, fill);

            if (e.triggeredOnly)
            {
                context.batcher.outline(bx1, y + 5, Math.min(bx2, tx + tw), y + ROW - 5, Colors.setA(color, 0.9F));
            }

            String label = e.triggeredOnly ? UIKeys.VFX_TIMELINE_EVENT_SPAWN.get() : (e.looping ? UIKeys.VFX_TIMELINE_CONTINUOUS.get() : "");

            if (!label.isEmpty() && bx2 - bx1 > font.getWidth(label) + 8)
            {
                context.batcher.text(label, bx1 + 5, y + (ROW - font.getHeight()) / 2 + 1, e.triggeredOnly ? 0xFFE6EFF7 : 0xFF03212A, false);
            }

            for (VfxBurst burst : e.bursts)
            {
                for (int c = 0; c < Math.min(burst.cycles, 64); c++)
                {
                    float t = start + burst.time + c * burst.interval;

                    if (t > span)
                    {
                        break;
                    }

                    int x = tx + Math.round(t / span * tw);

                    context.batcher.box(x - 3, y + 2, x + 4, y + 4, 0xFFFF3D81);
                    context.batcher.box(x - 2, y + 4, x + 3, y + 6, 0xFFFF3D81);
                    context.batcher.box(x - 1, y + 6, x + 2, y + 8, 0xFFFF3D81);
                }
            }

            for (VfxEventRule rule : e.events)
            {
                int target = -1;

                for (int i = 0; i < system.emitters.size(); i++)
                {
                    if (system.emitters.get(i).id.equals(rule.targetEmitterId))
                    {
                        target = i;
                    }
                }

                if (target >= 0)
                {
                    int x = tx + Math.round(Math.min(span, start + 0.02F) / span * tw);

                    context.batcher.box(x, y + ROW - 5, x + 5, y + ROW - 1, PALETTE[target % PALETTE.length]);
                }
            }
        }

        if (system.emitters.size() > rows)
        {
            String more = "+" + (system.emitters.size() - rows - this.scroll);

            context.batcher.text(more, a.ex() - 8 - font.getWidth(more), a.ey() - font.getHeight() - 3, 0xFF6D8296, false);
        }

        if (runner != null)
        {
            float age = runner.systemAge;

            if (system.looping && age > span)
            {
                age = age % span;
            }

            int x = tx + Math.round(Math.min(span, age) / span * tw);

            context.batcher.box(x, ry, x + 2, a.ey(), 0xFFFF3D81);
        }

        context.batcher.box(a.x, a.y, a.ex(), a.y + 1, Colors.setA(Colors.WHITE, 0.14F));

        super.render(context);
    }
}
