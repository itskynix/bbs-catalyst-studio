package mchorse.bbs_mod.ui.film.details;

import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.forms.editors.utils.UIFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.StencilMap;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.ui.utils.StencilFormFramebuffer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.GuiState;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public class UIFormBoneView extends UIFormRenderer
{
    private static final int HEIGHT = 170;
    private static final int CLICK_DISTANCE = 3;
    private static final int BACKDROP_ON_LIGHT = 0xcc2a2a2a;

    private final Supplier<String> selected;
    private final BiConsumer<String, Boolean> picker;

    private final StencilFormFramebuffer stencil = new StencilFormFramebuffer();
    private final StencilMap stencilMap = new StencilMap();
    private final Area viewport = new Area();

    private List<String> bones = Collections.emptyList();
    private Pose pose;

    private boolean pressed;
    private int pressX;
    private int pressY;
    private int stencilW;
    private int stencilH;

    public UIFormBoneView(Supplier<String> selected, BiConsumer<String, Boolean> picker)
    {
        this.selected = selected;
        this.picker = picker;
        this.grid = false;

        this.h(HEIGHT);
        this.context((menu) ->
        {
            menu.action(Icons.FONT, L10n.lang("bbs.ui.film.character.bone_names"), BBSSettings.detailsBoneNames.get(), () ->
            {
                BBSSettings.detailsBoneNames.set(!BBSSettings.detailsBoneNames.get());
            });
        });
    }

    public void fill(Form target, List<String> bones, Pose pose)
    {
        this.form = FormUtils.copy(target);
        this.bones = bones;
        this.pose = pose;

        this.reset();
        this.setDistance(2.6F);
        this.stencil.clearPicking();
    }

    public void setForm(Form target)
    {
        this.form = FormUtils.copy(target);
        this.stencil.clearPicking();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            this.pressed = true;
            this.pressX = context.mouseX;
            this.pressY = context.mouseY;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        boolean click = this.pressed && Math.abs(context.mouseX - this.pressX) < CLICK_DISTANCE && Math.abs(context.mouseY - this.pressY) < CLICK_DISTANCE;

        this.pressed = false;

        if (click && this.area.isInside(context))
        {
            String bone = this.getHoveredBone();

            if (bone != null)
            {
                this.picker.accept(bone, Window.isCtrlPressed());
            }
        }

        return super.subMouseReleased(context);
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return Window.isCtrlPressed() && super.subMouseScrolled(context);
    }

    private String getHoveredBone()
    {
        Pair<Form, String> pair = this.stencil.hasPicked() ? this.stencil.getPicked() : null;

        return pair != null && pair.a == this.form && !pair.b.isEmpty() ? pair.b : null;
    }

    @Override
    protected boolean usesBackdrop()
    {
        return false;
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.lightSurfaces() ? BACKDROP_ON_LIGHT : Colors.A50);

        this.ensureStencil();

        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();
        stack.translate(this.area.x - context.globalX(this.area.x), this.area.y - context.globalY(this.area.y), 0F);
        super.render(context);
        stack.pop();

        context.batcher.clip(this.area, context);

        String hovered = this.area.isInside(context) ? this.getHoveredBone() : null;

        if (hovered != null)
        {
            this.stencil.renderPreview(context, this.area);
        }

        Batcher2D.keepWhite++;

        if (BBSSettings.detailsBoneNames.get())
        {
            this.renderNames(context);
        }

        String label = hovered != null ? hovered : this.selected.get();

        if (label != null && !label.isEmpty())
        {
            context.batcher.textShadow(label, this.area.x + 4, this.area.ey() - context.batcher.getFont().getHeight() - 3, Colors.LIGHTEST_GRAY);
        }

        if (this.area.isInside(context))
        {
            FontRenderer font = context.batcher.getFont();
            String hint = L10n.lang("bbs.ui.film.character.zoom_hint").get();

            context.batcher.textShadow(hint, this.area.ex() - font.getWidth(hint) - 4, this.area.y + 4, Colors.LIGHTEST_GRAY);
        }

        Batcher2D.keepWhite--;

        context.batcher.unclip(context);
    }

    private void ensureStencil()
    {
        this.stencil.setup(Link.bbs("stencil_details"));

        if (this.stencilW != this.area.w || this.stencilH != this.area.h)
        {
            this.stencilW = this.area.w;
            this.stencilH = this.area.h;
            this.stencil.resizeGUI(this.area.w, this.area.h);
        }
    }

    @Override
    protected void setupViewport(UIContext context)
    {
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);

        this.viewport.set(context.globalX(this.area.x), context.globalY(this.area.y), this.area.w, this.area.h);

        int[] area = UIUtils.viewportArea(this.viewport);

        this.camera.updatePerspectiveProjection(area[2], area[3]);
        this.camera.updateView();
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        if (this.form instanceof IPosedForm posed && this.pose != null)
        {
            posed.getPose().setRuntimeValue(this.pose.copy());
        }

        FormPortals.ensureStencil(true);

        FormRenderingContext formContext = new FormRenderingContext()
            .set(FormRenderType.PREVIEW, this.entity, context.batcher.getContext().getMatrices(), LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
            .camera(this.camera)
            .modelRenderer(context.getTick());

        FormTranslucentQueue.begin();
        FormUtilsClient.render(this.form, formContext);
        FormTranslucentQueue.flush();

        if (this.area.isInside(context) && !this.isDragging())
        {
            GlStateManager._disableScissorTest();

            this.stencilMap.setup();
            this.stencil.apply();

            FormUtilsClient.render(this.form, formContext.stencilMap(this.stencilMap));

            this.stencil.pickGUI(context, this.area, 0, Gizmo.STENCIL_MAX);
            this.stencil.unbind(this.stencilMap);

            GuiState.restoreMainTarget();

            GlStateManager._enableScissorTest();
        }
        else if (!this.area.isInside(context))
        {
            this.stencil.clearPicking();
        }
    }

    private void renderNames(UIContext context)
    {
        if (this.form == null)
        {
            return;
        }

        MatrixCache matrices = FormUtilsClient.getRenderer(this.form).collectMatrices(this.entity, context.getTransition());
        FontRenderer font = context.batcher.getFont();
        String current = this.selected.get();
        List<String> ordered = new ArrayList<>(this.bones);
        List<Area> taken = new ArrayList<>();

        if (ordered.remove(current))
        {
            ordered.add(0, current);
        }

        for (String bone : ordered)
        {
            MatrixCacheEntry entry = matrices.get(bone);

            if (entry.matrix() == null)
            {
                continue;
            }

            Vector4f point = new Vector4f(0F, 0F, 0F, 1F);

            entry.matrix().transform(point);
            point.x -= (float) this.camera.position.x;
            point.y -= (float) this.camera.position.y;
            point.z -= (float) this.camera.position.z;
            this.camera.view.transform(point);
            this.camera.projection.transform(point);

            if (point.w <= 0F)
            {
                continue;
            }

            int x = this.area.x + Math.round((point.x / point.w * 0.5F + 0.5F) * this.area.w);
            int y = this.area.y + Math.round((0.5F - point.y / point.w * 0.5F) * this.area.h);
            boolean active = bone.equals(current);

            context.batcher.box(x - 1, y - 1, x + 2, y + 2, active ? Colors.WHITE : Colors.A100 | BBSSettings.primaryColor.get());

            Area label = new Area();

            label.set(x + 4, y - font.getHeight() / 2, font.getWidth(bone), font.getHeight());

            if (this.isFree(label, taken))
            {
                taken.add(label);
                context.batcher.textShadow(bone, label.x, label.y, active ? Colors.WHITE : Colors.LIGHTEST_GRAY);
            }
        }
    }

    private boolean isFree(Area label, List<Area> taken)
    {
        for (Area other : taken)
        {
            if (label.x < other.ex() && other.x < label.ex() && label.y < other.ey() && other.y < label.ey())
            {
                return false;
            }
        }

        return true;
    }
}
