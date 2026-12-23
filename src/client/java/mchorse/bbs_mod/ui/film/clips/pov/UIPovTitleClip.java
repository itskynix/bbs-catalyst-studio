package mchorse.bbs_mod.ui.film.clips.pov;

import mchorse.bbs_mod.film.pov.PovTitleClip;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;

public class UIPovTitleClip extends UIPovClip<PovTitleClip>
{
    public UIPovTitleClip(PovTitleClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.editKeyframes.tooltip(key("title_card.tooltip"));
        this.panels.add(this.section(key("title_card.title"), this.editKeyframes));
    }
}
