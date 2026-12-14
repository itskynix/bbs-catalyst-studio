package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.function.Supplier;

public class UIKeyNavigator extends UIElement
{
    public static final int WIDTH = 42;

    private static final int PART = WIDTH / 3;
    private static final int BUTTON = 16;
    private static final int KEYED = 0xffb02e;
    private static final int KEYED_HOVER = 0xffd580;
    private static final int INK = 0xcccccc;
    private static final int INK_ON_LIGHT = 0x3a3a3a;
    private static final int INK_DISABLED = 0x808080;
    private static final int[] DIAMOND = {1, 2, 3, 4, 5, 6, 6, 5, 4, 3, 2, 1};
    private static final float SAME_TICK = 0.001F;

    private final UIFilmPanel filmPanel;
    private final Supplier<List<KeyframeChannel<?>>> channels;

    public UIKeyNavigator(UIFilmPanel filmPanel, Supplier<List<KeyframeChannel<?>>> channels)
    {
        this.filmPanel = filmPanel;
        this.channels = channels;

        this.tooltip(L10n.lang("bbs.ui.film.character.keyframe"));
        this.w(WIDTH).h(20);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton != 0 || !this.area.isInside(context))
        {
            return super.subMouseClicked(context);
        }

        int part = (context.mouseX - this.area.x) / PART;

        if (part == 1)
        {
            this.toggleKeyframe();
        }
        else
        {
            this.jump(part == 0 ? -1 : 1);
        }

        return true;
    }

    private float getTick()
    {
        return this.filmPanel.replayEditor.getReplay().getTime(this.filmPanel.getReplayCursor(0F));
    }

    private int find(KeyframeChannel<?> channel, float tick)
    {
        List<? extends Keyframe<?>> keyframes = channel.getKeyframes();

        for (int i = 0; i < keyframes.size(); i++)
        {
            if (Math.abs(keyframes.get(i).getTick() - tick) < SAME_TICK)
            {
                return i;
            }
        }

        return -1;
    }

    private Float neighbour(float tick, int direction)
    {
        Float found = null;

        for (KeyframeChannel<?> channel : this.channels.get())
        {
            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                float other = keyframe.getTick();

                if ((other - tick) * direction > SAME_TICK && (found == null || (other - found) * direction < 0F))
                {
                    found = other;
                }
            }
        }

        return found;
    }

    protected boolean isKeyed(float tick)
    {
        for (KeyframeChannel<?> channel : this.channels.get())
        {
            if (this.find(channel, tick) >= 0)
            {
                return true;
            }
        }

        return false;
    }

    protected List<KeyframeChannel<?>> writable()
    {
        return this.channels.get();
    }

    protected void toggleKeyframe()
    {
        float tick = this.getTick();
        boolean keyed = this.isKeyed(tick);

        for (KeyframeChannel<?> channel : keyed ? this.channels.get() : this.writable())
        {
            if (!keyed)
            {
                this.insert(channel, tick);
            }
            else if (this.find(channel, tick) >= 0)
            {
                channel.remove(this.find(channel, tick));
            }
        }
    }

    protected void insert(KeyframeChannel<?> channel, float tick)
    {
        this.insertCurrent(channel, tick);
    }

    private <T> void insertCurrent(KeyframeChannel<T> channel, float tick)
    {
        T value = channel.interpolate(tick);

        channel.insert(tick, value == null ? channel.getFactory().createEmpty() : value);
    }

    private void jump(int direction)
    {
        Float target = this.neighbour(this.getTick(), direction);

        if (target != null)
        {
            this.filmPanel.setCursor((float) Math.round(this.filmPanel.getSceneWarp().timelineTime(target)));
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.filmPanel.replayEditor.getReplay() != null)
        {
            float tick = this.getTick();

            Batcher2D.keepWhite++;

            this.renderArrow(context, 0, -1, this.neighbour(tick, -1) != null);
            this.renderKey(context, this.isKeyed(tick), this.isAnimated());
            this.renderArrow(context, 2, 1, this.neighbour(tick, 1) != null);

            Batcher2D.keepWhite--;
        }

        super.render(context);
    }

    private boolean isAnimated()
    {
        for (KeyframeChannel<?> channel : this.channels.get())
        {
            if (!channel.getKeyframes().isEmpty())
            {
                return true;
            }
        }

        return false;
    }

    private boolean renderHover(UIContext context, int part, boolean enabled)
    {
        int x = this.area.x + part * PART;
        int y = this.area.my() - BUTTON / 2;
        boolean hover = enabled && this.area.isInside(context) && context.mouseX >= x && context.mouseX < x + PART;

        if (hover)
        {
            int color = Colors.setA(BBSSettings.primaryColor.get(), BBSSettings.lightSurfaces() ? 0.85F : 0.45F);

            context.batcher.box(x + 1, y, x + PART - 1, y + BUTTON, color);
            context.batcher.box(x, y + 1, x + 1, y + BUTTON - 1, color);
            context.batcher.box(x + PART - 1, y + 1, x + PART, y + BUTTON - 1, color);
        }

        return hover;
    }

    private static int ink()
    {
        return Colors.A100 | (BBSSettings.lightSurfaces() ? INK_ON_LIGHT : INK);
    }

    private void renderArrow(UIContext context, int part, int direction, boolean enabled)
    {
        boolean hover = this.renderHover(context, part, enabled);
        int color = hover ? Colors.WHITE : enabled ? ink() : Colors.setA(INK_DISABLED, 0.45F);
        int x = this.area.x + part * PART + PART / 2;

        context.batcher.icon(direction < 0 ? Icons.FRAME_PREV : Icons.FRAME_NEXT, color, x, this.area.my(), 0.5F, 0.5F);
    }

    private void renderKey(UIContext context, boolean keyed, boolean animated)
    {
        boolean hover = this.renderHover(context, 1, true);
        int x = this.area.x + PART + PART / 2;
        int y = this.area.my();

        if (keyed)
        {
            context.batcher.icon(Icons.KEYFRAME_DIAMOND, Colors.A100 | (hover ? KEYED_HOVER : KEYED), x, y, 0.5F, 0.5F);
        }
        else
        {
            this.renderHollowDiamond(context, x, y, hover ? Colors.WHITE : animated ? Colors.A100 | KEYED : ink());
        }
    }

    private void renderHollowDiamond(UIContext context, int x, int y, int color)
    {
        int shade = Colors.mulRGB(color, 0.85F);

        for (int row = 0; row < DIAMOND.length; row++)
        {
            int half = DIAMOND[row];
            int top = y - DIAMOND.length / 2 + row;
            int tint = row >= DIAMOND.length - 2 ? shade : color;

            if (half > 2)
            {
                context.batcher.box(x - half, top, x - half + 2, top + 1, tint);
                context.batcher.box(x + half - 2, top, x + half, top + 1, tint);
            }
            else
            {
                context.batcher.box(x - half, top, x + half, top + 1, tint);
            }
        }
    }
}
