package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.utils.UI;

import java.util.Locale;
import java.util.TreeMap;

final class UIDanceDepth
{
    private static final String PREFIX = "bbs.ui.video_dance.depth.";
    private static final String[] PART = {"actor", "left_arm", "right_arm", "left_leg", "right_leg"};

    final UIElement controls;
    private final UIDancePanel panel;
    private final UIButton target;
    private final UIButton near;
    private final UIButton far;
    private final UIButton key;
    private final UIButton zero;
    private final UIButton delete;
    private final UIButton previous;
    private final UIButton next;
    private final UIButton undo;
    private final UIButton redo;
    private final UIButton peer;
    private final UIButton lock;
    private int part;
    private int partner;
    private int hand = 1;
    private DanceMotion motion;
    private int start;
    private int end;

    UIDanceDepth(UIDancePanel panel)
    {
        this.panel = panel;
        this.target = button("actor", () -> this.part = (this.part + 1) % PART.length);
        this.target.tooltip(L10n.lang(PREFIX + "help"));
        this.near = button("near", () -> this.adjust(0.1D));
        this.far = button("far", () -> this.adjust(-0.1D));
        this.key = button("key", () -> this.adjust(0D));
        this.key.tooltip(L10n.lang(PREFIX + "key_help"));
        this.zero = button("zero", () -> this.set(0D));
        this.delete = button("delete", () ->
        {
            this.keys().edit(this.part, this.panel.getFrame(), null);
            this.panel.depthChanged();
        });
        this.previous = button("previous", () -> this.jump(false));
        this.next = button("next", () -> this.jump(true));
        this.undo = button("undo", () -> this.restore(false));
        this.redo = button("redo", () -> this.restore(true));
        this.peer = button("partner", this::cyclePartner);
        this.lock = button("distance", this::toggle);
        this.lock.tooltip(L10n.lang(PREFIX + "lock_help"));
        this.controls = UI.column(2, UI.label(L10n.lang(PREFIX + "title")), this.target,
            UI.row(2, this.near, this.far), this.key, UI.row(2, this.zero, this.delete),
            UI.row(2, this.previous, this.next), this.peer, this.lock, UI.row(2, this.undo, this.redo));
    }

    private static UIButton button(String key, Runnable action)
    {
        UIButton button = new UIButton(L10n.lang(PREFIX + key), b -> action.run());

        button.h(18);

        return button;
    }

    private DanceDepthKeys keys()
    {
        return this.panel.slot(this.panel.getSelected()).depth;
    }

    static int part(int joint)
    {
        return switch (joint)
        {
            case 7, 9 -> 1;
            case 8, 10 -> 2;
            case 13, 15 -> 3;
            case 14, 16 -> 4;
            default -> 0;
        };
    }

    void select(int joint)
    {
        this.part = part(joint);
    }

    boolean selected(int joint)
    {
        return this.part != 0 && this.part == part(joint);
    }

    private double amount()
    {
        return this.keys().value(this.part, this.panel.getFrame(), this.start, this.end);
    }

    private void adjust(double delta)
    {
        this.set(this.amount() + delta);
    }

    private void set(double value)
    {
        this.keys().depth(this.part, this.panel.getFrame(), Math.abs(value) < 1.0E-7D ? 0D : value);
        this.panel.depthChanged();
    }

    private void restore(boolean redo)
    {
        int frame = this.keys().restore(redo);

        if (frame >= 0)
        {
            this.panel.seek(frame);
            this.panel.depthChanged();
        }
    }

    private void jump(boolean forward)
    {
        TreeMap<Integer, DanceDepthKeys.Key> track = this.keys().tracks.get(this.part);
        Integer frame = forward ? track.higherKey(this.panel.getFrame()) : track.lowerKey(this.panel.getFrame());

        if (frame != null)
        {
            this.panel.pause();
            this.panel.seek(frame);
        }
    }

