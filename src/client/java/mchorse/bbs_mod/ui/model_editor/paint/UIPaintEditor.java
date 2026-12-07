package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.model_editor.ModelFaces;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorPanel;
import mchorse.bbs_mod.ui.model_editor.UIModelEditorRenderer;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.io.File;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.utils.resources.PlayerSkins;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Paint & Skin Editor controller: coordinates the 2D canvas dock, top paint
 * toolbar, 3D raycast painting, brush/color settings, and layer stack.
 */
public class UIPaintEditor extends UIElement implements
    UIPaintCanvas.Host,
    UIPaintToolbar.Host,
    UIModelEditorRenderer.PaintHandler
{
    private static final int TITLE_BAR_H = 18;
    private static final int LAYER_ROW_H = 18;
    private static final int[] PALETTE = {
        0xFFFFFFFF, 0xFFCCCCCC, 0xFF777777, 0xFF1E1E1E, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
        0xFF00ACC1, 0xFF1E88E5, 0xFF5E35B1, 0xFFD81B60, 0xFFF2C8A0, 0xFFC68642, 0xFF6D4C41, 0xFF2B3761
    };

    private final UIModelEditorPanel modelPanel;
    private final PaintDocument document = new PaintDocument();
    private final UIPaintToolbar toolbar;
    private final UIElement canvasDock;
    private UIIcon skinBtn;
    private boolean skinLoading;
    private final UIPaintCanvas canvas;

    private final UIColor colorPicker;
    private final UITrackpad brushSize;
    private final UITrackpad brushOpacity;
    private final UIToggle mirrorToggle;
    private final UITrackpad layerOpacity;
    private final LayerList layerList;

    private ModelInstance instance;
    private Model model;

    private PaintTool tool = PaintTool.BRUSH;
    private int activeColor = 0xFFE53935;
    private int size = 1;
    private float opacity = 1F;
    private boolean mirrorX;
    private boolean showUVWireframe = true;
    private boolean showGrid = true;

    private int lastPx = -1;
    private int lastPy = -1;

    public UIPaintEditor(UIModelEditorPanel panel)
    {
        this.modelPanel = panel;
        this.toolbar = new UIPaintToolbar(this);
        this.canvas = new UIPaintCanvas(this);
        this.canvasDock = this.createCanvasDock();

        /* Top half of right pane: Brush & Color */
        UIElement brushPane = new UIElement();
        UIElement brushHeader = this.createTitleBar(brushPane, mchorse.bbs_mod.ui.utils.icons.Icons.BRUSH, UIKeys.MODEL_EDITOR_PAINT_HEADER_BRUSH);

        this.colorPicker = new UIColor((c) -> this.activeColor = c);
        this.colorPicker.withAlpha().direction(Direction.LEFT);
        this.colorPicker.setColor(this.activeColor);

        UIElement swatchRow1 = this.createSwatchRow(0, 8);
        UIElement swatchRow2 = this.createSwatchRow(8, 16);

        this.brushSize = new UITrackpad((v) -> this.size = Math.max(1, v.intValue())).integer().limit(1, 16);
        this.brushSize.setValue(1D);

        this.brushOpacity = new UITrackpad((v) -> this.opacity = Math.max(0F, Math.min(1F, v.floatValue() / 100F))).integer().limit(0, 100);
        this.brushOpacity.setValue(100D);

        this.mirrorToggle = new UIToggle(UIKeys.MODEL_EDITOR_PAINT_MIRROR_X, (b) -> this.mirrorX = b.getValue());

        UIScrollView brushScroll = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            this.colorPicker,
            swatchRow1,
            swatchRow2,
            UI.labelRow(UIKeys.MODEL_EDITOR_PAINT_BRUSH_SIZE, this.brushSize),
            UI.labelRow(UIKeys.MODEL_EDITOR_PAINT_OPACITY, this.brushOpacity),
            this.mirrorToggle
        );
        brushScroll.relative(brushPane).x(0).y(TITLE_BAR_H).w(1F).h(1F, -TITLE_BAR_H);
        brushPane.add(brushHeader, brushScroll);

        /* Bottom half of right pane: Layers */
        UIElement layersPane = new UIElement();
        UIElement layersHeader = this.createTitleBar(layersPane, mchorse.bbs_mod.ui.utils.icons.Icons.LIST, UIKeys.MODEL_EDITOR_PAINT_HEADER_LAYERS);

        UIIcon addLayer = new UIIcon(Icons.ADD, (b) ->
        {
            this.document.addLayer("Layer " + (this.document.layers.size() + 1));
            this.syncLayersAndGpu();
        });
        addLayer.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_ADD);

        UIIcon dupeLayer = new UIIcon(Icons.DUPE, (b) ->
        {
            this.document.duplicateActiveLayer();
            this.syncLayersAndGpu();
        });
        dupeLayer.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_DUPLICATE);

        UIIcon mergeDown = new UIIcon(Icons.DOWNLOAD, (b) ->
        {
            this.document.mergeDown();
            this.syncLayersAndGpu();
        });
        mergeDown.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_MERGE);

        UIIcon moveUp = new UIIcon(Icons.ARROW_UP, (b) ->
        {
            this.document.moveActiveLayer(1);
            this.syncLayersAndGpu();
        });
        moveUp.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_UP);

        UIIcon moveDown = new UIIcon(Icons.ARROW_DOWN, (b) ->
        {
            this.document.moveActiveLayer(-1);
            this.syncLayersAndGpu();
        });
        moveDown.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_DOWN);

        UIIcon delLayer = new UIIcon(Icons.REMOVE, (b) ->
        {
            this.document.removeActiveLayer();
            this.syncLayersAndGpu();
        });
        delLayer.tooltip(UIKeys.MODEL_EDITOR_PAINT_LAYER_REMOVE);

        this.skinBtn = new UIIcon(Icons.USER, (b) -> this.promptSkin());
        this.skinBtn.tooltip(UIKeys.MORPH_STUDIO_SKIN_TOOLTIP);

        UIElement layerActions = UI.strip(UIConstants.ICON_SIZE, addLayer, dupeLayer, mergeDown, moveUp, moveDown, delLayer, this.skinBtn);

        this.layerOpacity = new UITrackpad((v) ->
        {
            this.document.setLayerOpacity(this.document.activeIndex, v.floatValue() / 100F);
            this.uploadGpu();
        }).integer().limit(0, 100);
        this.layerOpacity.setValue(100D);

        this.layerList = new LayerList();

        UIElement layerControls = UI.column(UIConstants.MARGIN, UIConstants.SCROLL_PADDING,
            layerActions,
            UI.labelRow(UIKeys.MODEL_EDITOR_PAINT_LAYER_OPACITY, this.layerOpacity)
        );
        layerControls.relative(layersPane).x(0).y(TITLE_BAR_H).w(1F).h(50);
        this.layerList.relative(layersPane).x(0).y(TITLE_BAR_H + 50).w(1F).h(1F, -(TITLE_BAR_H + 50));

        layersPane.add(layersHeader, layerControls, this.layerList);

        brushPane.relative(this).x(0).y(0).w(1F).h(0.5F);
        layersPane.relative(this).x(0).y(0.5F, 2).w(1F).h(0.5F, -2);

        this.add(brushPane, layersPane);
        this.registerKeybinds();
    }

    private UIElement createCanvasDock()
    {
        UIElement dock = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                super.render(context);

                int size = Math.min(120, Math.max(64, this.area.w / 2));

                context.batcher.clip(this.area, context);
                SlantedShapes.watermark(context, Icons.POSE, this.area.x - size / 5, this.area.ey() - size, size, 0.08F);
                context.batcher.unclip(context);
            }
        };
        UIElement titleBar = this.createTitleBar(dock, mchorse.bbs_mod.ui.utils.icons.Icons.IMAGE, UIKeys.MODEL_EDITOR_PAINT_HEADER_CANVAS);

        this.canvas.relative(dock).x(0).y(TITLE_BAR_H).w(1F).h(1F, -TITLE_BAR_H);
        dock.add(titleBar, this.canvas);

        return dock;
    }

    private UIElement createTitleBar(UIElement parent, mchorse.bbs_mod.ui.utils.icons.Icon icon, IKey labelKey)
    {
        return mchorse.bbs_mod.ui.model_editor.ModelTitleBar.create(parent, icon, labelKey, TITLE_BAR_H);
    }

    private UIElement createSwatchRow(int start, int end)
    {
        UIElement row = new UIElement();

        row.row(2).height(14);

        for (int i = start; i < end; i++)
        {
            int swatchColor = PALETTE[i];
            UIClickable<UIElement> btn = new UIClickable<>((b) ->
            {
                this.activeColor = swatchColor;
                this.colorPicker.setColor(swatchColor);
            })
            {
                @Override
                protected UIElement get()
                {
                    return this;
                }

                @Override
                protected void renderSkin(UIContext context)
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), swatchColor);

                    if (UIPaintEditor.this.activeColor == swatchColor || this.hover)
                    {
                        context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.WHITE);
                    }
                }
            };

            btn.h(14);
            row.add(btn);
        }

        return row;
    }

    private void registerKeybinds()
    {
        IKey category = UIKeys.MODEL_EDITOR_TITLE;
        Supplier<Boolean> open = () -> this.instance != null;

        this.keys().register(Keys.MODEL_EDITOR_PAINT_BRUSH, () -> this.setTool(PaintTool.BRUSH)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_PAINT_ERASER, () -> this.setTool(PaintTool.ERASER)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_PAINT_FILL, () -> this.setTool(PaintTool.FILL)).active(open).category(category);
        this.keys().register(Keys.MODEL_EDITOR_PAINT_EYEDROPPER, () -> this.setTool(PaintTool.EYEDROPPER)).active(open).category(category);
        this.keys().register(Keys.COPY, () -> this.document.copyActiveLayer()).active(open).category(category);
        this.keys().register(Keys.PASTE, () ->
        {
            if (this.document.pasteLayer())
            {
                this.syncLayersAndGpu();
            }
        }).active(open).category(category);
        this.keys().register(Keys.DELETE, () ->
        {
            this.document.removeActiveLayer();
            this.syncLayersAndGpu();
        }).active(open).category(category);
    }

    private void promptSkin()
    {
        if (this.skinLoading)
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(UIKeys.MORPH_STUDIO_SKIN_TITLE, UIKeys.MORPH_STUDIO_SKIN_MESSAGE, (name) ->
        {
            String nickname = name == null ? "" : name.trim();

            if (!PlayerSkins.isNickname(nickname))
            {
                this.skinError(UIKeys.MORPH_STUDIO_SKIN_INVALID);

                return;
            }

            this.skinLoading = true;
            this.skinBtn.setEnabled(false);

            boolean queued = PlayerSkins.request(PlayerSkins.link(nickname), nickname, (loaded) -> this.finishSkin(nickname, loaded));

            if (!queued)
            {
                this.finishSkin(nickname, PlayerSkins.getFile(nickname) != null);
            }
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void finishSkin(String nickname, boolean loaded)
    {
        this.skinLoading = false;
        this.skinBtn.setEnabled(true);

        File file = PlayerSkins.getFile(nickname);

        if (!loaded || file == null || !this.document.addImageLayer(nickname, file))
        {
            this.skinError(UIKeys.MORPH_STUDIO_SKIN_NOT_FOUND.format(nickname));

            return;
        }

        this.syncLayersAndGpu();
    }

    private void skinError(IKey message)
    {
        UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(UIKeys.MORPH_STUDIO_SKIN_TITLE, message));
    }

    public UIPaintToolbar toolbar()
    {
        return this.toolbar;
    }

    public UIElement canvasPanel()
    {
        return this.canvasDock;
    }

    public boolean isDirty()
    {
        return this.document.dirty;
    }

    public void fill(ModelInstance instance)
    {
        this.instance = instance;
        this.model = instance != null && instance.getModel() instanceof Model cubic ? cubic : null;

        if (instance == null)
        {
            this.document.createBlank(64, 64);
            this.syncLayersOnly();
            this.canvas.syncSize(null, null, 64, 64);

            return;
        }

        Texture texture = this.resolveTexture();

        this.document.loadFromTexture(texture);
        this.syncLayersOnly();
        this.canvas.syncSize(this.instance, this.model, this.document.width, this.document.height);
    }

    public boolean undo()
    {
        if (this.document.undo())
        {
            this.syncLayersAndGpu();

            return true;
        }

        return false;
    }

    public boolean redo()
    {
        if (this.document.redo())
        {
            this.syncLayersAndGpu();

            return true;
        }

        return false;
    }

    public void saveTexture()
    {
        if (this.instance == null)
        {
            return;
        }

        Link link = this.instance.getTexture();
        File target = link == null ? null : BBSMod.getProvider().getFile(link);

        if (target == null)
        {
            link = Link.assets(ModelManager.MODELS_PREFIX + this.instance.id + "/texture.png");
            target = BBSMod.getProvider().getFile(link);

            if (target != null && this.modelPanel.getData() != null)
            {
                this.modelPanel.getData().texture.set(link);
            }
        }

        if (target == null)
        {
            return;
        }

        try
        {
            this.document.saveToPng(target);
            this.uploadGpu();
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    private Texture resolveTexture()
    {
        if (this.instance == null || this.instance.getTexture() == null)
        {
            return null;
        }

        return BBSModClient.getTextures().getTexture(this.instance.getTexture());
    }

    private void uploadGpu()
    {
        Texture texture = this.resolveTexture();

        if (texture != null)
        {
            this.document.uploadToTexture(texture);
        }
    }

    private void syncLayersOnly()
    {
        List<PaintLayer> reversed = new ArrayList<>();

        for (int i = this.document.layers.size() - 1; i >= 0; i--)
        {
            reversed.add(this.document.layers.get(i));
        }

        this.layerList.setList(reversed);

        PaintLayer active = this.document.getActiveLayer();

        if (active != null)
        {
            this.layerList.setCurrent(active);
            this.layerOpacity.setValue(Math.round(active.opacity * 100F));
        }
    }

    private void syncLayersAndGpu()
    {
        this.syncLayersOnly();
        this.uploadGpu();
        this.canvas.syncSize(this.instance, this.model, this.document.width, this.document.height);
    }

    private void applyTemplate(SkinTemplates template)
    {
        if (template == null)
        {
            return;
        }

        int prevSize = this.model == null ? 0 : this.model.textureWidth;

        this.document.applyTemplate(template);

        if (this.model != null && (this.model.textureWidth != template.size || this.model.textureHeight != template.size))
        {
            if (prevSize == 64 && this.model.textureHeight == 64 && template.size == 128)
            {
                this.scaleAllCubeUVs(2F);
            }

            this.model.setTextureSize(template.size, template.size);
            this.instance.rebakeGroups(this.model.getOrderedGroups());
            this.modelPanel.markModelEdited();
            this.modelPanel.refresh();
        }

        this.syncLayersAndGpu();
    }

    private void scaleAllCubeUVs(float factor)
    {
        for (ModelGroup group : this.model.getOrderedGroups())
        {
            for (ModelCube cube : group.cubes)
            {
                for (CubeFace face : ModelFaces.ALL)
                {
                    ModelUV uv = cube.getUV(face);

                    if (uv != null)
                    {
                        uv.from(uv.sx() * factor, uv.sy() * factor, uv.ex() * factor, uv.ey() * factor);
                    }
                }
            }
        }
    }

    private boolean handlePress(int px, int py, boolean altEyedropper)
    {
        if (px < 0 || py < 0 || px >= this.document.width || py >= this.document.height)
        {
            return false;
        }

        if (altEyedropper || this.tool == PaintTool.EYEDROPPER)
        {
            int sampled = this.document.sampleColor(px, py);

            if ((sampled >>> 24) > 0)
            {
                this.activeColor = sampled;
                this.colorPicker.setColor(sampled);
            }

            return true;
        }

        if (this.tool == PaintTool.FILL)
        {
            if (this.document.floodFill(px, py, this.activeColor, this.mirrorX))
            {
                this.uploadGpu();
            }

            return true;
        }

        this.document.beginStroke();
        this.lastPx = px;
        this.lastPy = py;

        if (this.document.paintLine(px, py, px, py, this.activeColor, this.size, this.opacity, this.tool == PaintTool.ERASER, this.mirrorX))
        {
            this.uploadGpu();
        }

        return true;
    }

    private boolean handleDrag(int px, int py, boolean altEyedropper)
    {
        if (px < 0 || py < 0 || px >= this.document.width || py >= this.document.height)
        {
            return false;
        }

        if (altEyedropper || this.tool == PaintTool.EYEDROPPER)
        {
            int sampled = this.document.sampleColor(px, py);

            if ((sampled >>> 24) > 0)
            {
                this.activeColor = sampled;
                this.colorPicker.setColor(sampled);
            }

            return true;
        }

        if (this.tool == PaintTool.FILL)
        {
            return true;
        }

        int sx = this.lastPx < 0 ? px : this.lastPx;
        int sy = this.lastPy < 0 ? py : this.lastPy;

        this.lastPx = px;
        this.lastPy = py;

        if (this.document.paintLine(sx, sy, px, py, this.activeColor, this.size, this.opacity, this.tool == PaintTool.ERASER, this.mirrorX))
        {
            this.uploadGpu();
        }

        return true;
    }

    private void handleRelease()
    {
        this.lastPx = -1;
        this.lastPy = -1;
        this.document.endStroke();
    }

    private int mapX(int modelPx)
    {
        if (this.model == null || this.model.textureWidth <= 0 || this.model.textureWidth == this.document.width)
        {
            return modelPx;
        }

        return Math.max(0, Math.min(this.document.width - 1, modelPx * this.document.width / this.model.textureWidth));
    }

    private int mapY(int modelPy)
    {
        if (this.model == null || this.model.textureHeight <= 0 || this.model.textureHeight == this.document.height)
        {
            return modelPy;
        }

        return Math.max(0, Math.min(this.document.height - 1, modelPy * this.document.height / this.model.textureHeight));
    }

    @Override
    public boolean onPaintPress(int pixelX, int pixelY, boolean altEyedropper)
    {
        return this.handlePress(this.mapX(pixelX), this.mapY(pixelY), altEyedropper);
    }

    @Override
    public boolean onPaintDrag(int pixelX, int pixelY, boolean altEyedropper)
    {
        return this.handleDrag(this.mapX(pixelX), this.mapY(pixelY), altEyedropper);
    }

    @Override
    public void onPaintRelease()
    {
        this.handleRelease();
    }

    @Override
    public PaintDocument getDocument()
    {
        return this.document;
    }

    @Override
    public boolean isShowGrid()
    {
        return this.showGrid;
    }

    @Override
    public void toggleShowGrid()
    {
        this.showGrid = !this.showGrid;
        this.modelPanel.renderer.setTexelGrid(this.showGrid);
    }

    @Override
    public boolean isShowUVWireframe()
    {
        return this.showUVWireframe;
    }

    @Override
    public void toggleShowUVWireframe()
    {
        this.showUVWireframe = !this.showUVWireframe;
    }

    @Override
    public boolean isMirrorX()
    {
        return this.mirrorX;
    }

    @Override
    public void toggleMirrorX()
    {
        this.mirrorX = !this.mirrorX;
        this.mirrorToggle.setValue(this.mirrorX);
    }

    @Override
    public boolean on2DPress(int px, int py, boolean altEyedropper)
    {
        return this.handlePress(px, py, altEyedropper);
    }

    @Override
    public boolean on2DDrag(int px, int py, boolean altEyedropper)
    {
        return this.handleDrag(px, py, altEyedropper);
    }

    @Override
    public void on2DRelease()
    {
        this.handleRelease();
    }

    @Override
    public PaintTool getTool()
    {
        return this.tool;
    }

    @Override
    public void setTool(PaintTool tool)
    {
        this.tool = tool;
    }

    @Override
    public void openTemplateMenu()
    {
        this.getContext().replaceContextMenu((menu) ->
        {
            for (SkinTemplates template : SkinTemplates.values())
            {
                menu.action(Icons.POSE, template.label, () -> this.applyTemplate(template));
            }

            menu.action(Icons.REFRESH, UIKeys.MODEL_EDITOR_PAINT_RELOAD_DISK, () ->
            {
                if (this.instance != null && this.instance.getTexture() != null)
                {
                    BBSModClient.getTextures().delete(this.instance.getTexture());
                    this.fill(this.instance);
                }
            });
        });
    }

    @Override
    public boolean canUndo()
    {
        return this.document.canUndo();
    }

    @Override
    public boolean canRedo()
    {
        return this.document.canRedo();
    }

    @Override
    public void onToolbarUndo()
    {
        if (this.undo())
        {
            UIUtils.playClick();
        }
    }

    @Override
    public void onToolbarRedo()
    {
        if (this.redo())
        {
            UIUtils.playClick();
        }
    }

    @Override
    public void onToolbarSave()
    {
        this.saveTexture();
        UIUtils.playClick();
    }

    private class LayerList extends UIList<PaintLayer>
    {
        public LayerList()
        {
            super((list) ->
            {
                if (!list.isEmpty())
                {
                    PaintLayer picked = list.get(0);
                    int idx = UIPaintEditor.this.document.layers.indexOf(picked);

                    if (idx >= 0)
                    {
                        UIPaintEditor.this.document.activeIndex = idx;
                        UIPaintEditor.this.layerOpacity.setValue(Math.round(picked.opacity * 100F));
                    }
                }
            });

            this.scroll.scrollItemSize = LAYER_ROW_H;
            this.background();
        }

        @Override
        protected boolean pressItem(int index, UIContext context)
        {
            PaintLayer layer = this.visible().get(index);
            int rightEdge = this.area.ex() - 4;
            int eyeX = rightEdge - 16;

            if (context.mouseX >= eyeX && context.mouseX < rightEdge)
            {
                int docIndex = UIPaintEditor.this.document.layers.indexOf(layer);

                UIPaintEditor.this.document.setLayerVisible(docIndex, !layer.visible);
                UIPaintEditor.this.uploadGpu();

                return true;
            }

            return super.pressItem(index, context);
        }

        @Override
        protected void renderElementPart(UIContext context, PaintLayer layer, int i, int x, int y, boolean hover, boolean selected)
        {
            FontRenderer font = context.batcher.getFont();
            int h = this.rowHeight();
            int textX = x + 6;
            int eyeX = this.area.ex() - 20;
            int textColor = layer.visible ? RowStyle.textColor(hover || selected) : Colors.setA(Colors.WHITE, 0.4F);
            String label = font.limitToWidth(layer.name + " (" + Math.round(layer.opacity * 100F) + "%)", eyeX - textX - 4);

            context.batcher.textShadow(label, textX, y + (h - font.getHeight()) / 2, textColor);

            Icon eye = layer.visible ? Icons.VISIBLE : Icons.INVISIBLE;
            int eyeColor = layer.visible ? Colors.setA(Colors.WHITE, 0.8F) : 0xFFFF6E6E;

            context.batcher.icon(eye, eyeColor, eyeX, y + (h - 16) / 2);
        }
    }
}
