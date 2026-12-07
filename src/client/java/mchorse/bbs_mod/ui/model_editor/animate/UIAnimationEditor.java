package mchorse.bbs_mod.ui.model_editor.animate;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.CubicModelAnimator;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.animation.ActionConfig;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.Constant;
import mchorse.bbs_mod.math.molang.MolangParser;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.math.molang.expressions.MolangValue;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragEndEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.model_editor.ModelSlotKind;
import mchorse.bbs_mod.ui.model_editor.ModelSlotTarget;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIStringList;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Blockbench-style Animation Editor right inspector pane paired with
 * {@link UIAnimationTimeline} at the bottom of the Model Editor.
 */
public class UIAnimationEditor extends UIElement implements UIAnimationTimeline.Host
{
    private static final int HEADER_H = 18;
    private static final int MAX_UNDO = 40;

    private final UIModelEditorPanel modelPanel;
    private final UIAnimationTimeline timeline;
    private final UIScrollView scroll;

    private final UIIcon addClipBtn;
    private final UIIcon dupeClipBtn;
    private final UIIcon removeClipBtn;
    private final UIStringList clipList;
    private final UITextbox nameBox;

    private final UIStringList boneList;

    private final UIPropTransform poseTransform;
    private final Transform poseValue = new Transform();
    private final UIButton resetPoseBtn;

    private final List<MapType> undoStack = new ArrayList<>();
    private final List<MapType> redoStack = new ArrayList<>();

    private ModelInstance instance;
    private Model model;
    private Animation activeAnimation;
    private String selectedBone;

    private ActionConfig.PlaybackMode playbackMode = ActionConfig.PlaybackMode.LOOP;
    private IInterp activeInterp = Interpolations.LINEAR;
    private boolean playing;
    private boolean pingPongReverse;
    private float currentTick;
    private long lastFrameNanos;

    private boolean syncing;
    private boolean dragUndoRecorded;
    private String poseUndoKey = "";
    private long poseUndoTime;

    public UIAnimationEditor(UIModelEditorPanel panel)
    {
        this.modelPanel = panel;
        this.timeline = new UIAnimationTimeline(this);

        this.addClipBtn = new UIIcon(Icons.ADD, (b) -> this.onAddClip());
        this.addClipBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_CLIP_ADD);

