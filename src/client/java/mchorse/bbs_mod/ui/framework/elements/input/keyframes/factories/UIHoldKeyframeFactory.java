package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.OpenableModel;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIHoldKeyframeFactory extends UIKeyframeFactory<String>
{
    private final UIButton pick;

    public static UIButton button(UIFilmPanel panel, Consumer<String> callback, Supplier<String> value)
    {
        UIButton button = new UIButton(UIKeys.GENERAL_NONE, (b) ->
        {
            Map<String, IEntity> doors = new LinkedHashMap<>();

            panel.getController().getEntities().forEach((id, entity) ->
            {
                if (entity.getForm() instanceof BlockForm form && OpenableModel.kindOf(form.blockState.get()) != null)
                {
                    doors.put(id, entity);
                }
            });

            UIAnchorKeyframeFactory.displayActors(b.getContext(), doors, value.get(), callback);
        });

        button.tooltip(L10n.lang("bbs.ui.film.character.holding.tooltip"));
        button.valueBinding(() -> button.label = label(panel, value.get()));

        return button;
    }

    private static IKey label(UIFilmPanel panel, String id)
    {
        if (id.isEmpty() || panel.getData() == null)
        {
            return UIKeys.GENERAL_NONE;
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

        this.pick = panel == null ? null : button(panel, this::setValue, this.keyframe::getValue);

        if (this.pick != null)
        {
            this.scroll.add(this.pick);
        }
    }
}
