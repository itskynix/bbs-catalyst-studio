package mchorse.bbs_mod.physics.client.ragdoll;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.presets.UIDataContextMenu;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.physics.client.collision.PhysicsPresets;
import mchorse.bbs_mod.physics.client.forms.PhysicsKeys;
import mchorse.bbs_mod.physics.client.forms.PhysicsFields;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.physics.client.forms.UIBoneSection;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollIO;
import mchorse.bbs_mod.physics.ragdoll.RagdollJoint;
import mchorse.bbs_mod.physics.ragdoll.RagdollJointKind;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

public class UIRagdollSection extends UIBoneSection
{
    public UILabel boneTitle;

    public UICirculate kind;
    private final UIElement kindRow;

    public UITrackpad swing;
    public UITrackpad swingPlane;
    private final UIElement swingRow;
    public UITrackpad twistMin;
    public UITrackpad twistMax;
    private final UIElement twistRow;

    public UICirculate hingeAxis;
    private final UIElement hingeAxisRow;
    public UITrackpad hingeMin;
    public UITrackpad hingeMax;
    private final UIElement hingeRow;

    public UIButton attachTo;
    private final UIElement attachRow;
    public UIButton resetBone;

    private FormRagdoll ragdoll = FormRagdoll.EMPTY;
    private String presetGroup = "";

    public UIRagdollSection(Runnable relayout)
    {
        super(relayout);

        this.bones.context(() -> new UIDataContextMenu(PhysicsPresets.RAGDOLL, this.presetGroup, this::toPresetData, this::applyPresetData).tooltips("_CopyRagdoll",
            PhysicsKeys.RAGDOLL_CONTEXT_COPY,
            PhysicsKeys.RAGDOLL_CONTEXT_PASTE,
            PhysicsKeys.RAGDOLL_CONTEXT_RESET,
            PhysicsKeys.RAGDOLL_CONTEXT_SAVE,
            PhysicsKeys.RAGDOLL_CONTEXT_NAME
        ));

        this.boneTitle = UI.label(IKey.EMPTY, UIConstants.LIST_ITEM_HEIGHT, Colors.LIGHTER_GRAY);
        this.boneTitle.labelAnchor(0F, 0.5F);

        this.kind = new UICirculate((b) ->
        {
            if (!this.syncing)
            {
                this.editJoint((joint) -> joint.withKind(RagdollJointKind.values()[b.getValue()]));
                this.updateLabels();
            }
        });

        for (RagdollJointKind value : RagdollJointKind.values())
        {
            this.kind.addLabel(PhysicsKeys.jointKind(value));
        }

        this.kind.tooltip(PhysicsKeys.RAGDOLL_KIND_TOOLTIP);
        this.kindRow = UI.labelRow(PhysicsKeys.RAGDOLL_KIND, this.kind);

        this.swing = this.degrees(0D, 180D, (joint, v) -> joint.withSwing(v));
        this.swing.tooltip(PhysicsKeys.RAGDOLL_SWING_TOOLTIP);
        this.swingPlane = this.degrees(0D, 180D, (joint, v) -> joint.withSwingPlane(v));
        this.swingPlane.tooltip(PhysicsKeys.RAGDOLL_SWING_PLANE_TOOLTIP);
        this.swingRow = UI.column(UIConstants.MARGIN, 0, UI.label(PhysicsKeys.RAGDOLL_SWING), UI.row(this.swing, this.swingPlane));

        this.twistMin = this.degrees(-180D, 180D, (joint, v) -> joint.withTwist(v, joint.twistMax()));
        this.twistMax = this.degrees(-180D, 180D, (joint, v) -> joint.withTwist(joint.twistMin(), v));
        this.twistRow = UI.column(UIConstants.MARGIN, 0, UI.label(PhysicsKeys.RAGDOLL_TWIST), UI.row(this.twistMin, this.twistMax));

        this.hingeAxis = new UICirculate((b) ->
        {
            if (!this.syncing)
            {
                this.editJoint((joint) -> joint.withHingeAxis(b.getValue()));
            }
        });
        this.hingeAxis.addLabel(IKey.constant("X"));
        this.hingeAxis.addLabel(IKey.constant("Y"));
        this.hingeAxis.addLabel(IKey.constant("Z"));
        this.hingeAxis.tooltip(PhysicsKeys.RAGDOLL_HINGE_AXIS_TOOLTIP);
        this.hingeAxisRow = UI.labelRow(PhysicsKeys.RAGDOLL_HINGE_AXIS, this.hingeAxis);

        this.hingeMin = this.degrees(-180D, 180D, (joint, v) -> joint.withHinge(v, joint.hingeMax()));
        this.hingeMax = this.degrees(-180D, 180D, (joint, v) -> joint.withHinge(joint.hingeMin(), v));
        this.hingeRow = UI.column(UIConstants.MARGIN, 0, UI.label(PhysicsKeys.RAGDOLL_HINGE), UI.row(this.hingeMin, this.hingeMax));

        this.attachTo = new UIButton(PhysicsKeys.RAGDOLL_ATTACH_AUTO, (b) -> this.openAttachMenu());
        this.attachTo.tooltip(PhysicsKeys.RAGDOLL_ATTACH_TOOLTIP);
        this.attachRow = UI.labelRow(PhysicsKeys.RAGDOLL_ATTACH, this.attachTo);

        this.resetBone = new UIButton(PhysicsKeys.RAGDOLL_RESET_BONE, (b) ->
        {
            this.editJoint((joint) -> RagdollJoint.DEFAULT);
            this.updateLabels();
        });
    }

