package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.ui.model_editor.ModelCard;
import mchorse.bbs_mod.ui.model_editor.ModelTitleBar;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragEndEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UIPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformOp;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.ModelNode;
import mchorse.bbs_mod.ui.model_editor.ModelSlotKind;
import mchorse.bbs_mod.ui.utils.GizmoDrag;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.function.Consumer;

/**
 * Right-bottom numeric inspector for the selected bone/group or cube.
 */
public class UIStudioInspector extends UIElement
{
    private static final int TITLE_BAR_H = 18;
    private static final float EPSILON = 1E-4F;

    private final Host host;
    private final UIScrollView scroll;
    private final UIElement body;
    private final UITextbox name;

    public final UIPropTransform groupTransform;
    public final Transform anchor = new Transform();
    public final Transform anchorApplied = new Transform();

    public final UIPropTransform cubeTransform;
    public final Transform standin = new Transform();
    public final Transform applied = new Transform();

    private final UIElement pivotRow;
    private final UITrackpad[] pivotFields = new UITrackpad[3];
    private final UITrackpad inflate;
    private final UIElement inflateRow;
    private final UIButton resetRotation;
    private final ModelCard identityCard;
    private final ModelCard boneCard;
    private final ModelCard cubeCard;

    private boolean rowEdit;
    private boolean typedEdit;

    public interface Host
    {
        void beginTransformEdit();

        void commitGroupTransform();

        void commitCubeTransform();

        void endTransformEdit();

        void onRename(String to);

        void onSetCubePivot(int axis, float value, boolean typed);

        void onSetInflate(float value, boolean typed);

        void onCenterPivot();

        void onResetRotation();

        void onPasteCubes(Vector3d origin, Vector3d size, Vector3d rotation);

        GizmoDrag buildHotkeyDrag();

        boolean isTargetKind(ModelSlotKind kind);

        boolean canHotkeyGroupTransform(TransformOp op);

        boolean canHotkeyCubeTransform(TransformOp op);
    }

    public UIStudioInspector(Host host)
    {
        this.host = host;

        this.name = new UITextbox(64, (str) -> this.host.onRename(str));
        this.name.delayedInput();

        this.groupTransform = new UIPropTransform().noScale();
        this.groupTransform.labels(UIKeys.MODEL_EDITOR_MODEL_PIVOT, UIKeys.TRANSFORMS_SCALE, UIKeys.MODEL_EDITOR_MODEL_ROTATION);
        this.groupTransform.callbacks(this.host::beginTransformEdit, this.host::commitGroupTransform, this.host::endTransformEdit);
        this.groupTransform.hotkeyDrag(this.host::buildHotkeyDrag);
        this.groupTransform.translateAction(UIKeys.MODEL_EDITOR_MODEL_GROUP_CENTER_ANCHOR, Icons.SPHERE, this.host::onCenterPivot);

        this.cubeTransform = new UICubeTransform().noUniformScale();
        this.cubeTransform.labels(UIKeys.MODEL_EDITOR_MODEL_CUBE_POSITION, UIKeys.MODEL_EDITOR_MODEL_CUBE_SIZE, UIKeys.MODEL_EDITOR_MODEL_ROTATION);
        this.cubeTransform.callbacks(this.host::beginTransformEdit, this.host::commitCubeTransform, this.host::endTransformEdit);
        this.cubeTransform.hotkeyDrag(this.host::buildHotkeyDrag);

        IKey raw = IKey.constant("%s (%s)");
        IKey[] axes = {UIKeys.GENERAL_X, UIKeys.GENERAL_Y, UIKeys.GENERAL_Z};
        int[] colors = {Colors.RED, Colors.GREEN, Colors.BLUE};

        for (int i = 0; i < 3; i++)
        {
            int axis = i;
            UITrackpad field = new UITrackpad((v) -> this.host.onSetCubePivot(axis, v.floatValue(), this.rowEdit && this.typedEdit)).block().onlyNumbers();

            field.tooltip(raw.format(UIKeys.MODEL_EDITOR_MODEL_PIVOT, axes[i]));
            field.textbox.setColor(colors[i]);
            field.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.endTransformEdit());
            this.pivotFields[i] = field;
        }

        UIIcon pivotIcon = new UIIcon(Icons.SPHERE, (b) -> this.host.onCenterPivot());

        pivotIcon.disabledColor = pivotIcon.hoverColor = Colors.WHITE;
        pivotIcon.tooltip(UIKeys.MODEL_EDITOR_MODEL_CUBE_CENTER_PIVOT);
        this.pivotRow = this.cubeTransform.addRow(pivotIcon, this.pivotFields[0], this.pivotFields[1], this.pivotFields[2]);