        this.dupeClipBtn = new UIIcon(Icons.DUPE, (b) -> this.onDuplicateClip());
        this.dupeClipBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_CLIP_DUPLICATE);

        this.removeClipBtn = new UIIcon(Icons.REMOVE, (b) -> this.onRemoveClip());
        this.removeClipBtn.tooltip(UIKeys.MODEL_EDITOR_ANIMATE_CLIP_REMOVE);

        this.clipList = new UIStringList((list) ->
        {
            if (!this.syncing && !list.isEmpty())
            {
                this.selectAnimation(list.get(0));
            }
        });
        this.clipList.background();

        this.nameBox = new UITextbox(64, this::onRenameClip);
        this.nameBox.placeholder(UIKeys.MODEL_EDITOR_ANIMATE_CLIP_NAME);

        this.boneList = new UIStringList((list) ->
        {
            if (!this.syncing && !list.isEmpty())
            {
                this.selectBone(list.get(0));
            }
        });
        this.boneList.background();

        this.poseTransform = new UIPropTransform();
        this.poseTransform.callbacks(() ->
        {
            if (this.syncing)
            {
                return;
            }

            long now = System.currentTimeMillis();
            String key = this.selectedBone + "@" + this.currentTick;

            if (!key.equals(this.poseUndoKey) || now - this.poseUndoTime > 600L)
            {
                this.pushUndoSnapshot();
            }

            this.poseUndoKey = key;
            this.poseUndoTime = now;
        }, this::commitPose, () -> this.dragUndoRecorded = false);
        this.poseTransform.hotkeyDrag(() ->
        {
            ModelSlotTarget target = this.shownTarget();

            return target == null ? null : this.modelPanel.renderer.buildGizmoDrag(target);
        });
        this.poseTransform.enableHotkeys(() -> this.isVisible() && this.shownTarget() != null);

        this.resetPoseBtn = new UIButton(UIKeys.MODEL_EDITOR_ANIMATE_RESET_POSE, (b) -> this.onResetBonePose());

        this.scroll = UI.scrollView(6, 4);
        this.scroll.scroll.cancelScrolling();

        UIElement clipsHeader = this.headerRow(
            UIKeys.MODEL_EDITOR_ANIMATE_HEADER_CLIPS,
            UI.strip(UIConstants.ICON_SIZE, this.addClipBtn, this.dupeClipBtn, this.removeClipBtn)
        );
        UIElement bonesHeader = this.headerRow(UIKeys.MODEL_EDITOR_ANIMATE_HEADER_BONES, null);
        UIElement poseHeader = this.headerRow(UIKeys.MODEL_EDITOR_ANIMATE_HEADER_POSE, null);

        this.clipList.h(84);
        this.boneList.h(96);

        this.scroll.add(
            clipsHeader,
            this.clipList,
            this.nameBox,
            bonesHeader,
            this.boneList,
            poseHeader,
            this.poseTransform,
            this.resetPoseBtn
        );

        this.scroll.full(this);
        this.add(this.scroll);

        this.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.dragUndoRecorded = false);
        this.registerKeybinds();
    }

    private void registerKeybinds()
    {
        IKey category = UIKeys.MODEL_EDITOR_TITLE;
        Supplier<Boolean> open = () -> this.activeAnimation != null;

        this.keys().register(Keys.MODEL_EDITOR_ANIMATE_PLAY, this::togglePlay).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_ANIMATE_KEY_ADD, this::addKeyframeAll).active(open).category(category);
        this.keys().register(Keys.DELETE, this::removeKeyframeAtPlayhead).active(open).category(category);
    }

    private UIElement headerRow(IKey title, UIElement actions)
    {
        UIElement row = new UIElement();

        row.h(HEADER_H);
        row.add(new UIRenderable((context) ->
        {
            context.batcher.box(row.area.x, row.area.y, row.area.ex(), row.area.ey(), BBSSettings.chromeSurface());
            mchorse.bbs_mod.ui.utils.SlantedShapes.header(context, row.area, mchorse.bbs_mod.ui.utils.icons.Icons.GRAPH, title.get(), HEADER_H);
        }));

        if (actions != null)
        {
            actions.relative(row).x(1F, -2).y(0.5F).w(UIConstants.ICON_SIZE * 3).anchor(1F, 0.5F);
            row.add(actions);
        }

        return row;
    }

    public UIAnimationTimeline timeline()
    {
        return this.timeline;
    }

    public String selectedBone()
    {
        return this.selectedBone;
    }

    public boolean isPlaying()
    {
        return this.playing;
    }

    public Animation getPreviewAnimation()
    {
        return this.activeAnimation;
    }

    public float getPreviewTick()
    {
        return this.currentTick;
    }

    public void fill(ModelInstance instance)
    {
        this.instance = instance;
        this.model = instance != null && instance.getModel() instanceof Model cubic ? cubic : null;
        this.playing = false;
        this.pingPongReverse = false;
        this.currentTick = 0F;
        this.lastFrameNanos = 0L;
        this.undoStack.clear();
        this.redoStack.clear();

        this.rebuildClipsList();
        this.rebuildBonesList();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.syncAnimatePreview();
    }

    public void stopPlayback()
    {
        this.playing = false;
        this.lastFrameNanos = 0L;
    }

    private void rebuildClipsList()
    {
        this.syncing = true;

        try
        {
            this.clipList.clear();

            if (this.instance != null && this.instance.animations != null)
            {
                for (Animation anim : this.instance.animations.getAll())
                {
                    this.clipList.add(anim.id);
                }

                this.clipList.sort();
            }

            if (this.activeAnimation != null && (this.instance == null || this.instance.animations.get(this.activeAnimation.id) != this.activeAnimation))
            {
                this.activeAnimation = null;
            }

            if (this.activeAnimation == null && !this.clipList.getList().isEmpty())
            {
                this.activeAnimation = this.instance.animations.get(this.clipList.getList().get(0));
            }

            if (this.activeAnimation != null)
            {
                this.clipList.setCurrentScroll(this.activeAnimation.id);
            }
        }
        finally
        {
            this.syncing = false;
        }
    }

    private void rebuildBonesList()
    {
        this.syncing = true;

        try
        {
            this.boneList.clear();

            if (this.model != null)
            {
                for (ModelGroup group : this.model.getOrderedGroups())
                {
                    this.boneList.add(group.id);
                }
            }

            if (this.selectedBone != null && (this.model == null || this.model.getGroup(this.selectedBone) == null))
            {
                this.selectedBone = null;
            }

            if (this.selectedBone == null && !this.boneList.getList().isEmpty())
            {
                this.selectedBone = this.boneList.getList().get(0);
            }

            if (this.selectedBone != null)
            {
                this.boneList.setCurrentScroll(this.selectedBone);
            }
        }
        finally
        {
            this.syncing = false;
        }
    }

    public boolean selectBone(String bone)
    {
        if (this.model == null || bone == null || this.model.getGroup(bone) == null)
        {
            return false;
        }

        this.selectedBone = bone;
        this.syncing = true;
        this.boneList.setCurrentScroll(bone);
        this.syncing = false;

        this.syncInspector();
        this.timeline.syncControls();

        return true;
    }

    private void selectAnimation(String id)
    {
        if (this.instance == null || this.instance.animations == null)
        {
            return;
        }

        this.activeAnimation = this.instance.animations.get(id);
        this.playing = false;
        this.pingPongReverse = false;
        this.currentTick = 0F;
        this.lastFrameNanos = 0L;

        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.syncAnimatePreview();
    }

    private void pushUndoSnapshot()
    {
        if (this.instance == null || this.instance.animations == null)
        {
            return;
        }

        MapType snapshot = this.instance.animations.toData();

        this.undoStack.add(snapshot);

        if (this.undoStack.size() > MAX_UNDO)
        {
            this.undoStack.remove(0);
        }

        this.redoStack.clear();
    }

    public boolean undo()
    {
        if (this.undoStack.isEmpty() || this.instance == null || this.instance.animations == null)
        {
            return false;
        }

        this.redoStack.add(this.instance.animations.toData());
        MapType prev = this.undoStack.remove(this.undoStack.size() - 1);

        this.restoreAnimationsSnapshot(prev);

        return true;
    }

    public boolean redo()
    {
        if (this.redoStack.isEmpty() || this.instance == null || this.instance.animations == null)
        {
            return false;
        }

        this.undoStack.add(this.instance.animations.toData());
        MapType next = this.redoStack.remove(this.redoStack.size() - 1);

        this.restoreAnimationsSnapshot(next);

        return true;
    }

    private void restoreAnimationsSnapshot(MapType data)
    {
        String activeId = this.activeAnimation != null ? this.activeAnimation.id : null;

        this.instance.animations.animations.clear();
        this.instance.animations.fromData(data);
        this.activeAnimation = activeId != null ? this.instance.animations.get(activeId) : null;

        this.rebuildClipsList();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private String uniqueClipName(String base)
    {
        if (this.instance == null || this.instance.animations == null)
        {
            return base;
        }

        String candidate = base;
        int idx = 1;

        while (this.instance.animations.get(candidate) != null)
        {
            idx += 1;
            candidate = base + "_" + idx;
        }

        return candidate;
    }

    private void onAddClip()
    {
        if (this.instance == null || this.instance.animations == null)
        {
            return;
        }

        this.pushUndoSnapshot();

        String name = this.uniqueClipName("animation");
        Animation anim = new Animation(name, this.instance.animations.parser);

        anim.setLength(1D);
        this.instance.animations.add(anim);
        this.activeAnimation = anim;
        this.currentTick = 0F;
        this.playing = false;

        this.rebuildClipsList();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private void onDuplicateClip()
    {
        if (this.instance == null || this.instance.animations == null || this.activeAnimation == null)
        {
            return;
        }

        this.pushUndoSnapshot();

        String copyName = this.uniqueClipName(this.activeAnimation.id + "_copy");
        MapType data = this.activeAnimation.toData();
        Animation copy = new Animation(copyName, this.instance.animations.parser);

        copy.fromData(data);
        this.instance.animations.add(copy);
        this.activeAnimation = copy;
        this.playing = false;

        this.rebuildClipsList();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private void onRemoveClip()
    {
        if (this.instance == null || this.instance.animations == null || this.activeAnimation == null)
        {
            return;
        }

        this.pushUndoSnapshot();
        this.instance.animations.animations.remove(this.activeAnimation.id);
        this.activeAnimation = null;
        this.playing = false;
        this.currentTick = 0F;

        this.rebuildClipsList();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private void onRenameClip(String rawName)
    {
        if (this.syncing || this.instance == null || this.instance.animations == null || this.activeAnimation == null)
        {
            return;
        }

        String next = rawName == null ? "" : rawName.trim();

        if (next.isEmpty() || next.equals(this.activeAnimation.id))
        {
            return;
        }

        if (this.instance.animations.get(next) != null)
        {
            next = this.uniqueClipName(next);
        }

        this.pushUndoSnapshot();

        Animation renamed = new Animation(next, this.instance.animations.parser);

        renamed.setLength(this.activeAnimation.getLength());
        renamed.parts.putAll(this.activeAnimation.parts);

        this.instance.animations.animations.remove(this.activeAnimation.id);
        this.instance.animations.add(renamed);
        this.activeAnimation = renamed;

        this.rebuildClipsList();
        this.syncInspector();
        this.modelPanel.markModelEdited();
    }

    private AnimationPart ensurePart()
    {
        if (this.activeAnimation == null || this.selectedBone == null)
        {
            return null;
        }

        AnimationPart part = this.activeAnimation.parts.get(this.selectedBone);

        if (part == null)
        {
            part = new AnimationPart(this.activeAnimation.parser);
            this.activeAnimation.parts.put(this.selectedBone, part);
        }

        return part;
    }

    private void syncInspector()
    {
        this.syncing = true;

        try
        {
            boolean hasClip = this.activeAnimation != null;
            boolean hasBone = hasClip && this.selectedBone != null;

            this.addClipBtn.setEnabled(this.instance != null);
            this.dupeClipBtn.setEnabled(hasClip);
            this.removeClipBtn.setEnabled(hasClip);
            this.nameBox.setEnabled(hasClip);
            this.nameBox.setText(hasClip ? this.activeAnimation.id : "");
            this.resetPoseBtn.setEnabled(hasBone);

            UIUtils.setEnabledDeep(this.poseTransform, hasBone);

            Vector3d pos = new Vector3d(0D, 0D, 0D);
            Vector3d rot = new Vector3d(0D, 0D, 0D);
            Vector3d scale = new Vector3d(1D, 1D, 1D);

            if (hasBone)
            {
                AnimationPart part = this.activeAnimation.parts.get(this.selectedBone);

                if (part != null)
                {
                    CubicModelAnimator.interpolateList(pos, part.x, part.y, part.z, this.currentTick, 0D);
                    CubicModelAnimator.interpolateList(rot, part.rx, part.ry, part.rz, this.currentTick, 0D);
                    CubicModelAnimator.interpolateList(scale, part.sx, part.sy, part.sz, this.currentTick, 1D);
                }
            }

            this.poseValue.identity();
            this.poseValue.translate.set((float) pos.x, (float) pos.y, (float) pos.z);
            this.poseValue.rotate.set(MathUtils.toRad((float) -rot.x), MathUtils.toRad((float) -rot.y), MathUtils.toRad((float) rot.z));
            this.poseValue.scale.set((float) scale.x, (float) scale.y, (float) scale.z);
            this.poseTransform.setTransform(this.poseValue);
        }
        finally
        {
            this.syncing = false;
        }
    }

    private void commitPose()
    {
        if (this.syncing || this.activeAnimation == null || this.selectedBone == null)
        {
            return;
        }

        Transform t = this.poseTransform.getTransform();

        this.onPoseChanged(UIAnimationTimeline.ChannelKind.POSITION, 0, t.translate.x);
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.POSITION, 1, t.translate.y);
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.POSITION, 2, t.translate.z);
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.ROTATION, 0, MathUtils.toDeg(t.rotate.x));
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.ROTATION, 1, MathUtils.toDeg(t.rotate.y));
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.ROTATION, 2, MathUtils.toDeg(t.rotate.z));
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.SCALE, 0, t.scale.x);
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.SCALE, 1, t.scale.y);
        this.onPoseChanged(UIAnimationTimeline.ChannelKind.SCALE, 2, t.scale.z);
    }

    public ModelSlotTarget shownTarget()
    {
        if (this.activeAnimation == null || this.selectedBone == null)
        {
            return null;
        }

        return new ModelSlotTarget(this.selectedBone, ModelSlotKind.POSE, this.poseTransform);
    }

    private void onPoseChanged(UIAnimationTimeline.ChannelKind kind, int axis, double value)
    {
        if (this.syncing)
        {
            return;
        }

        AnimationPart part = this.ensurePart();

        if (part == null)
        {
            return;
        }

        float tick = this.currentTick;
        double stored = value;

        if (kind == UIAnimationTimeline.ChannelKind.ROTATION && (axis == 0 || axis == 1))
        {
            stored = -value;
        }

        this.ensureTripletKeys(part, kind, tick);
        KeyframeChannel<MolangExpression> target = this.channelFor(part, kind, axis);

        this.setChannelKey(target, tick, stored, this.activeInterp);
        this.dragUndoRecorded = false;
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private void onResetBonePose()
    {
        if (this.activeAnimation == null || this.selectedBone == null)
        {
            return;
        }

        this.pushUndoSnapshot();

        AnimationPart part = this.ensurePart();

        if (part == null)
        {
            return;
        }

        float tick = this.currentTick;

        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.POSITION, tick, 0D, 0D, 0D);
        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.ROTATION, tick, 0D, 0D, 0D);
        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.SCALE, tick, 1D, 1D, 1D);

        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    private KeyframeChannel<MolangExpression> channelFor(AnimationPart part, UIAnimationTimeline.ChannelKind kind, int axis)
    {
        if (kind == UIAnimationTimeline.ChannelKind.POSITION)
        {
            return axis == 0 ? part.x : (axis == 1 ? part.y : part.z);
        }

        if (kind == UIAnimationTimeline.ChannelKind.ROTATION)
        {
            return axis == 0 ? part.rx : (axis == 1 ? part.ry : part.rz);
        }

        return axis == 0 ? part.sx : (axis == 1 ? part.sy : part.sz);
    }

    private void ensureTripletKeys(AnimationPart part, UIAnimationTimeline.ChannelKind kind, float tick)
    {
        KeyframeChannel<MolangExpression> c0 = this.channelFor(part, kind, 0);
        KeyframeChannel<MolangExpression> c1 = this.channelFor(part, kind, 1);
        KeyframeChannel<MolangExpression> c2 = this.channelFor(part, kind, 2);
        double defVal = kind == UIAnimationTimeline.ChannelKind.SCALE ? 1D : 0D;

        Vector3d current = new Vector3d();

        CubicModelAnimator.interpolateList(current, c0, c1, c2, tick, defVal);

        if (this.findKeyIndex(c0, tick) < 0)
        {
            this.setChannelKey(c0, tick, current.x, this.activeInterp);
        }

        if (this.findKeyIndex(c1, tick) < 0)
        {
            this.setChannelKey(c1, tick, current.y, this.activeInterp);
        }

        if (this.findKeyIndex(c2, tick) < 0)
        {
            this.setChannelKey(c2, tick, current.z, this.activeInterp);
        }
    }

    private void setTripletValues(AnimationPart part, UIAnimationTimeline.ChannelKind kind, float tick, double v0, double v1, double v2)
    {
        this.setChannelKey(this.channelFor(part, kind, 0), tick, v0, this.activeInterp);
        this.setChannelKey(this.channelFor(part, kind, 1), tick, v1, this.activeInterp);
        this.setChannelKey(this.channelFor(part, kind, 2), tick, v2, this.activeInterp);
    }

    private int findKeyIndex(KeyframeChannel<MolangExpression> channel, float tick)
    {
        List<Keyframe<MolangExpression>> list = channel.getKeyframes();

        for (int i = 0; i < list.size(); i++)
        {
            if (Math.abs(list.get(i).getTick() - tick) < 1E-4F)
            {
                return i;
            }
        }

        return -1;
    }

    private void setChannelKey(KeyframeChannel<MolangExpression> channel, float tick, double value, IInterp interp)
    {
        MolangParser parser = this.activeAnimation.parser;
        MolangValue expr = new MolangValue(parser, new Constant(value));
        int idx = this.findKeyIndex(channel, tick);

        if (idx >= 0)
        {
            Keyframe<MolangExpression> kf = channel.get(idx);

            kf.setValue(expr);

            if (interp != null)
            {
                kf.getInterpolation().setInterp(interp);
            }
        }
        else
        {
            int inserted = channel.insert(tick, expr);

            if (interp != null)
            {
                channel.get(inserted).getInterpolation().setInterp(interp);
            }

            channel.sort();
        }
    }

    @Override
    public Animation getAnimation()
    {
        return this.activeAnimation;
    }

    @Override
    public AnimationPart getPart()
    {
        return this.activeAnimation != null && this.selectedBone != null
            ? this.activeAnimation.parts.get(this.selectedBone)
            : null;
    }

    @Override
    public String getBoneName()
    {
        return this.selectedBone;
    }

    @Override
    public void togglePlay()
    {
        if (this.activeAnimation == null)
        {
            return;
        }

        if (!this.playing)
        {
            float maxTicks = Math.max(1F, (float) this.activeAnimation.getLengthInTicks());

            if ((this.playbackMode == ActionConfig.PlaybackMode.ONE_SHOT || this.playbackMode == ActionConfig.PlaybackMode.HOLD) && this.currentTick >= maxTicks - 0.01F)
            {
                this.currentTick = 0F;
            }

            this.playing = true;
            this.lastFrameNanos = System.nanoTime();
        }
        else
        {
            this.playing = false;
            this.lastFrameNanos = 0L;
        }

        this.timeline.syncControls();
    }

    @Override
    public void rewind()
    {
        this.playing = false;
        this.pingPongReverse = false;
        this.currentTick = 0F;
        this.lastFrameNanos = 0L;

        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.syncAnimatePreview();
    }

    @Override
    public float getCurrentTick()
    {
        return this.currentTick;
    }

    @Override
    public void setCurrentTick(float tick)
    {
        if (this.activeAnimation == null)
        {
            return;
        }

        float maxTicks = Math.max(1F, (float) this.activeAnimation.getLengthInTicks());

        this.currentTick = Math.max(0F, Math.min(maxTicks, tick));
        this.detectActiveInterpAtPlayhead();
        this.syncInspector();
        this.timeline.syncControls();
        this.modelPanel.syncAnimatePreview();
    }

    private void detectActiveInterpAtPlayhead()
    {
        AnimationPart part = this.getPart();

        if (part == null)
        {
            return;
        }

        for (KeyframeChannel<MolangExpression> ch : part.channels)
        {
            int idx = this.findKeyIndex(ch, this.currentTick);

            if (idx >= 0)
            {
                this.activeInterp = ch.get(idx).getInterpolation().getInterp();

                return;
            }
        }
    }

    @Override
    public ActionConfig.PlaybackMode getPlaybackMode()
    {
        return this.playbackMode;
    }

    @Override
    public void setPlaybackMode(ActionConfig.PlaybackMode mode)
    {
        this.playbackMode = mode == null ? ActionConfig.PlaybackMode.LOOP : mode;
        this.pingPongReverse = false;
        this.timeline.syncControls();
    }

    @Override
    public void setDurationSeconds(double seconds)
    {
        if (this.activeAnimation == null)
        {
            return;
        }

        double clamped = Math.max(0.1D, Math.min(60D, seconds));

        if (Math.abs(clamped - this.activeAnimation.getLength()) < 1E-5D)
        {
            return;
        }

        this.pushUndoSnapshot();
        this.activeAnimation.setLength(clamped);

        float maxTicks = Math.max(1F, (float) this.activeAnimation.getLengthInTicks());

        if (this.currentTick > maxTicks)
        {
            this.currentTick = maxTicks;
        }

        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    @Override
    public IInterp getActiveInterp()
    {
        return this.activeInterp;
    }

    @Override
    public void setActiveInterp(IInterp interp)
    {
        this.activeInterp = interp == null ? Interpolations.LINEAR : interp;

        AnimationPart part = this.getPart();

        if (part != null)
        {
            boolean anyUpdated = false;

            for (KeyframeChannel<MolangExpression> ch : part.channels)
            {
                int idx = this.findKeyIndex(ch, this.currentTick);

                if (idx >= 0)
                {
                    if (!anyUpdated)
                    {
                        this.pushUndoSnapshot();
                        anyUpdated = true;
                    }

                    ch.get(idx).getInterpolation().setInterp(this.activeInterp);
                }
            }

            if (anyUpdated)
            {
                this.modelPanel.markModelEdited();
                this.modelPanel.syncAnimatePreview();
            }
        }

        this.timeline.syncControls();
    }

    @Override
    public void addKeyframeAll()
    {
        if (this.activeAnimation == null || this.selectedBone == null)
        {
            return;
        }

        this.pushUndoSnapshot();

        AnimationPart part = this.ensurePart();

        if (part == null)
        {
            return;
        }

        float tick = this.currentTick;

        Transform t = this.poseTransform.getTransform();

        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.POSITION, tick, t.translate.x, t.translate.y, t.translate.z);
        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.ROTATION, tick, -MathUtils.toDeg(t.rotate.x), -MathUtils.toDeg(t.rotate.y), MathUtils.toDeg(t.rotate.z));
        this.setTripletValues(part, UIAnimationTimeline.ChannelKind.SCALE, tick, t.scale.x, t.scale.y, t.scale.z);

        this.timeline.syncControls();
        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    @Override
    public void removeKeyframeAtPlayhead()
    {
        AnimationPart part = this.getPart();

        if (part == null)
        {
            return;
        }

        boolean removed = false;

        for (KeyframeChannel<MolangExpression> ch : part.channels)
        {
            int idx = this.findKeyIndex(ch, this.currentTick);

            if (idx >= 0)
            {
                if (!removed)
                {
                    this.pushUndoSnapshot();
                    removed = true;
                }

                ch.remove(idx);
            }
        }

        if (removed)
        {
            this.syncInspector();
            this.timeline.syncControls();
            this.modelPanel.markModelEdited();
            this.modelPanel.syncAnimatePreview();
        }
    }

    @Override
    public void beginTimelineKeyDrag()
    {
        this.pushUndoSnapshot();
    }

    @Override
    public void moveChannelKeyframes(UIAnimationTimeline.ChannelKind kind, float fromTick, float toTick)
    {
        AnimationPart part = this.getPart();

        if (part == null)
        {
            return;
        }

        for (int axis = 0; axis < 3; axis++)
        {
            KeyframeChannel<MolangExpression> ch = this.channelFor(part, kind, axis);
            int idx = this.findKeyIndex(ch, fromTick);

            if (idx >= 0)
            {
                int existingTarget = this.findKeyIndex(ch, toTick);

                if (existingTarget >= 0 && existingTarget != idx)
                {
                    ch.remove(existingTarget);
                    idx = this.findKeyIndex(ch, fromTick);
                }

                if (idx >= 0)
                {
                    ch.get(idx).setTick(toTick);
                    ch.sort();
                }
            }
        }

        this.modelPanel.markModelEdited();
        this.modelPanel.syncAnimatePreview();
    }

    @Override
    public void endTimelineKeyDrag()
    {
        this.syncInspector();
        this.timeline.syncControls();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.playing && this.activeAnimation != null)
        {
            long now = System.nanoTime();
            double dt = this.lastFrameNanos == 0L ? 0D : Math.min(0.1D, (now - this.lastFrameNanos) / 1_000_000_000D);

            this.lastFrameNanos = now;

            float maxTicks = Math.max(1F, (float) this.activeAnimation.getLengthInTicks());
            float delta = (float) (dt * 20D * (this.pingPongReverse ? -1D : 1D));

            this.currentTick += delta;

            if (this.playbackMode == ActionConfig.PlaybackMode.PING_PONG)
            {
                if (this.currentTick >= maxTicks)
                {
                    this.currentTick = Math.max(0F, maxTicks - (this.currentTick - maxTicks));
                    this.pingPongReverse = true;
                }
                else if (this.currentTick <= 0F)
                {
                    this.currentTick = Math.min(maxTicks, -this.currentTick);
                    this.pingPongReverse = false;
                }
            }
            else if (this.playbackMode == ActionConfig.PlaybackMode.HOLD)
            {
                if (this.currentTick >= maxTicks)
                {
                    this.currentTick = maxTicks;
                    this.playing = false;
                    this.lastFrameNanos = 0L;
                    this.timeline.syncControls();
                }
            }
            else if (this.playbackMode == ActionConfig.PlaybackMode.ONE_SHOT)
            {
                if (this.currentTick >= maxTicks)
                {
                    this.currentTick = 0F;
                    this.playing = false;
                    this.lastFrameNanos = 0L;
                    this.timeline.syncControls();
                }
            }
            else
            {
                if (this.currentTick >= maxTicks)
                {
                    this.currentTick %= maxTicks;
                }
            }

            this.syncInspector();
            this.modelPanel.syncAnimatePreview();
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
        super.render(context);
    }
}
