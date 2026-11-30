package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.forms.PhysicsForms;

public class UIBalloonFormPanel extends UIFormPanel<BalloonForm>
{
    public final PhysicsFields.Texture skin = new PhysicsFields.Texture(() -> this.form, this::getContext);

    public UITrackpad radius;
    public UITrackpad segments;
    public UITrackpad rings;

    public UITrackpad inflation;
    public UITrackpad stiffness;
    public UITrackpad mass;
    public UITrackpad gravity;
    public UITrackpad friction;
    public UITrackpad restitution;
    public UITrackpad damping;
    public final UITrackpad authority = PhysicsFields.authority((value) -> PhysicsForms.setAuthority(this.form, value));

    public UIBalloonFormPanel(UIForm editor)
    {
        super(editor);


        this.radius = new UITrackpad((value) -> this.form.radius.set(value.floatValue()));
        this.radius.limit(0.1D, 8D).tooltip(PhysicsKeys.BALLOON_RADIUS);
        this.segments = new UITrackpad((value) ->
        {
            this.form.segments.set(value.intValue());
            this.syncRings();
        });
        this.segments.limit(3D, 32D).integer().tooltip(PhysicsKeys.BALLOON_SEGMENTS);
        this.rings = new UITrackpad((value) -> this.form.rings.set(value.intValue()));
        this.rings.limit(2D, 24D).integer().tooltip(PhysicsKeys.BALLOON_RINGS);

        this.inflation = new UITrackpad((value) -> this.form.inflation.set(value.floatValue()));
        this.inflation.limit(0D, 1D).tooltip(PhysicsKeys.BALLOON_INFLATION);
        this.stiffness = new UITrackpad((value) -> this.form.stiffness.set(value.floatValue()));
        this.stiffness.limit(0D, 1D).tooltip(PhysicsKeys.BALLOON_STIFFNESS);
        this.mass = new UITrackpad((value) -> this.form.mass.set(value.floatValue()));
        this.mass.limit(0.01D, 1000D).tooltip(PhysicsKeys.BALLOON_MASS);
        this.gravity = new UITrackpad((value) -> this.form.gravity.set(value.floatValue()));
        this.gravity.limit(-2D, 2D).tooltip(PhysicsKeys.BALLOON_GRAVITY);

        this.friction = new UITrackpad((value) -> this.form.friction.set(value.floatValue()));
        this.friction.limit(0D, 1D).tooltip(PhysicsKeys.FRICTION);
        this.restitution = new UITrackpad((value) -> this.form.restitution.set(value.floatValue()));
        this.restitution.limit(0D, 1D).tooltip(PhysicsKeys.RESTITUTION);
        this.damping = new UITrackpad((value) -> this.form.damping.set(value.floatValue()));
        this.damping.limit(0D, 1D).tooltip(PhysicsKeys.BALLOON_DAMPING);


        var appearance = PhysicsFields.section(PhysicsKeys.SECTION_APPEARANCE, "balloon.appearance");
        this.skin.addTo(appearance.fields);
        this.options.add(appearance);
        this.options.add(PhysicsFields.section(PhysicsKeys.BALLOON_BALL, "balloon.geometry",
            this.radius, UI.row(this.segments, this.rings)));
        this.options.add(PhysicsFields.section(PhysicsKeys.BALLOON_SKIN, "balloon.skin",
            this.inflation, this.stiffness, this.mass, this.gravity,
            UI.row(this.friction, this.restitution), this.damping));
        this.options.add(PhysicsFields.section(PhysicsKeys.SECTION_ANIMATION, "balloon.animation",
            UI.labelRow(PhysicsKeys.AUTHORITY, this.authority)));

    }

    @Override
    public void startEdit(BalloonForm form)
    {
        super.startEdit(form);

        this.skin.sync(form);

        this.radius.setValue(form.radius.get());
        this.segments.setValue(form.segments.get());
        this.syncRings();

        this.inflation.setValue(form.inflation.get());
        this.stiffness.setValue(form.stiffness.get());
        this.mass.setValue(form.mass.get());
        this.gravity.setValue(form.gravity.get());
        this.friction.setValue(form.friction.get());
        this.restitution.setValue(form.restitution.get());
        this.damping.setValue(form.damping.get());
        this.authority.setValue(PhysicsForms.getAuthority(form));
    }

    private void syncRings()
    {
        this.rings.limit(BalloonForm.minimumRings(this.form.segments.get()), 24D).integer();
        this.rings.setValue(this.form.getRings());
    }
}
