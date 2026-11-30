package mchorse.bbs_mod.ui.film.utils.shader;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.RoundedDraw;
import mchorse.bbs_mod.ui.framework.elements.windows.UIGlassButton;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;
import mchorse.bbs_mod.utils.iris.ShaderMenu;

import java.util.function.Consumer;

public class UIShaderOptionCell extends UIElement
{
    public static final int CELL_HEIGHT = 20;

    private static final int MIN_VALUE_WIDTH = 44;
    private static final int LABEL_PADDING = 6;
    private static final float ADDED_BORDER_LIGHTEN = 0.4F;

    public final ShaderMenu.Cell cell;

    private final Consumer<UIShaderOptionCell> callback;
    private final UIToggle toggle;

    private String label = "";
    private String value;
    private final Double numericValue;
    private boolean added;
    private boolean hover;

    public UIShaderOptionCell(ShaderMenu.Cell cell, Consumer<UIShaderOptionCell> callback)
    {
        this.cell = cell;
        this.callback = callback;

        this.value = cell.type == ShaderMenu.CellType.PROFILE
            ? (cell.profileName == null ? "" : cell.profileName)
            : (cell.currentValue == null ? "" : cell.currentValue);
        this.numericValue = parseNumeric(cell.currentValue);

        this.h(CELL_HEIGHT);

        if (cell.type == ShaderMenu.CellType.OPTION && cell.booleanOption)
        {
            this.toggle = new UIToggle(IKey.constant(""), "true".equals(cell.currentValue), null);
            this.toggle.setEnabled(false);
            this.toggle.relative(this).x(LABEL_PADDING).y(0).w(1F, -LABEL_PADDING * 2).h(1F);

            this.add(this.toggle);
        }
        else
        {
            this.toggle = null;
        }
    }

    private static Double parseNumeric(String value)
    {
        if (value == null)
        {
            return null;
        }

        try
        {
            return Double.parseDouble(value.trim());
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    public UIShaderOptionCell label(String label)
    {
        this.label = label == null ? "" : label;

        if (this.toggle != null)
        {
            this.toggle.label(IKey.constant(this.label));
        }

        return this;
    }

    public UIShaderOptionCell value(String value)
    {
        this.value = value == null ? "" : value;

        return this;
    }

    public UIShaderOptionCell added(boolean added)
    {
        this.added = added;

        return this;
    }

    public boolean isAdded()
    {
        return this.added;
    }

    public boolean isActivatable()
    {
        if (!this.isEnabled())
        {
            return false;
        }

        if (this.cell.type == ShaderMenu.CellType.LINK)
        {
            return true;
        }

        if (this.cell.type == ShaderMenu.CellType.OPTION)
        {
            return this.cell.curvable && !this.added;
        }

        return false;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.isActivatable() && this.area.isInside(context))
        {
            UIUtils.playClick();

            if (this.callback != null)
            {
                this.callback.accept(this);
            }

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.hover = this.area.isInside(context);

        if (this.isActivatable() && this.hover)
        {
            context.requestCursor(GLFW.GLFW_HAND_CURSOR);
        }

        this.renderSkin(context);

        super.render(context);
    }

    private void renderSkin(UIContext context)
    {
        if (this.cell.type == ShaderMenu.CellType.EMPTY)
        {
            return;
        }

        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        Area a = this.area;
        boolean activatable = this.isActivatable();
        boolean lightBackground = activatable || this.added;

        if (lightBackground)
        {
            UIGlassButton.paintGround(context, a, false, activatable && this.hover);
        }
        else
        {
            RoundedDraw.fill(batcher, a.x, a.y, a.ex(), a.ey(), 4, RoundedDraw.ALL, Colors.A50);
        }

        if (this.added)
        {
            RoundedDraw.outline(batcher, a.x, a.y, a.ex(), a.ey(), 4, RoundedDraw.ALL, addedBorderColor());
            RoundedDraw.outline(batcher, a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, 3, RoundedDraw.ALL, addedBorderColor());
        }

        if (this.toggle != null)
        {
            return;
        }

        int textY = a.my(font.getHeight());
        int valueWidth = 0;

        if (this.cell.type == ShaderMenu.CellType.OPTION || this.cell.type == ShaderMenu.CellType.PROFILE)
        {
            valueWidth = Math.max(MIN_VALUE_WIDTH, font.getWidth(this.value) + 8);
            valueWidth = Math.min(valueWidth, a.w - LABEL_PADDING * 2);

            int vx = a.ex() - valueWidth - 2;
            int vy = a.y + 2;
            int vh = a.h - 4;

            int boxColor = this.cell.slider && this.numericValue != null ? BBSSettings.chromeSurface() : Colors.A50;

            batcher.box(vx, vy, vx + valueWidth, vy + vh, boxColor);

            int tx = vx + (valueWidth - font.getWidth(this.value)) / 2;

            batcher.text(this.value, tx, textY, Colors.WHITE, true);
        }
        else if (this.cell.type == ShaderMenu.CellType.LINK)
        {
            String arrow = ">";

            valueWidth = font.getWidth(arrow) + LABEL_PADDING;

            batcher.text(arrow, a.ex() - LABEL_PADDING - font.getWidth(arrow), textY, this.textColor(false), true);
        }

        int labelWidth = a.w - LABEL_PADDING * 2 - valueWidth;

        if (labelWidth > 0)
        {
            boolean nonCurvableOption = this.cell.type == ShaderMenu.CellType.OPTION && !this.cell.curvable;

            batcher.text(font.limitToWidth(this.label, labelWidth), a.x + LABEL_PADDING, textY, this.textColor(nonCurvableOption), true);
        }
    }

    private static int addedBorderColor()
    {
        return Colors.lerp(BBSSettings.primaryColor.get() | Colors.A100, Colors.opaque(Colors.WHITE), ADDED_BORDER_LIGHTEN);
    }

    private int textColor(boolean nonCurvableOption)
    {
        return nonCurvableOption ? Colors.GRAY : Colors.WHITE;
    }
}
