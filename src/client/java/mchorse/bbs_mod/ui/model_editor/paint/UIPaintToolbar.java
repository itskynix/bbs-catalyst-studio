package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Top 26px toolbar above the 3D viewport in Paint / Skin Editor mode.
 */
public class UIPaintToolbar extends UIElement
{
    public static final int HEIGHT = 26;

    private final Host host;
    private final UIIcon undoBtn;
    private final UIIcon redoBtn;
    private final UIIcon saveBtn;

    public interface Host
    {
        PaintTool getTool();

        void setTool(PaintTool tool);

        boolean isMirrorX();

        void toggleMirrorX();

        boolean isShowUVWireframe();

        void toggleShowUVWireframe();

        boolean isShowGrid();

        void toggleShowGrid();

        void openTemplateMenu();

        boolean canUndo();

        boolean canRedo();

        void onToolbarUndo();

        void onToolbarRedo();

        boolean isDirty();

        void onToolbarSave();
    }

    public UIPaintToolbar(Host host)
    {
        this.host = host;

        int size = UIConstants.ICON_SIZE;
        UIElement left = new UIElement();

        left.row(2).height(size);

        for (PaintTool tool : PaintTool.values())
        {
            UIIcon btn = new UIIcon(tool.icon, (b) -> this.host.setTool(tool));

            btn.wh(size, size);
            btn.tooltip(tool.label, Direction.BOTTOM);
            btn.highlight(() -> this.host.getTool() == tool, Direction.BOTTOM);
            left.add(btn);
        }

        UIIcon mirror = new UIIcon(Icons.FLIP_HORIZONTAL, (b) -> this.host.toggleMirrorX());

        mirror.wh(size, size);
        mirror.highlight(this.host::isMirrorX, Direction.BOTTOM);
        mirror.tooltip(UIKeys.MODEL_EDITOR_PAINT_MIRROR_X, Direction.BOTTOM);

        UIIcon wireframe = new UIIcon(Icons.OUTLINE, (b) -> this.host.toggleShowUVWireframe());

        wireframe.wh(size, size);
        wireframe.highlight(this.host::isShowUVWireframe, Direction.BOTTOM);
        wireframe.tooltip(UIKeys.MODEL_EDITOR_PAINT_UV_WIREFRAME, Direction.BOTTOM);

        UIIcon grid = new UIIcon(Icons.CHECKBOARD, (b) -> this.host.toggleShowGrid());

        grid.wh(size, size);
        grid.highlight(this.host::isShowGrid, Direction.BOTTOM);
        grid.tooltip(UIKeys.MODEL_EDITOR_PAINT_GRID, Direction.BOTTOM);

        UIButton templates = new UIButton(UIKeys.MODEL_EDITOR_PAINT_TEMPLATES, (b) -> this.host.openTemplateMenu());

        templates.w(92).h(size);
        templates.tooltip(UIKeys.MODEL_EDITOR_PAINT_TEMPLATES_TIP, Direction.BOTTOM);

        this.saveBtn = new UIIcon(Icons.SAVED, (b) -> this.host.onToolbarSave());
        this.saveBtn.wh(size, size);
        this.saveBtn.tooltip(UIKeys.MODEL_EDITOR_PAINT_SAVE_PNG, Direction.BOTTOM);

        UIElement center = UI.row(4, 0, size, mirror, wireframe, grid, templates, this.saveBtn);

        this.undoBtn = new UIIcon(Icons.UNDO, (b) -> this.host.onToolbarUndo());
        this.undoBtn.wh(size, size);
        this.undoBtn.tooltip(UIKeys.MENU_EDIT_UNDO, Direction.BOTTOM);

        this.redoBtn = new UIIcon(Icons.REDO, (b) -> this.host.onToolbarRedo());
        this.redoBtn.wh(size, size);
        this.redoBtn.tooltip(UIKeys.MENU_EDIT_REDO, Direction.BOTTOM);

        UIElement right = UI.strip(size, this.undoBtn, this.redoBtn);

        left.relative(this).x(6).y(0.5F).anchor(0F, 0.5F).w(size * PaintTool.values().length + 6);
        center.relative(this).x(0.5F).y(0.5F).anchor(0.5F, 0.5F).w(size * 4 + 92 + 16);
        right.relative(this).x(1F, -6).y(0.5F).anchor(1F, 0.5F).w(size * 2);

        this.add(left, center, right);
    }

    public void syncState()
    {
        this.undoBtn.setEnabled(this.host.canUndo());
        this.redoBtn.setEnabled(this.host.canRedo());
        this.saveBtn.setEnabled(this.host.isDirty());
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
        context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), Colors.setA(Colors.WHITE, 0.1F));

        this.syncState();
        super.render(context);
    }
}
