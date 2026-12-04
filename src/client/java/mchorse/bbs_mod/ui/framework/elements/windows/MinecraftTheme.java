package mchorse.bbs_mod.ui.framework.elements.windows;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

public final class MinecraftTheme
{
    //? if >=1.21 {
    private static final Identifier DIRT = Ids.of("minecraft", "textures/block/dirt.png");
    //?} else {
    /*private static final Identifier DIRT = Ids.of("minecraft", "textures/gui/options_background.png");
    *///?}

    //? if >=1.20.4 {
    private static final Identifier BUTTON = Ids.of("minecraft", "widget/button");
    private static final Identifier BUTTON_HOVER = Ids.of("minecraft", "widget/button_highlighted");
    private static final Identifier SLIDER = Ids.of("minecraft", "widget/slider");
    private static final Identifier HANDLE = Ids.of("minecraft", "widget/slider_handle");
    private static final Identifier HANDLE_HOVER = Ids.of("minecraft", "widget/slider_handle_highlighted");
    private static final Identifier FIELD = Ids.of("minecraft", "widget/text_field");
    private static final Identifier FIELD_FOCUS = Ids.of("minecraft", "widget/text_field_highlighted");
    //?}

    //? if >=1.20.4 {
    private static final Identifier TAB = Ids.of("minecraft", "widget/tab");
    private static final Identifier TAB_HOVER = Ids.of("minecraft", "widget/tab_highlighted");
    private static final Identifier TAB_SELECTED = Ids.of("minecraft", "widget/tab_selected");
    private static final Identifier TAB_SELECTED_HOVER = Ids.of("minecraft", "widget/tab_selected_highlighted");
    private static final Identifier HOTBAR = Ids.of("minecraft", "hud/hotbar");
    //?}

    private static final int SWITCH_ON = 0xc04c9a4c;
    private static final int TILE = 32;
    private static final int MIN_SURFACE_SIDE = 16;
    private static final int MIN_SURFACE_AREA = 900;

    public static final int EDGE = 0xff000000;
    public static final int RIM = 0xff4a4a4a;
    public static final int FIELD_RIM = 0xffa0a0a0;

    private MinecraftTheme()
    {}

    public static boolean on()
    {
        return BBSSettings.uiTheme() == BBSSettings.THEME_MINECRAFT;
    }

    public static boolean surface(Batcher2D batcher, float x1, float y1, float x2, float y2, int color)
    {
        float w = x2 - x1;
        float h = y2 - y1;

        if (w < MIN_SURFACE_SIDE || h < MIN_SURFACE_SIDE || w * h < MIN_SURFACE_AREA || !on())
        {
            return false;
        }

        float shade = fixedShade(color);

        if (shade <= 0F && (color >>> 24) != 255)
        {
            return false;
        }

        if (shade <= 0F)
        {
            if (color == BBSSettings.baseSurface()) shade = 0.27F;
            else if (color == BBSSettings.deepSurface()) shade = 0.2F;
            else if (color == BBSSettings.chromeSurface()) shade = 0.34F;
            else if (color == BBSSettings.raisedSurface()) shade = 0.42F;
            else return false;
        }

        dirt(batcher, Math.round(x1), Math.round(y1), Math.round(x2), Math.round(y2), shade);

        return true;
    }

    private static float fixedShade(int color)
    {
        switch (color)
        {
            case 0xf0080a10:
            case 0xf00c1017:
            case 0xd010141e:
                return 0.2F;
            case 0xf0101722:
            case 0xf0111822:
            case 0xc010141d:
            case 0xc010141e:
            case 0xd911161f:
                return 0.27F;
            case 0xff181d27:
                return 0.34F;
            case 0xe01a2232:
            case 0xf0162230:
                return 0.44F;
            default:
                return 0F;
        }
    }

    public static void dirt(Batcher2D batcher, int x1, int y1, int x2, int y2, float shade)
    {
        if (x2 <= x1 || y2 <= y1)
        {
            return;
        }

        DrawContext context = batcher.getContext();

        batcher.flush();
        RenderSystem.enableBlend();
        context.setShaderColor(shade, shade, shade, 1F);
        context.drawTexture(DIRT, x1, y1, (float) Math.floorMod(x1, TILE), (float) Math.floorMod(y1, TILE), x2 - x1, y2 - y1, TILE, TILE);
        context.setShaderColor(1F, 1F, 1F, 1F);
    }

