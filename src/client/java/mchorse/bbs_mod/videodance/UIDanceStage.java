package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.FormRenderType;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.UIModelRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;

public class UIDanceStage extends UIModelRenderer
{
    private static final float SPACING = 1.4F;

    private final UIDancePanel panel;

    public UIDanceStage(UIDancePanel panel)
    {
        this.panel = panel;
    }

    public void look(float yaw)
    {
        int count = this.panel.getDancerCount();

        this.setPosition(0F, 1F, 0F);
        this.setRotation(yaw, 0F);
        this.setDistance(3.6F + Math.max(0, count - 1) * 1.1F);
    }

    @Override
    protected void renderUserModel(UIContext context)
    {
        MatrixStack stack = context.batcher.getContext().getMatrices();
        int count = this.panel.getDancerCount();

        for (int i = 0; i < count; i++)
        {
            Form form = this.panel.preview(i);

            if (form == null)
            {
                continue;
            }

            stack.push();
            stack.translate((i - (count - 1) / 2F) * SPACING, 0F, 0F);

            FormRenderingContext rendering = new FormRenderingContext()
                .set(FormRenderType.PREVIEW, this.entity, stack, LightmapTextureManager.pack(15, 15), OverlayTexture.DEFAULT_UV, context.getTransition())
                .camera(this.camera)
                .modelRenderer(context.getTick());

            FormUtilsClient.render(form, rendering);
            stack.pop();
        }
    }
}
