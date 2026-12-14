package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.film.UIClipsPanel;
import mchorse.bbs_mod.ui.film.UIScriptImport;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.film.clips.widgets.UIPlacement;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public final class UIDialogueClip extends UIClip<DialogueClip>
{
    public UIDialogueClip(DialogueClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.camera.dialogue." + id);
    }

    @Override
    protected void registerPanels()
    {
        UIPlacement placement = this.placement(this.clip.placement, DialogueClip.defaultPlacement());
        UITextarea<TextLine> line = new UITextarea<>(text -> this.editor.editMultiple(this.clip.line, value -> value.set(text)));

        line.background().wrap(true).padding(5).h(58);
        this.bind(line, () -> line.setText(this.clip.line.get()));
        this.panels.add(UI.row(UI.label(key("speaker")), this.enabled.label(IKey.EMPTY).w(26)));
        this.panels.add(UI.row(this.textbox(64, this.clip.speaker), this.color(this.clip.accent).w(70)));
        if (this.editor instanceof UIClipsPanel panel)
        {
            UIButton actor = new UIButton(() -> this.clip.actor.get().isBlank() ? key("actor_any").get() : this.clip.actor.get(), b -> this.chooseActor(panel));

            actor.tooltip(key("actor_tooltip"));
            this.panels.add(UI.row(UI.label(UIScriptImport.key("actor")), actor));
        }

        this.panels.add(UI.label(key("line")), line);
        this.panels.add(UI.label(key("note")), this.textbox(256, this.clip.note));
        this.panels.add(UI.row(UI.label(key("layer")), UI.label(key("start")), UI.label(key("duration"))));
        this.panels.add(UI.row(this.layer, this.tick, this.duration));
        this.panels.add(this.toggle(key("recording"), this.clip.recording));
        this.panels.add(this.toggle(key("notes"), this.clip.showNote));
        this.panels.add(this.toggle(key("next"), this.clip.showNext));
        if (this.editor instanceof UIClipsPanel panel)
        {
            this.panels.add(new UIButton(UIScriptImport.key("title"), b -> UIScriptImport.open(panel.filmPanel)));
        }
        this.panels.add(this.section(UIKeys.CAMERA_PANELS_PLACEMENT, placement.fields()));
    }

    private void chooseActor(UIClipsPanel panel)
    {
        Film film = panel.filmPanel.getData();

        if (film == null)
        {
            return;
        }

        this.getContext().replaceContextMenu(menu ->
        {
            menu.action(Icons.CLOSE, key("actor_any"), () -> this.setActor(""));

            for (Replay replay : film.replays.getList())
            {
                String name = replay.getName();

                menu.action(Icons.PLAYER, IKey.raw(name), name.equals(this.clip.actor.get()), () -> this.setActor(name));
            }
        });
    }

    private void setActor(String name)
    {
        this.editor.editMultiple(this.clip.actor, value -> value.set(name));
    }
}
