package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.film.FilmTarget;
import mchorse.bbs_mod.film.replays.Replay;

public class MotionPathPin
{
    private final UIFilmController controller;

    public MotionPathPin(UIFilmController controller)
    {
        this.controller = controller;
    }

    private Replay pinnedReplay;
    private FilmTarget pinnedTarget = FilmTarget.NONE;

    public boolean isPinned()
    {
        if (this.pinnedReplay != null && this.controller.panel.getData() != null && !this.controller.panel.getData().replays.getList().contains(this.pinnedReplay))
        {
            this.unpin();
        }

        return this.pinnedReplay != null;
    }

    public void pin()
    {
        Replay replay = this.controller.getReplay();

        this.pinnedReplay = replay;
        this.pinnedTarget = replay == null ? FilmTarget.NONE : this.controller.getEditTarget();
    }

    public void unpin()
    {
        this.pinnedReplay = null;
        this.pinnedTarget = FilmTarget.NONE;
    }

    public void toggle()
    {
        if (this.isPinned())
        {
            this.unpin();
        }
        else
        {
            this.pin();
        }
    }

    public Replay getReplay()
    {
        return this.pinnedReplay;
    }

    public FilmTarget getTarget()
    {
        return this.pinnedTarget;
    }
}
