package mchorse.bbs_mod.physics.client.collision;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

import java.util.List;

public final class CollisionPreview
{
    private CollisionPreview()
    {}

    public static void render(Form form, IEntity entity, MatrixStack stack, float transition, String selection)
    {
        if (form == null || entity == null || stack == null)
        {
            return;
        }

        if (BBSPhysicsSettings.collisionPreview == null || !BBSPhysicsSettings.collisionPreview.get())
        {
            return;
        }

        List<CollisionCollector.Piece> pieces = CollisionCollector.collectAll(form, null);

        if (pieces.isEmpty())
        {
            return;
        }

        RenderSystem.disableDepthTest();

        try
        {
            MatrixCache matrices = FormUtilsClient.getRenderer(form).collectMatrices(entity, transition);

            for (CollisionCollector.Piece piece : pieces)
            {
                if (!owns(selection, piece.path()))
                {
                    continue;
                }

                MatrixCacheEntry entry = matrices.get(piece.path());

                if (entry == null || entry.matrix() == null)
                {
                    continue;
                }

                stack.push();
                MatrixStackUtils.multiply(stack, entry.matrix());

                for (CollisionShapes.SubShape sub : piece.shapes())
                {
                    Vector3f offset = sub.offset();

                    stack.push();
                    stack.translate(offset.x, offset.y, offset.z);
                    stack.multiply(sub.rotation());

                    CollisionWireframe.draw(stack, sub, 0.2F, 1F, 0.5F, 1F);

                    stack.pop();
                }

                stack.pop();
            }
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.warn("The collision preview could not be drawn.", e);
        }
        finally
        {
            RenderSystem.enableDepthTest();
        }
    }

    static boolean owns(String selection, String path)
    {
        return selection == null || path.equals(selection) || path.startsWith(selection + "/");
    }
}