    private static void box(Batcher2D b, int x1, int y1, int x2, int y2, int color)
    {
        b.box(x1, y1, x2, y2, color);
    }

    private static void bevel(Batcher2D b, int x1, int y1, int x2, int y2, int fill, int light, int dark)
    {
        box(b, x1, y1, x2, y2, EDGE);
        box(b, x1 + 1, y1 + 1, x2 - 1, y2 - 1, fill);
        box(b, x1 + 1, y1 + 1, x2 - 1, y1 + 2, light);
        box(b, x1 + 1, y1 + 1, x1 + 2, y2 - 1, light);
        box(b, x1 + 1, y2 - 3, x2 - 1, y2 - 1, dark);
    }

    private static void widget(Batcher2D b, int x, int y, int w, int h, boolean hover)
    {
        //? if >=1.20.4 {
        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(hover ? BUTTON_HOVER : BUTTON, x, y, w, h);
        //?} else {
        /*bevel(b, x, y, x + w, y + h, hover ? 0xff7d86be : 0xff6f6f6f, hover ? 0xffbdc6ff : 0xffaaaaaa, hover ? 0xff565c86 : 0xff565656);
        *///?}
    }

    private static void rail(Batcher2D b, int x, int y, int w, int h)
    {
        //? if >=1.20.4 {
        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(SLIDER, x, y, w, h);
        //?} else {
        /*bevel(b, x, y, x + w, y + h, 0xff2b2b2b, 0xff1a1a1a, 0xff3a3a3a);
        *///?}
    }

    private static void handle(Batcher2D b, int x, int y, int w, int h, boolean hover)
    {
        //? if >=1.20.4 {
        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(hover ? HANDLE_HOVER : HANDLE, x, y, w, h);
        //?} else {
        /*bevel(b, x, y, x + w, y + h, hover ? 0xff9fa8e0 : 0xff8b8b8b, 0xffd0d0d0, 0xff555555);
        *///?}
    }

    public static void button(Batcher2D b, Area a, boolean primary, boolean hover)
    {
        widget(b, a.x, a.y, a.w, a.h, hover || primary);

        if (primary && !hover)
        {
            box(b, a.x + 2, a.ey() - 3, a.ex() - 2, a.ey() - 2, Colors.A100 | BBSSettings.primaryColor.get());
        }
    }

    public static void toggle(Batcher2D b, int x, int y, int w, int h, boolean on, boolean hover, float slide)
    {
        rail(b, x, y, w, h);

        if (on)
        {
            box(b, x + 1, y + 1, x + w - 1, y + h - 1, SWITCH_ON);
        }

        int knob = 8;

        handle(b, x + Math.round((w - knob) * slide), y, knob, h, hover);
    }

    public static void slider(Batcher2D b, int start, int end, int cy, int thumbX, boolean lit)
    {
        rail(b, start - 4, cy - 7, end - start + 8, 14);
        handle(b, thumbX - 4, cy - 7, 8, 14, lit);
    }

    public static void textbox(Batcher2D b, Area a, boolean focused)
    {
        //? if >=1.20.4 {
        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(focused ? FIELD_FOCUS : FIELD, a.x, a.y, a.w, a.h);
        //?} else {
        /*box(b, a.x, a.y, a.ex(), a.ey(), focused ? 0xffffffff : FIELD_RIM);
        box(b, a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, EDGE);
        *///?}
    }

    public static void window(Batcher2D b, Area a, int titleEnd, int footerStart)
    {
        dirt(b, a.x, a.y, a.ex(), titleEnd, 0.36F);
        dirt(b, a.x, titleEnd, a.ex(), footerStart, 0.22F);
        dirt(b, a.x, footerStart, a.ex(), a.ey(), 0.36F);
        box(b, a.x, titleEnd, a.ex(), titleEnd + 1, EDGE);

        if (footerStart < a.ey())
        {
            box(b, a.x, footerStart, a.ex(), footerStart + 1, EDGE);
        }
    }

    public static void frame(Batcher2D b, int x1, int y1, int x2, int y2, boolean front)
    {
        b.outline(x1, y1, x2, y2, EDGE);
        b.outline(x1 + 1, y1 + 1, x2 - 1, y2 - 1, front ? FIELD_RIM : RIM);
    }

