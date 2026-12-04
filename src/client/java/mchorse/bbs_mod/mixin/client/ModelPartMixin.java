package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import mchorse.bbs_mod.forms.renderers.mob.MobRenderContext;
import net.minecraft.client.model.ModelPart;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;

@Mixin(ModelPart.class)
public abstract class ModelPartMixin implements IBBSModelPart
{
    @Shadow @Final private Map<String, ModelPart> children;

    @Unique
    private String bbs$name;

    @Unique
    private ModelPart bbs$parent;

    @Override
    public String bbs$getName()
    {
        return this.bbs$name;
    }

    @Override
    public void bbs$setName(String name)
    {
        this.bbs$name = name;
    }

    @Override
    public ModelPart bbs$getParent()
    {
        return this.bbs$parent;
    }

    @Override
    public void bbs$setParent(ModelPart parent)
    {
        this.bbs$parent = parent;
    }

    @Override
    public Map<String, ModelPart> bbs$children()
    {
        return this.children;
    }

    //? if >=1.21
    @ModifyVariable(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;III)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    //? if <1.21
    /*@ModifyVariable(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;IIFFFF)V", at = @At("HEAD"), ordinal = 0, argsOnly = true)*/
    private int bbs$pickingLight(int light)
    {
        MobRenderContext context = MobRenderContext.current();

        return context == null || !context.isPicking() ? light : context.partLight((ModelPart) (Object) this);
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bbs$nameChildren(List<ModelPart.Cuboid> cuboids, Map<String, ModelPart> children, CallbackInfo info)
    {
        for (Map.Entry<String, ModelPart> entry : children.entrySet())
        {
            IBBSModelPart child = (IBBSModelPart) (Object) entry.getValue();

            child.bbs$setName(entry.getKey());
            child.bbs$setParent((ModelPart) (Object) this);
        }
    }
}
