package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.utils.BoneSelection;
import mchorse.bbs_mod.ui.utils.IBoneSelectionHost;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.bones.UIBoneTreeList;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.physics.collision.CollisionMode;
import mchorse.bbs_mod.physics.collision.FormCollision;
import mchorse.bbs_mod.physics.collision.FormCollisions;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public abstract class UIBoneSection extends UIElement
{
    public final UIBoneTreeList bones;
    public final UISearchList<String> bonesSearch;
    public final UIToggle enabled;

    private final Runnable relayout;

    protected Form form;
    protected ModelInstance model;

    protected String bone = "";

    private final BoneSelection detachedSelection = new BoneSelection();

    protected FormCollision collision = FormCollision.EMPTY;

    protected boolean syncing;

    protected UIBoneSection(Runnable relayout)
    {
        this.relayout = relayout;

        this.column(UIConstants.MARGIN).vertical().stretch();
        this.expand();

        this.bones = new UIPhysicsBoneList((l) ->
        {
            if (this.model != null)
            {
                this.bone = l.isEmpty() ? "" : l.get(0);

                this.boneSelection().set(this.bone);
            }

            this.onBonePicked();
        })
        {
            @Override
            public void renderListElement(UIContext context, String element, int i, int x, int y, boolean hover, boolean selected)
            {
                super.renderListElement(context, element, i, x, y, hover, selected);

                UIBoneSection.this.renderMargin(context, element, y);
            }

        };
        this.bones.background();

        this.bonesSearch = new UISearchList<>(this.bones);
        this.bonesSearch.label(UIKeys.GENERAL_SEARCH);
        this.bonesSearch.h(20 + UIConstants.LIST_ITEM_HEIGHT * 8).expand();

        this.enabled = new UIToggle(PhysicsKeys.BONES_ENABLED, (toggle) ->
        {
            if (this.syncing || this.form == null || this.model == null)
            {
                return;
            }

            List<String> targets = this.editableTargets();

            if (!targets.isEmpty())
            {
                this.setParticipation(targets, toggle.getValue());
            }

            this.syncEnabled();
        });
        this.enabled.tooltip(PhysicsKeys.BONES_ENABLED_TOOLTIP);
    }

    protected abstract void setParticipation(List<String> bones, boolean ticked);

    protected abstract boolean isParticipating(String bone);

    protected boolean canParticipate(String bone)
    {
        return true;
    }

    protected abstract void onBonePicked();

    protected boolean showsMarkup()
    {
        return false;
    }

    protected void setForm(Form form, boolean pick)
    {
        this.form = form;
        this.model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;
        this.collision = FormCollisions.get(form);

        if (this.model == null || this.model.model == null)
        {
            this.model = null;
            this.bone = "";

            return;
        }

        this.bones.fillBones(this.model.model, null);
        this.bones.filter(this.bonesSearch.search.getText());

        this.bone = "";

        if (pick && !this.pickBoneInList(this.boneSelection().get()) && !this.bones.getList().isEmpty())
        {
            this.bone = this.bones.getList().get(0);
            this.bones.setCurrentScroll(this.bone);
        }
    }

    protected List<String> targets()
    {
        List<String> targets = new ArrayList<>(this.bones.getCurrent());

        if (targets.isEmpty() && !this.bone.isEmpty())
        {
            targets.add(this.bone);
        }

        return targets;
    }

    private List<String> editableTargets()
    {
        List<String> targets = this.targets();

        targets.removeIf((bone) -> !this.canParticipate(bone));

        return targets;
    }

    protected void syncEnabled()
    {
        if (this.enabled == null)
        {
            return;
        }

        List<String> targets = this.editableTargets();
        boolean any = targets.stream().anyMatch(this::isParticipating);
        boolean all = !targets.isEmpty() && targets.stream().allMatch(this::isParticipating);
        boolean previous = this.syncing;

        this.syncing = true;

        try
        {
            this.enabled.setValue(all);
            this.enabled.setEnabled(this.form != null && this.model != null && !targets.isEmpty());
            this.enabled.label = any && !all ? PhysicsKeys.BONES_ENABLED_MIXED : PhysicsKeys.BONES_ENABLED;
        }
        finally
        {
            this.syncing = previous;
        }
    }

    public boolean pickBoneInList(String bone)
    {
        if (this.model == null || bone == null || bone.isEmpty() || !this.bones.getList().contains(bone))
        {
            return false;
        }

        this.bone = bone;

        this.boneSelection().set(bone);
        this.bones.setCurrentScroll(bone);
        this.onBonePicked();

        return true;
    }

    protected BoneSelection boneSelection()
    {
        IBoneSelectionHost host = this.getAncestor(IBoneSelectionHost.class);

        return host == null ? this.detachedSelection : host.getBoneSelection();
    }

    protected boolean isMarked(String bone)
    {
        return this.collision.get(bone).mode() != CollisionMode.NONE;
    }

    protected void relayout()
    {
        this.relayout.run();
    }

    protected UITrackpad knob(double min, double max, IKey tooltip, Consumer<Float> edit)
    {
        UITrackpad pad = new UITrackpad((v) ->
        {
            if (!this.syncing)
            {
                edit.accept(v.floatValue());
            }
        });

        pad.limit(min, max).increment(0.05D);
        pad.tooltip(tooltip);

        return pad;
    }

    @Override
    public void render(UIContext context)
    {
        if (this.form != null)
        {
            this.collision = FormCollisions.get(this.form);
        }

        this.syncEnabled();
        super.render(context);
    }

    private void renderMargin(UIContext context, String element, int y)
    {
        if (this.model == null || this.form == null || !this.showsMarkup())
        {
            return;
        }

        CollisionMode mode = this.collision.get(element).mode();

        if (mode != CollisionMode.NONE)
        {
            int mid = y + UIConstants.LIST_ITEM_HEIGHT / 2;
            int dot = this.bones.area.ex() - 8;

            context.batcher.box(dot, mid - 2, dot + 4, mid + 2, Colors.A100 | PhysicsColors.markup(mode));
        }
    }
}
