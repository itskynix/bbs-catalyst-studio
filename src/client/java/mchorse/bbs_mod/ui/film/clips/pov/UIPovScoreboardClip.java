package mchorse.bbs_mod.ui.film.clips.pov;

import mchorse.bbs_mod.film.pov.PovScoreboardClip;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;

public class UIPovScoreboardClip extends UIPovClip<PovScoreboardClip>
{
    public UIPovScoreboardClip(PovScoreboardClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.editKeyframes.tooltip(key("scoreboard.tooltip"));
        this.panels.add(this.section(key("scoreboard.title"), this.editKeyframes));
    }
}
