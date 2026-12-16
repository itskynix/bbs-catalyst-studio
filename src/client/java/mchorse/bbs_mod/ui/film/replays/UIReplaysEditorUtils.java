package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.pose.PoseBones;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.animation.Animation;
import mchorse.bbs_mod.cubic.data.animation.AnimationPart;
import mchorse.bbs_mod.cubic.ik.ModelIKRuntime;
import mchorse.bbs_mod.film.replays.FormProperties;
import mchorse.bbs_mod.film.replays.tracks.TrackDescriptor;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.film.FilmTarget;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.effects.FormEffect;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.ILatticeForm;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.math.molang.expressions.MolangExpression;
import mchorse.bbs_mod.ui.film.ICursor;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.items.FoldState;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeEditor;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframeSheet;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIAnchorKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIPoseTransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UITransformKeyframeFactory;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UISlicePoseKeyframeFactory;
import mchorse.bbs_mod.ui.film.controller.FilmSliceTool;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.graphs.IUIKeyframeGraph;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.settings.values.core.ValuePose;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIReplaysEditorUtils
{
    private static final int BONE_TRACK_HUE_COUNT = 12;

    public static void addOverlayTrackAction(ContextMenuManager menu, UIKeyframeSheet sheet, Consumer<TrackId> refresh)
    {
        if (sheet == null) return;
        TrackId track = TrackId.parse(sheet.id);
        Form owner = UIReplaysEditor.getSheetForm(sheet);
        if (track == null || track.kind() != TrackKind.PROPERTY || owner == null) return;

        String name = track.subject();
        boolean pose = name.equals("pose") || name.startsWith("pose_overlay");
        boolean transform = name.equals("transform") || name.startsWith("transform_overlay");
        if ((!pose && !transform) || (pose && !(owner instanceof IPosedForm))) return;

        ValueInt count = pose ? BBSSettings.recordingPoseOverlays : BBSSettings.recordingTransformOverlays;
        if (count.get() >= count.getMax()) return;
        menu.action(Icons.ADD, L10n.lang(pose ? "bbs.ui.keyframes.context.add_pose_track" : "bbs.ui.keyframes.context.add_transform_track"), () ->
        {
            if (count.get() >= count.getMax()) return;
            count.set(count.get() + 1);
            owner.syncOverlayTracks();
            refresh.accept(TrackId.property(track.formPath(), pose ? "pose" : "transform"));
        });
    }

    public static void insertPoseKeyframesAtTick(Replay replay, float tick, FoldState<String> expandedPoseIds)
    {
        if (replay == null)
        {
            return;
        }

        FoldState<String> expanded = expandedPoseIds == null ? new FoldState<>() : expandedPoseIds;
        Form form = replay.form.get();

        BaseValue.edit(replay.properties, (props) ->
        {
            for (Map.Entry<TrackId, KeyframeChannel> entry : props.tracks.entrySet())
            {
                TrackId track = entry.getKey();
                KeyframeChannel<?> channel = entry.getValue();

                if (track.is(TrackKind.BONE))
                {
                    if (expanded.isExpanded(poseTrackIdOf(track)))
                    {
                        insertPoseTransformKeyframe((KeyframeChannel<PoseTransform>) channel, tick, null);
                    }
                }
                else if (isWholePoseTrack(track, channel) && !expanded.isExpanded(track.toKey()))
                {
                    insertWholePoseKeyframe(form, (KeyframeChannel<Pose>) channel, tick);
                }
            }
        });
    }

    private static String poseTrackIdOf(TrackId track)
    {
        return TrackId.property(track.formPath(), FormProperties.POSE_PROPERTY).toKey();
    }

    private static boolean isWholePoseTrack(TrackId track, KeyframeChannel<?> channel)
    {
        return track.is(TrackKind.PROPERTY)
            && track.subject().equals(FormProperties.POSE_PROPERTY)
            && channel.getFactory() == KeyframeFactories.POSE;
    }

    private static void insertWholePoseKeyframe(Form form, KeyframeChannel<Pose> channel, float tick)
    {
        KeyframeSegment<Pose> segment = channel.find(tick);
        Pose pose;

        if (segment != null)
        {
            pose = segment.createInterpolated();
        }
        else
        {
            BaseValue property = form == null ? null : FormUtils.getProperty(form, channel.getId());
            Object value = property instanceof BaseValueBasic basic ? basic.get() : null;

            pose = value instanceof Pose formPose
                ? channel.getFactory().copy(formPose)
                : channel.getFactory().createEmpty();
        }

        channel.insertInheriting(tick, pose);
    }

    public static void buildSheets(List<TrackDescriptor> catalog, List<UIKeyframeSheet> sheets)
    {
        Map<TrackId, UIKeyframeSheet> rows = new HashMap<>();

        for (TrackDescriptor track : catalog)
        {
            UIKeyframeSheet sheet = new UIKeyframeSheet(track);

            rows.put(track.id(), sheet);
            sheets.add(sheet);
        }

        for (TrackDescriptor track : catalog)
        {
            if (track.parent() != null)
            {
                rows.get(track.id()).setParent(rows.get(track.parent()));
            }
        }

        hideUnusedEffects(sheets);
        groupSections(sheets);
    }

    private record TrackGroup(String id, IKey title, Icon icon, int color, Set<String> tracks) {}

    private static final List<TrackGroup> TRACK_GROUPS = List.of(
        new TrackGroup("mask_slice", UIKeys.FORMS_EDITORS_MASK_SLICE_SECTION, Icons.CUT, 0x8a6cff, Set.of(
            "mask_rotation_x", "mask_rotation_y", "mask_rotation_z",
            "mask_pos_x", "mask_pos_y", "mask_scale_x", "mask_scale_y",
            "slice_pose")),
        new TrackGroup("dissolve", L10n.lang("bbs.ui.film.track_groups.dissolve"), Icons.FADING, 0xff7a1a, Set.of(
            "dissolveProgress", "dissolveMode", "dissolveEdge", "dissolveBurnColor")),
        new TrackGroup("shatter", L10n.lang("bbs.ui.film.track_groups.shatter"), Icons.SHARD, 0x4cd7e0, Set.of(
            "shatterProgress", "shatterSpread")),
        new TrackGroup("damaged", L10n.lang("bbs.ui.film.track_groups.damaged"), Icons.SKULL, 0xff5a5a, Set.of(
            "damaged", "damaged_model")),
        new TrackGroup("lattice", L10n.lang("bbs.ui.film.track_groups.lattice"), Icons.OUTLINE, 0xffc21a, Set.of(
            "lattice_center", "lattice_points", "lattice_bulge")),
        new TrackGroup("illusions", L10n.lang("bbs.ui.film.track_groups.illusions"), Icons.FOUR_STAR, 0xb48cff, Set.of(
            "illusions_count", "illusions_spread", "illusions_opacity", "illusions_pattern", "illusions_plane", "illusions_face", "illusions_front", "illusions_back", "illusions_left",
            "illusions_right", "illusions_up", "illusions_down", "illusions_diagonal", "illusions_cumulative", "illusions_fade_out", "illusions_invert_fade", "illusions_offset",
            "illusions_jitter", "illusions_delay")),
        new TrackGroup("appearance", L10n.lang("bbs.ui.film.track_groups.appearance"), Icons.VISIBLE, 0x40bfff, Set.of(
            "visible", "color_overlay", "additive_color", "lighting", "shaderShadow", "render_layer", "render_last", "pickable")),
        new TrackGroup("transform", L10n.lang("bbs.ui.film.track_groups.transform"), Icons.ORBIT, 0x4cd7e0, Set.of(
            "transform", "transform_overlay", "anchor", "uiScale")),
        new TrackGroup("hitbox", L10n.lang("bbs.ui.film.track_groups.hitbox"), Icons.BLOCK, 0xff5a5a, Set.of(
            "hitbox", "hitboxWidth", "hitboxHeight", "hitboxSneakMultiplier", "hitboxEyeHeight")),
        new TrackGroup("movement", L10n.lang("bbs.ui.film.track_groups.movement"), Icons.FORWARD, 0x6bd66b, Set.of(
            "hp", "movement_speed", "step_height", "locomotion_smoothing", "locomotion_time", "orient_to_movement", "use_controller_desired_rotation", "rotation_rate")),
        new TrackGroup("behavior", L10n.lang("bbs.ui.film.track_groups.behavior"), Icons.PLAYER, 0xffa733, Set.of(
            "has_ai", "ai_idle_min", "ai_idle_max", "ai_speed", "ai_seed", "ai_avoidance")),
        new TrackGroup("openables", L10n.lang("bbs.ui.film.track_groups.openables"), Icons.GEAR, 0xb480ff, Set.of(
            "interactive_openables", "openable_angle", "hold_open_angle", "openable_threshold", "auto_open"))
    );

    private static TrackGroup groupOf(UIKeyframeSheet sheet)
    {
        TrackDescriptor track = sheet.descriptor;

        if (track == null || sheet.parent != null || !track.id().is(TrackKind.PROPERTY))
        {
            return null;
        }

        for (TrackGroup group : TRACK_GROUPS)
        {
            if (group.tracks().contains(track.id().subject()))
            {
                return group;
            }
        }

        return null;
    }

    private static FormEffect effectOf(UIKeyframeSheet sheet)
    {
        if (sheet.parent != null || sheet.property == null || sheet.descriptor == null || !sheet.descriptor.id().is(TrackKind.PROPERTY))
        {
            return null;
        }

        return sheet.property.getParent() instanceof FormEffect effect ? effect : null;
    }

    private static void hideUnusedEffects(List<UIKeyframeSheet> sheets)
    {
        sheets.removeIf((sheet) ->
        {
            TrackGroup group = groupOf(sheet);

            if (group == null || (sheet.channel != null && !sheet.channel.isEmpty()))
            {
                return false;
            }

            Form owner = sheet.descriptor.owner();

            return switch (group.id())
            {
                case "lattice" -> !(owner instanceof ILatticeForm lattice) || (!lattice.getLattice().enabled.get() && !lattice.getLattice().bulgeEnabled.get());
                case "damaged" -> !(owner instanceof ModelForm model) || model.damagedModel.get().isEmpty();
                case "illusions" -> !sheet.descriptor.id().subject().equals("illusions_count") && owner != null && owner.illusions.count.get() <= 0;
                default -> false;
            };
        });
    }

    private static void groupSections(List<UIKeyframeSheet> sheets)
    {
        Map<String, UIKeyframeSheet.Section> sections = new HashMap<>();
        Map<UIKeyframeSheet.Section, List<UIKeyframeSheet>> members = new LinkedHashMap<>();

        for (UIKeyframeSheet sheet : sheets)
        {
            TrackGroup group = groupOf(sheet);
            FormEffect effect = effectOf(sheet);

            if (group == null && effect == null)
            {
                continue;
            }

            String id = group != null ? group.id() + "/" + sheet.descriptor.id().formPath() : "fx/" + effect.getId();
            UIKeyframeSheet.Section section = sections.computeIfAbsent(id, (key) -> group != null
                ? new UIKeyframeSheet.Section(key, group.title(), group.icon(), group.color())
                : new UIKeyframeSheet.Section(key, L10n.lang("bbs.ui.forms.editors.fx_stack.type." + effect.getType()), Icons.POST_PROCESS_STACK, 0xb48cff));

            sheet.section = section;
            members.computeIfAbsent(section, (s) -> new ArrayList<>()).add(sheet);
        }

        for (List<UIKeyframeSheet> group : members.values())
        {
            int at = sheets.indexOf(group.get(0));

            sheets.removeAll(group);
            sheets.addAll(Math.min(at, sheets.size()), group);
        }
    }

    public static void pruneTree(List<UIKeyframeSheet> sheets)
    {
        Set<UIKeyframeSheet> present = new HashSet<>(sheets);

        for (UIKeyframeSheet sheet : sheets)
        {
            sheet.children.removeIf(child -> !present.contains(child));

            if (sheet.parent != null && !present.contains(sheet.parent))
            {
                sheet.parent = null;
            }
        }
    }

    public static <T> void forEachSelectedKeyframe(UIKeyframes editor, Keyframe<?> keyframe, Consumer<Keyframe<T>> consumer)
    {
        if (editor == null || keyframe == null)
        {
            return;
        }

        Float tick = editor.getAutoKeyframeTick();

        for (UIKeyframeSheet sheet : editor.getGraph().getSheets())
        {
            if (sheet.channel.getFactory() != keyframe.getFactory())
            {
                continue;
            }

            if (tick == null)
            {
                for (Keyframe selected : sheet.selection.getSelected())
                {
                    consumer.accept((Keyframe<T>) selected);
                }
            }
            else if (!sheet.selection.getSelected().isEmpty())
            {
                Keyframe<T> target = sheet.ensureKeyframe(tick);

                if (target != null)
                {
                    consumer.accept(target);
                }
            }
        }
    }

    private static void insertPoseTransformKeyframe(KeyframeChannel<PoseTransform> channel, float tick, PoseTransform value)
    {
        KeyframeSegment<PoseTransform> segment = channel.find(tick);
        PoseTransform poseTransform = value == null
            ? segment != null ? segment.createInterpolated() : new PoseTransform()
            : (PoseTransform) value.copy();

        channel.insertInheriting(tick, poseTransform);
    }

    public static UIPropTransform getEditableTransform(UIKeyframeEditor editor)
    {
        if (editor == null || editor.editor == null)
        {
            return null;
        }

        if (editor.editor instanceof UITransformKeyframeFactory transformKeyframeFactory)
        {
            return transformKeyframeFactory.transform;
        }
        else if (editor.editor instanceof UIAnchorKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.transform;
        }
        else if (editor.editor instanceof UIPoseKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.poseEditor.transform;
        }
        else if (editor.editor instanceof UIPoseTransformKeyframeFactory keyframeFactory)
        {
            return keyframeFactory.transform;
        }

        return null;
    }

    public static UIPropTransform getFilmGizmoTransform(UIFilmPanel panel, float transition)
    {
        if (panel.getController().getEditTarget().is(FilmTarget.Kind.ROOT))
        {
            UIReplayPropTransform replayTransform = panel.replayEditor.replayTransform;

            replayTransform.syncFromReplay(
                panel.replayEditor.getReplay(),
                panel.getController().getCurrentEntity(),
                panel.getReplayCursor(transition)
            );

            return replayTransform;
        }

        return getEditableTransform(panel.replayEditor.keyframeEditor);
    }

    public static boolean startFilmGizmo(UIFilmPanel panel, UIContext context, int stencilIndex, float gizmoTransition)
    {
        if (panel.isFlying() || panel.getSelectedReplayRecording() != null)
        {
            return false;
        }

        UIPropTransform transform = getFilmGizmoTransform(panel, gizmoTransition);
        GizmoDrag drag = buildFilmGizmoDrag(
            panel,
            panel.getCamera(),
            panel.preview.getViewport(),
            transform,
            gizmoTransition
        );

        boolean started = Gizmo.INSTANCE.start(stencilIndex, context.mouseX, context.mouseY, transform, drag);

        if (started && transform instanceof UIReplayPropTransform)
        {
            panel.replayEditor.showReplayTracks();
        }

        return started;
    }

    public static void configureFilmHotkeyDrag(UIFilmPanel panel, UIContext context)
    {
        float transition = panel.replayEditor.getContext() == null ? 0F : panel.replayEditor.getContext().getTransition();

        UIReplayPropTransform replayTransform = panel.replayEditor.replayTransform;

        replayTransform.syncFromReplay(
            panel.replayEditor.getReplay(),
            panel.getController().getCurrentEntity(),
            panel.getReplayCursor(transition)
        );
        replayTransform.hotkeyDrag(() -> buildFilmGizmoDrag(
            panel,
            panel.getCamera(),
            panel.preview.getViewport(),
            replayTransform,
            transition
        ));

        if (panel.replayEditor.keyframeEditor != null && panel.replayEditor.keyframeEditor.editor instanceof UISlicePoseKeyframeFactory slice)
        {
            slice.transform.hotkeyDrag(() -> FilmSliceTool.hotkeyDrag(panel.replayEditor.getContext() == null ? 0F : panel.replayEditor.getContext().getTransition()));
        }

        UIPropTransform transform = getEditableTransform(panel.replayEditor.keyframeEditor);

        if (transform == null)
        {
            return;
        }

        transform.hotkeyDrag(() -> buildFilmGizmoDrag(
            panel,
            panel.getCamera(),
            panel.preview.getViewport(),
            transform,
            panel.replayEditor.getContext() == null ? 0F : panel.replayEditor.getContext().getTransition()
        ));

        UIKeyframeEditor hotkeyEditor = panel.replayEditor.keyframeEditor;
        boolean pose = hotkeyEditor != null && hotkeyEditor.editor instanceof UIPoseKeyframeFactory;

        transform.worldTransform(pose ? new FilmBoneWorldProvider(panel) : null);
        transform.rotationConstrained(pose ? () -> isFilmBoneRotationConstrained(panel) : null);
    }

    private static boolean isFilmBoneRotationConstrained(UIFilmPanel panel)
    {
        UIKeyframeEditor keyframeEditor = panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null || !(keyframeEditor.editor instanceof UIPoseKeyframeFactory))
        {
            return false;
        }

        IEntity entity = panel.getController().getCurrentEntity();
        Pair<String, TransformSpace> bone = keyframeEditor.getBone();

        if (entity == null || bone == null || bone.a == null)
        {
            return false;
        }

        UIKeyframeSheet sheet = keyframeEditor.getSheet(keyframeEditor.editor.getKeyframe());
        BaseValueBasic property = sheet == null ? null : FormUtils.getProperty(entity.getForm(), sheet.id);
        Form owner = property == null ? null : FormUtils.getForm(property);

        if (!(owner instanceof ModelForm modelForm))
        {
            return false;
        }

        ModelInstance instance = ModelFormRenderer.getModel(modelForm);

        return instance != null && ModelIKRuntime.isRotationConstrained(instance.model, modelForm, StringUtils.fileName(bone.a));
    }

    public static GizmoDrag buildFilmGizmoDrag(
        UIFilmPanel panel,
        Camera camera,
        Area viewport,
        UIPropTransform transform,
        float transition
    )
    {
        GizmoDrag drag = GizmoDrag.fromRenderedGizmo(camera, viewport);

        if (drag == null || panel == null)
        {
            return drag;
        }

        IEntity entity = panel.getController().getCurrentEntity();

        drag.setGlobalAxes(FilmMatrices.getReplayWorldAxes(entity, transition));

        if (transform == null || transform.getTransform() == null)
        {
            return drag;
        }

        if (transform instanceof UIReplayPropTransform && entity != null)
        {
            buildReplayGizmoDrag(camera, drag, entity, transition);

            return drag;
        }

        UIKeyframeEditor keyframeEditor = panel.replayEditor.keyframeEditor;

        if (keyframeEditor == null)
        {
            return drag;
        }

        Pair<String, TransformSpace> bone = keyframeEditor.getBone();
        Replay replay = panel.replayEditor.getReplay();

        if (bone == null || bone.a == null || replay == null || entity == null)
        {
            if (keyframeEditor.isFormAnchorTrack() && replay != null && entity != null)
            {
                buildAnchorGizmoDrag(panel, camera, drag, transform, replay, entity, transition);
            }

            return drag;
        }

        sampleGizmoAxes(panel, drag, transform, replay, entity, transition, () -> FilmMatrices.getGizmoBoneCompositeMatrix(
            panel.getController().getEntities(),
            entity,
            replay,
            camera.position.x,
            camera.position.y,
            camera.position.z,
            transition,
            bone.a,
            true
        ));

        drag.setFrameAxes(
            FilmMatrices.getGizmoBoneCompositeMatrix(
                panel.getController().getEntities(), entity, replay,
                camera.position.x, camera.position.y, camera.position.z, transition, bone.a, true
            ),
            FilmMatrices.getGizmoBoneCompositeMatrix(
                panel.getController().getEntities(), entity, replay,
                camera.position.x, camera.position.y, camera.position.z, transition, bone.a, false
            )
        );

        drag.setAdditiveRotationBase(filmPoseRotationBase(keyframeEditor, entity, transition, bone.a));

        return drag;
    }

    private static void buildReplayGizmoDrag(Camera camera, GizmoDrag drag, IEntity entity, float transition)
    {
        drag.setRotateAxes(drag.gizmoWorldAxes);

        Matrix4f placement = FilmMatrices.getMatrixForRenderWithRotation(
            entity, camera.position.x, camera.position.y, camera.position.z, transition
        );

        drag.setFrameAxes(placement, placement);
    }

    private static Vector3f filmPoseRotationBase(UIKeyframeEditor keyframeEditor, IEntity entity, float transition, String bonePath)
    {
        if (!(keyframeEditor.editor instanceof UIPoseKeyframeFactory))
        {
            return null;
        }

        UIKeyframeSheet sheet = keyframeEditor.getSheet(keyframeEditor.editor.getKeyframe());

        if (sheet == null)
        {
            return null;
        }

        BaseValueBasic property = FormUtils.getProperty(entity.getForm(), sheet.id);

        if (!(property instanceof ValuePose valuePose))
        {
            return null;
        }

        Vector3f evaluated = FilmMatrices.getGizmoBoneEvaluatedRotation(entity, transition, bonePath);

        return FormUtils.additivePoseRotationBase(valuePose, StringUtils.fileName(bonePath), evaluated);
    }

    private static void buildAnchorGizmoDrag(
        UIFilmPanel panel,
        Camera camera,
        GizmoDrag drag,
        UIPropTransform transform,
        Replay replay,
        IEntity entity,
        float transition
    )
    {
        sampleGizmoAxes(panel, drag, transform, replay, entity, transition, () -> FilmMatrices.getGizmoAnchorCompositeMatrix(
            panel.getController().getEntities(),
            entity,
            replay,
            camera.position.x,
            camera.position.y,
            camera.position.z,
            transition
        ));
    }

    private static void sampleGizmoAxes(UIFilmPanel panel, GizmoDrag drag, UIPropTransform transform, Replay replay, IEntity entity, float transition, Supplier<Matrix4f> composite)
    {
        Supplier<Matrix4f> matrixSampler = () ->
        {
            applyFormProperties(panel, replay, entity, transition);

            Matrix4f matrix = composite.get();

            return matrix == null ? new Matrix4f() : matrix;
        };

        drag.setRotateAxes(GizmoDrag.computeRotateAxes(transform.getTransform(), matrixSampler));
        drag.setJacobian(GizmoDrag.computeTranslateJacobian(
            transform.getTransform(),
            () -> matrixSampler.get().getTranslation(new Vector3f())
        ));

        applyFormProperties(panel, replay, entity, transition);
    }

    private static void applyFormProperties(UIFilmPanel panel, Replay replay, IEntity entity, float transition)
    {
        Form form = entity.getForm();

        if (form != null)
        {
            replay.properties.applyProperties(form, mchorse.bbs_mod.film.SceneTime.of(replay, panel.getCursor(), panel.getRunner().getTransition(transition)));
        }
    }

    public static void pickForm(UIKeyframeEditor keyframeEditor, ICursor cursor, Form form, String bone)
    {
        pickForm(keyframeEditor, cursor, form, bone, false);
    }

    public static void pickForm(UIKeyframeEditor keyframeEditor, ICursor cursor, Form form, String bone, boolean insert)
    {
        if (form == null || keyframeEditor == null)
        {
            return;
        }

        if (!(form instanceof IPosedForm))
        {
            UIKeyframeSheet sheet = getPreferredPropertySheet(keyframeEditor.view.getGraph(), FormUtils.getPath(form), "transform");

            if (sheet != null)
            {
                if (insert)
                {
                    insertIntoPropertySheet(keyframeEditor, "", sheet);
                }
                else
                {
                    pickProperty(keyframeEditor, cursor, "", sheet, false);
                }
            }

            return;
        }

        if (bone == null || bone.isEmpty())
        {
            return;
        }

        if (!insert && Window.isCtrlPressed()
            && keyframeEditor.editor instanceof UIPoseKeyframeFactory poseFactory
            && poseFactory.poseEditor.hasBone(bone))
        {
            poseFactory.poseEditor.selectBone(bone, true);

            return;
        }

        String path = FormUtils.getPath(form);
        String boneKey = TrackId.bone(path, bone).toKey();

        if (!insert)
        {
            IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
            Keyframe selected = graph.getSelected();
            UIKeyframeSheet currentSheet = selected != null ? graph.getSheet(selected) : null;
            TrackId currentPath = currentSheet == null ? null : TrackId.parse(currentSheet.id, TrackKind.BONE);
            if (currentPath != null && !path.equals(currentPath.formPath()))
            {
                return;
            }
            if (isPoseSheet(currentSheet, path))
            {
                float tick = keyframeEditor.view.getTick();
                Keyframe closest = getClosestKeyframe(currentSheet, tick);
                if (closest != null)
                {
                    if (currentSheet.selection.getSelected().size() <= 1)
                    {
                        forceSelectInSheet(graph, currentSheet, closest);
                    }
                    cursor.setCursor(closest.getTick());
                }
                updatePoseEditorBoneSelection(keyframeEditor, bone);
                return;
            }
        }

        if (insert)
        {
            UIKeyframeSheet sheet = resolveBoneSheet(keyframeEditor, boneKey, path);

            if (sheet == null)
            {
                return;
            }

            if (isPoseSheet(sheet, path))
            {
                insertIntoPropertySheet(keyframeEditor, bone, sheet);
                return;
            }

            IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
            Keyframe selected = graph.getSelected();
            UIKeyframeSheet currentSheet = selected != null ? graph.getSheet(selected) : null;

            if (isPoseSheet(currentSheet, path))
            {
                return;
            }

            pickProperty(keyframeEditor, cursor, bone, sheet, true);
            return;
        }

        UIKeyframeSheet sheet = resolveBoneSheet(keyframeEditor, boneKey, path);

        if (sheet != null)
        {
            pickProperty(keyframeEditor, cursor, bone, sheet, false);
        }
    }

    private static UIKeyframeSheet resolveBoneSheet(UIKeyframeEditor keyframeEditor, String boneKey, String formPath)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        UIKeyframeSheet sheet = graph.getSheet(boneKey);

        if (sheet == null)
        {
            for (UIKeyframeSheet s : graph.getSheets())
            {
                if (s.id != null && s.id.equalsIgnoreCase(boneKey))
                {
                    sheet = s;
                    break;
                }
            }
        }

        if (sheet != null)
        {
            if (sheet.channel.isEmpty())
            {
                UIKeyframeSheet poseSheet = getPreferredPropertySheet(graph, formPath, "pose");

                if (poseSheet != null)
                {
                    return poseSheet;
                }
            }

            return sheet;
        }

        return getPreferredPropertySheet(graph, formPath, "pose");
    }

    private static UIKeyframeSheet getPropertySheet(IUIKeyframeGraph graph, String formPath, String property)
    {
        for (UIKeyframeSheet sheet : graph.getSheets())
        {
            if (isPropertySheet(sheet, formPath, property))
            {
                return sheet;
            }
        }

        return null;
    }

    private static UIKeyframeSheet getPreferredPropertySheet(IUIKeyframeGraph graph, String formPath, String property)
    {
        Keyframe selected = graph.getSelected();
        UIKeyframeSheet current = selected != null ? graph.getSheet(selected) : null;

        if (isPropertySheet(current, formPath, property))
        {
            return current;
        }

        UIKeyframeSheet last = graph.getLastSheet();

        if (isPropertySheet(last, formPath, property))
        {
            return last;
        }

        return getPropertySheet(graph, formPath, property);
    }

    private static void pickProperty(UIKeyframeEditor keyframeEditor, ICursor cursor, String bone, String key, boolean insert)
    {
        UIKeyframeSheet sheet = keyframeEditor.view.getGraph().getSheet(key);

        if (sheet != null)
        {
            pickProperty(keyframeEditor, cursor, bone, sheet, insert);
        }
    }

    private static void pickProperty(UIKeyframeEditor keyframeEditor, ICursor filmPanel, String bone, UIKeyframeSheet sheet, boolean insert)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        float tick = keyframeEditor.view.getTick();

        if (insert)
        {
            Keyframe keyframe = graph.addKeyframe(sheet, tick, null);
            graph.selectKeyframe(keyframe);
            return;
        }

        Keyframe closest = getClosestKeyframe(sheet, tick);

        TrackId path = TrackId.parse(sheet.id, TrackKind.BONE);
        String boneForEditor = path != null ? path.subject() : bone;

        if (closest != null)
        {
            if (sheet.selection.getSelected().size() <= 1)
            {
                forceSelectInSheet(graph, sheet, closest);
            }
            updatePoseEditorBoneSelection(keyframeEditor, boneForEditor);
            filmPanel.setCursor(closest.getTick());
        }
        else
        {
            updatePoseEditorBoneSelection(keyframeEditor, boneForEditor);
        }
    }

    private static Keyframe getClosestKeyframe(UIKeyframeSheet sheet, float tick)
    {
        KeyframeSegment segment = sheet.channel.find(tick);

        return segment != null ? segment.getClosest() : null;
    }

    private static Keyframe getKeyframeAt(UIKeyframeSheet sheet, float tick)
    {
        for (Object o : sheet.channel.getKeyframes())
        {
            Keyframe keyframe = (Keyframe) o;

            if (keyframe.getTick() == tick)
            {
                return keyframe;
            }
        }

        return null;
    }

    private static void insertIntoPropertySheet(UIKeyframeEditor keyframeEditor, String bone, UIKeyframeSheet sheet)
    {
        IUIKeyframeGraph graph = keyframeEditor.view.getGraph();
        float tick = keyframeEditor.view.getTick();
        Keyframe existing = getKeyframeAt(sheet, tick);

        if (existing != null)
        {
            if (sheet.selection.getSelected().size() <= 1)
            {
                forceSelectInSheet(graph, sheet, existing);
            }
        }
        else
        {
            Keyframe keyframe = graph.addKeyframe(sheet, tick, null);
            graph.selectKeyframe(keyframe);
        }

        updatePoseEditorBoneSelection(keyframeEditor, bone);
    }

    private static boolean isPoseSheet(UIKeyframeSheet sheet, String formPath)
    {
        return isPropertySheet(sheet, formPath, "pose");
    }

    private static boolean isPropertySheet(UIKeyframeSheet sheet, String formPath, String property)
    {
        if (sheet == null || sheet.id == null)
        {
            return false;
        }

        String prefix = formPath.isEmpty() ? "" : formPath + FormUtils.PATH_SEPARATOR;

        return sheet.id.equals(prefix + property) || sheet.id.startsWith(prefix + property + "_overlay");
    }

    private static void forceSelectInSheet(IUIKeyframeGraph graph, UIKeyframeSheet sheet, Keyframe keyframe)
    {
        graph.clearSelection();
        sheet.selection.add(keyframe);
        graph.pickKeyframe(keyframe);
    }

    private static void updatePoseEditorBoneSelection(UIKeyframeEditor keyframeEditor, String bone)
    {
        if (keyframeEditor.editor instanceof UIPoseKeyframeFactory poseFactory)
        {
            poseFactory.poseEditor.selectBone(bone);
        }
    }

    public static void animationToPoseKeyframes(
        UIKeyframeEditor keyframeEditor, UIKeyframeSheet sheet,
        ModelForm modelForm, IEntity entity,
        float tick, String animationKey, boolean onlyKeyframes, int length, int step
    ) {
        ModelInstance model = ModelFormRenderer.getModel(modelForm);
        Animation animation = model.animations.get(animationKey);

        if (animation != null)
        {
            keyframeEditor.view.getDopeSheet().clearSelection();

            if (onlyKeyframes)
            {
                List<Float> list = getTicks(animation);

                for (float i : list)
                {
                    fillAnimationPose(sheet, i, model, entity, animation, tick);
                }
            }
            else
            {
                for (int i = 0; i < length; i += step)
                {
                    fillAnimationPose(sheet, i, model, entity, animation, tick);
                }
            }

            keyframeEditor.view.getDopeSheet().pickSelected();
        }
    }

    private static List<Float> getTicks(Animation animation)
    {
        Set<Float> integers = new HashSet<>();

        for (AnimationPart value : animation.parts.values())
        {
            for (KeyframeChannel<MolangExpression> channel : value.channels)
            {
                for (Keyframe<MolangExpression> keyframe : channel.getKeyframes())
                {
                    integers.add(keyframe.getTick());
                }
            }
        }

        ArrayList<Float> ticks = new ArrayList<>(integers);

        Collections.sort(ticks);

        return ticks;
    }

    private static void fillAnimationPose(UIKeyframeSheet sheet, float i, ModelInstance model, IEntity entity, Animation animation, float current)
    {
        model.model.resetPose();
        model.model.apply(entity, animation, i, 1F, 0F, false);

        int insert = sheet.channel.insert(current + i, model.model.createPose());

        sheet.selection.add(insert);
    }

    @SuppressWarnings("unchecked")
    public static boolean posesToLimbTracks(FormProperties properties, UIKeyframeSheet poseSheet)
    {
        if (properties == null || poseSheet == null || poseSheet.getPosedForm() == null)
        {
            return false;
        }

        TrackId track = TrackId.parse(poseSheet.id);
        if (track == null) return false;
        String formPath = track.formPath();
        Form form = UIReplaysEditor.getSheetForm(poseSheet);
        IBoneHierarchy hierarchy = FormUtilsClient.getBoneHierarchy(form);

        if (!(form instanceof IPosedForm) || hierarchy == null)
        {
            return false;
        }

        ModelInstance model = form instanceof ModelForm targetModelForm ? ModelFormRenderer.getModel(targetModelForm) : null;
        List<String> bones = new ArrayList<>(hierarchy.getGroupKeysInHierarchyOrder());

        bones.removeIf((bone) -> model != null && PoseBones.isHidden(model.getDisabledBones(), bone));

        List<Keyframe<Pose>> selectedKeyframes = (List<Keyframe<Pose>>) (List<?>) poseSheet.selection.getSelected();

        if (selectedKeyframes.isEmpty() || bones.isEmpty() || selectedKeyframes.stream().anyMatch(keyframe -> keyframe.getValue() == null))
        {
            return false;
        }

        bones.removeIf(bone -> selectedKeyframes.stream().noneMatch(keyframe ->
        {
            PoseTransform transform = keyframe.getValue().get(bone);

            return transform != null && !transform.isDefault();
        }));

        if (bones.isEmpty())
        {
            return false;
        }

        BaseValue.edit(properties, target ->
        {
            for (Keyframe<Pose> keyframe : selectedKeyframes)
            {
                Pose pose = keyframe.getValue();
                float tick = keyframe.getTick();

                for (String bone : bones)
                {
                    KeyframeChannel<PoseTransform> limbChannel = (KeyframeChannel<PoseTransform>) target.getOrCreate(TrackId.bone(formPath, bone));

                    if (limbChannel == null)
                    {
                        continue;
                    }

                    PoseTransform transform = pose.get(bone);
                    PoseTransform copy = transform == null ? new PoseTransform() : (PoseTransform) transform.copy();
                    int index = limbChannel.insert(tick, copy);
                    Keyframe<PoseTransform> limbKf = limbChannel.get(index);

                    limbKf.copyOverExtra(keyframe);
                }
            }

            poseSheet.selection.removeSelected();
        });

        return true;
    }

    public static void clearIKTracks(Replay replay, ModelForm modelForm)
    {
        if (replay == null || modelForm == null)
        {
            return;
        }

        ModelInstance model = ModelFormRenderer.getModel(modelForm);

        if (model == null)
        {
            return;
        }

        List<String> controllers = ModelIKRuntime.getControllers(model);
        List<String> poleControllers = ModelIKRuntime.getPoleControllers(model);
        String path = FormUtils.getPath(modelForm);

        BaseValue.edit(replay.properties, (props) ->
        {
            for (String controller : controllers)
            {
                props.remove(TrackId.ikTarget(path, controller));
            }

            for (String controller : poleControllers)
            {
                props.remove(TrackId.poleTarget(path, controller));
            }
        });
    }

    public interface FormPicker
    {
        void pick(Form form, String bone, boolean insert);
    }

    public static boolean pickFormWithOffers(UIContext context, Pair<Form, String> pair, FormPicker picker)
    {
        boolean select = context.mouseButton == 0 || (context.mouseButton == 2 && Window.isCtrlPressed());
        boolean insert = context.mouseButton == 1;

        if (!select && !insert)
        {
            return false;
        }

        if (Window.isShiftPressed())
        {
            offerHierarchy(context, pair.a, pair.b, (bone) -> picker.pick(pair.a, bone, insert));
        }
        else
        {
            picker.pick(pair.a, pair.b, insert);
        }

        return true;
    }

    public static void offerAdjacent(UIContext context, Form form, String bone, Consumer<String> consumer)
    {
        if (form == null)
        {
            return;
        }

        if (!bone.isEmpty())
        {
            IBoneHierarchy hierarchy = FormUtilsClient.getBoneHierarchy(form);
            ModelInstance model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;

            if (hierarchy == null)
            {
                return;
            }

            context.replaceContextMenu((menu) ->
            {
                for (String modelGroup : hierarchy.getAdjacentGroups(bone))
                {
                    if (model != null && PoseBones.isHidden(model.getDisabledBones(), modelGroup))
                    {
                        continue;
                    }

                    menu.action(Icons.LIMB, IKey.constant(modelGroup), () -> consumer.accept(modelGroup));
                }

                menu.autoKeys();
            });
        }
    }

    public static void offerHierarchy(UIContext context, Form form, String bone, Consumer<String> consumer)
    {
        if (form == null)
        {
            return;
        }

        if (!bone.isEmpty())
        {
            IBoneHierarchy hierarchy = FormUtilsClient.getBoneHierarchy(form);
            ModelInstance model = form instanceof ModelForm modelForm ? ModelFormRenderer.getModel(modelForm) : null;

            if (hierarchy == null)
            {
                return;
            }

            context.replaceContextMenu((menu) ->
            {
                for (String modelGroup : hierarchy.getHierarchyGroups(bone))
                {
                    if (model != null && PoseBones.isHidden(model.getDisabledBones(), modelGroup))
                    {
                        continue;
                    }

                    menu.action(Icons.LIMB, IKey.constant(modelGroup), () -> consumer.accept(modelGroup));
                }

                menu.autoKeys();
            });
        }
    }
}
