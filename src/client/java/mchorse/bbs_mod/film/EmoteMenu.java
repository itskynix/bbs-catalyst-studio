package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.replays.UIRadialReplayScreen;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

import java.util.List;

public class EmoteMenu
{
    private static final float DEAD_ZONE = 30F;
    private static final float INNER = 34F;
    private static final float OUTER = 124F;
    private static final float RIM = 3F;
    private static final float LABEL = 86F;
    private static final float ENTER = 78F;
    private static final float REACH = 112F;
    private static final float SPEED = 0.55F;
    private static final float GAP = 0.012F;
    private static final int LABEL_WIDTH = 50;
    private static final int LINE = 10;
    private static final long POP = 110L;
    private static final long SETTLE = 140L;

    private static List<Section> sections = List.of();
    private static Section section;
    private static float x;
    private static float y;
    private static long opened;

    public static boolean isOpen()
    {
        return !sections.isEmpty();
    }

    public static void open(List<Section> list)
    {
        sections = list;
        enter(null);
    }

    public static void close()
    {
        sections = List.of();
        section = null;
    }

    private static void enter(Section next)
    {
        section = next;
        x = 0F;
        y = 0F;
        opened = System.currentTimeMillis();
    }

    public static boolean look(double dx, double dy)
    {
        if (!isOpen())
        {
            return false;
        }

        if (section != null && System.currentTimeMillis() - opened < SETTLE)
        {
            return true;
        }

        x += (float) dx * SPEED;
        y += (float) dy * SPEED;

        float length = (float) Math.hypot(x, y);

        if (section == null && length > ENTER)
        {
            enter(sections.get(pick(sections.size())));
        }
        else if (length > REACH)
        {
            x *= REACH / length;
            y *= REACH / length;
        }

        return true;
    }

    public static void scroll(int step)
    {
        int count = count();
        int next = Math.floorMod(pick(count) < 0 ? 0 : pick(count) + step, count);
        double angle = Math.PI * 2D * next / count;

        x = (float) Math.sin(angle) * (ENTER - 8F);
        y = (float) -Math.cos(angle) * (ENTER - 8F);
    }

    public static Choice choice()
    {
        int index = pick(count());

        if (index < 0)
        {
            return null;
        }

        return section == null ? new Choice(sections.get(index).id, -1) : new Choice(section.id, index);
    }

    private static int count()
    {
        return section == null ? sections.size() : section.items.size();
    }

    private static int pick(int count)
    {
        if (count == 0 || Math.hypot(x, y) < DEAD_ZONE)
        {
            return -1;
        }

        return Math.floorMod((int) Math.round(Math.atan2(x, -y) / (Math.PI * 2D) * count), count);
    }

    public static void render(Batcher2D batcher, int width, int height)
    {
        if (!isOpen())
        {
            return;
        }

        MatrixStack matrices = batcher.getContext().getMatrices();
        FontRenderer font = batcher.getFont();
        float pop = Math.min((System.currentTimeMillis() - opened) / (float) POP, 1F);
        float fit = Math.min(1F, (Math.min(width, height) - 12F) / ((OUTER + RIM) * 2F));
        float scale = fit * (0.85F + 0.15F * pop * (2F - pop));
        int count = count();
        int picked = pick(count);
        double size = Math.PI * 2D / count;
        int accent = BBSSettings.primaryColor(0);

        matrices.push();
        matrices.translate(width / 2F, height / 2F, 0F);
        matrices.scale(scale, scale, 1F);

        Matrix4f matrix = matrices.peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();

        UIRadialReplayScreen.fan(matrix, 0, 0, 0F, INNER - 3F, 0D, Math.PI * 2D, 40, 0xC0101418);

        for (int i = 0; i < count; i++)
        {
            boolean active = section != null && i == section.active;
            boolean hovered = i == picked;
            double from = i * size - size / 2D + GAP;
            double to = i * size + size / 2D - GAP;
            int steps = Math.max(6, 60 / count);
            int rim = hovered || active ? Colors.A100 | accent : 0xFF50586A;

            UIRadialReplayScreen.fan(matrix, 0, 0, INNER, OUTER, from, to, steps, hovered ? 0xD0000000 | accent : 0xC0242830);
            UIRadialReplayScreen.fan(matrix, 0, 0, OUTER, OUTER + RIM, from, to, steps, rim);
        }

        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();

        for (int i = 0; i < count; i++)
        {
            String key = section == null ? sections.get(i).title : section.items.get(i);
            double angle = i * size;

            label(batcher, font, L10n.lang(key).get(), (float) Math.sin(angle) * LABEL, (float) -Math.cos(angle) * LABEL, section == null ? 90 : LABEL_WIDTH);
        }

        if (section != null)
        {
            label(batcher, font, L10n.lang(section.title).get(), 0F, 0F, 58);
        }

        matrices.pop();
    }

    private static void label(Batcher2D batcher, FontRenderer font, String text, float x, float y, int width)
    {
        List<String> lines = font.wrap(text, width);
        float top = y - (lines.size() * LINE - 2) / 2F;

        for (int i = 0; i < lines.size(); i++)
        {
            batcher.textShadow(lines.get(i), Math.round(x - font.getWidth(lines.get(i)) / 2F), Math.round(top + i * LINE), Colors.WHITE);
        }
    }

    public enum Kind
    {
        SIT(null), LIE(null), GESTURE(Emote.Group.POSE), TALK(Emote.Group.TALK), FEELING(Emote.Group.FEELING);

        public final Emote.Group group;

        private Kind(Emote.Group group)
        {
            this.group = group;
        }
    }

    public record Section(Kind id, String title, List<String> items, int active)
    {}

    public record Choice(Kind section, int item)
    {}
}