    private UITrackpad degrees(double min, double max, JointEdit edit)
    {
        UITrackpad pad = new UITrackpad((v) ->
        {
            if (!this.syncing)
            {
                this.editJoint((joint) -> edit.apply(joint, v.floatValue()));
            }
        });

        pad.limit(min, max).increment(5D).values(1D, 0.5D, 5D);

        return pad;
    }

    private RagdollJoint joint()
    {
        return this.ragdoll.get(this.bone);
    }

    private List<String> jointed()
    {
        List<String> bones = new ArrayList<>();

        for (String bone : this.targets())
        {
            if (this.isMarked(bone) && this.ragdoll.isPart(bone))
            {
                bones.add(bone);
            }
        }

        return bones;
    }

    private void editJoint(UnaryOperator<RagdollJoint> edit)
    {
        if (this.model == null || this.bone.isEmpty())
        {
            return;
        }

        FormRagdoll ragdoll = this.ragdoll;

        for (String bone : this.jointed())
        {
            ragdoll = ragdoll.with(bone, edit.apply(ragdoll.get(bone)));
        }

        this.setRagdoll(ragdoll);
    }

    @Override
    protected void setParticipation(List<String> bones, boolean ticked)
    {
        FormRagdoll ragdoll = this.ragdoll;

        for (String bone : bones)
        {
            ragdoll = ragdoll.withPart(bone, ticked);
        }

        this.setRagdoll(ragdoll);
        this.updateLabels();
    }

    @Override
    protected boolean canParticipate(String bone)
    {
        return this.form != null && this.model != null && this.isMarked(bone);
    }

    @Override
    protected boolean isParticipating(String bone)
    {
        return this.ragdoll.isPart(bone);
    }

    @Override
    protected boolean showsMarkup()
    {
        return true;
    }

    private void setRagdoll(FormRagdoll ragdoll)
    {
        this.ragdoll = ragdoll;

        if (this.form != null)
        {
            FormRagdolls.set(this.form, ragdoll);
        }
    }

