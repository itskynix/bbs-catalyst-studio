package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.ParseResults;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.ChangeCause;
import mchorse.bbs_mod.actions.types.blocks.InteractBlockActionClip;
import mchorse.bbs_mod.actions.types.chat.CommandActionClip;
import mchorse.bbs_mod.blocks.collision.ModelColliders;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.ClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.CreativeInventoryActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractBlockC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractItemC2SPacket;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.network.ServerPlayerInteractionManager;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayNetworkHandler.class)
public class ServerPlayNetworkHandlerMixin
{
    @Shadow
    public ServerPlayerEntity player;


    /* Standing on a model shaped collision is not flying */
    @Inject(method = "isEntityOnAir", at = @At("HEAD"), cancellable = true)
    private void bbs$standingOnModel(Entity entity, CallbackInfoReturnable<Boolean> info)
    {
        Box below = entity.getBoundingBox().expand(0.0625D).stretch(0D, -0.55D, 0D);

        if (!ModelColliders.find(entity.getWorld(), below).isEmpty())
        {
            info.setReturnValue(false);
        }
    }

    @WrapMethod(method = "onPlayerInteractBlock")
    private void bbs$causeInteractBlock(PlayerInteractBlockC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @WrapMethod(method = "onPlayerAction")
    private void bbs$causeAction(PlayerActionC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @WrapMethod(method = "onPlayerInteractItem")
    private void bbs$causeInteractItem(PlayerInteractItemC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @WrapMethod(method = "onPlayerInteractEntity")
    private void bbs$causeInteractEntity(PlayerInteractEntityC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @WrapMethod(method = "onCreativeInventoryAction")
    private void bbs$causeCreativeInventory(CreativeInventoryActionC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @WrapMethod(method = "onClickSlot")
    private void bbs$causeClickSlot(ClickSlotC2SPacket packet, Operation<Void> original)
    {
        java.util.UUID previous = ChangeCause.enter(this.player.getUuid());

        try
        {
            original.call(packet);
        }
        finally
        {
            ChangeCause.leave(previous);
        }
    }

    @Inject(method = "parse", at = @At("HEAD"))
    public void onParse(String command, CallbackInfoReturnable<ParseResults<ServerCommandSource>> info)
    {
        BBSMod.getActions().addAction(this.player, () ->
        {
            CommandActionClip clip = new CommandActionClip();

            clip.command.set(command);

            return clip;
        });
    }

    @Redirect(method = "onPlayerInteractBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerInteractionManager;interactBlock(Lnet/minecraft/server/network/ServerPlayerEntity;Lnet/minecraft/world/World;Lnet/minecraft/item/ItemStack;Lnet/minecraft/util/Hand;Lnet/minecraft/util/hit/BlockHitResult;)Lnet/minecraft/util/ActionResult;"))
    private ActionResult redirectOnBlockInteract(ServerPlayerInteractionManager manager, ServerPlayerEntity player, World world, ItemStack stack, Hand hand, BlockHitResult hitResult)
    {
        BBSMod.getActions().addAction(this.player, () ->
        {
            InteractBlockActionClip clip = new InteractBlockActionClip();

            clip.hit.setHitResult(hitResult);
            clip.hand.set(hand == Hand.MAIN_HAND);

            return clip;
        });

        return manager.interactBlock(player, world, stack, hand, hitResult);
    }
}