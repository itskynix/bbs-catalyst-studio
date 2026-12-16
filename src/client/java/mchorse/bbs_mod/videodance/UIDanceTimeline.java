package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.Locale;
import java.util.TreeMap;

public class UIDanceTimeline extends UIElement
{
    private static final int LABEL = 56;
    private static final int LEAST = 40;
    private static final double[] STEPS = {0.1D, 0.25D, 0.5D, 1D, 2D, 5D, 10D, 15D, 30D, 60D, 120D, 300D};

    private final UIDancePanel panel;

    private boolean scrubbing;
    private boolean sliding;
    private boolean panning;
    private int lastMouse;
    private int lastFrame = -1;
    private double zoom = 1D;
    private double first;

    public UIDanceTimeline(UIDancePanel panel)
    {
        this.panel = panel;
    }

    private double span(int total)
    {
        return Math.max(Math.min(LEAST, total), total / this.zoom);
    }

    private float wide()
    {
        return Math.max(1F, this.area.w - LABEL - 1);
    }

    private void limit(int total)
    {
        this.first = Math.max(0D, Math.min(total - this.span(total), this.first));
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return false;
        }

        this.lastMouse = context.mouseX;

        if (context.mouseButton == 2)
        {
            this.panning = true;

            return true;
        }

        if (context.mouseButton != 0)
        {
            return false;
        }

        if (this.zoom > 1D && context.mouseY >= this.area.ey() - 5 && context.mouseX >= this.area.x + LABEL)
        {
            this.sliding = true;
        }
        else
        {
            this.panel.pause();
            this.scrubbing = true;
        }

        return true;
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        this.scrubbing = false;
        this.sliding = false;
        this.panning = false;

        return false;
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (!this.area.isInside(context) || context.mouseWheel == 0)
        {
            return false;
        }

        int total = this.panel.getTotalFrames();
        double span = this.span(total);

        if (Window.isShiftPressed())
        {
            this.first -= Math.signum(context.mouseWheel) * span * 0.15D;
        }
        else
        {
            double part = Math.max(0D, Math.min(1D, (context.mouseX - this.area.x - LABEL) / this.wide()));
            double under = this.first + part * span;

            this.zoom = Math.max(1D, Math.min(Math.max(1D, total / (double) LEAST), this.zoom * Math.pow(1.25D, context.mouseWheel)));
            this.first = under - part * this.span(total);
        }

        this.limit(total);

