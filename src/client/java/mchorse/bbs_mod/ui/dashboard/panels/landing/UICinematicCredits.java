package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.Person;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class UICinematicCredits extends UIElement
{
    private static final int BACKGROUND = 0xFF0B0F19;
    private static final float SPEED = 42F;
    private static final int FADE = 60;
    private static final long END_WAIT_MS = 3500L;

    public static final Entry[] TESTERS = {
        new Entry("Mho \u00b7 Mho1", "mho"),
        new Entry("Wity \u00b7 xWity", "wity"),
        new Entry("Mobzae \u00b7 mobzae", "mobzae")
    };

    public static final String HEADS = "textures/credits/";

    private static final Identifier STEVE = Ids.of("minecraft", "textures/entity/player/wide/steve.png");
    private static final Map<String, Skin> SKINS = new HashMap<>();
    private static final int HEAD_SIZE = 54;
    private static final int TESTER_HEAD_SIZE = 44;

    public record Entry(String name, String head)
    {}

    private record Line(String text, float scale, int color, int gap, String head, int headSize)
    {
        Line(String text, float scale, int color, int gap)
        {
            this(text, scale, color, gap, null, 0);
        }

        static Line head(String head, int size, int gap)
        {
            return new Line("", 1F, 0xFFFFFFFF, gap, head, size);
        }
    }

    private record Skin(Identifier id, int width, int height, boolean skin)
    {}

    private static Skin skin(String head)
    {
        return SKINS.computeIfAbsent(head, (key) ->
        {
            Identifier own = Ids.of(BBSMod.MOD_ID, HEADS + key + ".png");

            try
            {
                var resource = MinecraftClient.getInstance().getResourceManager().getResource(own);

                if (resource.isPresent())
                {
                    try (java.io.InputStream stream = resource.get().getInputStream())
                    {
                        byte[] header = stream.readNBytes(24);

                        if (header.length == 24)
                        {
                            int width = ((header[16] & 0xff) << 24) | ((header[17] & 0xff) << 16) | ((header[18] & 0xff) << 8) | (header[19] & 0xff);
                            int height = ((header[20] & 0xff) << 24) | ((header[21] & 0xff) << 16) | ((header[22] & 0xff) << 8) | (header[23] & 0xff);
                            boolean skin = width >= 64 && width % 64 == 0 && (height == width || height * 2 == width);

                            return new Skin(own, width, height, skin);
                        }
                    }
                }
            }
            catch (Throwable ignored)
            {}

            return new Skin(STEVE, 64, 64, true);
        });
    }

    private static int fitted(String head, int size)
    {
        return skin(head).id().equals(STEVE) ? Math.round(size * 0.7F) : size;
    }

    private static final java.util.Set<Identifier> SMOOTHED = new java.util.HashSet<>();

    private static void drawHead(UIContext context, String head, int x, int y, int size)
    {
        Skin skin = skin(head);

        context.batcher.flush();

        DrawContext draw = context.batcher.getContext();

        RenderSystem.enableBlend();

        if (skin.skin())
        {
            int unit = skin.width() / 64;

            draw.drawTexture(skin.id(), x, y, size, size, 8F * unit, 8F * unit, 8 * unit, 8 * unit, skin.width(), skin.height());
            draw.drawTexture(skin.id(), x, y, size, size, 40F * unit, 8F * unit, 8 * unit, 8 * unit, skin.width(), skin.height());
        }
        else
        {
            if (SMOOTHED.add(skin.id()))
            {
                MinecraftClient.getInstance().getTextureManager().getTexture(skin.id()).bindTexture();
                org.lwjgl.opengl.GL11.glTexParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_MIN_FILTER, org.lwjgl.opengl.GL11.GL_LINEAR);
                org.lwjgl.opengl.GL11.glTexParameteri(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, org.lwjgl.opengl.GL11.GL_TEXTURE_MAG_FILTER, org.lwjgl.opengl.GL11.GL_LINEAR);
            }

            draw.drawTexture(skin.id(), x, y, size, size, 0F, 0F, skin.width(), skin.height(), skin.width(), skin.height());
        }
    }

    private float offset;
    private boolean paused;
    private long last;
    private long endedAt;
    private final int[] cross = new int[4];

    public static void open(UIContext context)
    {
        UIElement overlay = context.menu.overlay;
        UICinematicCredits credits = new UICinematicCredits();

        credits.full(overlay);
        overlay.add(credits);
        overlay.resize();
    }

    private void close()
    {
        this.removeFromParent();
    }

    private static List<String> contributors()
    {
        List<String> lines = new ArrayList<>();

        try
        {
            ModContainer container = FabricLoader.getInstance().getModContainer(BBSMod.MOD_ID).orElse(null);

            if (container != null)
            {
                StringBuilder line = new StringBuilder();
                int count = 0;

                for (Person person : container.getMetadata().getContributors())
                {
                    line.append(count > 0 ? "  ·  " : "").append(person.getName());
                    count += 1;

                    if (count == 3)
                    {
                        lines.add(line.toString());
                        line.setLength(0);
                        count = 0;
                    }
                }

                if (count > 0)
                {
                    lines.add(line.toString());
                }
            }
        }
        catch (Throwable ignored)
        {}

        return lines;
    }

    private static String version()
    {
        try
        {
            ModContainer container = FabricLoader.getInstance().getModContainer(BBSMod.MOD_ID).orElse(null);

            return container == null ? "" : container.getMetadata().getVersion().getFriendlyString();
        }
        catch (Throwable e)
        {
            return "";
        }
    }

    private List<Line> build()
    {
        int accent = Colors.A100 | BBSSettings.primaryColor.get();
        int white = 0xFFF2F5FA;
        int soft = 0xFFB4BCCB;
        int dim = 0xFF7C8598;
        List<Line> lines = new ArrayList<>();
        String version = version();

        lines.add(new Line("Blockbuster Catalyst Studio", 2.4F, white, 10));

        if (!version.isEmpty())
        {
            lines.add(new Line(UIKeys.CREDITS_VERSION.format(version).get(), 1F, dim, 4));
        }

        lines.add(new Line("", 1F, white, 56));

        Object[][] people = {
            {"Kynix", UIKeys.CREDITS_ROLE_KYNIX, null, 0xFFB48CFF},
            {"McHorse", UIKeys.CREDITS_ROLE_MCHORSE, UIKeys.CREDITS_LICENSE_MIT, 0xFF4C9CFF},
            {"Wemppy", UIKeys.CREDITS_ROLE_WEMPPY, UIKeys.CREDITS_LICENSE_MIT, 0xFF6CE08A},
            {"qualett", UIKeys.CREDITS_ROLE_QUALETT, UIKeys.CREDITS_LICENSE_MIT, 0xFFFFB347},
            {"KaanMuti", UIKeys.CREDITS_ROLE_KAANMUTI, UIKeys.CREDITS_LICENSE_MIT, 0xFF5ED6C8},
            {"Glaxium", UIKeys.CREDITS_ROLE_GLAXIUM, null, 0xFFFF7A90}
        };

        String[] heads = {"kynix", "mchorse", "wemppy", "qualett", "kaanmuti", "glaxium"};
        int at = 0;

        for (Object[] person : people)
        {
            lines.add(Line.head(heads[at], fitted(heads[at], HEAD_SIZE), 12));
            at += 1;
            lines.add(new Line((String) person[0], 1.8F, (Integer) person[3], 8));
            lines.add(new Line(((IKey) person[1]).get(), 1F, soft, person[2] == null ? 44 : 6));

            if (person[2] != null)
            {
                lines.add(new Line(((IKey) person[2]).get(), 0.9F, dim, 44));
            }
        }

        if (TESTERS.length > 0)
        {
            lines.add(new Line(UIKeys.CREDITS_TESTERS.get(), 1.5F, accent, 16));
            lines.add(new Line(UIKeys.CREDITS_TESTERS_THANKS.get(), 1F, soft, 12));

            for (Entry tester : TESTERS)
            {
                lines.add(Line.head(tester.head(), fitted(tester.head(), TESTER_HEAD_SIZE), 10));
                lines.add(new Line(tester.name(), 1.2F, white, 18));
            }

            lines.add(new Line("", 1F, white, 34));
        }

        lines.add(new Line(UIKeys.CREDITS_CONTRIBUTIONS.get(), 1.5F, accent, 16));
        lines.add(new Line(UIKeys.CREDITS_THANKS.get(), 1F, soft, 8));
        lines.add(new Line(UIKeys.LANGUAGE_CREDITS.get(), 1F, soft, 8));

        for (String names : contributors())
        {
            lines.add(new Line(names, 1F, white, 8));
        }

        lines.add(new Line(UIKeys.CREDITS_NAMES_WHERE.get(), 0.9F, dim, 26));
        lines.add(new Line(UIKeys.CREDITS_LICENSES.get(), 1F, soft, 8));
        lines.add(new Line("THIRD_PARTY_LICENSES.md", 1F, white, 120));

        return lines;
    }

    private int height(List<Line> lines, int fontHeight)
    {
        int total = 0;

        for (Line line : lines)
        {
            total += (line.head() != null ? line.headSize() : Math.round(fontHeight * line.scale())) + line.gap();
        }

        return total;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && context.mouseX >= this.cross[0] && context.mouseX < this.cross[2] && context.mouseY >= this.cross[1] && context.mouseY < this.cross[3])
        {
            this.close();
        }

        return true;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        this.offset = Math.max(0F, this.offset - (float) context.mouseWheel * 48F);
        this.endedAt = 0L;

        return true;
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.close();
        }
        else if (context.isPressed(GLFW.GLFW_KEY_SPACE))
        {
            this.paused = !this.paused;
        }

        return true;
    }

    @Override
    public void render(UIContext context)
    {
        long now = System.nanoTime();
        float dt = this.last == 0L ? 0F : Math.min(0.1F, (now - this.last) / 1.0E9F);

        this.last = now;

        int x = this.area.x;
        int y = this.area.y;
        int w = this.area.w;
        int h = this.area.h;
        int cx = this.area.mx();
        int fontHeight = context.batcher.getFont().getHeight();
        List<Line> lines = this.build();
        int total = this.height(lines, fontHeight);
        boolean holding = Window.isMouseButtonPressed(0) && !(context.mouseX >= this.cross[0] && context.mouseX < this.cross[2] && context.mouseY >= this.cross[1] && context.mouseY < this.cross[3]);

        if (!this.paused && !holding)
        {
            this.offset += SPEED * dt;
        }

        float top = y + h - this.offset;

        if (top + total < y)
        {
            if (this.endedAt == 0L)
            {
                this.endedAt = System.currentTimeMillis();
            }
            else if (System.currentTimeMillis() - this.endedAt > END_WAIT_MS)
            {
                this.close();

                return;
            }
        }
        else
        {
            this.endedAt = 0L;
        }

        context.batcher.box(x, y, x + w, y + h, BACKGROUND);
        context.batcher.gradientHBox(x, y, x + w / 4, y + h, 0x99000000, 0x00000000);
        context.batcher.gradientHBox(x + w - w / 4, y, x + w, y + h, 0x00000000, 0x99000000);

        context.batcher.clip(x, y, w, h, context);

        MatrixStack stack = context.batcher.getContext().getMatrices();
        float line = top;

        for (Line entry : lines)
        {
            int size = entry.head() != null ? entry.headSize() : Math.round(fontHeight * entry.scale());

            if (entry.head() != null && line + size > y && line < y + h)
            {
                drawHead(context, entry.head(), cx - size / 2, Math.round(line), size);
            }

            if (!entry.text().isEmpty() && line + size > y && line < y + h)
            {
                int width = context.batcher.getFont().getWidth(entry.text());

                stack.push();
                stack.translate(cx, line, 0);
                stack.scale(entry.scale(), entry.scale(), 1F);
                context.batcher.text(entry.text(), -width / 2, 0, entry.color(), entry.scale() > 1.2F);
                context.batcher.flush();
                stack.pop();
            }

            line += size + entry.gap();
        }

        context.batcher.unclip(context);

        context.batcher.gradientVBox(x, y, x + w, y + FADE, BACKGROUND, 0x000B0F19);
        context.batcher.gradientVBox(x, y + h - FADE, x + w, y + h, 0x000B0F19, BACKGROUND);

        this.cross[0] = x + w - 40;
        this.cross[1] = y + 14;
        this.cross[2] = x + w - 14;
        this.cross[3] = y + 40;

        boolean hover = context.mouseX >= this.cross[0] && context.mouseX < this.cross[2] && context.mouseY >= this.cross[1] && context.mouseY < this.cross[3];

        context.batcher.box(this.cross[0], this.cross[1], this.cross[2], this.cross[3], hover ? 0x44FFFFFF : 0x1AFFFFFF);
        context.batcher.icon(Icons.CLOSE, hover ? 0xFFFFFFFF : 0xCCFFFFFF, this.cross[0] + 5, this.cross[1] + 5);

        if (this.paused)
        {
            String text = UIKeys.CREDITS_PAUSED.get();

            context.batcher.text(text, cx - context.batcher.getFont().getWidth(text) / 2, y + h - FADE / 2 - fontHeight / 2, 0xFF7C8598, false);
        }
    }
}
