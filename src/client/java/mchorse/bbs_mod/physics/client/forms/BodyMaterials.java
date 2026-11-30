package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;

import java.util.List;

public final class BodyMaterials
{
    public record Material(IKey label, float density)
    {}

    public static final List<Material> ALL = List.of(
        new Material(PhysicsKeys.MATERIAL_CORK, 240F),
        new Material(PhysicsKeys.MATERIAL_WOOD, 750F),
        new Material(PhysicsKeys.MATERIAL_WATER, 1000F),
        new Material(PhysicsKeys.MATERIAL_RUBBER, 1400F),
        new Material(PhysicsKeys.MATERIAL_CONCRETE, 2400F),
        new Material(PhysicsKeys.MATERIAL_STONE, 2500F),
        new Material(PhysicsKeys.MATERIAL_IRON, 7900F),
        new Material(PhysicsKeys.MATERIAL_GOLD, 19300F)
    );

    private BodyMaterials()
    {}

    public static float estimate(Form form, Material material)
    {
        float volume = 0F;

        for (CollisionCollector.Piece piece : CollisionCollector.collectBody(form, "", null))
        {
            for (CollisionShapes.SubShape sub : piece.shapes())
            {
                volume += 8F * sub.half().x * sub.half().y * sub.half().z;
            }
        }

        return volume * material.density();
    }
}