        return true;
    }

    private float position(double frame, int total)
    {
        double part = (frame - this.first) / this.span(total);

        return this.area.x + LABEL + (float) Math.max(0D, Math.min(1D, part)) * this.wide();
    }

    private boolean visible(double frame, int total)
    {
        return frame >= this.first && frame <= this.first + this.span(total);
    }

    private void handleDragging(UIContext context, int total)
    {
        double span = this.span(total);

        if (this.scrubbing)
        {
            double part = Math.max(-0.02D, Math.min(1.02D, (context.mouseX - this.area.x - LABEL) / this.wide()));

            this.panel.seek((int) Math.round(this.first + part * span));
        }
        else if (this.sliding)
        {
            this.first += (context.mouseX - this.lastMouse) / this.wide() * total;
        }
        else if (this.panning)
        {
            this.first -= (context.mouseX - this.lastMouse) / this.wide() * span;
        }

        this.lastMouse = context.mouseX;

        int frame = this.panel.getFrame();

        if (frame != this.lastFrame && !this.sliding && !this.panning && !this.visible(frame, total))
        {
            if (this.scrubbing)
            {
                this.first = frame < this.first ? frame : frame - span;
            }
            else
            {
                this.first = frame - span * 0.05D;
            }
        }

        this.lastFrame = frame;
        this.limit(total);
    }

    @Override
    public void render(UIContext context)
    {
        int total = this.panel.getTotalFrames();

        this.handleDragging(context, total);

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A50);
        context.batcher.clip(this.area, context);

        this.renderRuler(context, total);

        float start = this.position(this.panel.getRangeStart(), total);
        float end = this.position(this.panel.getRangeEnd(), total);

        context.batcher.box(start, this.area.y + 11, end, this.area.ey(), BBSSettings.primaryColor(Colors.A25));

        if (this.visible(this.panel.getRangeStart(), total))
        {
            context.batcher.box(start, this.area.y + 11, start + 2, this.area.ey(), BBSSettings.primaryColor(Colors.A100));
        }

        if (this.visible(this.panel.getRangeEnd(), total))
        {
            context.batcher.box(end - 2, this.area.y + 11, end, this.area.ey(), BBSSettings.primaryColor(Colors.A100));
        }

        this.renderRows(context, total);

        float x = this.position(this.panel.getFrame(), total);

        if (this.visible(this.panel.getFrame(), total))
        {
            context.batcher.box(x - 1, this.area.y, x + 1, this.area.ey(), 0xFFFF3D81);
            context.batcher.box(x - 3, this.area.y, x + 3, this.area.y + 3, 0xFFFF3D81);
        }

        if (this.zoom > 1D)
        {
            float from = this.area.x + LABEL + (float) (this.first / total) * this.wide();
            float to = from + Math.max(8F, (float) (this.span(total) / total) * this.wide());

            context.batcher.box(this.area.x + LABEL, this.area.ey() - 4, this.area.ex(), this.area.ey(), 0xC0000000);
            context.batcher.box(from, this.area.ey() - 4, to, this.area.ey(), BBSSettings.primaryColor(Colors.A100));
        }

        context.batcher.unclip(context);
        super.render(context);
    }

    private void renderRuler(UIContext context, int total)
    {
        double span = this.span(total);
        double pixels = this.wide() / (span / DanceVideo.RATE);
        double step = STEPS[STEPS.length - 1];

        for (double candidate : STEPS)
        {
            if (candidate * pixels >= 36D)
            {
                step = candidate;

                break;
            }
        }

        for (long index = (long) Math.ceil(this.first / DanceVideo.RATE / step); index * step * DanceVideo.RATE <= this.first + span; index++)
        {
            double second = index * step;
            float x = this.position(second * DanceVideo.RATE, total);
            int whole = (int) second;
            String text = step < 1D
                ? String.format(Locale.ROOT, "%d:%05.2f", whole / 60, second % 60D)
                : String.format(Locale.ROOT, "%d:%02d", whole / 60, whole % 60);

            context.batcher.box(x, this.area.y, x + 1, this.area.ey(), 0x30FFFFFF);
            context.batcher.textShadow(text, x + 3, this.area.y + 2);
        }
    }

    private void renderRows(UIContext context, int total)
    {
        int count = this.panel.getDancerCount();
        float row = Math.min(14F, (this.area.h - 17F) / Math.max(1, count));
        int offset = this.panel.getAnalysedStart();

        for (int i = 0; i < count; i++)
        {
            float y = this.area.y + 12 + i * row;
            int color = this.panel.color(i);
            DanceSlot slot = this.panel.slot(i);

            context.batcher.box(this.area.x, y, this.area.x + LABEL - 2, y + row - 1, i == this.panel.getSelected() ? 0xFF15303C : 0xFF0F1722);
            context.batcher.box(this.area.x, y, this.area.x + 2, y + row - 1, color);

            if (row >= 8F)
            {
                context.batcher.textShadow(context.batcher.getFont().limitToWidth(this.panel.name(i), LABEL - 8), this.area.x + 4, y + (row - 9F) / 2F);
            }

            List<DanceFrame> frames = slot.frames;
            int from = -1;

            for (int f = 0; frames != null && f <= frames.size(); f++)
            {
                boolean found = f < frames.size() && frames.get(f).found;

                if (found && from < 0)
                {
                    from = f;
                }
                else if (!found && from >= 0)
                {
                    float left = this.position(offset + from, total);
                    float right = this.position(offset + f, total);

                    if (right > left)
                    {
                        context.batcher.box(left, y + 2, right, y + row - 3, color & 0x99FFFFFF);
                    }

                    from = -1;
                }
            }

            for (int frame : slot.pins.keySet())
            {
                if (this.visible(frame, total))
                {
                    float x = this.position(frame, total);

                    context.batcher.box(x - 2, y + row / 2F - 3, x + 2, y + row / 2F + 2, 0xFFFFB02E);
                }
            }

            for (TreeMap<Integer, DanceDepthKeys.Key> track : slot.depth.tracks)
            {
                for (int frame : track.keySet())
                {
                    if (this.visible(frame, total))
                    {
                        float x = this.position(frame, total);

                        context.batcher.box(x - 2, y + row - 4, x + 2, y + row - 1, 0xFFD09AFF);
                    }
                }
            }
        }

        List<DanceFrame> first = count > 0 ? this.panel.slot(0).frames : null;

        for (int f = 0; first != null && f < first.size(); f++)
        {
            if (first.get(f).cut && this.visible(offset + f, total))
            {
                float x = this.position(offset + f, total);

                context.batcher.box(x, this.area.y + 11, x + 1, this.area.ey(), 0x60FFFFFF);
            }
        }
    }
}
