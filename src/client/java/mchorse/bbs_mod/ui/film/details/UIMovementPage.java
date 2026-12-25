package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIClimbKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIEmoteKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIHoldKeyframeFactory;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.RestChannel;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;
import java.util.function.Function;

public class UIMovementPage
{
    private static final int LABEL_WIDTH = 46;

    private final UIFilmPanel filmPanel;

    public final UIScrollView view;

    private final UIReplayExtras extras;

    public UIMovementPage(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;

        UISection transform = new UISection(L10n.lang("bbs.ui.film.character.transform"));
        UISection states = new UISection(L10n.lang("bbs.ui.film.character.states"));

        transform.fields.add(this.position());
        transform.fields.add(
            this.number(L10n.lang("bbs.ui.film.character.body_yaw"), (keyframes) -> keyframes.bodyYaw),
            this.number(L10n.lang("bbs.ui.film.character.head_yaw"), (keyframes) -> keyframes.headYaw),
            this.number(L10n.lang("bbs.ui.film.character.yaw"), (keyframes) -> keyframes.yaw),
            this.number(L10n.lang("bbs.ui.film.character.pitch"), (keyframes) -> keyframes.pitch)
        );

        for (EntityState state : EntityState.values())
        {
            states.fields.add(this.state(state));
        }

        UISection rests = new UISection(L10n.lang("bbs.ui.film.character.rest"));

        for (RestChannel rest : RestChannel.values())
        {
            rests.fields.add(this.rest(rest));
        }

        rests.fields.add(this.emote(EmoteState.STYLE, (keyframes) -> keyframes.restStyle));

        UISection hand = new UISection(L10n.lang("bbs.ui.film.character.hand"));

        hand.fields.add(this.emote(EmoteState.GESTURE, (keyframes) -> keyframes.gesture));
        hand.fields.add(this.holding(true));
        hand.fields.add(this.holding(false));
        hand.fields.add(UIHoldKeyframeFactory.inside(this::hold, this::held));
        hand.fields.add(UIHoldKeyframeFactory.push(this::hold, this::held));

        UISection climb = new UISection(L10n.lang("bbs.ui.film.character.climb"));
        UITrackpad progress = this.trackpad((keyframes) -> keyframes.climbProgress);
        UITrackpad tired = this.trackpad((keyframes) -> keyframes.climbTired);
        UIButton start = new UIButton(L10n.lang("bbs.ui.film.character.climb.start"), (b) ->
        {
            if (this.keyframes() != null && !UIClimbKeyframeFactory.write(this.keyframes(), this.getTick()))
            {
                b.getContext().notifyError(L10n.lang("bbs.ui.film.character.climb.no_wall"));
            }
        });

        start.tooltip(L10n.lang("bbs.ui.film.character.climb.start.tooltip"));
        progress.limit(0D, 1D).increment(0.1D).values(0.05D, 0.01D, 0.2D);
        tired.limit(0D, 1D).increment(0.1D).values(0.05D, 0.01D, 0.2D);
        tired.tooltip(L10n.lang("bbs.ui.film.character.climb_tired.tooltip"));
        progress.tooltip(L10n.lang("bbs.ui.film.character.climb_progress.tooltip"));
        climb.fields.add(start, UI.row(this.shift(false), this.shift(true)), this.line(L10n.lang("bbs.ui.film.character.climb_progress"), progress, (keyframes) -> keyframes.climbProgress), this.line(L10n.lang("bbs.ui.film.character.climb_tired"), tired, (keyframes) -> keyframes.climbTired));

        this.extras = new UIReplayExtras(filmPanel);
        this.view = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, transform, states, rests, hand, climb,
            this.extras.anchor, this.extras.equipment, this.extras.input);
    }

    private UIButton shift(boolean right)
    {
        UIButton button = new UIButton(L10n.lang(right ? "bbs.ui.film.character.climb.shift_right" : "bbs.ui.film.character.climb.shift_left"), (b) ->
        {
            if (this.keyframes() != null && !UIClimbKeyframeFactory.shift(this.keyframes(), this.getTick(), right))
            {
                b.getContext().notifyError(L10n.lang("bbs.ui.film.character.climb.no_shift"));
            }
        });

        button.tooltip(L10n.lang("bbs.ui.film.character.climb.shift.tooltip"));

        return button;
    }

    public void addFormSection(UIElement section)
    {
        this.view.addBefore(this.extras.anchor, section);
    }

    private ReplayKeyframes keyframes()
    {
        Replay replay = this.filmPanel.replayEditor.getReplay();

        return replay == null ? null : replay.keyframes;
    }

    private List<KeyframeChannel<?>> channels(List<Function<ReplayKeyframes, KeyframeChannel<Double>>> getters)
    {
        ReplayKeyframes keyframes = this.keyframes();

        return keyframes == null ? List.of() : getters.stream().<KeyframeChannel<?>>map((getter) -> getter.apply(keyframes)).toList();
    }

    private float getTick()
    {
        return this.filmPanel.replayEditor.getReplay().getTime(this.filmPanel.getReplayCursor(0F));
    }

    private void write(Function<ReplayKeyframes, KeyframeChannel<Double>> getter, double value)
    {
        if (this.keyframes() != null)
        {
            getter.apply(this.keyframes()).insert(this.getTick(), value);
        }
    }

    private double read(Function<ReplayKeyframes, KeyframeChannel<Double>> getter)
    {
        return getter.apply(this.keyframes()).interpolate(this.getTick());
    }

    private UITrackpad trackpad(Function<ReplayKeyframes, KeyframeChannel<Double>> getter)
    {
        UITrackpad trackpad = new UITrackpad((value) -> this.write(getter, value));

        trackpad.valueBinding(() ->
        {
            if (this.keyframes() != null)
            {
                trackpad.setValue(this.read(getter));
            }
        });

        return trackpad;
    }

    private UIElement position()
    {
        Function<ReplayKeyframes, KeyframeChannel<Double>> x = (keyframes) -> keyframes.x;
        Function<ReplayKeyframes, KeyframeChannel<Double>> y = (keyframes) -> keyframes.y;
        Function<ReplayKeyframes, KeyframeChannel<Double>> z = (keyframes) -> keyframes.z;
        UITrackpad trackX = this.trackpad(x);
        UITrackpad trackY = this.trackpad(y);
        UITrackpad trackZ = this.trackpad(z);

        trackX.tooltip(IKey.raw("X"));
        trackY.tooltip(IKey.raw("Y"));
        trackZ.tooltip(IKey.raw("Z"));

        UIElement row = new UIElement();
        UIElement fields = UI.row(2, trackX, trackY, trackZ);
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, () -> this.channels(List.of(x, y, z)));

        fields.relative(row).w(1F, -UIKeyNavigator.WIDTH).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(fields, navigator);

        return row;
    }

    private UIElement line(IKey label, UIElement field, Function<ReplayKeyframes, KeyframeChannel<Double>> getter)
    {
        UIElement row = new UIElement();
        UIElement name = UI.label(label, 20).labelAnchor(0F, 0.5F);
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, () -> this.channels(List.of(getter)));

        name.relative(row).w(LABEL_WIDTH).h(20);
        field.relative(row).x(LABEL_WIDTH).w(1F, -LABEL_WIDTH - UIKeyNavigator.WIDTH).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(name, field, navigator);

        return row;
    }

    private UIElement number(IKey label, Function<ReplayKeyframes, KeyframeChannel<Double>> getter)
    {
        return this.line(label, this.trackpad(getter), getter);
    }

    private UIElement rest(RestChannel rest)
    {
        Function<ReplayKeyframes, KeyframeChannel<Double>> getter = (keyframes) -> keyframes.rest(rest);
        UITrackpad trackpad = this.trackpad(getter);

        trackpad.limit(rest.min, rest.max).increment(0.1D).values(0.05D, 0.01D, 0.2D);
        trackpad.tooltip(L10n.lang("bbs.ui.film.character.rest." + rest.id + ".tooltip"));

        return this.line(L10n.lang("bbs.ui.film.character.rest." + rest.id), trackpad, getter);
    }

    private void hold(String value)
    {
        if (this.keyframes() != null)
        {
            this.keyframes().holding.insert(this.getTick(), value);
        }
    }

    private String held()
    {
        return this.keyframes() == null ? "" : this.keyframes().holding.interpolate(this.getTick(), "");
    }

    private UIElement holding(boolean right)
    {
        return this.picker(right ? HandHold.ID : HandHold.ID + "_left", UIHoldKeyframeFactory.button(this.filmPanel, right, this::hold, this::held), (keyframes) -> keyframes.holding);
    }

    private UIElement emote(String track, Function<ReplayKeyframes, KeyframeChannel<String>> getter)
    {
        UIButton button = UIEmoteKeyframeFactory.button(track, (id) ->
        {
            if (this.keyframes() != null)
            {
                getter.apply(this.keyframes()).insert(this.getTick(), id);
            }
        }, () -> this.keyframes() == null ? "" : getter.apply(this.keyframes()).interpolate(this.getTick(), ""));

        return this.picker(track, button, getter);
    }

    private UIElement picker(String track, UIButton button, Function<ReplayKeyframes, KeyframeChannel<String>> getter)
    {
        UIElement row = new UIElement();
        UIElement name = UI.label(L10n.lang("bbs.ui.film.character." + track), 20).labelAnchor(0F, 0.5F);
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, () -> this.keyframes() == null ? List.of() : List.of(getter.apply(this.keyframes())));

        name.relative(row).w(LABEL_WIDTH).h(20);
        button.relative(row).x(LABEL_WIDTH).w(1F, -LABEL_WIDTH - UIKeyNavigator.WIDTH).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(name, button, navigator);

        return row;
    }

    private UIElement state(EntityState state)
    {
        Function<ReplayKeyframes, KeyframeChannel<Double>> getter = (keyframes) -> keyframes.state(state);
        UIToggle toggle = new UIToggle(L10n.lang("bbs.ui.film.character.state." + state.id), (b) -> this.write(getter, b.getValue() ? 1D : 0D));
        UIElement row = new UIElement();
        UIKeyNavigator navigator = new UIKeyNavigator(this.filmPanel, () -> this.channels(List.of(getter)));

        toggle.valueBinding(() ->
        {
            if (this.keyframes() != null)
            {
                toggle.setValue(EntityState.isOn(this.read(getter)));
            }
        });

        toggle.relative(row).w(1F, -UIKeyNavigator.WIDTH - 4).h(20);
        navigator.relative(row).x(1F, -UIKeyNavigator.WIDTH);
        row.h(20);
        row.add(toggle, navigator);

        return row;
    }
}
