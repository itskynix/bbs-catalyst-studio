package mchorse.bbs_mod.ui.film.details;

import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.FormProperties;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.MobFormRenderer;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.utils.BoneSelection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.pose.UIPoseEditor;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class UIDetailsPosePage
{
    private static final float SAME_TICK = 0.001F;
    private static final String CLIPBOARD_KEY = "_CopyPose";

    private final UIFilmPanel filmPanel;

    public final UIScrollView view;

    private final Editor editor;
    private final UIFormBoneView boneView;

    private final Pose pose = new Pose();
    private final Pose snapshot = new Pose();

    private Replay replay;
    private Form form;
    private TrackId track;

    public UIDetailsPosePage(UIFilmPanel filmPanel)
    {
        this.filmPanel = filmPanel;
        this.editor = new Editor();
        this.boneView = new UIFormBoneView(() -> this.selection().get(), this::selectBone);
        this.view = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.editor);
    }

    public boolean fill(Replay replay, Form form, String path)
    {
        this.replay = null;
        this.form = null;

        if (!(form instanceof IPosedForm))
        {
            return false;
        }

        IBoneHierarchy hierarchy = null;
        Collection<String> disabled = null;
        String group = "";
        ModelInstance model = null;

        if (form instanceof ModelForm modelForm)
        {
            model = ((ModelFormRenderer) FormUtilsClient.getRenderer(modelForm)).getModel();

            if (model == null)
            {
                return false;
            }

            hierarchy = model.model;
            disabled = model.getDisabledBones();
            group = model.getPoseGroup();
        }
        else if (form instanceof MobForm mobForm)
        {
            MobRig rig = MobFormRenderer.getRig(mobForm);

            hierarchy = rig;
            group = mobForm.mobID.get();
        }

        List<String> bones = hierarchy == null
            ? List.copyOf(FormUtilsClient.getRenderer(form).getBones())
            : List.copyOf(hierarchy.getGroupKeysInHierarchyOrder());

        if (bones.isEmpty())
        {
            return false;
        }

        this.replay = replay;
        this.form = form;
        this.track = TrackId.property(path, FormProperties.POSE_PROPERTY);

        this.pose.copy(this.read());
        this.editor.setPose(this.pose, group);

        if (hierarchy == null)
        {
            this.editor.fillGroups(bones, false);
        }
        else
        {
            this.editor.fillGroups(hierarchy, model == null ? null : model.getFlippedParts(), false, disabled);
        }

        this.snapshot.copy(this.pose);
        List<String> visible = new ArrayList<>(bones);

        if (disabled != null)
        {
            visible.removeAll(disabled);
        }

        this.boneView.fill(form, visible, this.pose);
        this.editor.arrange();

        return true;
    }

    public void refreshForm(Form form)
    {
        if (this.replay != null && form instanceof IPosedForm)
        {
            this.form = form;
            this.boneView.setForm(form);
        }
    }

    public void sync()
    {
        if (this.replay == null)
        {
            return;
        }

        String bone = this.selection().get();

        if (!this.editor.groups.list.getCurrent().contains(bone) && this.editor.hasBone(bone))
        {
            this.editor.selectBone(bone);
        }

        if (!this.pose.equals(this.snapshot))
        {
            this.write();
            this.snapshot.copy(this.pose);

            return;
        }

        Pose current = this.read();

        if (!current.equals(this.snapshot))
        {
            this.pose.copy(current);
            this.editor.refresh();
            this.snapshot.copy(this.pose);
        }
    }

    public void addSection(UIElement section)
    {
        if (section != null)
        {
            this.editor.add(section);
        }
    }

    public void selectBone(String bone, boolean additive)
    {
        if (this.replay != null && this.editor.hasBone(bone))
        {
            this.editor.selectBone(bone, additive);
        }
        else
        {
            this.selection().set(bone);
        }
    }

    private BoneSelection selection()
    {
        return this.filmPanel.replayEditor.getBoneSelection();
    }

    private float getTick()
    {
        return this.replay.getTime(this.filmPanel.getReplayCursor(0F));
    }

    private Pose read()
    {
        KeyframeChannel<?> channel = this.replay.properties.get(this.track);

        if (channel != null && !channel.isEmpty() && channel.interpolate(this.getTick()) instanceof Pose value)
        {
            return value.copy();
        }

        return ((IPosedForm) this.form).getPose().getOriginalValue().copy();
    }

    @SuppressWarnings("unchecked")
    private KeyframeChannel<Pose> channel()
    {
        return this.replay.properties.getOrCreate(this.replay.form.get(), this.track);
    }

    private void write()
    {
        KeyframeChannel<Pose> channel = this.channel();

        if (channel == null)
        {
            return;
        }

        float tick = this.getTick();

        for (Keyframe<Pose> keyframe : channel.getKeyframes())
        {
            if (Math.abs(keyframe.getTick() - tick) < SAME_TICK)
            {
                keyframe.setValue(this.pose.copy(), true);

                return;
            }
        }

        channel.insert(tick, this.pose.copy());
    }

    private class Editor extends UIPoseEditor
    {
        private final UIKeyNavigator navigator;
        private final UIElement buttons;

        private Editor()
        {
            super();

            this.navigator = new UIKeyNavigator(UIDetailsPosePage.this.filmPanel, () ->
            {
                KeyframeChannel<Pose> channel = UIDetailsPosePage.this.replay == null ? null : UIDetailsPosePage.this.channel();

                return channel == null ? List.of() : List.<KeyframeChannel<?>>of(channel);
            })
            {
                @Override
                @SuppressWarnings("unchecked")
                protected void insert(KeyframeChannel<?> channel, float tick)
                {
                    ((KeyframeChannel<Pose>) channel).insert(tick, UIDetailsPosePage.this.pose.copy());
                }
            };

            this.groups.list.h(UIStringList.DEFAULT_HEIGHT * 8);

            UIButton reset = new UIButton(L10n.lang("bbs.ui.film.character.reset"), (b) -> this.resetBones());
            UIButton flip = new UIButton(L10n.lang("bbs.ui.film.character.flip"), (b) -> this.flipPose());
            UIButton copy = new UIButton(L10n.lang("bbs.ui.film.character.copy"), (b) -> this.copyPose());
            UIButton paste = new UIButton(L10n.lang("bbs.ui.film.character.paste"), (b) -> this.pasteClipboard());

            this.buttons = UI.column(UI.row(reset, flip), UI.row(copy, paste));
        }

        private void arrange()
        {
            this.removeAll();

            UISection map = new UISection(L10n.lang("bbs.ui.film.character.body_map"));

            map.fields.add(UIDetailsPosePage.this.boneView);
            this.add(map);

            UISection bones = new UISection(L10n.lang("bbs.ui.film.character.bones"));
            UISection transform = new UISection(L10n.lang("bbs.ui.film.character.bone_transform"));
            UIElement keys = new UIElement();
            UIElement name = UI.label(L10n.lang("bbs.ui.film.character.pose"), 20).labelAnchor(0F, 0.5F);

            name.relative(keys).w(1F, -UIKeyNavigator.WIDTH).h(20);
            this.navigator.relative(keys).x(1F, -UIKeyNavigator.WIDTH);
            keys.h(20);
            keys.add(name, this.navigator);

            bones.fields.add(this.groups);
            transform.fields.add(keys, this.boneVisible, UI.labelRow(UIKeys.POSE_CONTEXT_FIX, this.fix), this.transform, this.buttons);

            this.add(bones, transform, this.material);
        }

        private void refresh()
        {
            this.pickBones(this.groups.list.getCurrent());
        }

        private void resetBones()
        {
            for (String bone : this.groups.list.getCurrent())
            {
                this.getPose().transforms.remove(bone);
            }

            this.refresh();
        }

        private void copyPose()
        {
            Window.setClipboard((MapType) this.getPose().toData(), CLIPBOARD_KEY);
        }

        private void pasteClipboard()
        {
            MapType data = Window.getClipboardMap(CLIPBOARD_KEY);

            if (data != null)
            {
                this.pastePose(data);
            }
        }

        @Override
        protected BoneSelection boneSelection()
        {
            return UIDetailsPosePage.this.selection();
        }
    }
}
