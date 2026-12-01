package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.opengl.GL11;

public class BrandLogo
{
    private static final Link TEXTURE = Link.assets("textures/logo.png");

    public static void render(UIContext context, int x, int y, int size)
    {
        Texture texture = BBSModClient.getTextures().getTexture(TEXTURE, GL11.GL_LINEAR);

        context.batcher.texturedBox(texture, Colors.WHITE, x, y, size, size, 0, 0, texture.width, texture.height);
    }
}
