package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcons;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.events.UITrackpadDragEndEvent;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.ModelFaces;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Left-hand Blockbench UV & Texture dock supporting Box UV, Per-Face UV,
 * texture sheet presets, and 2D Auto-UV packing.
 */
public class UIStudioUVPanel extends UIElement implements UIStudioUVCanvas.Host
{
    private static final int TITLE_BAR_H = 18;
    private static final int TOP_BAR_H = 44;

    private final Host host;
    private final UIStudioUVCanvas canvas;
    private final UIScrollView controls;

    private final UIButton boxModeBtn;
    private final UIButton faceModeBtn;
    private final UIButton autoCubeBtn;
    private final UIButton autoModelBtn;

    private final UITrackpad sheetWidth;
    private final UITrackpad sheetHeight;

    private final UIElement boxControls;
    private final UITrackpad boxU;
    private final UITrackpad boxV;
    private final UIToggle boxMirror;

    private final UIElement faceControls;
    private final UIIcons faces;
    private final UITrackpad[] corners = new UITrackpad[4];
    private final UIElement cornerRow;
    private final UIIcon[] faceActions;

    private CubeFace selectedFace = CubeFace.FRONT;
    private boolean boxMode = true;

    public interface Host
    {
        ModelInstance getInstance();

        Model getModel();

        ModelCube getSelectedCube();

        void beginModelEdit();

        void editCube(IKey label, String mergeKey, Runnable mutation);

        void editModel(IKey label, String mergeKey, Runnable mutation);

        void closeEdit();
    }

