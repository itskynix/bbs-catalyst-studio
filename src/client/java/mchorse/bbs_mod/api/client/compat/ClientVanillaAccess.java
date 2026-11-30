package mchorse.bbs_mod.api.client.compat;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;

public final class ClientVanillaAccess
{
    private ClientVanillaAccess()
    {}

    public static Framebuffer getFramebuffer(MinecraftClient client)
    {
        return client.framebuffer;
    }

    public static void setFramebuffer(MinecraftClient client, Framebuffer framebuffer)
    {
        client.framebuffer = framebuffer;
    }
}