        this.inflate = new UITrackpad((v) -> this.host.onSetInflate(v.floatValue(), this.rowEdit && this.typedEdit));
        this.inflate.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.endTransformEdit());
        this.inflateRow = UI.labelRow(UIKeys.MODEL_EDITOR_MODEL_CUBE_INFLATE, this.inflate);

        this.resetRotation = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_RESET_ROTATION, (b) -> this.host.onResetRotation());

        this.trackRowEdits(
            this.cubeTransform.tx, this.cubeTransform.ty, this.cubeTransform.tz,
            this.cubeTransform.sx, this.cubeTransform.sy, this.cubeTransform.sz,
            this.cubeTransform.rx, this.cubeTransform.ry, this.cubeTransform.rz,
            this.groupTransform.tx, this.groupTransform.ty, this.groupTransform.tz,
            this.groupTransform.rx, this.groupTransform.ry, this.groupTransform.rz,
            this.pivotFields[0], this.pivotFields[1], this.pivotFields[2],
            this.inflate
        );

        this.body = new UIElement();
        this.body.column(UIConstants.MARGIN).vertical().stretch();
        this.identityCard = new ModelCard(UIKeys.MODEL_EDITOR_STUDIO_CARD_IDENTITY, 0xFF1FC8E3, UI.labelRow(UIKeys.MODEL_EDITOR_MODEL_GROUP_NAME, this.name));
        this.boneCard = new ModelCard(UIKeys.MODEL_EDITOR_STUDIO_CARD_BONE, 0xFFA45CFF, this.groupTransform);
        this.cubeCard = new ModelCard(UIKeys.MODEL_EDITOR_STUDIO_CARD_CUBE, 0xFFFFB02E, this.cubeTransform, this.inflateRow);
        this.body.add(this.identityCard, this.boneCard, this.cubeCard, this.resetRotation);

        UIElement titleBar = ModelTitleBar.create(this, Icons.PROPERTIES, UIKeys.MODEL_EDITOR_STUDIO_HEADER_INSPECTOR, TITLE_BAR_H);

        this.scroll = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING, this.body);
        this.scroll.relative(this).x(0).y(TITLE_BAR_H).w(1F).h(1F, -TITLE_BAR_H);
        this.add(titleBar, this.scroll);
    }

    private void trackRowEdits(UITrackpad... pads)
    {
        for (UITrackpad pad : pads)
        {
            Consumer<Double> callback = pad.callback;

            pad.callback = (value) ->
            {
                boolean prevRow = this.rowEdit;
                boolean prevTyped = this.typedEdit;

                this.rowEdit = true;
                this.typedEdit = pad.textbox.isFocused() && !pad.isDragging();

                try
                {
                    callback.accept(value);
                }
                finally
                {
                    this.rowEdit = prevRow;
                    this.typedEdit = prevTyped;
                }
            };
        }
    }

    public boolean isRowEdit()
    {
        return this.rowEdit;
    }

    public boolean isTypedEdit()
    {
        return this.typedEdit;
    }

    public boolean isPadDragging()
    {
        for (UITrackpad pad : new UITrackpad[] {
            this.groupTransform.tx, this.groupTransform.ty, this.groupTransform.tz,
            this.cubeTransform.tx, this.cubeTransform.ty, this.cubeTransform.tz,
            this.cubeTransform.sx, this.cubeTransform.sy, this.cubeTransform.sz,
            this.cubeTransform.rx, this.cubeTransform.ry, this.cubeTransform.rz,
            this.pivotFields[0], this.pivotFields[1], this.pivotFields[2],
            this.inflate
        })
        {
            if (pad.isDragging())
            {
                return true;
            }
        }

        return false;
    }

    public void focusName()
    {
        if (this.getContext() != null)
        {
            this.getContext().focus(this.name);
        }
    }

    public void setNameText(String text)
    {
        this.name.setText(text);
    }

    public void fill(ModelNode leader, ModelGroup leadGroup, ModelCube leadCube, ModelGroup sectionGroup, ModelCube sectionCube, boolean single)
    {
        boolean any = sectionGroup != null || sectionCube != null;

        this.name.setText(leadGroup != null ? leadGroup.id : leadCube != null ? leadCube.name : "");
        this.name.textbox.setPlaceholder(leadCube != null && leadCube.name.isEmpty() && leader != null
            ? IKey.constant(UIStudioOutliner.formatCubeLabel(leadCube, leader.cube()))
            : IKey.EMPTY);

        this.loadAnchor(sectionGroup);
        this.groupTransform.setTransform(this.anchor);
        this.loadCube(sectionCube);
        this.cubeTransform.setTransform(this.standin);

        this.cubeTransform.setVisible(sectionCube != null);
        this.cubeTransform.setRotationVisible(sectionGroup == null);
        this.cubeTransform.setRowVisible(this.pivotRow, sectionGroup == null);
        this.groupTransform.setVisible(sectionGroup != null || sectionCube == null);
        this.groupTransform.shareSpace(sectionGroup != null && sectionCube != null ? this.cubeTransform : null);
        this.inflateRow.setVisible(sectionCube != null);
        this.cubeCard.setVisible(sectionCube != null);
        this.boneCard.setVisible(sectionGroup != null || sectionCube == null);
        this.resetRotation.setVisible(any);

        UIUtils.setEnabledDeep(this.body, any);
        this.groupTransform.setRotationEnabled(sectionGroup != null);
        this.cubeTransform.setScaleEnabled(sectionCube != null);
        this.cubeTransform.setRotationEnabled(sectionCube != null);
        UIUtils.setEnabledDeep(this.pivotRow, sectionCube != null);
        this.inflate.setEnabled(sectionCube != null);
        this.name.setEnabled(single);
        this.resetRotation.setEnabled(any);

        this.scroll.resize();
        this.scroll.scroll.clamp();
    }

    public void loadAnchor(ModelGroup group)
    {
        this.anchor.identity();

        if (group != null)
        {
            Vector3f rotate = group.initial.rotate;

            this.anchor.translate.set(group.initial.translate);
            this.anchor.rotate.set(MathUtils.toRad(rotate.x), MathUtils.toRad(rotate.y), MathUtils.toRad(rotate.z));
        }

        this.anchorApplied.copy(this.anchor);
    }

    public boolean anchorMatches(ModelGroup group)
    {
        return group.initial.translate.equals(this.anchor.translate, EPSILON)
            && group.initial.rotate.equals(degreesOf(this.anchor, group.initial.rotate), EPSILON)
            && this.anchor.scale.equals(1F, 1F, 1F);
    }

    public void loadCube(ModelCube cube)
    {
        this.standin.identity();

        if (cube != null)
        {
            Vector3f rotate = cube.rotate;

            this.standin.translate.set(cube.origin);
            this.standin.scale.set(cube.size);
            this.standin.rotate.set(MathUtils.toRad(rotate.x), MathUtils.toRad(rotate.y), MathUtils.toRad(rotate.z));
        }

        this.applied.copy(this.standin);
        this.syncCubeRows(cube);
    }

    public void syncCubeRows(ModelCube cube)
    {
        for (int i = 0; i < 3; i++)
        {
            this.pivotFields[i].setValue(cube == null ? 0D : cube.pivot.get(i));
        }

        this.inflate.setValue(cube == null ? 0D : cube.inflate);
    }

    public boolean standinMatches(ModelCube cube)
    {
        return cube.origin.equals(this.standin.translate, EPSILON)
            && cube.size.equals(this.standin.scale, EPSILON)
            && cube.rotate.equals(degreesOf(this.standin, cube.rotate), EPSILON);
    }

    public static Vector3f degreesOf(Transform standin, Vector3f stored)
    {
        Vector3f radians = standin.rotate;

        if (standin.rotationMode == Transform.RotationMode.QUATERNION)
        {
            Vector3f reference = new Vector3f(MathUtils.toRad(stored.x), MathUtils.toRad(stored.y), MathUtils.toRad(stored.z));

            radians = Matrices.toCompatibleEulerZYXRadians(standin.quat, reference, new Vector3f());
        }

        return new Vector3f(MathUtils.toDeg(radians.x), MathUtils.toDeg(radians.y), MathUtils.toDeg(radians.z));
    }

    public static boolean sameTransform(Transform a, Transform b)
    {
        return a.translate.equals(b.translate)
            && a.scale.equals(b.scale)
            && a.rotate.equals(b.rotate)
            && a.quat.equals(b.quat)
            && a.rotationMode == b.rotationMode;
    }

    private static Vector3d copiedVector(ListType list, int offset)
    {
        Vector3d vector = new Vector3d();

        for (int i = 0; i < 3; i++)
        {
            if (list.get(offset + i).isNumeric())
            {
                vector.setComponent(i, list.get(offset + i).asNumeric().doubleValue());
            }
        }

        return vector;
    }

    private class UICubeTransform extends UIPropTransform
    {
        @Override
        public void pasteAll(ListType list)
        {
            UIStudioInspector.this.host.onPasteCubes(copiedVector(list, 0), copiedVector(list, 3), copiedVector(list, 6));
        }

        @Override
        public void pasteTranslation(Vector3d translation)
        {
            UIStudioInspector.this.host.onPasteCubes(translation, null, null);
        }

        @Override
        public void pasteScale(Vector3d scale)
        {
            UIStudioInspector.this.host.onPasteCubes(null, scale, null);
        }

        @Override
        public void pasteRotation(Vector3d rotation)
        {
            UIStudioInspector.this.host.onPasteCubes(null, null, rotation);
        }

        @Override
        protected void reset()
        {
            UIStudioInspector.this.host.onPasteCubes(new Vector3d(), new Vector3d(1D, 1D, 1D), new Vector3d());
        }
    }
}
