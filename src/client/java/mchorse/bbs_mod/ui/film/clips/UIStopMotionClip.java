package mchorse.bbs_mod.ui.film.clips;

import mchorse.bbs_mod.camera.clips.misc.StopMotionClip;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.film.IUIClipsDelegate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;

public class UIStopMotionClip extends UIClip<StopMotionClip>
{
    public UITrackpad hold;
    public UIToggle camera;
    public UIToggle actors;
    public UIToggle world;
    public UITrackpad boil;

    public UIStopMotionClip(StopMotionClip clip, IUIClipsDelegate editor)
    {
        super(clip, editor);
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.clips.stop_motion." + id);
    }

    @Override
    protected void registerUI()
    {
        super.registerUI();

        this.hold = this.trackpad(this.clip.hold);
        this.hold.limit(this.clip.hold).integer().tooltip(key("hold_tooltip"));
        this.camera = this.toggle(key("camera"), this.clip.camera);
        this.camera.tooltip(key("camera_tooltip"));
        this.actors = this.toggle(key("actors"), this.clip.actors);
        this.actors.tooltip(key("actors_tooltip"));
        this.world = this.toggle(key("world"), this.clip.world);
        this.world.tooltip(key("world_tooltip"));
        this.boil = this.trackpad(this.clip.boil);
        this.boil.limit(this.clip.boil).tooltip(key("boil_tooltip"));
    }

    @Override
    protected void registerPanels()
    {
        super.registerPanels();

        this.panels.add(this.section(key("hold"), this.hold));
        this.panels.add(this.section(key("scope"), this.camera, this.actors, this.world));
        this.panels.add(this.section(key("boil"), this.boil));
    }
}
