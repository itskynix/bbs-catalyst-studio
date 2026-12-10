package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.network.PresenceClient;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;

import java.util.List;
import java.util.UUID;

public class PresenceUi
{
    public static final int HEAD = 10;
    public static final int ROW = 14;

    public static void head(UIContext context, UUID id, int x, int y, int size, int color)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        PlayerListEntry entry = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(id);
        SkinTextures skin = entry != null ? entry.getSkinTextures() : DefaultSkinHelper.getSkinTextures(id);

        context.batcher.flush();
        PlayerSkinDrawer.draw(context.batcher.getContext(), skin, x, y, size);
        context.batcher.outline(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF000000 | color);
    }

    public static void heads(UIContext context, List<PresenceClient.Peer> peers, int right, int centerY)
    {
        int x = right;

        for (PresenceClient.Peer peer : peers)
        {
            x -= HEAD + 4;

            head(context, peer.id, x, centerY - HEAD / 2, HEAD, peer.color);

            if (peer.kind == PresenceClient.RECORDING)
            {
                context.batcher.box(x + HEAD - 3, centerY - HEAD / 2 - 1, x + HEAD + 1, centerY - HEAD / 2 + 3, 0xFFFF3B3B);
            }
            else if (peer.kind == PresenceClient.EDITING)
            {
                context.batcher.box(x + HEAD - 3, centerY - HEAD / 2 - 1, x + HEAD + 1, centerY - HEAD / 2 + 3, 0xFF4CD964);
            }
        }
    }

    public static void list(UIContext context, List<PresenceClient.Peer> peers, int right, int top)
    {
        if (peers.isEmpty())
        {
            return;
        }

        int width = 0;

        for (PresenceClient.Peer peer : peers)
        {
            width = Math.max(width, context.batcher.getFont().getWidth(peer.name));
        }

        int panelW = width + HEAD + 14;
        int x = right - panelW;

        context.batcher.box(x, top, right, top + peers.size() * ROW + 4, 0xAA000000);

        int y = top + 2;

        for (PresenceClient.Peer peer : peers)
        {
            boolean idle = peer.kind == PresenceClient.WATCHING;
            int alpha = idle ? 0x88 : 0xFF;

            head(context, peer.id, x + 4, y + (ROW - HEAD) / 2, HEAD, peer.color);
            context.batcher.textShadow(peer.name, x + HEAD + 9, y + (ROW - context.batcher.getFont().getHeight()) / 2, (alpha << 24) | 0xFFFFFF);

            if (peer.kind == PresenceClient.RECORDING)
            {
                context.batcher.box(right - 6, y + 4, right - 3, y + 7, 0xFFFF3B3B);
            }
            else if (peer.kind == PresenceClient.EDITING)
            {
                context.batcher.box(right - 6, y + 4, right - 3, y + 7, 0xFF4CD964);
            }

            y += ROW;
        }
    }

    public static void cursor(UIContext context, PresenceClient.Peer peer, int x, int y)
    {
        int color = 0xFF000000 | peer.color;

        for (int i = 0; i < 10; i++)
        {
            int w = Math.min(7, 1 + (int) (i * 0.7F));

            context.batcher.box(x - 1, y + i - 1, x + w + 1, y + i + 1, 0xFF000000);
        }

        for (int i = 0; i < 10; i++)
        {
            int w = Math.min(6, 1 + (int) (i * 0.7F));

            context.batcher.box(x, y + i, x + w, y + i + 1, color);
        }

        head(context, peer.id, x + 9, y + 6, HEAD, peer.color);
        context.batcher.textShadow(peer.name, x + 9 + HEAD + 4, y + 7, color);
    }
}
