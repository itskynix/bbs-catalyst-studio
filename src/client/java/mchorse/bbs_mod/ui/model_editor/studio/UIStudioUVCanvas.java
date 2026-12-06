package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.CubeFace;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelUV;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UICanvasEditor;
import mchorse.bbs_mod.ui.model_editor.ModelFaces;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * Interactive 2D UV canvas supporting both Box UV footprint dragging and
 * Per-Face UV corner/body dragging, with pixel grid and multi-cube overview.
 */
public class UIStudioUVCanvas extends UICanvasEditor
{
    private static final int HANDLE_TOLERANCE = 5;
    private static final int MOVE_HANDLE = 4;
    private static final int BOX_HANDLE = 5;

    private static final int[] FACE_COLORS = {
        0xFFFF5555,
        0xFF55FFFF,
        0xFF5599FF,
        0xFF55EE77,
        0xFFFFDD55,
        0xFFCC77FF
    };

    private final Host host;

    private ModelInstance instance;
    private Model model;
    private ModelCube cube;
    private boolean boxMode;

    private int sheetWidth = -1;
    private int sheetHeight = -1;

    private int handle = -1;
    private float startX1;
    private float startY1;
    private float startX2;
    private float startY2;

    public interface Host
    {
        CubeFace getSelectedFace();

        void onPickFace(CubeFace face);

        void onBeginUVDrag();

        void onDragBoxUV(int u, int v);

        void onDragFaceUV(CubeFace face, float x1, float y1, float x2, float y2);

        void onEndUVDrag();
    }

    public UIStudioUVCanvas(Host host)
    {
        this.host = host;

        this.removeAll();
    }

    public void fill(ModelInstance instance, Model model, ModelCube cube, boolean boxMode)
    {
        this.instance = instance;
        this.model = model;
        this.cube = cube;
        this.boxMode = boxMode;

        int width = model == null ? 0 : model.textureWidth;
        int height = model == null ? 0 : model.textureHeight;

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

        this.handle = -1;

        if (this.mouse != 0 || this.cube == null)
        {
            return;
        }

        if (this.boxMode)
        {
            Area box = this.boxUVArea(this.cube);

            if (box != null && box.isInside(context.mouseX, context.mouseY))
            {
                this.host.onBeginUVDrag();
                this.handle = BOX_HANDLE;
                this.startX1 = this.boxMinU(this.cube);
                this.startY1 = this.boxMinV(this.cube);
            }

            return;
        }

        ModelUV uv = this.cube.getUV(this.host.getSelectedFace());
        int corner = this.handleAt(uv, context.mouseX, context.mouseY);

        if (corner >= 0)
        {
            this.host.onBeginUVDrag();
            this.grab(uv, corner);

            return;
        }

        CubeFace found = this.faceAt(context.mouseX, context.mouseY);

        if (found != null)
        {
            this.host.onPickFace(found);
            this.host.onBeginUVDrag();
            this.grab(this.cube.getUV(found), MOVE_HANDLE);
        }
    }

    private void grab(ModelUV uv, int handle)
    {
        this.handle = handle;
        this.startX1 = uv.sx();
        this.startY1 = uv.sy();
        this.startX2 = uv.ex();
        this.startY2 = uv.ey();
    }

