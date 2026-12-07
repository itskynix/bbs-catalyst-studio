package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.ui.model_editor.ModelFaces;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;
import org.joml.Vector2i;

/**
 * Interactive 2D pixel-painting canvas displaying the model texture, optional
 * pixel grid and UV wireframe overlay, and hover pixel preview.
 */
public class UIPaintCanvas extends UICanvasEditor
{
    private final Host host;

    private ModelInstance instance;
    private Model model;
    private int sheetWidth = -1;
    private int sheetHeight = -1;
    private boolean painting2D;

    public interface Host
    {
        PaintDocument getDocument();

        boolean isShowUVWireframe();

        boolean isShowGrid();

        boolean isMirrorX();

        boolean on2DPress(int px, int py, boolean altEyedropper);

        boolean on2DDrag(int px, int py, boolean altEyedropper);

        void on2DRelease();
    }

    public UIPaintCanvas(Host host)
    {
        this.host = host;

        this.removeAll();
    }

    public void syncSize(ModelInstance instance, Model model, int width, int height)
    {
        this.instance = instance;
        this.model = model;

        if (width > 0 && height > 0 && (width != this.sheetWidth || height != this.sheetHeight))
        {
            this.sheetWidth = width;
            this.sheetHeight = height;
            this.setSize(width, height);
        }
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        super.subMouseScrolled(context);

        return this.area.isInside(context.mouseX, context.mouseY);
    }

    @Override
    protected void startDragging(UIContext context)
    {
        super.startDragging(context);

        if (this.mouse == 0)
        {
            Vector2i px = this.getHoverPixel(context.mouseX, context.mouseY);

            this.painting2D = true;
            this.host.on2DPress(px.x, px.y, Window.isAltPressed());
        }
    }

    @Override
    protected void dragging(UIContext context)
    {
        super.dragging(context);

        if (this.dragging && this.mouse == 0 && this.painting2D)
        {
            Vector2i px = this.getHoverPixel(context.mouseX, context.mouseY);

            this.host.on2DDrag(px.x, px.y, Window.isAltPressed());
        }
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.painting2D)
        {
            this.painting2D = false;
            this.host.on2DRelease();
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        this.area.render(context.batcher, BBSSettings.deepSurface());
    }

    @Override
    protected boolean shouldDrawCanvas(UIContext context)
    {
        return this.sheetWidth > 0 && this.sheetHeight > 0;
    }

    @Override
    protected void renderCanvasFrame(UIContext context)
    {
        Area sheet = this.calculate(-this.w / 2, -this.h / 2, this.w / 2, this.h / 2);

        if (this.instance != null && this.instance.getTexture() != null)
        {
            Texture texture = context.render.getTextures().getTexture(this.instance.getTexture());

            if (texture != null && texture.isValid())
            {
                context.batcher.fullTexturedBox(texture, sheet.x, sheet.y, sheet.w, sheet.h);
            }
        }
        else
        {
            this.renderDocumentFallback(context);
        }

        this.renderPixelGrid(context);

        if (this.host.isShowUVWireframe() && this.model != null)
        {
            this.renderUVWireframe(context);
        }

        if (this.host.isMirrorX())
        {
            int midX = this.toX(0);

            context.batcher.box(midX, sheet.y, midX + 1, sheet.ey(), 0x8055DDFF);
        }

        if (this.area.isInside(context))
        {
            Vector2i hover = this.getHoverPixel(context.mouseX, context.mouseY);

            if (hover.x >= 0 && hover.y >= 0 && hover.x < this.w && hover.y < this.h)
            {
                this.renderPixelHighlight(context, hover.x, hover.y, Colors.WHITE);

                if (this.host.isMirrorX())
                {
                    this.renderPixelHighlight(context, this.w - 1 - hover.x, hover.y, 0xAA55DDFF);
                }
            }
        }
    }

    private void renderDocumentFallback(UIContext context)
    {
        PaintDocument doc = this.host.getDocument();

        if (doc == null)
        {
            return;
        }

        for (int y = 0; y < doc.height; y++)
        {
            for (int x = 0; x < doc.width; x++)
            {
                int argb = doc.sampleColor(x, y);

                if ((argb >>> 24) == 0)
                {
                    continue;
                }

                Area px = this.pixelArea(x, y);

                context.batcher.box(px.x, px.y, px.ex(), px.ey(), argb);
            }
        }
    }

    private void renderPixelGrid(UIContext context)
    {
        if (!this.host.isShowGrid())
        {
            return;
        }

        double zoom = this.scaleX.getZoom();

        if (zoom < 4D)
        {
            return;
        }

        int lineColor = zoom >= 8D ? 0x24FFFFFF : 0x14FFFFFF;
        int minX = this.toX(-this.w / 2);
        int maxX = this.toX(this.w - this.w / 2);
        int minY = this.toY(-this.h / 2);
        int maxY = this.toY(this.h - this.h / 2);

        for (int gx = 0; gx <= this.w; gx++)
        {
            int sx = this.toX(gx - this.w / 2);

            context.batcher.box(sx, minY, sx + 1, maxY, lineColor);
        }

        for (int gy = 0; gy <= this.h; gy++)
        {
            int sy = this.toY(gy - this.h / 2);

            context.batcher.box(minX, sy, maxX, sy + 1, lineColor);
        }
    }

    private void renderUVWireframe(UIContext context)
    {
        for (ModelGroup group : this.model.getOrderedGroups())
        {
            for (ModelCube cube : group.cubes)
            {
                for (CubeFace face : ModelFaces.ALL)
                {
                    ModelUV uv = cube.getUV(face);

                    if (uv == null)
                    {
                        continue;
                    }

                    Area box = new Area(this.calculate(
                        Math.round(Math.min(uv.sx(), uv.ex())) - this.w / 2,
                        Math.round(Math.min(uv.sy(), uv.ey())) - this.h / 2,
                        Math.round(Math.max(uv.sx(), uv.ex())) - this.w / 2,
                        Math.round(Math.max(uv.sy(), uv.ey())) - this.h / 2
                    ));

                    context.batcher.outline(box.x, box.y, box.ex(), box.ey(), 0x45FFFFFF);
                }
            }
        }
    }

    private void renderPixelHighlight(UIContext context, int px, int py, int color)
    {
        Area box = this.pixelArea(px, py);

        context.batcher.outline(box.x, box.y, box.ex(), box.ey(), color);
    }

    private Area pixelArea(int px, int py)
    {
        return new Area(this.calculate(
            px - this.w / 2,
            py - this.h / 2,
            px + 1 - this.w / 2,
            py + 1 - this.h / 2
        ));
    }
}
