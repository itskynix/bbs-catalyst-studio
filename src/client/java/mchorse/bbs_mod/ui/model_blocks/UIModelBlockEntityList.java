package mchorse.bbs_mod.ui.model_blocks;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class UIModelBlockEntityList extends UIList<ModelBlockEntity>
{
    public static final int ROW = 20;

    private static final int ICON_X = 2;
    private static final int TEXT_X = 22;
    private static final int GAP = 6;
    private static final int RIGHT_PADDING = 6;
    private static final int PREVIEW = 40;

    private final Map<ModelBlockEntity, Double> distances = new HashMap<>();

    public UIModelBlockEntityList(Consumer<List<ModelBlockEntity>> callback)
    {
        super(callback);

        this.scroll.scrollItemSize = ROW;
    }

    public void setBlocks(Collection<ModelBlockEntity> blocks)
    {
        this.clear();
        this.add(new ArrayList<>(blocks));
        this.sort();
    }

    private static Vec3d eye()
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera camera = mc.gameRenderer.getCamera();

        if (camera != null)
        {
            return camera.getPos();
        }

        return mc.player == null ? Vec3d.ZERO : mc.player.getPos();
    }

    private double distance(ModelBlockEntity element)
    {
        Double distance = this.distances.get(element);

        return distance == null ? Double.MAX_VALUE : distance;
    }

    @Override
    protected boolean sortElements()
    {
        Vec3d eye = eye();

        this.distances.clear();

        for (ModelBlockEntity element : this.list)
        {
            this.distances.put(element, element.getPos().toCenterPos().distanceTo(eye));
        }

        this.list.sort(Comparator.comparingDouble(this::distance));

        return true;
    }

    @Override
    protected String elementToString(UIContext context, int i, ModelBlockEntity element)
    {
        return element.getName();
    }

    @Override
    protected void renderElementPart(UIContext context, ModelBlockEntity element, int i, int x, int y, boolean hover, boolean selected)
    {
        FontRenderer font = context.batcher.getFont();
        Form form = element.getProperties().getForm();
        BlockPos pos = element.getPos();
        String coords = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();

        String name = form == null ? coords : form.getDisplayName();
        String second = form == null ? "" : coords;
        Double distance = this.distances.get(element);
        String far = distance == null ? "" : UIKeys.MODEL_BLOCKS_DISTANCE.format(Math.round(distance)).get();

        boolean preview = form != null && BBSSettings.listModelPreview.get();
        Icon icon = form == null ? Icons.BLOCK : form.getIcon();
        int muted = Colors.setA(Colors.WHITE, 0.5F);
        int h = this.rowHeight();
        int textY = y + (h - font.getHeight()) / 2 + 1;
        int right = x + this.area.w - RIGHT_PADDING
            - (this.scroll.hasScrollbar() ? this.scroll.getScrollbarWidth() : 0)
            - (preview ? PREVIEW : 0);
        int farW = font.getWidth(far);
        int textX = x + TEXT_X;

        int nameColor = element.getProperties().isEnabled()
            ? RowStyle.textColor(hover || selected)
            : RowStyle.textColor(hover || selected, Colors.GRAY);

        context.batcher.icon(icon, RowStyle.iconColor(hover || selected), x + ICON_X, y + h / 2, 0F, 0.5F);
        context.batcher.text(far, right - farW, textY, muted, false);

        String limited = font.limitToWidth(name, right - farW - GAP - textX);

        context.batcher.text(limited, textX, textY, nameColor, false);

        if (!second.isEmpty())
        {
            int secondX = textX + font.getWidth(limited) + GAP;
            int secondW = right - farW - GAP - secondX;

            if (secondW > font.getWidth("..."))
            {
                context.batcher.text(font.limitToWidth(second, secondW), secondX, textY, muted, false);
            }
        }

        if (preview)
        {
            int previewX = x + this.area.w - PREVIEW
                - (this.scroll.hasScrollbar() ? this.scroll.getScrollbarWidth() : 0);

            int previewY = y + h / 2 - PREVIEW / 2;

            context.batcher.clip(previewX, y, PREVIEW, h, context);

            FormUtilsClient.renderUI(form, context, previewX, previewY, previewX + PREVIEW, previewY + PREVIEW);

            context.batcher.unclip(context);
        }
    }
}