    private void openAttachMenu()
    {
        if (this.model == null || this.form == null || this.bone.isEmpty())
        {
            return;
        }

        String current = this.joint().attachTo();

        boolean many = this.jointed().size() > 1;

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.REFRESH, PhysicsKeys.RAGDOLL_ATTACH_AUTO, current.isEmpty(), () ->
            {
                this.editJoint((joint) -> joint.withAttachTo(""));
                this.updateLabels();
            });

            for (String bone : this.bones.getList())
            {
                if ((bone.equals(this.bone) && !many) || !this.isMarked(bone) || !this.ragdoll.isPart(bone))
                {
                    continue;
                }

                menu.action(Icons.LIMB, IKey.constant(bone), bone.equals(current), () -> this.attachTo(bone));
            }
        });
    }

    private void attachTo(String target)
    {
        FormRagdoll ragdoll = this.ragdoll;

        for (String bone : this.jointed())
        {
            if (!bone.equals(target))
            {
                ragdoll = ragdoll.with(bone, ragdoll.get(bone).withAttachTo(target));
            }
        }

        this.setRagdoll(ragdoll);
        this.updateLabels();
    }

    private MapType toPresetData()
    {
        return RagdollIO.toData(this.ragdoll);
    }

    private void applyPresetData(MapType map)
    {
        this.setRagdoll(RagdollIO.fromData(map));
        this.updateLabels();
    }

    public void setForm(Form form)
    {
        this.ragdoll = FormRagdolls.get(form);
        this.presetGroup = "";

        super.setForm(form, true);

        if (this.model != null)
        {
            this.presetGroup = this.model.getPoseGroup();
        }

        this.updateLabels();
    }

    @Override
    protected void onBonePicked()
    {
        this.updateLabels();
    }

    private void updateLabels()
    {
        if (this.kind == null)
        {
            return;
        }

        this.syncEnabled();
        RagdollJoint joint = this.joint();

        this.syncing = true;

        try
        {
            this.kind.setValue(joint.kind().ordinal());
            this.swing.setValue(joint.swing());
            this.swingPlane.setValue(joint.swingPlane());
            this.twistMin.setValue(joint.twistMin());
            this.twistMax.setValue(joint.twistMax());
            this.hingeAxis.setValue(joint.hingeAxis());
            this.hingeMin.setValue(joint.hingeMin());
            this.hingeMax.setValue(joint.hingeMax());
        }
        finally
        {
            this.syncing = false;
        }

        this.attachTo.label = joint.attachTo().isEmpty() ? PhysicsKeys.RAGDOLL_ATTACH_AUTO : IKey.constant(joint.attachTo());

        int reach = this.jointed().size();

        this.boneTitle.label = this.bone.isEmpty()
            ? IKey.EMPTY
            : (reach > 1 ? PhysicsKeys.BONES_MULTI.format(this.bone, reach - 1) : IKey.constant(this.bone));

        this.rebuild(joint);
    }

    private void rebuild(RagdollJoint joint)
    {
        boolean editable = this.model != null && !this.bone.isEmpty() && this.isMarked(this.bone) && this.ragdoll.isPart(this.bone);

        this.removeAll();
        this.add(PhysicsFields.boneSection("physics.ragdoll.bones", this.bonesSearch, this.enabled));

        if (!editable)
        {
            this.relayout();

            return;
        }

        UISection settings = PhysicsFields.section(PhysicsKeys.SECTION_JOINT, "physics.ragdoll.joint", this.boneTitle, this.kindRow);
        this.add(settings);

        if (joint.kind() == RagdollJointKind.CONE)
        {
            settings.fields.add(this.swingRow, this.twistRow);
        }
        else if (joint.kind() == RagdollJointKind.HINGE)
        {
            settings.fields.add(this.hingeAxisRow, this.hingeRow);
        }

        if (joint.kind() != RagdollJointKind.FREE)
        {
            settings.fields.add(this.attachRow);
        }

        settings.fields.add(this.resetBone);
        this.relayout();
    }

    private interface JointEdit
    {
        RagdollJoint apply(RagdollJoint joint, float value);
    }
}
