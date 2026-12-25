package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIEmoteKeyframeFactory extends UIKeyframeFactory<String>
{
    public static UIButton button(String track, Consumer<String> callback, Supplier<String> value)
    {
        UIButton button = new UIButton(UIKeys.GENERAL_NONE, (b) -> b.getContext().replaceContextMenu((menu) ->
        {
            String current = value.get();

            menu.action(Icons.CLOSE, UIKeys.GENERAL_NONE, current.isEmpty(), () -> callback.accept(""));

            for (Emote emote : Emote.list(EmoteState.GESTURE.equals(track)))
            {
                menu.action(emote.kind == Emote.Kind.LYING ? Icons.ARC : Icons.POSE, title(emote.id), emote.id.equals(current), () -> callback.accept(emote.id));
            }
        }));

        button.tooltip(L10n.lang("bbs.ui.film.character." + track + ".tooltip"));
        button.valueBinding(() -> button.label = title(value.get()));

        return button;
    }

    private static IKey title(String id)
    {
        return Emote.get(id) == null ? UIKeys.GENERAL_NONE : L10n.lang("bbs.emote." + id);
    }

    public UIEmoteKeyframeFactory(Keyframe<String> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        this.scroll.add(button(editor.getGraph().getSheet(keyframe).channel.getId(), this::setValue, this.keyframe::getValue));
    }
}
