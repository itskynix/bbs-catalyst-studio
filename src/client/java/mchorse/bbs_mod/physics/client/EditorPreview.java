package mchorse.bbs_mod.physics.client;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.UIForms;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.physics.client.collision.CollisionPreview;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollPreview;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;

public final class EditorPreview
{
    private EditorPreview()
    {}

    public static void render(Form form, IEntity entity, Area area, UIContext context, UIFormEditor editor)
    {
        if (area == null || context == null)
        {
            return;
        }

        MatrixStack stack = context.batcher.getContext().getMatrices();
        float transition = context.getTransition();
        String selection = selection(form, editor);

        UIUtils.viewportArea(area);

        try
        {
            CollisionPreview.render(form, entity, stack, transition, selection);
            RagdollPreview.render(form, entity, stack, transition, selection);
        }
        finally
        {
            MinecraftClient mc = MinecraftClient.getInstance();

            RenderSystem.viewport(0, 0, mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight());
        }
    }

    private static String selection(Form form, UIFormEditor editor)
    {
        if (editor == null || editor.formsList == null)
        {
            return null;
        }

        UIForms.FormEntry current = editor.formsList.getCurrentFirst();
        Form selected = current == null ? null : current.getForm();

        if (selected == null || selected == form)
        {
            return null;
        }

        String path = FormUtils.getPath(selected);

        return path.isEmpty() ? null : path;
    }
}
