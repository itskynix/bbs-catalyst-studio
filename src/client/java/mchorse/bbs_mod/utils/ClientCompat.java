package mchorse.bbs_mod.utils;

import net.minecraft.client.MinecraftClient;

public class ClientCompat
{
    public static double getReach(MinecraftClient mc)
    {
        //? if >=1.21 {
        /*return mc.player == null ? 4.5D : mc.player.getBlockInteractionRange();
        *///?} else {
        return mc.interactionManager == null ? 4.5D : mc.interactionManager.getReachDistance();
        //?}
    }

    public static net.minecraft.client.texture.Sprite effectSprite(MinecraftClient mc, net.minecraft.entity.effect.StatusEffect effect)
    {
        //? if >=1.21 {
        /*return mc.getStatusEffectSpriteManager().getSprite(EffectCompat.entry(effect));
        *///?} else {
        return mc.getStatusEffectSpriteManager().getSprite(effect);
        //?}
    }
}