    private void cyclePartner()
    {
        if (this.part > 0 && this.part < 3)
        {
            this.hand = 3 - this.hand;

            if (this.hand == 2)
            {
                return;
            }
        }

        this.partner = (this.partner + 1) % this.panel.getDancerCount();

        if (this.partner == this.panel.getSelected())
        {
            this.partner = (this.partner + 1) % this.panel.getDancerCount();
        }
    }

    private void toggle()
    {
        int frame = this.panel.getFrame();
        DanceDepthKeys.Lock active = this.keys().active(this.part, frame, this.start);
        DanceDepthKeys peerKeys = this.part >= 3 ? null : this.panel.slot(this.partner).depth;

        this.keys().lock(this.part, frame, active == null ? new DanceDepthKeys.Lock(peerKeys, this.hand) : DanceDepthKeys.RELEASE);
        this.panel.depthChanged();
    }

    void refresh(boolean ready)
    {
        int frame = this.panel.getFrame();
        int base = this.panel.getAnalysedStart();
        int offset = frame - base;
        DanceMotion current = this.panel.slot(this.panel.getSelected()).motion;
        int count = this.panel.getDancerCount();
        boolean enabled = ready && current != null && offset >= 0 && offset < current.length();

        if (enabled && (current != this.motion || frame < this.start || frame >= this.end))
        {
            this.motion = current;
            this.start = frame;
            this.end = frame + 1;

            while (this.start > base && !current.cut[this.start - base])
            {
                this.start--;
            }

            while (this.end < base + current.length() && !current.cut[this.end - base])
            {
                this.end++;
            }
        }

        if (this.partner >= count || this.partner == this.panel.getSelected())
        {
            this.partner = (this.panel.getSelected() + 1) % count;
        }

        DanceDepthKeys keys = this.keys();
        TreeMap<Integer, DanceDepthKeys.Key> track = keys.tracks.get(this.part);
        DanceDepthKeys.Lock active = enabled ? keys.active(this.part, frame, this.start) : null;
        boolean foot = this.part >= 3;
        boolean pair = !foot && count > 1;

        if (active != null && pair)
        {
            for (int i = 0; i < count; i++)
            {
                if (this.panel.slot(i).depth == active.partner())
                {
                    this.partner = i;
                    this.hand = active.hand();
                }
            }
        }

        this.target.label = IKey.raw((this.panel.getSelected() + 1) + " · " + L10n.lang(PREFIX + PART[this.part]).get() + "  ›");
        this.near.setEnabled(enabled);
        this.far.setEnabled(enabled);
        this.zero.setEnabled(enabled);
        this.key.setEnabled(enabled);
        this.key.label = enabled ? L10n.lang(PREFIX + "key").format(String.format(Locale.ROOT, "%+.2f", this.amount())) : L10n.lang(PREFIX + "unavailable");
        this.key.color(track.containsKey(frame) ? 0xFF6F419F : 0xFF2A3B4F);
        this.delete.setEnabled(enabled && track.containsKey(frame));
        this.previous.setEnabled(ready && track.lowerKey(frame) != null);
        this.next.setEnabled(ready && track.higherKey(frame) != null);
        this.undo.setEnabled(ready && keys.canUndo());
        this.redo.setEnabled(ready && keys.canRedo());
        this.peer.setEnabled(pair && active == null);
        String who = this.part == 0 ? "partner" : this.hand == 1 ? "left_hand" : "right_hand";

        this.peer.label = pair ? L10n.lang(PREFIX + who).format(this.partner + 1) : L10n.lang(PREFIX + (foot ? "ground" : "need_partner"));
        this.lock.setEnabled(enabled && (foot || pair && this.panel.slot(this.partner).motion != null));
        this.lock.label = L10n.lang(PREFIX + (active != null ? "release" : foot ? "foot" : this.part == 0 ? "distance" : "hold"));
        this.lock.color(active != null ? 0xFF14755B : 0xFF2A3B4F);
    }
}