    public UIStudioUVPanel(Host host)
    {
        this.host = host;

        this.boxModeBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_UV_BOX_MODE, (b) -> this.setBoxMode(true));
        this.faceModeBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_UV_FACE_MODE, (b) -> this.setBoxMode(false));

        this.autoCubeBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_CUBE, (b) -> this.autoPackCube());
        this.autoCubeBtn.tooltip(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_CUBE_TIP);

        this.autoModelBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_MODEL, (b) -> this.autoPackModel());
        this.autoModelBtn.tooltip(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_MODEL_TIP);

        UIElement titleBar = new UIElement();
        titleBar.relative(this).x(0).y(0).w(1F).h(TITLE_BAR_H);
        titleBar.add(new UIRenderable((context) ->
        {
            context.batcher.box(titleBar.area.x, titleBar.area.y, titleBar.area.ex(), titleBar.area.ey(), BBSSettings.chromeSurface());
            context.batcher.box(titleBar.area.x, titleBar.area.ey() - 1, titleBar.area.ex(), titleBar.area.ey(), Colors.setA(Colors.WHITE, 0.1F));
        }));

        UILabel title = UI.label(UIKeys.MODEL_EDITOR_STUDIO_HEADER_UV, TITLE_BAR_H, Colors.setA(Colors.WHITE, 0.85F)).labelAnchor(0F, 0.5F);
        title.relative(titleBar).x(6).y(0).w(1F, -12).h(TITLE_BAR_H);
        titleBar.add(title);

        UIElement header = UI.column(2, 2,
            UI.row(2, this.boxModeBtn, this.faceModeBtn),
            UI.row(2, this.autoCubeBtn, this.autoModelBtn)
        );
        header.relative(this).x(0).y(TITLE_BAR_H).w(1F).h(TOP_BAR_H);

        this.canvas = new UIStudioUVCanvas(this);
        this.canvas.relative(this).x(0).y(TITLE_BAR_H + TOP_BAR_H).w(1F);

        this.sheetWidth = new UITrackpad((v) -> this.applyTextureSize()).integer().limit(1, 2048);
        this.sheetHeight = new UITrackpad((v) -> this.applyTextureSize()).integer().limit(1, 2048);
        this.sheetWidth.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_SHEET_WIDTH);
        this.sheetHeight.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_SHEET_HEIGHT);
        this.sheetWidth.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.closeEdit());
        this.sheetHeight.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.closeEdit());

        UIButton presetBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_UV_PRESET, (b) -> this.openPresetMenu());

        this.boxU = new UITrackpad((v) -> this.applyBoxFromFields()).integer();
        this.boxV = new UITrackpad((v) -> this.applyBoxFromFields()).integer();
        this.boxU.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_BOX_U);
        this.boxV.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_BOX_V);
        this.boxU.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.closeEdit());
        this.boxV.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.closeEdit());

        this.boxMirror = new UIToggle(UIKeys.MODEL_EDITOR_MODEL_UV_BOX_MIRROR, (b) -> this.applyBoxFromFields());

        this.boxControls = UI.column(UIConstants.MARGIN,
            UI.label(UIKeys.MODEL_EDITOR_MODEL_UV_BOX),
            UI.row(this.boxU, this.boxV),
            this.boxMirror
        );

        this.faces = new UIIcons((b) -> this.onPickFace(ModelFaces.ALL.get(b.getValue())));

        for (CubeFace face : ModelFaces.ALL)
        {
            this.faces.add(ModelFaces.icon(face), ModelFaces.label(face));
        }

        this.faces.stretch();
        this.faces.h(UIConstants.CONTROL_HEIGHT);
        this.faces.setValue(this.selectedFace.ordinal());

        IKey[] cornerLabels = {
            UIKeys.MODEL_EDITOR_MODEL_UV_X1, UIKeys.MODEL_EDITOR_MODEL_UV_Y1,
            UIKeys.MODEL_EDITOR_MODEL_UV_X2, UIKeys.MODEL_EDITOR_MODEL_UV_Y2
        };

        for (int i = 0; i < 4; i++)
        {
            int index = i;
            UITrackpad pad = new UITrackpad((v) -> this.setCorner(index, v.floatValue()));

            pad.tooltip(cornerLabels[i]);
            pad.getEvents().register(UITrackpadDragEndEvent.class, (e) -> this.host.closeEdit());
            this.corners[i] = pad;
        }

        this.cornerRow = UI.row(this.corners[0], this.corners[1], this.corners[2], this.corners[3]);

        UIIcon drawn = new UIIcon(() -> this.currentUV() != null ? Icons.VISIBLE : Icons.INVISIBLE, (b) -> this.toggleFaceDrawn());
        UIIcon flipX = new UIIcon(Icons.FLIP_HORIZONTAL, (b) -> this.mutateFace(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_FLIP, ModelUV::flipX));
        UIIcon flipY = new UIIcon(Icons.FLIP_VERTICAL, (b) -> this.mutateFace(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_FLIP, ModelUV::flipY));
        UIIcon rotate = new UIIcon(Icons.REFRESH, (b) -> this.mutateFace(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_ROTATE, ModelUV::rotate90));
        UIIcon fit = new UIIcon(Icons.SCALE, (b) -> this.fitToSide());
        UIIcon maximize = new UIIcon(Icons.FULLSCREEN, (b) -> this.maximizeFace());
        UIIcon applyAll = new UIIcon(Icons.GALLERY, (b) -> this.applyToAllFaces());

        drawn.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_DRAWN);
        flipX.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_FLIP_X);
        flipY.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_FLIP_Y);
        rotate.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_ROTATE);
        fit.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_FIT);
        maximize.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_MAXIMIZE);
        applyAll.tooltip(UIKeys.MODEL_EDITOR_MODEL_UV_APPLY_ALL);

        this.faceActions = new UIIcon[] {flipX, flipY, rotate, fit, maximize, applyAll};

        UIElement actionsRow = UI.row(0, 0, UIConstants.ICON_SIZE,
            drawn.w(0), flipX.w(0), flipY.w(0), rotate.w(0), fit.w(0), maximize.w(0), applyAll.w(0));

        this.faceControls = UI.column(UIConstants.MARGIN,
            this.faces,
            this.cornerRow,
            actionsRow
        );

        this.controls = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            this.boxControls,
            this.faceControls,
            UI.label(UIKeys.MODEL_EDITOR_MODEL_UV_SHEET),
            UI.row(this.sheetWidth, this.sheetHeight, presetBtn)
        );
        this.controls.relative(this).x(0).w(1F);

        this.add(titleBar, header, this.canvas, this.controls);
        this.setBoxMode(true);
    }

    @Override
    protected void afterResizeApplied()
    {
        super.afterResizeApplied();

        int topOffset = TITLE_BAR_H + TOP_BAR_H;
        int available = Math.max(0, this.area.h - topOffset);
        int side = Math.max(80, Math.min(this.area.w, available / 2));

        this.canvas.y(topOffset).h(side);
        this.controls.y(topOffset + side).h(1F, -(topOffset + side));
    }

    public boolean isDragging()
    {
        for (UITrackpad pad : new UITrackpad[] {
            this.corners[0], this.corners[1], this.corners[2], this.corners[3],
            this.boxU, this.boxV, this.sheetWidth, this.sheetHeight
        })
        {
            if (pad.isDragging())
            {
                return true;
            }
        }

        return this.canvas.dragging;
    }

    public void fill()
    {
        Model model = this.host.getModel();
        ModelCube cube = this.host.getSelectedCube();

        this.sheetWidth.setValue(model == null ? 0D : model.textureWidth);
        this.sheetHeight.setValue(model == null ? 0D : model.textureHeight);

        this.autoCubeBtn.setEnabled(cube != null);
        this.autoModelBtn.setEnabled(model != null);
        UIUtils.setEnabledDeep(this.boxControls, cube != null);
        UIUtils.setEnabledDeep(this.faceControls, cube != null);
        this.sheetWidth.setEnabled(model != null);
        this.sheetHeight.setEnabled(model != null);

        this.syncBoxFields(cube);
        this.syncFaceFields(cube);
    }

    private void setBoxMode(boolean boxMode)
    {
        this.boxMode = boxMode;
        this.boxControls.setVisible(boxMode);
        this.faceControls.setVisible(!boxMode);

        if (boxMode)
        {
            this.boxModeBtn.primary();
            this.faceModeBtn.primaryStyle = false;
        }
        else
        {
            this.faceModeBtn.primary();
            this.boxModeBtn.primaryStyle = false;
        }

        this.fill();
        this.controls.resize();
    }

    private void syncBoxFields(ModelCube cube)
    {
        if (cube == null)
        {
            this.boxU.setValue(0D);
            this.boxV.setValue(0D);
            this.boxMirror.setValue(false);

            return;
        }

        float minU = Float.POSITIVE_INFINITY;
        float minV = Float.POSITIVE_INFINITY;

        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV uv = cube.getUV(face);

            if (uv != null)
            {
                minU = Math.min(minU, Math.min(uv.sx(), uv.ex()));
                minV = Math.min(minV, Math.min(uv.sy(), uv.ey()));
            }
        }

        this.boxU.setValue(Float.isFinite(minU) ? Math.round(minU) : 0D);
        this.boxV.setValue(Float.isFinite(minV) ? Math.round(minV) : 0D);
        this.boxMirror.setValue(cube.front != null && cube.front.sx() > cube.front.ex());
    }

    private void syncFaceFields(ModelCube cube)
    {
        ModelUV uv = cube == null ? null : cube.getUV(this.selectedFace);
        ModelUV shown = uv != null || cube == null ? uv : cube.getHiddenUV(this.selectedFace);

        for (int i = 0; i < 4; i++)
        {
            this.corners[i].setValue(shown == null ? 0D : this.cornerValue(shown, i));
        }

        UIUtils.setEnabledDeep(this.cornerRow, uv != null);

        for (UIIcon action : this.faceActions)
        {
            action.setEnabled(uv != null);
        }
    }

    private double cornerValue(ModelUV uv, int index)
    {
        return switch (index)
        {
            case 0 -> uv.sx();
            case 1 -> uv.sy();
            case 2 -> uv.ex();
            default -> uv.ey();
        };
    }

    private ModelUV currentUV()
    {
        ModelCube cube = this.host.getSelectedCube();

        return cube == null ? null : cube.getUV(this.selectedFace);
    }

    private void applyBoxFromFields()
    {
        ModelCube cube = this.host.getSelectedCube();

        if (cube == null)
        {
            return;
        }

        int u = (int) this.boxU.getValue();
        int v = (int) this.boxV.getValue();
        boolean mirror = this.boxMirror.getValue();

        this.host.editCube(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_BOX, "uv:box", () -> cube.setupBoxUV(new Vector2f(u, v), mirror));
    }

    private void setCorner(int index, float value)
    {
        ModelUV uv = this.currentUV();

        if (uv == null || this.cornerValue(uv, index) == value)
        {
            return;
        }

        float[] c = {uv.sx(), uv.sy(), uv.ex(), uv.ey()};

        c[index] = value;

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV), "uv:" + this.selectedFace.name(), () -> uv.from(c[0], c[1], c[2], c[3]));
    }

    private void toggleFaceDrawn()
    {
        ModelCube cube = this.host.getSelectedCube();

        if (cube == null)
        {
            return;
        }

        boolean show = cube.getUV(this.selectedFace) == null;
        CubeFace face = this.selectedFace;

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_DRAWN), null, () ->
        {
            if (show)
            {
                cube.showUV(face);
            }
            else
            {
                cube.hideUV(face);
            }
        });
        this.syncFaceFields(cube);
        this.host.closeEdit();
    }

    private void mutateFace(IKey label, Consumer<ModelUV> change)
    {
        ModelUV uv = this.currentUV();

        if (uv == null)
        {
            return;
        }

        this.host.editCube(this.faceLabel(label), null, () -> change.accept(uv));
        this.syncFaceFields(this.host.getSelectedCube());
        this.host.closeEdit();
    }

    private void fitToSide()
    {
        ModelCube cube = this.host.getSelectedCube();
        ModelUV uv = this.currentUV();

        if (cube == null || uv == null)
        {
            return;
        }

        Vector2f size = cube.faceSize(this.selectedFace);
        float w = Math.copySign(size.x, uv.ex() - uv.sx());
        float h = Math.copySign(size.y, uv.ey() - uv.sy());

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_FIT), null, () -> uv.from(uv.sx(), uv.sy(), uv.sx() + w, uv.sy() + h));
        this.syncFaceFields(cube);
        this.host.closeEdit();
    }

    private void maximizeFace()
    {
        Model model = this.host.getModel();
        ModelUV uv = this.currentUV();

        if (model == null || uv == null)
        {
            return;
        }

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_MAXIMIZE), null, () -> uv.from(0F, 0F, model.textureWidth, model.textureHeight));
        this.syncFaceFields(this.host.getSelectedCube());
        this.host.closeEdit();
    }

    private void applyToAllFaces()
    {
        ModelCube cube = this.host.getSelectedCube();
        ModelUV source = this.currentUV();

        if (cube == null || source == null)
        {
            return;
        }

        List<CubeFace> drawn = new ArrayList<>();

        for (CubeFace face : ModelFaces.ALL)
        {
            if (face != this.selectedFace && cube.getUV(face) != null)
            {
                drawn.add(face);
            }
        }

        if (drawn.isEmpty())
        {
            return;
        }

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_APPLY_ALL), null, () ->
        {
            for (CubeFace face : drawn)
            {
                ModelUV target = cube.getUV(face);

                target.from(source.sx(), source.sy(), source.ex(), source.ey());
                target.rotation = source.rotation;
            }
        });
        this.host.closeEdit();
    }

    private void applyTextureSize()
    {
        Model model = this.host.getModel();

        if (model == null)
        {
            return;
        }

        int width = Math.max(1, (int) this.sheetWidth.getValue());
        int height = Math.max(1, (int) this.sheetHeight.getValue());

        if (model.textureWidth == width && model.textureHeight == height)
        {
            return;
        }

        this.host.editModel(UIKeys.MODEL_EDITOR_MODEL_UNDO_TEXTURE_SIZE.format(width, height), "texture_size", () -> model.setTextureSize(width, height));
    }

    private void openPresetMenu()
    {
        Model model = this.host.getModel();

        if (model == null)
        {
            return;
        }

        int[] sizes = {16, 32, 64, 128, 256, 512};

        this.getContext().replaceContextMenu((menu) ->
        {
            for (int size : sizes)
            {
                menu.action(Icons.IMAGE, IKey.raw(size + " x " + size), () ->
                {
                    this.host.editModel(UIKeys.MODEL_EDITOR_MODEL_UNDO_TEXTURE_SIZE.format(size, size), null, () -> model.setTextureSize(size, size));
                    this.host.closeEdit();
                    this.fill();
                });
            }
        });
    }

    private void autoPackCube()
    {
        Model model = this.host.getModel();
        ModelCube cube = this.host.getSelectedCube();

        if (model == null || cube == null)
        {
            return;
        }

        this.host.editModel(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_CUBE, null, () -> AutoUVPacker.packCube(model, cube, 1));
        this.host.closeEdit();
        this.fill();
    }

    private void autoPackModel()
    {
        Model model = this.host.getModel();

        if (model == null)
        {
            return;
        }

        this.host.editModel(UIKeys.MODEL_EDITOR_STUDIO_UV_AUTO_MODEL, null, () -> AutoUVPacker.packModel(model, 1));
        this.host.closeEdit();
        this.fill();
    }

    private IKey faceLabel(IKey action)
    {
        return action.format(ModelFaces.label(this.selectedFace));
    }

    @Override
    public CubeFace getSelectedFace()
    {
        return this.selectedFace;
    }

    @Override
    public void onPickFace(CubeFace face)
    {
        this.selectedFace = face;
        this.faces.setValue(face.ordinal());
        this.syncFaceFields(this.host.getSelectedCube());
    }

    @Override
    public void onBeginUVDrag()
    {
        this.host.beginModelEdit();
    }

    @Override
    public void onDragBoxUV(int u, int v)
    {
        ModelCube cube = this.host.getSelectedCube();

        if (cube == null)
        {
            return;
        }

        boolean mirror = this.boxMirror.getValue();

        this.host.editCube(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV_BOX, "uv:box", () -> cube.setupBoxUV(new Vector2f(u, v), mirror));
        this.syncBoxFields(cube);
    }

    @Override
    public void onDragFaceUV(CubeFace face, float x1, float y1, float x2, float y2)
    {
        ModelCube cube = this.host.getSelectedCube();
        ModelUV uv = cube == null ? null : cube.getUV(face);

        if (uv == null || (uv.sx() == x1 && uv.sy() == y1 && uv.ex() == x2 && uv.ey() == y2))
        {
            return;
        }

        this.host.editCube(this.faceLabel(UIKeys.MODEL_EDITOR_MODEL_UNDO_UV), "uv:" + face.name(), () -> uv.from(x1, y1, x2, y2));
        this.syncFaceFields(cube);
    }

    @Override
    public void onEndUVDrag()
    {
        this.host.closeEdit();
    }

    @Override
    public void render(UIContext context)
    {
        this.canvas.fill(this.host.getInstance(), this.host.getModel(), this.host.getSelectedCube(), this.boxMode);

        super.render(context);

        int size = Math.min(120, Math.max(64, this.area.w / 2));

        context.batcher.clip(this.area, context);
        SlantedShapes.watermark(context, Icons.POSE, this.area.x - size / 5, this.area.ey() - size, size, 0.08F);
        context.batcher.unclip(context);
    }
}
