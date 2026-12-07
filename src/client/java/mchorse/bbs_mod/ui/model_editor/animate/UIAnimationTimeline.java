package mchorse.bbs_mod.ui.model_editor.animate;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;

/**
 * Bottom Blockbench-style animation timeline dock with transport controls,
 * interpolation selector, playhead scrubbing, and draggable keyframe diamonds.
 */
public class UIAnimationTimeline extends UIElement
{
    public static final int HEIGHT = 150;

    private static final int TOOLBAR_H = 26;
    private static final int LABEL_W = 86;
    private static final int RULER_H = 20;
    private static final int ROW_GAP = 2;

    private final Host host;
    private final UIIcon playBtn;
    private final UIIcon rewindBtn;
    private final UICirculate modeBtn;
    private final UITrackpad durationPad;
    private final UICirculate interpBtn;
    private final UIIcon addKeyBtn;
    private final UIIcon removeKeyBtn;

    private boolean scrubbing;
    private ChannelKind draggingChannel;
    private float dragSourceTick;
    private float dragOrigTick;
    private boolean syncing;
    private int slideY;

    public enum ChannelKind
    {
        POSITION,
        ROTATION,
        SCALE
    }

    public interface Host
    {
        Animation getAnimation();

        AnimationPart getPart();

        String getBoneName();

        boolean isPlaying();

        void togglePlay();

        void rewind();

        float getCurrentTick();

        void setCurrentTick(float tick);

        ActionConfig.PlaybackMode getPlaybackMode();

        void setPlaybackMode(ActionConfig.PlaybackMode mode);

        void setDurationSeconds(double seconds);

        IInterp getActiveInterp();

        void setActiveInterp(IInterp interp);

        void addKeyframeAll();

        void removeKeyframeAtPlayhead();

        void beginTimelineKeyDrag();

        void moveChannelKeyframes(ChannelKind kind, float fromTick, float toTick);

        void endTimelineKeyDrag();
    }

    public UIAnimationTimeline(Host host)
    {
        this.host = host;

        int size = UIConstants.ICON_SIZE;
        Supplier<Icon> playIcon = () -> this.host.isPlaying() ? Icons.PAUSE : Icons.PLAY;

        this.playBtn = new UIIcon(playIcon, (b) -> this.host.togglePlay());
        this.playBtn.tooltip(() -> (this.host.isPlaying() ? UIKeys.MODEL_EDITOR_ANIMATE_PAUSE : UIKeys.MODEL_EDITOR_ANIMATE_PLAY).get());

        this.rewindBtn = new UIIcon(Icons.REVERSE, (b) -> this.host.rewind());
        this.rewindBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_REWIND);

