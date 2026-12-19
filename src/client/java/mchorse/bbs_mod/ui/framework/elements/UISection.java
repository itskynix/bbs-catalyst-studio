package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.ui.utils.resizers.ChildResizer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;

import java.util.Map;
import java.util.function.Consumer;

public class UISection extends UIElement
{
    private static final int HEADER_HEIGHT = 10;
    private static final int ARROW_SIZE = 8;
    private static final int ICON_WIDTH = 20;
    private static final int PADDING = 4;

    private static final Area HEADER = new Area();
    private static final Area HOVER = new Area();

    public UILabel title;
    public UIElement fields;

    private boolean expanded = true;
    private Consumer<UISection> callback;

    public UISection()
    {
        this(IKey.EMPTY);
    }

    public UISection(IKey title)
    {
        super();

        this.title = new UILabel(title)
        {
            @Override
            public void render(UIContext context)
            {
                UISection.this.renderHeader(context, this);
            }
        };
        this.title.h(HEADER_HEIGHT);

        this.fields = new UIElement();
        this.fields.column().stretch().vertical().height(20);

        this.column(UIConstants.MARGIN).stretch().vertical().padding(PADDING);
        this.add(this.title, this.fields);
    }

    public UISection title(IKey title)
    {
        this.title.label = title;

        return this;
    }

    public UISection onToggle(Consumer<UISection> callback)
    {
        this.callback = this.callback == null ? callback : this.callback.andThen(callback);

        return this;
    }

    public UISection remember(Map<String, Boolean> folds, String key, boolean defaultExpanded)
    {
        this.setExpanded(folds.getOrDefault(key, defaultExpanded));

        return this.onToggle((section) -> folds.put(key, section.isExpanded()));
    }

    public boolean isExpanded()
    {
        return this.expanded;
    }

    public void toggle()
    {
        this.setExpanded(!this.expanded);
    }

    public void setExpanded(boolean expanded)
    {
        if (this.expanded == expanded)
        {
            return;
        }

        this.expanded = expanded;

        if (expanded)
        {
            this.add(this.fields);
        }
        else
        {
            this.fields.removeFromParent();
        }

        if (this.callback != null)
        {
            this.callback.accept(this);
        }

        this.resizeParent();
    }

    public void resizeParent()
    {
        UIElement parent = this.getParent();

        if (parent == null)
        {
            return;
        }

        while (parent.getParent() != null && parent.resizer() instanceof ChildResizer)
        {
            parent = parent.getParent();
        }

        parent.resize();
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.raisedSurface());

        if (!MinecraftTheme.on() && !ClassicTheme.on() && this.headerArea().isInside(context))
        {
            Area header = this.headerArea();

            RowStyle.hover(context.batcher, header.x, header.y, header.w, header.h, 0);
        }

        boolean lightInputs = BBSSettings.lightInputs;

        BBSSettings.lightInputs = false;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = lightInputs;
        }
    }

    private void renderHeader(UIContext context, UILabel title)
    {
        Area header = title.area;

        HEADER.set(header.x, header.y, header.w, header.h + 1);

        if (ClassicTheme.on())
        {
            HEADER.set(header.x - 2, header.y - 2, header.w + 4, header.h + 5);
            ClassicTheme.button(context.batcher, HEADER, false, this.headerArea().isInside(context));
            HEADER.set(header.x + 3, header.y, header.w - 6, header.h + 1);
        }
        else if (MinecraftTheme.on())
        {
            HEADER.set(header.x - 2, header.y - 2, header.w + 4, header.h + 5);
            MinecraftTheme.button(context.batcher, HEADER, false, this.headerArea().isInside(context));
            HEADER.set(header.x + 3, header.y, header.w - 6, header.h + 1);
        }

        renderHeader(context, HEADER, title.label, null, this.expanded, title.color);
    }

    private Area headerArea()
    {
        HOVER.set(this.area.x, this.area.y, this.area.w, this.title.area.ey() + PADDING - this.area.y);

        return HOVER;
    }

    public static void renderHeader(UIContext context, Area area, IKey title, Icon icon, Boolean expanded, int color)
    {
        FontRenderer font = context.batcher.getFont();
        int x = area.x;
        int right = area.ex();

        if (icon != null)
        {
            context.batcher.icon(icon, Colors.WHITE, x, area.my(), 0F, 0.5F);
            x += ICON_WIDTH;
        }

        if (expanded != null)
        {
            renderArrow(context, right - ARROW_SIZE / 2F, area.my(), expanded, color);
            right -= ARROW_SIZE + 2;
        }

        String label = font.limitToWidth(title.get(), right - x);

        context.batcher.textShadow(label, x, area.my(font.getHeight()), color);
    }

    public static void renderArrow(UIContext context, float cx, float cy, boolean expanded)
    {
        renderArrow(context, cx, cy, expanded, Colors.WHITE);
    }

    public static void renderArrow(UIContext context, float cx, float cy, boolean expanded, int color)
    {
        MatrixStack matrices = context.batcher.getContext().getMatrices();

        matrices.push();
        matrices.translate(cx, cy, 0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(expanded ? 90F : 0F), 0F, 0F, 0F);
        context.batcher.icon(Icons.ARROW_SMALL, color, 0, 0, 0.5F, 0.5F);
        matrices.pop();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.headerArea().isInside(context))
        {
            this.toggle();

            return true;
        }

        return super.subMouseClicked(context);
    }
}