    @Override
    protected void dragging(UIContext context)
    {
        super.dragging(context);

        if (!this.dragging || this.mouse != 0 || this.handle < 0 || this.cube == null)
        {
            return;
        }

        float dx = (context.mouseX - this.lastX) / (float) this.scaleX.getZoom();
        float dy = (context.mouseY - this.lastY) / (float) this.scaleY.getZoom();

        if (Window.isShiftPressed())
        {
            if (Math.abs(dx) > Math.abs(dy))
            {
                dy = 0F;
            }
            else
            {
                dx = 0F;
            }
        }

        if (this.handle == BOX_HANDLE)
        {
            this.host.onDragBoxUV(Math.round(this.startX1 + dx), Math.round(this.startY1 + dy));

            return;
        }

        float x1 = this.startX1;
        float y1 = this.startY1;
        float x2 = this.startX2;
        float y2 = this.startY2;

        if (this.handle == MOVE_HANDLE)
        {
            x1 += dx;
            x2 += dx;
            y1 += dy;
            y2 += dy;
        }
        else
        {
            if (this.handle == 0 || this.handle == 3)
            {
                x1 += dx;
            }
            else
            {
                x2 += dx;
            }

            if (this.handle == 0 || this.handle == 1)
            {
                y1 += dy;
            }
            else
            {
                y2 += dy;
            }
        }

        this.host.onDragFaceUV(this.host.getSelectedFace(), Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2));
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.handle >= 0)
        {
            this.handle = -1;
            this.host.onEndUVDrag();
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
        return this.model != null && this.sheetWidth > 0 && this.sheetHeight > 0;
    }

    @Override
    protected void renderCanvasFrame(UIContext context)
    {
        Area sheet = this.calculate(-this.w / 2, -this.h / 2, this.w / 2, this.h / 2);

        if (this.instance != null && this.instance.getTexture() != null)
        {
            context.batcher.fullTexturedBox(context.render.getTextures().getTexture(this.instance.getTexture()), sheet.x, sheet.y, sheet.w, sheet.h);
        }

        this.renderPixelGrid(context);
        this.renderOtherCubesOverview(context);

        if (this.cube == null)
        {
            return;
        }

        if (this.boxMode)
        {
            this.renderBoxFaces(context);

            return;
        }

        this.renderPerFaceUVs(context);
    }

    private void renderPixelGrid(UIContext context)
    {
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

    private void renderOtherCubesOverview(UIContext context)
    {
        for (ModelGroup group : this.model.getOrderedGroups())
        {
            for (ModelCube other : group.cubes)
            {
                if (other == this.cube)
                {
                    continue;
                }

                for (CubeFace face : ModelFaces.ALL)
                {
                    ModelUV uv = other.getUV(face);

                    if (uv == null)
                    {
                        continue;
                    }

                    Area box = this.box(uv);

                    context.batcher.outline(box.x, box.y, box.ex(), box.ey(), 0x33FFFFFF);
                }
            }
        }
    }

    private void renderBoxFaces(UIContext context)
    {
        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV uv = this.cube.getUV(face);

            if (uv == null)
            {
                continue;
            }

            Area box = this.box(uv);
            int color = FACE_COLORS[face.ordinal()];

            context.batcher.normalizedBox(box.x, box.y, box.ex(), box.ey(), Colors.setA(color, 0.28F));
            context.batcher.outline(box.x, box.y, box.ex(), box.ey(), Colors.setA(color, 0.85F));
        }

        Area outer = this.boxUVArea(this.cube);

        if (outer != null)
        {
            int accent = Colors.A100 | BBSSettings.primaryColor.get();

            context.batcher.outline(outer.x, outer.y, outer.ex(), outer.ey(), accent);
        }
    }

    private void renderPerFaceUVs(UIContext context)
    {
        CubeFace picked = this.host.getSelectedFace();
        ModelUV pickedUV = this.cube.getUV(picked);
        boolean hovering = !this.dragging && this.area.isInside(context);
        int hoveredCorner = hovering ? this.handleAt(pickedUV, context.mouseX, context.mouseY) : -1;
        CubeFace hovered = !hovering ? null : hoveredCorner >= 0 ? picked : this.faceAt(context.mouseX, context.mouseY);

        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV other = this.cube.getUV(face);

            if (other == null || face == picked)
            {
                continue;
            }

            Area box = this.box(other);
            int color = FACE_COLORS[face.ordinal()];
            boolean lit = face == hovered;

            context.batcher.normalizedBox(box.x, box.y, box.ex(), box.ey(), Colors.setA(color, lit ? 0.35F : 0.18F));
            context.batcher.outline(box.x, box.y, box.ex(), box.ey(), Colors.setA(color, lit ? 0.9F : 0.45F));
        }

        if (pickedUV == null)
        {
            return;
        }

        Area box = this.box(pickedUV);
        int accent = Colors.A100 | BBSSettings.primaryColor.get();

        context.batcher.normalizedBox(box.x, box.y, box.ex(), box.ey(), Colors.setA(accent, hovered == picked && hoveredCorner < 0 ? 0.42F : 0.25F));
        context.batcher.outline(box.x, box.y, box.ex(), box.ey(), accent);

        for (int i = 0; i < 4; i++)
        {
            Area at = this.corner(pickedUV, i);
            int size = i == hoveredCorner ? 4 : 3;

            context.batcher.box(at.x - size, at.y - size, at.x + size, at.y + size, Colors.WHITE);
            context.batcher.box(at.x - size + 1, at.y - size + 1, at.x + size - 1, at.y + size - 1, i == hoveredCorner ? Colors.WHITE : accent);
        }
    }

    private int handleAt(ModelUV uv, int mouseX, int mouseY)
    {
        if (uv == null)
        {
            return -1;
        }

        for (int i = 0; i < 4; i++)
        {
            Area at = this.corner(uv, i);

            if (Math.abs(at.x - mouseX) <= HANDLE_TOLERANCE && Math.abs(at.y - mouseY) <= HANDLE_TOLERANCE)
            {
                return i;
            }
        }

        return -1;
    }

    private CubeFace faceAt(int mouseX, int mouseY)
    {
        CubeFace found = null;
        int smallest = Integer.MAX_VALUE;

        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV uv = this.cube.getUV(face);
            Area box = uv == null ? null : this.box(uv);

            if (box == null || !box.isInside(mouseX, mouseY))
            {
                continue;
            }

            int size = box.w * box.h;

            if (size < smallest)
            {
                smallest = size;
                found = face;
            }
        }

        return found;
    }

    private Area boxUVArea(ModelCube cube)
    {
        int minU = this.boxMinU(cube);
        int minV = this.boxMinV(cube);
        int bw = AutoUVPacker.boxWidth(cube);
        int bh = AutoUVPacker.boxHeight(cube);

        return new Area(this.calculate(minU - this.w / 2, minV - this.h / 2, minU + bw - this.w / 2, minV + bh - this.h / 2));
    }

    private int boxMinU(ModelCube cube)
    {
        float min = Float.POSITIVE_INFINITY;

        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV uv = cube.getUV(face);

            if (uv != null)
            {
                min = Math.min(min, Math.min(uv.sx(), uv.ex()));
            }
        }

        return Float.isFinite(min) ? Math.round(min) : 0;
    }

    private int boxMinV(ModelCube cube)
    {
        float min = Float.POSITIVE_INFINITY;

        for (CubeFace face : ModelFaces.ALL)
        {
            ModelUV uv = cube.getUV(face);

            if (uv != null)
            {
                min = Math.min(min, Math.min(uv.sy(), uv.ey()));
            }
        }

        return Float.isFinite(min) ? Math.round(min) : 0;
    }

    private Area box(ModelUV uv)
    {
        return new Area(this.calculate(
            Math.round(Math.min(uv.sx(), uv.ex())) - this.w / 2,
            Math.round(Math.min(uv.sy(), uv.ey())) - this.h / 2,
            Math.round(Math.max(uv.sx(), uv.ex())) - this.w / 2,
            Math.round(Math.max(uv.sy(), uv.ey())) - this.h / 2
        ));
    }

    private Area corner(ModelUV uv, int index)
    {
        float x = index == 0 || index == 3 ? uv.sx() : uv.ex();
        float y = index == 0 || index == 1 ? uv.sy() : uv.ey();

        return new Area(this.calculate(
            Math.round(x) - this.w / 2,
            Math.round(y) - this.h / 2,
            Math.round(x) - this.w / 2,
            Math.round(y) - this.h / 2
        ));
    }
}
