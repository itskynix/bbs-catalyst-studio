package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Consumer;

/**
 * The question before a recording is thrown away on leaving the world, in the studio's own look: a
 * card over the dimmed world with the warning and two buttons. Staying is what Escape does.
 */
public class RecapQuitScreen extends Screen
{
    private static final int WIDTH = 260;
    private static final int PADDING = 12;
    private static final int BUTTON_HEIGHT = 20;
    private static final int HEADER = 22;

    private final Consumer<Boolean> answer;
    /* One for the screen's life: a batcher made every frame holds its buffer until it is collected */
    private Batcher2D batcher;

    public RecapQuitScreen(Consumer<Boolean> answer)
    {
        super(Text.literal(L10n.lang("bbs.recap.quit.title").get()));

        this.answer = answer;
    }

    private List<OrderedText> lines()
    {
        return this.textRenderer.wrapLines(Text.literal(L10n.lang("bbs.recap.quit.message").get()), WIDTH - PADDING * 2);
    }

    private int cardHeight()
    {
        return HEADER + PADDING + this.lines().size() * 11 + PADDING + BUTTON_HEIGHT + PADDING;
    }

    private int cardX()
    {
        return (this.width - WIDTH) / 2;
    }

    private int cardY()
    {
        return (this.height - this.cardHeight()) / 2;
    }

    /** Which button the point is over: 1 leaves, 0 stays, -1 neither. */
    private int buttonAt(double x, double y)
    {
        int top = this.cardY() + this.cardHeight() - PADDING - BUTTON_HEIGHT;
        int each = (WIDTH - PADDING * 3) / 2;

        if (y < top || y >= top + BUTTON_HEIGHT)
        {
            return -1;
        }

        if (x >= this.cardX() + PADDING && x < this.cardX() + PADDING + each)
        {
            return 1;
        }

        return x >= this.cardX() + WIDTH - PADDING - each && x < this.cardX() + WIDTH - PADDING ? 0 : -1;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta)
    {
        this.renderBackground(context, mouseX, mouseY, delta);

        if (this.batcher == null)
        {
            this.batcher = new Batcher2D(context);
        }

        this.batcher.setContext(context);

        int x = this.cardX();
        int y = this.cardY();
        int height = this.cardHeight();
        int each = (WIDTH - PADDING * 3) / 2;
        int top = y + height - PADDING - BUTTON_HEIGHT;
        int hover = this.buttonAt(mouseX, mouseY);

        RecapStyle.surface(this.batcher, x, y, x + WIDTH, y + height, HEADER, true);
        this.batcher.box(x + PADDING, y + 8, x + PADDING + 6, y + 14, RecapStyle.red());
        RecapStyle.button(this.batcher, x + PADDING, top, x + PADDING + each, top + BUTTON_HEIGHT, false, hover == 1);
        RecapStyle.button(this.batcher, x + WIDTH - PADDING - each, top, x + WIDTH - PADDING, top + BUTTON_HEIGHT, true, hover == 0);
        this.batcher.flush();

        context.drawText(this.textRenderer, this.title, x + PADDING + 12, y + 7, RecapStyle.text(), RecapStyle.headerShadow());

        int line = y + HEADER + PADDING;

        for (OrderedText text : this.lines())
        {
            context.drawText(this.textRenderer, text, x + PADDING, line, RecapStyle.text(), false);
            line += 11;
        }

        this.label(context, L10n.lang("bbs.recap.quit.yes").get(), x + PADDING + each / 2, top, RecapStyle.red());
        this.label(context, L10n.lang("bbs.recap.quit.no").get(), x + WIDTH - PADDING - each / 2, top, Colors.WHITE);
        context.draw();
        this.batcher.setContext(null);
    }

    private void label(DrawContext context, String text, int center, int top, int color)
    {
        context.drawText(this.textRenderer, text, center - this.textRenderer.getWidth(text) / 2, top + (BUTTON_HEIGHT - 8) / 2, color, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        int at = button == 0 ? this.buttonAt(mouseX, mouseY) : -1;

        if (at >= 0)
        {
            this.answer.accept(at == 1);

            return true;
        }

        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers)
    {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE)
        {
            this.answer.accept(false);

            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean shouldCloseOnEsc()
    {
        return false;
    }
}