    public static void tooltip(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        int fill = 0xf0100010;

        box(b, x1, y1 - 1, x2, y1, fill);
        box(b, x1, y2, x2, y2 + 1, fill);
        box(b, x1 - 1, y1, x2 + 1, y2, fill);
        b.gradientVBox(x1, y1 + 1, x1 + 1, y2 - 1, 0xc05000ff, 0xc028007f);
        b.gradientVBox(x2 - 1, y1 + 1, x2, y2 - 1, 0xc05000ff, 0xc028007f);
        box(b, x1, y1, x2, y1 + 1, 0xc05000ff);
        box(b, x1, y2 - 1, x2, y2, 0xc028007f);
    }

    public static void header(Batcher2D b, Area area, int height)
    {
        dirt(b, area.x, area.y, area.ex(), area.y + height, 0.38F);
        box(b, area.x, area.y + height - 2, area.ex(), area.y + height - 1, EDGE);
        box(b, area.x, area.y + height - 1, area.ex(), area.y + height, RIM);
    }

    public static void row(Batcher2D b, int x, int y, int w, int h, boolean header, boolean hover, boolean picked)
    {
        if (header)
        {
            box(b, x, y, x + w, y + h, 0x66000000);
        }

        if (picked)
        {
            box(b, x, y, x + w, y + h, 0xcc000000);
            b.outline(x, y, x + w, y + h, hover ? 0xffffffff : 0xff909090);
        }
        else if (hover)
        {
            box(b, x, y, x + w, y + h, 0x30ffffff);
        }
    }

    public static void tab(Batcher2D b, Area a, boolean selected, boolean hover)
    {
        //? if >=1.20.4 {
        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(selected ? (hover ? TAB_SELECTED_HOVER : TAB_SELECTED) : (hover ? TAB_HOVER : TAB), a.x, a.y, a.w, a.h);
        //?} else {
        /*bevel(b, a.x, a.y, a.ex(), a.ey(), selected ? 0xff5a5a5a : 0xff2e2e2e, hover ? 0xffffffff : 0xff808080, 0xff202020);
        *///?}
    }

    public static void slot(Batcher2D b, int x, int y, int w, int h)
    {
        //? if >=1.20.4 {
        int left = w / 2;
        int top = h / 2;

        b.flush();
        RenderSystem.enableBlend();
        b.drawGuiTexture(HOTBAR, 182, 22, 0, 0, x, y, left, top);
        b.drawGuiTexture(HOTBAR, 182, 22, 21 - (w - left), 0, x + left, y, w - left, top);
        b.drawGuiTexture(HOTBAR, 182, 22, 0, 22 - (h - top), x, y + top, left, h - top);
        b.drawGuiTexture(HOTBAR, 182, 22, 21 - (w - left), 22 - (h - top), x + left, y + top, w - left, h - top);
        //?} else {
        /*bevel(b, x, y, x + w, y + h, 0xff3a3a3a, 0xff8b8b8b, 0xff1a1a1a);
        *///?}
    }

    public static void clip(Batcher2D b, int x1, int y1, int x2, int y2, boolean lit)
    {
        if (x2 - x1 < 3)
        {
            return;
        }

        box(b, x1 + 1, y1 + 1, x2 - 1, y1 + 2, 0x66ffffff);
        box(b, x1 + 1, y1 + 1, x1 + 2, y2 - 1, 0x66ffffff);
        box(b, x1 + 1, y2 - 3, x2 - 1, y2 - 1, 0x66000000);
        b.outline(x1, y1, x2, y2, lit ? 0xffffffff : EDGE);
    }

    public static void plate(Batcher2D b, Area a)
    {
        dirt(b, a.x, a.y, a.ex(), a.ey(), 0.3F);
        frame(b, a.x, a.y, a.ex(), a.ey(), false);
    }

    public static void selection(Batcher2D b, Area a)
    {
        box(b, a.x, a.y, a.ex(), a.ey(), 0x55ffffff);
        b.outline(a.x, a.y, a.ex(), a.ey(), 0xffe0e0e0);
    }

    public static void scrollbar(Batcher2D b, int x1, int y1, int x2, int y2, boolean active)
    {
        box(b, x1, y1, x2, y2, active ? 0xffb0b0b0 : 0xff808080);
        box(b, x1, y1, x2 - 1, y2 - 1, active ? 0xffe8e8e8 : 0xffc0c0c0);
        box(b, x1 + 1, y1 + 1, x2 - 1, y2 - 1, active ? 0xffc8c8c8 : 0xffa0a0a0);
    }
}
