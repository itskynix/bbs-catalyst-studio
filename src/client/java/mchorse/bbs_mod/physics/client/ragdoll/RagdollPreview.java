package mchorse.bbs_mod.physics.client.ragdoll;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import mchorse.bbs_mod.physics.chain.FormChain;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.JointWireframe;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollJoint;
import mchorse.bbs_mod.physics.ragdoll.RagdollJointKind;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class RagdollPreview
{
    private static final int WELD = 0xFFCC66FF;

    private RagdollPreview()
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

        String prefix = selection == null ? "" : selection;
        Form target = selection == null ? form : FormUtils.getForm(form, selection);

        if (!(target instanceof ModelForm modelForm) || !FormRagdolls.isEnabled(target))
        {
            return;
        }

        ModelInstance instance = ModelFormRenderer.getModel(modelForm);
        Model model = instance != null && instance.model instanceof Model cubic ? cubic : null;

        if (model == null)
        {
            return;
        }

        try
        {
            MatrixCache matrices = FormUtilsClient.getRenderer(form).collectMatrices(entity, transition);
            FormRagdoll config = FormRagdolls.get(target);
            FormChain chains = FormChains.get(target);
            List<CollisionCollector.Piece> bones = bonePieces(form, matrices, model, prefix, chains);

            if (bones.isEmpty())
            {
                return;
            }

            Map<String, String> welds = RagdollWelds.resolve(config, bones, prefix, model);
            List<CollisionCollector.Piece> pieces = new ArrayList<>(bones.size());
            List<CollisionCollector.Piece> candidates = new ArrayList<>(bones.size());

            for (CollisionCollector.Piece piece : bones)
            {
                if (welds.containsKey(piece.label()))
                {
                    continue;
                }

                candidates.add(piece);

                if (config.isPart(piece.label()))
                {
                    pieces.add(piece);
                }
            }

            Matrix4f identity = new Matrix4f();
            Map<String, String> attachment = RagdollAttachment.resolve(config, candidates, model, matrices, identity);

            RenderSystem.disableDepthTest();

            try
            {
                for (CollisionCollector.Piece piece : pieces)
                {
                    draw(stack, piece, candidates, attachment, config, matrices, identity);
                }

                for (CollisionCollector.Piece piece : bones)
                {
                    String owner = welds.get(piece.label());

                    if (owner != null)
                    {
                        drawWeld(stack, piece, bones, owner, matrices, identity);
                    }
                }
            }
            finally
            {
                RenderSystem.enableDepthTest();
            }
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.warn("The ragdoll preview could not be drawn.", e);
        }
    }

    private static void draw(MatrixStack stack, CollisionCollector.Piece piece, List<CollisionCollector.Piece> pieces, Map<String, String> attachment, FormRagdoll config, MatrixCache matrices, Matrix4f identity)
    {
        Vector3f pivot = RagdollAttachment.pivotWorld(piece, matrices, identity);

        if (pivot == null)
        {
            return;
        }

        RagdollJoint joint = config.get(piece.label());
        String parent = attachment.get(piece.label());
        Vector3f target = parent == null ? null : RagdollAttachment.pivotWorld(find(pieces, parent), matrices, identity);

        JointWireframe.draw(stack, pivot, target, colorOf(joint, parent));
    }

    private static void drawWeld(MatrixStack stack, CollisionCollector.Piece piece, List<CollisionCollector.Piece> pieces, String owner, MatrixCache matrices, Matrix4f identity)
    {
        Vector3f pivot = RagdollAttachment.pivotWorld(piece, matrices, identity);

        if (pivot == null)
        {
            return;
        }

        JointWireframe.draw(stack, pivot, RagdollAttachment.pivotWorld(find(pieces, owner), matrices, identity), WELD);
    }

    private static CollisionCollector.Piece find(List<CollisionCollector.Piece> pieces, String bone)
    {
        for (CollisionCollector.Piece piece : pieces)
        {
            if (piece.label().equals(bone))
            {
                return piece;
            }
        }

        return null;
    }

    private static int colorOf(RagdollJoint joint, String parent)
    {
        if (parent == null)
        {
            return 0xFFFFFFFF;
        }

        if (joint.kind() == RagdollJointKind.HINGE)
        {
            return 0xFFFFAA33;
        }

        if (joint.kind() == RagdollJointKind.FIXED)
        {
            return 0xFF88FF88;
        }

        if (joint.kind() == RagdollJointKind.FREE)
        {
            return 0xFF888888;
        }

        return 0xFF33FFFF;
    }

    private static List<CollisionCollector.Piece> bonePieces(Form form, MatrixCache matrices, Model model, String prefix, FormChain chains)
    {
        List<CollisionCollector.Piece> pieces = new ArrayList<>();

        for (CollisionCollector.Piece piece : CollisionCollector.collectAll(form, matrices))
        {
            if (RagdollWelds.isBonePiece(piece, prefix) && model.getGroup(piece.label()) != null && !chains.claims(piece.label()))
            {
                pieces.add(piece);
            }
        }

        return pieces;
    }
}