        this.modeBtn = new UICirculate((b) ->
        {
            if (!this.syncing)
            {
                this.host.setPlaybackMode(ActionConfig.PlaybackMode.values()[b.getValue()]);
            }
        });
        this.modeBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_LOOP);
        this.modeBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_ONE_SHOT);
        this.modeBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_HOLD);
        this.modeBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_MODE_PING_PONG);
        this.modeBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_MODE);

        this.durationPad = new UITrackpad((v) ->
        {
            if (!this.syncing)
            {
                this.host.setDurationSeconds(v.doubleValue());
            }
        });
        this.durationPad.limit(0.1D, 60D);
        this.durationPad.values(0.05D, 0.01D, 0.25D);
        this.durationPad.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_CLIP_DURATION);

        this.interpBtn = new UICirculate((b) ->
        {
            if (!this.syncing)
            {
                IInterp interp = switch (b.getValue())
                {
                    case 1 -> Interpolations.HERMITE;
                    case 2 -> Interpolations.CONST;
                    default -> Interpolations.LINEAR;
                };

                this.host.setActiveInterp(interp);
            }
        });
        this.interpBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_INTERP_LINEAR);
        this.interpBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_INTERP_SMOOTH);
        this.interpBtn.addLabel(UIKeys.MODEL_EDITOR_ANIMATE_INTERP_STEP);
        this.interpBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_INTERP);

        this.addKeyBtn = new UIIcon(Icons.ADD, (b) -> this.host.addKeyframeAll());
        this.addKeyBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_KEY_ADD);

        this.removeKeyBtn = new UIIcon(Icons.REMOVE, (b) -> this.host.removeKeyframeAtPlayhead());
        this.removeKeyBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_KEY_REMOVE);

        this.playBtn.wh(size, size);
        this.rewindBtn.wh(size, size);
        this.addKeyBtn.wh(size, size);
        this.removeKeyBtn.wh(size, size);

        UIElement transport = UI.strip(size, this.rewindBtn, this.playBtn);

        this.modeBtn.w(88).h(size);
        this.durationPad.w(68).h(size);
        this.interpBtn.w(84).h(size);

        UIElement keyOps = UI.strip(size, this.addKeyBtn, this.removeKeyBtn);
        UIElement bar = new UIElement();

        bar.row(4).height(size);
        bar.add(transport, this.modeBtn, this.durationPad, this.interpBtn, keyOps);
        bar.relative(this).x(6).y(3).w(1F, -12).h(size);

        this.add(bar);
        this.syncControls();
    }

    public void setSlideY(int slideY)
    {
        this.slideY = slideY;
    }

    public void syncControls()
    {
        this.syncing = true;

        try
        {
            Animation animation = this.host.getAnimation();
            boolean hasAnim = animation != null;
            boolean hasBone = hasAnim && this.host.getBoneName() != null;

            this.playBtn.setEnabled(hasAnim);
            this.rewindBtn.setEnabled(hasAnim);
            this.modeBtn.setEnabled(hasAnim);
            this.durationPad.setEnabled(hasAnim);
            this.interpBtn.setEnabled(hasBone);
            this.addKeyBtn.setEnabled(hasBone);
            this.removeKeyBtn.setEnabled(hasBone);

            this.modeBtn.setValue(this.host.getPlaybackMode().ordinal());

            if (hasAnim)
            {
                this.durationPad.setValue(animation.getLength());
            }

            IInterp active = this.host.getActiveInterp();
            int interpIdx = active == Interpolations.HERMITE ? 1 : (active == Interpolations.CONST ? 2 : 0);

            this.interpBtn.setValue(interpIdx);
        }
        finally
        {
            this.syncing = false;
        }
    }

    private int trackX()
    {
        return this.area.x + LABEL_W + 6;
    }

    private int trackW()
    {
        return Math.max(40, this.area.ex() - 10 - this.trackX());
    }

    private int bodyY()
    {
        return this.area.y + TOOLBAR_H;
    }

    private float maxTicks()
    {
        Animation animation = this.host.getAnimation();

        if (animation == null)
        {
            return 20F;
        }

        return Math.max(1F, (float) animation.getLengthInTicks());
    }

    private int tickToX(float tick)
    {
        float frac = Math.max(0F, Math.min(1F, tick / this.maxTicks()));

        return this.trackX() + Math.round(frac * this.trackW());
    }

    private float xToTick(int mouseX)
    {
        float frac = (mouseX - this.trackX()) / (float) Math.max(1, this.trackW());

        frac = Math.max(0F, Math.min(1F, frac));

        return Math.round(frac * this.maxTicks() * 2F) / 2F;
    }

    private int rowY(int index)
    {
        int start = this.bodyY() + RULER_H + 2;
        int avail = Math.max(18, (this.area.ey() - 4 - start - ROW_GAP * 2) / 3);

        return start + index * (avail + ROW_GAP);
    }

    private int rowH()
    {
        int start = this.bodyY() + RULER_H + 2;

        return Math.max(16, (this.area.ey() - 4 - start - ROW_GAP * 2) / 3);
    }

    private ChannelKind channelAtY(int mouseY)
    {
        ChannelKind[] kinds = ChannelKind.values();
        int h = this.rowH();

        for (int i = 0; i < kinds.length; i++)
        {
            int y = this.rowY(i);

            if (mouseY >= y && mouseY <= y + h)
            {
                return kinds[i];
            }
        }

        return null;
    }

    private Set<Float> collectTicks(AnimationPart part, ChannelKind kind)
    {
        Set<Float> ticks = new TreeSet<>();

        if (part == null)
        {
            return ticks;
        }

        KeyframeChannel<MolangExpression> c1 = kind == ChannelKind.POSITION ? part.x : (kind == ChannelKind.ROTATION ? part.rx : part.sx);
        KeyframeChannel<MolangExpression> c2 = kind == ChannelKind.POSITION ? part.y : (kind == ChannelKind.ROTATION ? part.ry : part.sy);
        KeyframeChannel<MolangExpression> c3 = kind == ChannelKind.POSITION ? part.z : (kind == ChannelKind.ROTATION ? part.rz : part.sz);

        for (Keyframe<MolangExpression> kf : c1.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : c2.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        for (Keyframe<MolangExpression> kf : c3.getKeyframes())
        {
            ticks.add(kf.getTick());
        }

        return ticks;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (super.subMouseClicked(context))
        {
            return true;
        }

        if (!this.area.isInside(context) || context.mouseButton != 0 || this.host.getAnimation() == null)
        {
            return this.area.isInside(context);
        }

        if (context.mouseY >= this.bodyY() && context.mouseX >= this.trackX() - 4)
        {
            AnimationPart part = this.host.getPart();
            ChannelKind row = this.channelAtY(context.mouseY);

            if (row != null && part != null)
            {
                for (float tick : this.collectTicks(part, row))
                {
                    int kx = this.tickToX(tick);

                    if (Math.abs(context.mouseX - kx) <= 5)
                    {
                        this.draggingChannel = row;
                        this.dragOrigTick = tick;
                        this.dragSourceTick = tick;
                        this.host.setCurrentTick(tick);
                        this.host.beginTimelineKeyDrag();

                        return true;
                    }
                }
            }

            this.scrubbing = true;
            this.host.setCurrentTick(this.xToTick(context.mouseX));

            return true;
        }

        return true;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.draggingChannel != null)
        {
            this.draggingChannel = null;
            this.host.endTimelineKeyDrag();

            return true;
        }

        if (this.scrubbing)
        {
            this.scrubbing = false;

            return true;
        }

        return super.subMouseReleased(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.area.isInside(context) && this.host.getAnimation() != null)
        {
            float step = context.mouseWheel > 0 ? -1F : 1F;
            float next = Math.max(0F, Math.min(this.maxTicks(), this.host.getCurrentTick() + step));

            this.host.setCurrentTick(next);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.slideY == 0)
        {
            this.renderTimeline(context);

            return;
        }

        context.shiftY(-this.slideY);

        try
        {
            this.renderTimeline(context);
        }
        finally
        {
            context.shiftY(this.slideY);
        }
    }

    private void renderTimeline(UIContext context)
    {
        if (this.draggingChannel != null)
        {
            float targetTick = this.xToTick(context.mouseX);

            if (Math.abs(targetTick - this.dragSourceTick) >= 0.01F)
            {
                this.host.moveChannelKeyframes(this.draggingChannel, this.dragSourceTick, targetTick);
                this.dragSourceTick = targetTick;
                this.host.setCurrentTick(targetTick);
            }
        }
        else if (this.scrubbing)
        {
            this.host.setCurrentTick(this.xToTick(context.mouseX));
        }

        int x1 = this.area.x;
        int y1 = this.area.y;
        int x2 = this.area.ex();
        int y2 = this.area.ey();

        context.batcher.box(x1, y1, x2, y2, BBSSettings.deepSurface());
        context.batcher.box(x1, y1, x2, y1 + TOOLBAR_H, BBSSettings.chromeSurface());
        context.batcher.box(x1, y1, x2, y1 + 1, Colors.setA(Colors.WHITE, 0.14F));
        context.batcher.box(x1, y1 + TOOLBAR_H - 1, x2, y1 + TOOLBAR_H, Colors.setA(Colors.WHITE, 0.1F));

        Animation animation = this.host.getAnimation();
        float tick = this.host.getCurrentTick();
        String timeText = animation == null
            ? "--"
            : String.format(Locale.US, "%.1ft  %.2fs", tick, tick / 20F);

        int timeW = context.batcher.getFont().getWidth(timeText);

        context.batcher.textShadow(timeText, x2 - timeW - 8, y1 + 9, Colors.setA(Colors.WHITE, 0.8F));

        if (animation == null)
        {
            String empty = UIKeys.MODEL_EDITOR_ANIMATE_EMPTY.get();
            int ew = context.batcher.getFont().getWidth(empty);

            context.batcher.textShadow(empty, (x1 + x2 - ew) / 2, (y1 + TOOLBAR_H + y2) / 2 - 4, Colors.setA(Colors.WHITE, 0.5F));
            super.render(context);

            return;
        }

        int tx = this.trackX();
        int tw = this.trackW();
        int by = this.bodyY();
        int rh = this.rowH();
        float maxT = this.maxTicks();

        /* Left channel labels column */
        context.batcher.box(x1, by, x1 + LABEL_W, y2, Colors.setA(0, 0.25F));
        context.batcher.box(x1 + LABEL_W, by, x1 + LABEL_W + 1, y2, Colors.setA(Colors.WHITE, 0.08F));

        String bone = this.host.getBoneName();
        String header = bone != null ? bone : UIKeys.MODEL_EDITOR_ANIMATE_HEADER_BONES.get();

        context.batcher.textShadow(header, x1 + 6, by + 6, Colors.setA(Colors.WHITE, 0.75F));

        String[] names = {
            UIKeys.MODEL_EDITOR_ANIMATE_CHANNEL_POSITION.get(),
            UIKeys.MODEL_EDITOR_ANIMATE_CHANNEL_ROTATION.get(),
            UIKeys.MODEL_EDITOR_ANIMATE_CHANNEL_SCALE.get()
        };
        int[] rowColors = {
            Colors.setA(0xFF4FC3F7, 0.9F),
            Colors.setA(0xFFFFB74D, 0.9F),
            Colors.setA(0xFF81C784, 0.9F)
        };

        /* Time ruler */
        context.batcher.box(tx, by, tx + tw, by + RULER_H, Colors.setA(0, 0.2F));
        int step = maxT <= 25F ? 5 : (maxT <= 80F ? 10 : 20);

        for (int t = 0; t <= (int) Math.ceil(maxT); t += step)
        {
            int rx = this.tickToX(t);

            context.batcher.box(rx, by + RULER_H - 6, rx + 1, by + RULER_H, Colors.setA(Colors.WHITE, 0.45F));
            context.batcher.textShadow(String.valueOf(t), rx + 2, by + 4, Colors.setA(Colors.WHITE, 0.6F));
        }

        AnimationPart part = this.host.getPart();
        ChannelKind[] kinds = ChannelKind.values();

        for (int i = 0; i < kinds.length; i++)
        {
            int ry = this.rowY(i);

            context.batcher.box(x1 + 2, ry, x1 + LABEL_W - 2, ry + rh, Colors.setA(Colors.WHITE, i % 2 == 0 ? 0.04F : 0.02F));
            context.batcher.textShadow(names[i], x1 + 6, ry + (rh - 8) / 2, rowColors[i]);

            context.batcher.box(tx, ry, tx + tw, ry + rh, Colors.setA(Colors.WHITE, i % 2 == 0 ? 0.04F : 0.025F));
            context.batcher.box(tx, ry + rh / 2, tx + tw, ry + rh / 2 + 1, Colors.setA(Colors.WHITE, 0.06F));

            if (part != null)
            {
                int cy = ry + rh / 2;

                for (float kTick : this.collectTicks(part, kinds[i]))
                {
                    int kx = this.tickToX(kTick);
                    boolean active = Math.abs(kTick - tick) < 0.25F;
                    int color = active ? 0xFFFFFFFF : 0xFFFFB02E;

                    int dark = Colors.setA(0, 0.85F);

                    context.batcher.box(kx - 1, cy - 5, kx + 1, cy + 5, dark);
                    context.batcher.box(kx - 3, cy - 4, kx + 3, cy + 4, dark);
                    context.batcher.box(kx - 5, cy - 1, kx + 5, cy + 1, dark);
                    context.batcher.box(kx - 1, cy - 4, kx + 1, cy + 4, color);
                    context.batcher.box(kx - 2, cy - 3, kx + 2, cy + 3, color);
                    context.batcher.box(kx - 4, cy - 1, kx + 4, cy + 1, color);
                }
            }
        }

        /* Playhead line */
        int px = this.tickToX(tick);

        context.batcher.box(px - 1, by, px + 1, y2 - 2, 0xFFFF3D81);
        context.batcher.box(px - 3, by, px + 4, by + 6, 0xFFFF3D81);

        super.render(context);
    }
}
