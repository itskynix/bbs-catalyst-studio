package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

public class UIHoldKeyframeFactory extends UIKeyframeFactory<String>
{
    public static UIButton button(UIFilmPanel panel, boolean right, Consumer<String> callback, Supplier<String> value)
    {
        UIButton button = new UIButton(UIKeys.GENERAL_NONE, (b) ->
        {
            Map<String, IEntity> doors = new LinkedHashMap<>();

            panel.getController().getEntities().forEach((id, entity) ->
            {
                if (entity.getForm() instanceof BlockForm)
                {
                    doors.put(id, entity);
                }
            });

            UIAnchorKeyframeFactory.displayActors(b.getContext(), doors, HandHold.outside(HandHold.part(value.get(), right)), (id) ->
            {
                String other = HandHold.part(value.get(), !right);
                String picked = isInside(value.get()) ? HandHold.inside(id) : isPush(value.get()) ? HandHold.push(id) : id;

                callback.accept(right ? HandHold.join(picked, other) : HandHold.join(other, picked));
            });
        });

        button.tooltip(L10n.lang(right ? "bbs.ui.film.character.holding.tooltip" : "bbs.ui.film.character.holding_left.tooltip"));
        button.valueBinding(() -> button.label = label(panel, HandHold.outside(HandHold.part(value.get(), right))));

        return button;
    }

    public static UIToggle inside(Consumer<String> callback, Supplier<String> value)
    {
        return mark("holding_inside", HandHold::inside, UIHoldKeyframeFactory::isInside, callback, value);
    }

    public static UIToggle push(Consumer<String> callback, Supplier<String> value)
    {
        return mark("holding_push", HandHold::push, UIHoldKeyframeFactory::isPush, callback, value);
    }

    private static UIToggle mark(String id, UnaryOperator<String> marker, Predicate<String> marked, Consumer<String> callback, Supplier<String> value)
    {
        UIToggle toggle = new UIToggle(L10n.lang("bbs.ui.film.character." + id), (b) ->
        {
            String right = HandHold.outside(HandHold.part(value.get(), true));
            String left = HandHold.outside(HandHold.part(value.get(), false));

            callback.accept(b.getValue()
                ? HandHold.join(marker.apply(right.isEmpty() ? left : right), marker.apply(left.isEmpty() ? right : left))
                : HandHold.join(right, left));
        });

        toggle.tooltip(L10n.lang("bbs.ui.film.character." + id + ".tooltip"));
        toggle.valueBinding(() -> toggle.setValue(marked.test(value.get())));

        return toggle;
    }

    private static boolean isInside(String value)
    {
        return new HandHold.Grip(HandHold.part(value, true), 1F).isInside() || new HandHold.Grip(HandHold.part(value, false), 1F).isInside();
    }

    private static boolean isPush(String value)
    {
        return new HandHold.Grip(HandHold.part(value, true), 1F).isPush() || new HandHold.Grip(HandHold.part(value, false), 1F).isPush();
    }

    private static IKey label(UIFilmPanel panel, String id)
    {
        if (id.isEmpty() || panel.getData() == null)
        {
            return UIKeys.GENERAL_NONE;
        }

        if (new HandHold.Grip(id, 1F).isBlock())
        {
            return L10n.lang("bbs.ui.film.character.holding.world");
        }

        for (Replay replay : panel.getData().replays.getList())
        {
            if (replay.getId().equals(id))
            {
                return IKey.raw(replay.getName());
            }
        }

        return UIKeys.GENERAL_NONE;
    }

    public UIHoldKeyframeFactory(Keyframe<String> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        if (panel != null)
        {
            this.scroll.add(button(panel, true, this::setValue, this.keyframe::getValue));
            this.scroll.add(button(panel, false, this::setValue, this.keyframe::getValue));
            this.scroll.add(inside(this::setValue, this.keyframe::getValue));
            this.scroll.add(push(this::setValue, this.keyframe::getValue));
        }
    }
}
