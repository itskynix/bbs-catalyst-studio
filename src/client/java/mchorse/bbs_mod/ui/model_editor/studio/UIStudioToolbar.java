package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.EnumMap;
import java.util.Map;

/**
 * Top modeling toolbar above the 3D viewport with Blockbench-style tools,
 * quick modeling actions, and viewport display toggles.
 */
public class UIStudioToolbar extends UIElement
{
    public static final int HEIGHT = 26;
    public static final int CLASSIC_HEIGHT = 20;

    public static int height()
    {
        return ClassicTheme.on() ? CLASSIC_HEIGHT : HEIGHT;
    }

    private final Host host;
    private final Map<StudioTool, UIIcon> toolButtons = new EnumMap<>(StudioTool.class);

    private final UIIcon addCube;
    private final UIIcon addBone;
    private final UIIcon duplicate;
    private final UIIcon mirrorX;
    private final UIIcon centerPivot;
    private final UIIcon delete;
    private final UIIcon autoRig;
    private final UIIcon importBBModel;
    private final UIIcon exportBBModel;
    private final UIIcon skeletonToggle;
    private final UIIcon outlinesToggle;
    private UIElement[] groups = new UIElement[0];
    private UIElement leftGroup;
    private UIElement centerGroup;
    private UIElement rightGroup;
    private boolean classicApplied;

    public interface Host
    {
        StudioTool getTool();

        void setTool(StudioTool tool);

        boolean hasSelection();

        boolean hasBoneTarget();

        boolean isShowSkeleton();

        void toggleShowSkeleton();

        boolean isShowOutlines();

        void toggleShowOutlines();

        void onToolbarAddCube();

        void onToolbarAddBone();

        void onToolbarDuplicate();

        void onToolbarMirrorX();

        void onToolbarCenterPivot();

        void onToolbarDelete();

        void onToolbarAutoRig();

        void onToolbarImportBBModel();

        void onToolbarExportBBModel();
    }

    public UIStudioToolbar(Host host)
    {
        this.host = host;

        int size = UIConstants.ICON_SIZE;
        UIElement left = new UIElement();

        left.row(2).height(size);

        for (StudioTool tool : StudioTool.values())
        {
            UIIcon btn = new UIIcon(tool.icon, (b) -> this.host.setTool(tool));

            btn.wh(size, size);
            btn.tooltip(tool.label);
            btn.highlight(() -> this.host.getTool() == tool, Direction.BOTTOM);
            this.toolButtons.put(tool, btn);
            left.add(btn);
        }

        this.addCube = new UIIcon(Icons.BLOCK, (b) -> this.host.onToolbarAddCube());
        this.addCube.tooltip(UIKeys.MODEL_EDITOR_MODEL_CUBE_ADD);

        this.addBone = new UIIcon(Icons.POSE, (b) -> this.host.onToolbarAddBone());
        this.addBone.tooltip(UIKeys.MODEL_EDITOR_MODEL_GROUP_ADD);

        this.duplicate = new UIIcon(Icons.DUPE, (b) -> this.host.onToolbarDuplicate());
        this.duplicate.tooltip(UIKeys.MODEL_EDITOR_MODEL_DUPLICATE);

        this.mirrorX = new UIIcon(Icons.FLIP_HORIZONTAL, (b) -> this.host.onToolbarMirrorX());
        this.mirrorX.tooltip(UIKeys.MODEL_EDITOR_STUDIO_MIRROR_X);

        this.centerPivot = new UIIcon(Icons.SPHERE, (b) -> this.host.onToolbarCenterPivot());
        this.centerPivot.tooltip(UIKeys.MODEL_EDITOR_STUDIO_CENTER_PIVOT);

        this.delete = new UIIcon(Icons.REMOVE, (b) -> this.host.onToolbarDelete());
        this.delete.tooltip(UIKeys.MODEL_EDITOR_MODEL_REMOVE);

        UIElement center = UI.strip(size, this.addCube, this.addBone, this.duplicate, this.mirrorX, this.centerPivot, this.delete);

        this.autoRig = new UIIcon(Icons.WRENCH, (b) -> this.host.onToolbarAutoRig());
        this.autoRig.wh(size, size);
        this.autoRig.tooltip(UIKeys.MODEL_EDITOR_STUDIO_AUTO_RIG);

        this.importBBModel = new UIIcon(Icons.UPLOAD, (b) -> this.host.onToolbarImportBBModel());
        this.importBBModel.wh(size, size);
        this.importBBModel.tooltip(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_IMPORT);

        this.exportBBModel = new UIIcon(Icons.DOWNLOAD, (b) -> this.host.onToolbarExportBBModel());
        this.exportBBModel.wh(size, size);
        this.exportBBModel.tooltip(UIKeys.MODEL_EDITOR_STUDIO_BBMODEL_EXPORT);

        this.skeletonToggle = new UIIcon(Icons.LIMB, (b) -> this.host.toggleShowSkeleton());
        this.skeletonToggle.wh(size, size);
        this.skeletonToggle.highlight(this.host::isShowSkeleton, Direction.BOTTOM);
        this.skeletonToggle.tooltip(UIKeys.MODEL_EDITOR_STUDIO_TOGGLE_SKELETON);

        this.outlinesToggle = new UIIcon(Icons.FULLSCREEN, (b) -> this.host.toggleShowOutlines());
        this.outlinesToggle.wh(size, size);
        this.outlinesToggle.highlight(this.host::isShowOutlines, Direction.BOTTOM);
        this.outlinesToggle.tooltip(UIKeys.MODEL_EDITOR_STUDIO_TOGGLE_OUTLINES);

        UIElement right = UI.strip(size, this.autoRig, this.importBBModel, this.exportBBModel, this.skeletonToggle, this.outlinesToggle);

        left.relative(this).x(6).y(0.5F).anchor(0F, 0.5F).w(size * StudioTool.values().length + (StudioTool.values().length - 1) * 2);
        center.relative(this).x(0.5F).y(0.5F).anchor(0.5F, 0.5F).w(size * 6);
        right.relative(this).x(1F, -6).y(0.5F).anchor(1F, 0.5F).w(size * 5 + 8);

        this.leftGroup = left;
        this.centerGroup = center;
        this.rightGroup = right;
        this.groups = new UIElement[] {left, center, right};
        this.delete.hoverColor = 0xFFFF5470;
        this.add(left, center, right);
    }

