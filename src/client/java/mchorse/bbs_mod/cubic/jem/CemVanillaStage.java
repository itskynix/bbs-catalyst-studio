package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.renderers.mob.MobRig;
import mchorse.bbs_mod.forms.renderers.mob.MobRigs;
import mchorse.bbs_mod.forms.renderers.mob.MobStandIn;
import mchorse.bbs_mod.forms.renderers.mob.VanillaPose;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;

public class CemVanillaStage implements ICemVanillaStage
{
    private static final String PLAYER = "player";
    private static final String PLAYER_SLIM = "player_slim";

    private final String entity;
    private final boolean baby;
    private final boolean player;
    private final boolean slim;
    private final CemPartNames names;

    private final MobStandIn standIn = new MobStandIn();
    private final CemVanillaSeed seed = new CemVanillaSeed();
    private Entity last;

    public CemVanillaStage(String jem)
    {
        this.entity = CemNames.entity(jem);
        this.baby = CemNames.baby(jem);
        this.player = this.entity.equals(PLAYER) || this.entity.equals(PLAYER_SLIM);
        this.slim = this.entity.equals(PLAYER_SLIM);
        this.names = CemPartNames.of(this.entity);
    }

    private Entity entity()
    {
        Entity entity = this.standIn.ensure(this.player ? PLAYER : this.entity, "", this.slim, this.player);

        if (entity != null && entity != this.last)
        {
            this.last = entity;

            if (this.baby && entity instanceof MobEntity mob)
            {
                mob.setBaby(true);
            }
        }

        return entity;
    }

    @Override
    public void tick(IEntity source)
    {
        if (this.entity() != null)
        {
            this.standIn.tick(source);
        }
    }

    @Override
    public CemVanillaSeed seed(IEntity source, float transition)
    {
        Entity entity = this.entity();
        LivingEntityRenderer renderer = entity == null ? null : VanillaPose.renderer(entity);

        if (renderer == null)
        {
            return null;
        }

        MobRig rig = MobRigs.of(renderer.getModel());

        VanillaPose.animate(renderer, (LivingEntity) entity, transition);

        for (String root : rig.getRootGroupKeys())
        {
            this.read(rig, root, 0F, 0F, 0F);
        }

        return this.seed;
    }

    private void read(MobRig rig, String name, float ox, float oy, float oz)
    {
        ModelPart part = rig.part(name);

        if (part == null)
        {
            return;
        }

        float ax = ox + part.pivotX;
        float ay = oy + part.pivotY;
        float az = oz + part.pivotZ;
        String optifine = this.names.optifine(name);

        this.fill(this.seed.part(optifine), part, ax, ay, az);

        if (!optifine.equals(name))
        {
            this.fill(this.seed.part(name), part, ax, ay, az);
        }

        for (String child : rig.getDirectChildrenKeys(name))
        {
            this.read(rig, child, ax, ay, az);
        }
    }

    private void fill(CemVanillaSeed.Part slot, ModelPart part, float ax, float ay, float az)
    {
        slot.tx = part.pivotX;
        slot.ty = part.pivotY;
        slot.tz = part.pivotZ;
        slot.ax = ax;
        slot.ay = ay;
        slot.az = az;
        slot.rx = part.pitch;
        slot.ry = part.yaw;
        slot.rz = part.roll;
        slot.sx = part.xScale;
        slot.sy = part.yScale;
        slot.sz = part.zScale;
        slot.visible = part.visible;
    }
}
