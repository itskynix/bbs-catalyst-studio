package mchorse.bbs_mod.ui.dashboard.textures;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanels;
import mchorse.bbs_mod.ui.dashboard.panels.bar.UIPanelActionBar;
import mchorse.bbs_mod.ui.dashboard.textures.data.Document;
import mchorse.bbs_mod.ui.dashboard.textures.data.TextureAnimation;
import mchorse.bbs_mod.ui.dashboard.textures.frames.UIFramesPanel;
import mchorse.bbs_mod.ui.dashboard.textures.layers.UILayersPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIModelPicker;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UISliderTrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.joml.Vector2i;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public class UITexturePainter extends UIElement
{
    private UITextureEditor editor;

    private static final int TOOL_BAR_W = 20;
    private static final float DEFAULT_OPTIONS_WIDTH = 0.2F;
    private static final float DEFAULT_PREVIEW_WIDTH = 0.3F;
    private static final int MIN_OPTIONS_WIDTH = 140;
    private static final int MAX_BRUSH_SIZE = 1024;
    private static final int DEFAULT_FRAMES_HEIGHT = 90;
    private static final int MIN_FRAMES_HEIGHT = 44;
    private static final int MAX_FRAMES_HEIGHT = 300;

    private static final Map<String, Boolean> SECTION_FOLDS = new HashMap<>();

    public UISliderTrackpad brightness;
    public UITrackpad brushSize;
    public UISliderTrackpad brushSoftness;

    public UIColor primary;
    public UIColor secondary;
    private UIElement colorPickersRow;

    public UIIcon saveIcon;
    public UIIcon resizeIcon;
    public UIIcon extractIcon;
    public UIIcon macrosIcon;
    public UIIcon animationIcon;

    private TexturePaintTool activeTool = TexturePaintTool.BRUSH;
    private TextureStrokeShape activeStrokeShape = TextureStrokeShape.SQUARE;
    private boolean brushBuildUp;

    private TexturePaintTool toolBeforeAltPipette;

    private TexturePaintTool toolBeforeSecondaryEraser;

    private UIScrollView toolBar;
    private UIPanelActionBar actionBar;
    private UIElement editorHost;
    private UIScrollView options;
    private UISplitter optionsDraggable;

    private UIElement optionsHost;
    private UILayersPanel layersPanel;

    private UIIcon toolIconBrush;
    private UIIcon toolIconEraser;
    private UIIcon toolIconMove;
    private UIIcon toolIconFill;
    private UIIcon toolIconPipette;
    private UIIcon toolIconSelection;
    private UIIcon modelPreviewIcon;

    private UIElement modelPreviewHost;
    private UISplitter modelPreviewDraggable;
    private UIModelPreviewPanel modelPreviewPanel;

    private UIElement canvasHost;
    private UIElement framesHost;
    private UIFramesPanel framesPanel;
    private UISplitter framesDraggable;

    private UIElement brushSizeRow;
    private UIElement brushSoftnessRow;
    private UIToggle roundBrushToggle;
    private UIToggle brushBuildUpToggle;
    private UIToggle alphaLockToggle;
    private UIElement eraserOpacityRow;
    private UISliderTrackpad eraserOpacity;

    private UISection animationSection;
    private UITrackpad frametime;
    private UITrackpad frameWidth;
    private UITrackpad frameHeight;

    private UIElement content;
    private final Consumer<Link> saveCallback;

    private BiConsumer<UITextureEditor, Link> renameHandler;

    public UITexturePainter(Consumer<Link> saveCallback)
    {
        this.saveCallback = saveCallback;

        this.content = new UIElement();
        this.content.relative(this).w(1F).h(1F);

        this.buildActions();
        this.buildToolBar();
        this.buildOptions();
        this.buildModelPreviewHost();
        this.buildEditorHost();

        this.content.add(new UIRenderable(this::renderPanelBackground),
            this.toolBar, this.optionsHost, this.modelPreviewHost, this.editorHost, this.optionsDraggable, this.modelPreviewDraggable);
        this.add(this.content);

        this.refreshToolUi();
        this.registerShortcuts();
    }

    public UITexturePainter onRename(BiConsumer<UITextureEditor, Link> renameHandler)
    {
        this.renameHandler = renameHandler;

        return this;
    }

    private void buildActions()
    {
        this.saveIcon = new UIIcon(() ->
        {
            UITextureEditor ed = this.getCurrentEditor();

            return ed != null && ed.isDirty() ? Icons.SAVE : Icons.SAVED;
        }, (b) ->
        {
            if (Window.isShiftPressed())
            {
                this.withEditor(UITextureEditor::saveCurrentTexture);
            }
            else
            {
                this.withEditor(UITextureEditor::openSaveOverlay);
            }
        });
        this.saveIcon.tooltip(UIKeys.TEXTURES_SAVE_TOOLTIP);

        this.resizeIcon = new UIIcon(Icons.FULLSCREEN, (b) -> this.withEditor(UITextureEditor::openResizeOverlay));
        this.resizeIcon.tooltip(UIKeys.TEXTURES_RESIZE);
        this.extractIcon = new UIIcon(Icons.UPLOAD, (b) -> this.withEditor(UITextureEditor::openExtractOverlay));
        this.extractIcon.tooltip(UIKeys.TEXTURES_EXTRACT_FRAMES_TITLE);
        this.modelPreviewIcon = new UIIcon(Icons.POSE, (b) -> this.toggleModelPreview());
        this.modelPreviewIcon.tooltip(UIKeys.TEXTURES_PREVIEW_MODEL);
        this.animationIcon = new UIIcon(Icons.FILM, (b) -> this.withEditor(this::toggleAnimation));
        this.animationIcon.tooltip(UIKeys.TEXTURES_FRAMES_TOGGLE);
        this.macrosIcon = new UIIcon(Icons.WRENCH, (b) -> this.openMacrosMenu());
        this.macrosIcon.tooltip(UIKeys.TEXTURES_MACROS_TOOLTIP);
    }

    private void openMacrosMenu()
    {
        if (this.editor == null)
        {
            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            menu.action(Icons.ERASER, UIKeys.TEXTURES_MACROS_CLEAR, () -> this.withEditor((editor) -> editor.applyMacroToWindow(PixelMacro.CLEAR)));
            menu.action(Icons.FLIP_HORIZONTAL, UIKeys.TEXTURES_MACROS_FLIP_H, () -> this.withEditor((editor) -> editor.applyMacroToWindow(PixelMacro.FLIP_HORIZONTAL)));
            menu.action(Icons.FLIP_VERTICAL, UIKeys.TEXTURES_MACROS_FLIP_V, () -> this.withEditor((editor) -> editor.applyMacroToWindow(PixelMacro.FLIP_VERTICAL)));
        });
    }

    public void installActions(UIPanelActionBar bar)
    {
        this.actionBar = bar;

        bar.action(this.resizeIcon)
            .action(this.extractIcon)
            .action(this.macrosIcon)
            .action(this.animationIcon, this::isAnimated)
            .action(this.modelPreviewIcon, this.modelPreviewHost::isVisible)
            .common(this.saveIcon);
    }

    public void setActionsVisible(boolean visible)
    {
        this.saveIcon.setVisible(visible);
        this.resizeIcon.setVisible(visible);
        this.extractIcon.setVisible(visible);
        this.macrosIcon.setVisible(visible);
        this.animationIcon.setVisible(visible);
        this.modelPreviewIcon.setVisible(visible);

        if (this.actionBar != null)
        {
            this.actionBar.sync();
        }
    }

    private void buildToolBar()
    {
        this.toolBar = new UIScrollView();
        this.toolBar.scroll.cancelScrolling().noScrollbar();
        this.toolBar.scroll.scrollSpeed = 5;
        this.toolBar.relative(this.content).x(1F).anchorX(1F).w(TOOL_BAR_W).h(1F)
            .column(0).scroll().vertical();

        this.toolIconBrush = this.createToolIcon(Icons.BRUSH, UIKeys.TEXTURES_TOOLS_BRUSH, TexturePaintTool.BRUSH);
        this.toolIconEraser = this.createToolIcon(Icons.ERASER, UIKeys.TEXTURES_TOOLS_ERASER, TexturePaintTool.ERASER);
        this.toolIconMove = this.createToolIcon(Icons.ALL_DIRECTIONS, UIKeys.TEXTURES_TOOLS_MOVE, TexturePaintTool.MOVE);
        this.toolIconFill = this.createToolIcon(Icons.BUCKET, UIKeys.TEXTURES_TOOLS_FILL, TexturePaintTool.FILL);
        this.toolIconPipette = this.createToolIcon(Icons.EYEDROPPER, UIKeys.TEXTURES_TOOLS_EYEDROPPER, TexturePaintTool.PIPETTE);
        this.toolIconSelection = this.createToolIcon(Icons.OUTLINE, UIKeys.TEXTURES_TOOLS_SELECTION, TexturePaintTool.SELECTION);

        this.toolBar.add(this.toolIconBrush, this.toolIconEraser, this.toolIconMove,
            this.toolIconFill, this.toolIconPipette, this.toolIconSelection);
    }

    private void toggleModelPreview()
    {
        if (this.modelPreviewHost.isVisible())
        {
            this.closeModelPreview();
        }
        else
        {
            this.openModelPreview();
        }
    }

    private UIIcon createToolIcon(Icon icon, IKey tooltip, TexturePaintTool tool)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.userSelectTool(tool));

        button.highlight(() -> this.activeTool == tool, Direction.RIGHT);

        if (tooltip != null)
        {
            button.tooltip(tooltip, Direction.LEFT);
        }

        return button;
    }

    private void buildOptions()
    {
        this.optionsHost = new UIElement();

        this.optionsDraggable = UISplitter.fraction("texture_painter.options", DEFAULT_OPTIONS_WIDTH, 0F, 0.5F);
        this.optionsDraggable.measure(this.optionsHost, this.content).fromEnd().onChange(() ->
        {
            this.optionsHost.w(this.optionsDraggable.getValue());
            this.content.resize();
            this.optionsDraggable.resize();
        });

        this.optionsHost.relative(this.content).x(1F, -TOOL_BAR_W).anchorX(1F)
            .w(this.optionsDraggable.getValue())
            .minW(MIN_OPTIONS_WIDTH).h(1F);

        this.options = UI.scrollView(UIConstants.MARGIN, UIConstants.SCROLL_PADDING);
        this.options.scroll.cancelScrolling();
        this.options.relative(this.optionsHost).w(1F).h(0.5F);

        this.layersPanel = new UILayersPanel(this);
        this.layersPanel.relative(this.optionsHost).y(0.5F).w(1F).h(0.5F);

        this.optionsHost.add(this.options, this.layersPanel);

        this.optionsDraggable.relative(this.optionsHost).x(0F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);

        this.primary = new UIColor((c) -> {}).noLabel().withAlpha();
        this.primary.direction(Direction.LEFT).h(UIConstants.CONTROL_HEIGHT);
        this.primary.setColor(Colors.A100);
        this.primary.tooltip(UIKeys.TEXTURES_COLOR_PRIMARY);
        this.secondary = new UIColor((c) -> {}).noLabel().withAlpha();
        this.secondary.direction(Direction.LEFT).h(UIConstants.CONTROL_HEIGHT);
        this.secondary.setColor(Colors.WHITE);
        this.secondary.tooltip(UIKeys.TEXTURES_COLOR_SECONDARY);
        this.colorPickersRow = UI.row(UIConstants.MARGIN, this.primary, this.secondary);
        this.colorPickersRow.row().preferred(0).height(UIConstants.CONTROL_HEIGHT);

        this.alphaLockToggle = new UIToggle(UIKeys.TEXTURES_ALPHA_LOCK, false, (b) -> {});
        this.alphaLockToggle.h(UIConstants.CONTROL_HEIGHT);

        this.brightness = new UISliderTrackpad();
        this.brightness.limit(0, 1).setValue(0.7);
        this.brightness.tooltip(UIKeys.TEXTURES_VIEWER_BRIGHTNESS);

        this.brushSize = new UITrackpad((v) -> this.setBrushSize(v.intValue()));
        this.brushSize.integer().limit(1, MAX_BRUSH_SIZE, true).setValue(1);
        this.brushSoftness = new UISliderTrackpad((v) -> {});
        this.brushSoftness.integer().limit(0, 100, true).setValue(0);

        this.brushSizeRow = UI.labelRow(UIKeys.TEXTURES_BRUSH_SIZE, this.brushSize);
        this.brushSoftnessRow = UI.labelRow(UIKeys.TEXTURES_BRUSH_SOFTNESS, this.brushSoftness);
        this.roundBrushToggle = new UIToggle(UIKeys.TEXTURES_BRUSH_SHAPE_CIRCLE, this.activeStrokeShape == TextureStrokeShape.CIRCLE, (b) -> this.setRoundBrushEnabled(b.getValue()));
        this.roundBrushToggle.h(UIConstants.CONTROL_HEIGHT);
        this.brushBuildUpToggle = new UIToggle(UIKeys.TEXTURES_BRUSH_ACCUMULATIVE, this.brushBuildUp, (b) -> this.brushBuildUp = b.getValue());
        this.brushBuildUpToggle.h(UIConstants.CONTROL_HEIGHT);

        this.eraserOpacity = new UISliderTrackpad((v) -> {});
        this.eraserOpacity.limit(0, 100).setValue(100);
        this.eraserOpacityRow = UI.labelRow(UIKeys.TEXTURES_ERASER_OPACITY, this.eraserOpacity);

        this.frametime = new UITrackpad((v) -> this.withEditor((editor) -> editor.setFrametime(v.intValue())));
        this.frametime.limit(1, UIFramesPanel.MAX_TIME).integer();
        this.frameWidth = new UITrackpad((v) -> this.withEditor((editor) ->
        {
            editor.setFrameSize(v.intValue(), (int) this.frameHeight.getValue());
            this.framesPanel.sync();
        }));
        this.frameWidth.limit(1, 4096).integer();
        this.frameHeight = new UITrackpad((v) -> this.withEditor((editor) ->
        {
            editor.setFrameSize((int) this.frameWidth.getValue(), v.intValue());
            this.framesPanel.sync();
        }));
        this.frameHeight.limit(1, 4096).integer();

        this.animationSection = new UISection(UIKeys.TEXTURES_FRAMES_SECTION).remember(SECTION_FOLDS, "animation", true);
        this.animationSection.fields.add(
            UI.labelRow(UIKeys.TEXTURES_FRAMES_FRAMETIME, this.frametime),
            UI.labelRow(UIKeys.TEXTURES_FRAMES_FRAME_WIDTH, this.frameWidth),
            UI.labelRow(UIKeys.TEXTURES_FRAMES_FRAME_HEIGHT, this.frameHeight)
        );
        this.animationSection.setVisible(false);

        this.options.add(
            this.colorPickersRow,
            this.alphaLockToggle,
            UI.labelRow(UIKeys.TEXTURES_VIEWER_BRIGHTNESS, this.brightness),
            this.brushSizeRow,
            this.brushSoftnessRow,
            this.roundBrushToggle,
            this.brushBuildUpToggle,
            this.eraserOpacityRow,
            this.animationSection
        );
    }

    private void buildModelPreviewHost()
    {
        this.modelPreviewHost = new UIElement();
        this.modelPreviewHost.relative(this.content).x(0F).h(1F).w(0);
        this.modelPreviewHost.setVisible(false);

        this.modelPreviewPanel = new UIModelPreviewPanel(this);
        this.modelPreviewPanel.relative(this.modelPreviewHost).w(1F).h(1F);

        this.modelPreviewDraggable = UISplitter.fraction("texture_painter.preview", DEFAULT_PREVIEW_WIDTH, 0.1F, 0.8F);
        this.modelPreviewDraggable.measure(this.content).onChange(() ->
        {
            this.modelPreviewHost.w(this.modelPreviewDraggable.getValue());
            this.content.resize();
            this.modelPreviewDraggable.resize();
        });
        this.modelPreviewDraggable.relative(this.modelPreviewHost).x(1F).y(0.5F).w(6).h(40).anchor(0.5F, 0.5F);
        this.modelPreviewDraggable.setVisible(false);
    }

    private void buildEditorHost()
    {
        this.editorHost = new UIElement();
        this.editorHost.relative(this.modelPreviewHost).x(1F).h(1F)
            .wTo(this.optionsHost.area, 0F, -UIConstants.MARGIN);

        this.framesHost = new UIElement();
        this.framesHost.relative(this.editorHost).y(1F).w(1F).h(0).anchorY(1F);
        this.framesHost.setVisible(false);

        this.framesPanel = new UIFramesPanel(this);
        this.framesPanel.relative(this.framesHost).w(1F).h(1F);
        this.framesHost.add(this.framesPanel);

        this.framesDraggable = UISplitter.pixels("texture_painter.frames", DEFAULT_FRAMES_HEIGHT, MIN_FRAMES_HEIGHT, MAX_FRAMES_HEIGHT);
        this.framesDraggable.measure(this.editorHost).vertical().fromEnd().onChange(() ->
        {
            this.framesHost.h(this.framesDraggable.getPixels());
            this.editorHost.resize();
            this.framesDraggable.resize();
        });
        this.framesDraggable.relative(this.framesHost).x(0.5F).y(0F).w(40).h(6).anchor(0.5F, 0.5F);
        this.framesDraggable.setVisible(false);

        this.canvasHost = new UIElement();
        this.canvasHost.relative(this.editorHost).w(1F).hTo(this.framesHost.area, 0F);

        this.editorHost.add(this.framesHost, this.canvasHost, this.framesDraggable);
    }

    private void registerShortcuts()
    {
        IKey category = UIKeys.TEXTURES_KEYS_CATEGORY;

        this.keys().register(Keys.PIXEL_SWAP, this::swapColors).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_BRUSH, () -> this.userSelectTool(TexturePaintTool.BRUSH)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_ERASER, () -> this.userSelectTool(TexturePaintTool.ERASER)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_MOVE, () -> this.userSelectTool(TexturePaintTool.MOVE)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_FILL, () -> this.userSelectTool(TexturePaintTool.FILL)).inside().category(category);
        this.keys().register(Keys.PIXEL_TOOL_SELECTION, () -> this.userSelectTool(TexturePaintTool.SELECTION)).inside().category(category);
        this.keys().register(Keys.PIXEL_BRUSH_DEC, () -> this.adjustBrushSize(-1)).inside().category(category);
        this.keys().register(Keys.PIXEL_BRUSH_INC, () -> this.adjustBrushSize(1)).inside().category(category);
        this.keys().register(Keys.PIXEL_FRAME_PREV, () -> this.framesPanel.step(-1)).inside().strict().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_NEXT, () -> this.framesPanel.step(1)).inside().strict().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_FIRST, this.framesPanel::first).inside().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_LAST, this.framesPanel::last).inside().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_ADD, () -> this.framesPanel.addFrame(true)).inside().strict().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_ADD_EMPTY, () -> this.framesPanel.addFrame(false)).inside().active(this::isAnimated).category(category);
        this.keys().register(Keys.PIXEL_FRAME_PLAY, this.framesPanel::togglePlaying).inside().active(this::isAnimated).category(category);

        this.keys().register(Keys.UNDO, () -> this.withEditor(UITextureEditor::undo)).inside().active(() -> this.editor != null).category(category);
        this.keys().register(Keys.REDO, () -> this.withEditor(UITextureEditor::redo)).inside().active(() -> this.editor != null).category(category);

        UIElement savePlease = new UIElement().noCulling();

        savePlease.keys().register(Keys.SAVE, () ->
        {
            UIUtils.playClick();
            this.withEditor(UITextureEditor::saveCurrentTexture);
        }).active(() -> this.editor != null && this.isVisible()).category(category);

        this.add(savePlease);
    }

    private void renderPanelBackground(UIContext context)
    {
        this.content.area.render(context.batcher, BBSSettings.baseSurface());

        this.renderChromeSurface(context, this.toolBar.area);
        this.renderChromeSurface(context, this.optionsHost.area);
    }

    private void renderChromeSurface(UIContext context, Area area)
    {
        area.render(context.batcher, BBSSettings.chromeSurface());
    }

    public void openModelPreview()
    {
        UIModelPicker.open(this.getContext(), this.modelPreviewPanel.getModel(), this::openModelPreview);
    }

    public void openModelPreview(String model)
    {
        this.modelPreviewPanel.setModel(model);
        this.modelPreviewHost.add(this.modelPreviewPanel);
        this.modelPreviewHost.w(this.modelPreviewDraggable.getValue());
        this.modelPreviewHost.setVisible(true);
        this.modelPreviewDraggable.setVisible(true);

        this.editorHost.x(1F, UIConstants.MARGIN);
        this.resize();
    }

    public void closeModelPreview()
    {
        this.modelPreviewPanel.removeFromParent();
        this.modelPreviewPanel.cleanUp();
        this.modelPreviewHost.w(0);
        this.modelPreviewHost.setVisible(false);
        this.modelPreviewDraggable.setVisible(false);

        this.editorHost.x(1F);
        this.content.resize();
    }

    private void withEditor(Consumer<UITextureEditor> action)
    {
        UITextureEditor editor = this.getCurrentEditor();

        if (editor != null)
        {
            action.accept(editor);
        }
    }

    private boolean isAnimated()
    {
        return this.editor != null && this.editor.isAnimated();
    }

    private void toggleAnimation(UITextureEditor editor)
    {
        if (!editor.isAnimated())
        {
            this.setAnimated(editor, true);

            return;
        }

        Link link = editor.getTexture();
        File mcmeta = link != null && Link.isAssets(link) ? TextureAnimation.file(BBSMod.getAssetsPath(link.path)) : null;

        if (mcmeta != null && mcmeta.isFile())
        {
            UIConfirmOverlayPanel panel = new UIConfirmOverlayPanel(UIKeys.TEXTURES_FRAMES_DISABLE_TITLE, UIKeys.TEXTURES_FRAMES_DISABLE_MESSAGE, (confirmed) ->
            {
                if (confirmed)
                {
                    this.setAnimated(editor, false);
                }
            });

            UIOverlay.addOverlay(this.getContext(), panel);
        }
        else
        {
            this.setAnimated(editor, false);
        }
    }

    private void setAnimated(UITextureEditor editor, boolean animated)
    {
        editor.setAnimated(animated);
        this.framesPanel.sync();
        this.updateFramesVisibility();
    }

    public void enableAnimation()
    {
        this.withEditor((editor) ->
        {
            if (!editor.isAnimated())
            {
                this.setAnimated(editor, true);
            }
        });
    }

    private void updateFramesVisibility()
    {
        boolean animated = this.isAnimated();

        this.framesHost.h(animated ? this.framesDraggable.getPixels() : 0);
        this.framesHost.setVisible(animated);
        this.framesDraggable.setVisible(animated);
        this.editorHost.resize();

        this.animationSection.setVisible(animated);
        this.syncAnimationSettings();
        this.optionsHost.resize();
    }

    private void syncAnimationSettings()
    {
        Document document = this.editor == null ? null : this.editor.getDocument();

        if (document == null || document.animation == null)
        {
            return;
        }

        this.frametime.setValue(document.animation.frametime);
        this.frameWidth.setValue(document.frameWidth());
        this.frameHeight.setValue(document.frameHeight());
    }

    private void adjustBrushSize(int delta)
    {
        int n = MathUtils.clamp((int) this.brushSize.getValue() + delta, 1, MAX_BRUSH_SIZE);

        if (n == (int) this.brushSize.getValue())
        {
            return;
        }

        this.brushSize.setValue(n);
        this.setBrushSize(n);
    }

    public TexturePaintTool getActiveTexturePaintTool()
    {
        return this.activeTool;
    }

    public TextureStrokeShape getActiveTextureStrokeShape()
    {
        return this.activeStrokeShape;
    }

    public boolean isBrushBuildUpEnabled()
    {
        return this.brushBuildUp;
    }

    private void setActiveTool(TexturePaintTool tool)
    {
        if (this.activeTool == tool)
        {
            return;
        }

        this.activeTool = tool;
        this.refreshToolUi();
    }

    private void userSelectTool(TexturePaintTool tool)
    {
        this.toolBeforeAltPipette = null;
        this.toolBeforeSecondaryEraser = null;
        this.setActiveTool(tool);
    }

    private void setRoundBrushEnabled(boolean value)
    {
        this.activeStrokeShape = value ? TextureStrokeShape.CIRCLE : TextureStrokeShape.SQUARE;
    }

    private void updateAltPipetteHold()
    {
        boolean alt = Window.isAltPressed();

        if (alt && this.toolBeforeAltPipette == null && this.toolBeforeSecondaryEraser == null && this.activeTool != TexturePaintTool.PIPETTE)
        {
            this.toolBeforeAltPipette = this.activeTool;
            this.setActiveTool(TexturePaintTool.PIPETTE);
        }
        else if (!alt && this.toolBeforeAltPipette != null)
        {
            this.setActiveTool(this.toolBeforeAltPipette);
            this.toolBeforeAltPipette = null;
        }
    }

    private void setSecondaryEraser(boolean engage)
    {
        if (engage)
        {
            if (this.toolBeforeSecondaryEraser == null)
            {
                this.toolBeforeSecondaryEraser = this.activeTool;
                this.setActiveTool(TexturePaintTool.ERASER);
            }
        }
        else if (this.toolBeforeSecondaryEraser != null)
        {
            this.setActiveTool(this.toolBeforeSecondaryEraser);
            this.toolBeforeSecondaryEraser = null;
        }
    }

    private void refreshToolUi()
    {
        boolean strokeTool = this.activeTool == TexturePaintTool.BRUSH || this.activeTool == TexturePaintTool.ERASER;
        boolean eraserTool = this.activeTool == TexturePaintTool.ERASER;

        this.brushSizeRow.setVisible(strokeTool);
        this.brushSoftnessRow.setVisible(strokeTool);
        this.roundBrushToggle.setVisible(strokeTool);
        this.brushBuildUpToggle.setVisible(strokeTool);
        this.eraserOpacityRow.setVisible(eraserTool);

        this.optionsHost.resize();
    }

    public UITextureEditor openEditor(Link link)
    {
        Document document = this.loadDocument(link);

        return document == null ? null : this.createEditor(document);
    }

    private UITextureEditor createEditor(Document document)
    {
        UITextureEditor editor = new UITextureEditor();

        editor.setDocument(document);

        return editor;
    }

    private void bind(UITextureEditor editor)
    {
        editor.saveCallback(this.saveCallback);
        editor.renameCallback((newLink) ->
        {
            if (this.renameHandler != null)
            {
                this.renameHandler.accept(editor, newLink);
            }
        });
        editor.colorSupplier(() -> this.primary.picker.color);
        editor.pickColorConsumer((color) -> this.primary.setColor(color.getARGBColor()));
        editor.backgroundSupplier(() -> (float) this.brightness.getValue());
        editor.toolSupplier(this::getActiveTexturePaintTool);
        editor.strokeShapeSupplier(this::getActiveTextureStrokeShape);
        editor.strokeBuildUpSupplier(this::isBrushBuildUpEnabled);
        editor.alphaLockSupplier(() -> this.alphaLockToggle.getValue());
        editor.brushSoftnessSupplier(() -> (float) this.brushSoftness.getValue() / 100.0F);
        editor.eraserOpacitySupplier(() -> (float) this.eraserOpacity.getValue() / 100.0F);
        editor.secondaryEraserToggle(this::setSecondaryEraser);
        editor.frameStepper(this.framesPanel::step);
        editor.layersChangedCallback(() ->
        {
            if (this.layersPanel != null && this.getCurrentEditor() == editor)
            {
                this.layersPanel.updateLayers();
                this.framesPanel.sync();
                this.updateFramesVisibility();
            }
        });
        editor.setBrushSize((int) this.brushSize.getValue());
    }

    public void setEditor(UITextureEditor editor)
    {
        List<IUIElement> hostChildren = this.canvasHost.getChildren();

        if (!hostChildren.isEmpty() && hostChildren.get(0) instanceof UITextureEditor currentInHost)
        {
            this.canvasHost.remove(currentInHost);
        }

        this.editor = editor;

        if (editor != null)
        {
            this.bind(editor);
            editor.removeFromParent();
            this.canvasHost.prepend(editor);
            editor.full(this.canvasHost);
        }

        if (this.layersPanel != null)
        {
            this.layersPanel.setEditor(editor);
        }

        this.framesPanel.setEditor(editor);
        this.updateFramesVisibility();
        this.resize();
    }

    public UITextureEditor getCurrentEditor()
    {
        return this.editor;
    }

    public float getBackgroundBrightness()
    {
        return (float) this.brightness.getValue();
    }

    private Document loadDocument(Link link)
    {
        Document document = this.loadProject(link);

        if (document != null)
        {
            document.animation = TextureAnimation.read(link, document.width, document.height);
        }

        return document;
    }

    private Document loadProject(Link link)
    {
        File datFile = Document.datFile(BBSMod.getAssetsPath(link.path));

        if (datFile.isFile())
        {
            Document document = Document.read(link, datFile);

            if (document != null)
            {
                return document;
            }
        }

        Pixels pixels = loadPixels(link);

        return pixels == null ? null : Document.fromPixels(link, pixels);
    }

    private static Pixels loadPixels(Link link)
    {
        try
        {
            Pixels pixels = BBSModClient.getTextures().getPixels(link);

            if (pixels != null)
            {
                return toRGBA(pixels);
            }
        }
        catch (Exception e)
        {}

        return Texture.pixelsFromTexture(BBSModClient.getTextures().getTexture(link));
    }

    private static Pixels toRGBA(Pixels pixels)
    {
        if (pixels.bits == 4)
        {
            return pixels;
        }

        Pixels rgba = Pixels.fromSize(pixels.width, pixels.height);

        for (int y = 0; y < pixels.height; y++)
        {
            for (int x = 0; x < pixels.width; x++)
            {
                rgba.setColor(x, y, pixels.getColor(x, y));
            }
        }

        pixels.delete();
        rgba.rewindBuffer();

        return rgba;
    }

    private void swapColors()
    {
        int swap = this.primary.picker.color.getARGBColor();

        this.primary.setColor(this.secondary.picker.color.getARGBColor());
        this.secondary.setColor(swap);
    }

    private void setBrushSize(int size)
    {
        UITextureEditor editor = this.getCurrentEditor();
        if (editor != null)
        {
            editor.setBrushSize(size);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.updateAltPipetteHold();

        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = false;
        }

        UITextureEditor editor = this.getCurrentEditor();

        if (editor != null && editor.area.isInside(context) && editor.getPixels() != null)
        {
            this.renderHoverInfo(context, editor);
        }
    }

    private void renderHoverInfo(UIContext context, UITextureEditor editor)
    {
        Document document = editor.getDocument();
        Vector2i hover = editor.getHoverPixel(context.mouseX, context.mouseY);
        int tw = editor.getWidth();
        int th = editor.getHeight();
        int px = tw <= 0 ? 0 : MathUtils.clamp(hover.x - editor.getFrameX(), 0, tw - 1);
        int py = th <= 0 ? 0 : MathUtils.clamp(hover.y - editor.getFrameY(), 0, th - 1);
        Color color = editor.getMergedColor(hover.x, hover.y);

        int r = 0;
        int g = 0;
        int b = 0;
        int a = 0;

        if (color != null)
        {
            r = (int) Math.floor(color.r * 255);
            g = (int) Math.floor(color.g * 255);
            b = (int) Math.floor(color.b * 255);
            a = (int) Math.floor(color.a * 255);
        }

        String size = tw + "x" + th + " (" + px + ", " + py + ")";
        String rgba = "\u00A7cR\u00A7aG\u00A79B\u00A7rA (" + r + ", " + g + ", " + b + ", " + a + ")";
        String[] lines = document != null && document.animation != null
            ? new String[] {size, rgba, UIKeys.TEXTURES_FRAME_COUNTER.format(String.valueOf(editor.getFrame() + 1), String.valueOf(document.animation.frames.size())).get()}
            : new String[] {size, rgba};

        FontRenderer font = context.batcher.getFont();
        int margin = 10;
        int ty = this.canvasHost.area.y + margin;

        for (String line : lines)
        {
            context.batcher.textShadow(line, this.canvasHost.area.ex() - margin - font.getWidth(line), ty);

            ty += font.getHeight() + 2;
        }
    }
}