    public void syncState()
    {
        boolean hasSel = this.host.hasSelection();
        boolean hasBone = this.host.hasBoneTarget();

        this.addCube.setEnabled(hasBone);
        this.duplicate.setEnabled(hasSel);
        this.mirrorX.setEnabled(hasSel);
        this.centerPivot.setEnabled(hasSel);
        this.delete.setEnabled(hasSel);
    }

    private void syncClassic()
    {
        boolean classic = ClassicTheme.on();

        if (classic == this.classicApplied)
        {
            return;
        }

        this.classicApplied = classic;

        int size = UIConstants.ICON_SIZE;
        int tools = StudioTool.values().length;

        if (classic)
        {
            this.leftGroup.relative(this).x(4).y(0.5F).anchor(0F, 0.5F).w(size * tools + (tools - 1) * 2);
            this.centerGroup.relative(this).x(4 + size * tools + (tools - 1) * 2 + 8).y(0.5F).anchor(0F, 0.5F).w(size * 6);
            this.rightGroup.relative(this).x(1F, -4).y(0.5F).anchor(1F, 0.5F).w(size * 5 + 8);
        }
        else
        {
            this.leftGroup.relative(this).x(6).y(0.5F).anchor(0F, 0.5F).w(size * tools + (tools - 1) * 2);
            this.centerGroup.relative(this).x(0.5F).y(0.5F).anchor(0.5F, 0.5F).w(size * 6);
            this.rightGroup.relative(this).x(1F, -6).y(0.5F).anchor(1F, 0.5F).w(size * 5 + 8);
        }

        this.resize();
    }

    @Override
    public void render(UIContext context)
    {
        this.syncClassic();

        if (ClassicTheme.on())
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xff181818);

            super.render(context);

            return;
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
        context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), Colors.setA(Colors.WHITE, 0.1F));

        for (UIElement group : this.groups)
        {
            int gx = group.area.x - 4;
            int gy = this.area.y + 2;
            int gx2 = group.area.ex() + 4;
            int gy2 = this.area.ey() - 3;

            context.batcher.box(gx, gy, gx2, gy2, 0x38000000);
            context.batcher.outline(gx, gy, gx2, gy2, Colors.setA(Colors.WHITE, 0.08F));
        }


        super.render(context);
    }
}
