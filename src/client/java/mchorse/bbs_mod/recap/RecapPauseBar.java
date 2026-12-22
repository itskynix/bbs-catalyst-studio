package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.recap.RecapStyle;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.screen.narration.NarrationPart;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class RecapPauseBar extends ClickableWidget
{
    private static final int BUTTON = 22;
    private static final int BUTTON_H = 20;
    private static final int GAP = 2;
    private static final int GROUP_GAP = 9;
    private static final int PADDING = 4;
    private static final int TIME_H = 12;
    private static final int BOTTOM = 6;
    private static final int FOLDED_H = 18;
    private static final int FOLDED_TIME = 50;

    private enum Action
    {
        START("start", Icons.PLAY),
        STOP("stop", Icons.STOP),
        SAVE("save", Icons.SAVE),
        CANCEL("cancel", Icons.CLOSE),
        MARKER("marker", Icons.BOOKMARK),
        INSTANT("instant", Icons.RECAP_INSTANT),
        FOLD("fold", Icons.ARROW_DOWN);

        final String id;
        final Icon icon;

        Action(String id, Icon icon)
        {
            this.id = id;
            this.icon = icon;
        }
    }

    private final List<Action> actions = new ArrayList<>();
    private final Batcher2D batcher = new Batcher2D(null);
    private final boolean compact;
    private final int screenWidth;
    private final int screenHeight;

    private int buttonsX;
    private int buttonsY;

    public RecapPauseBar(int screenWidth, int screenHeight)
    {
        super(0, 0, 0, 0, Text.literal(L10n.lang("bbs.recap.bar.title").get()));

        this.actions.add(Action.START);
        this.actions.add(Action.STOP);
        this.actions.add(Action.SAVE);
        this.actions.add(Action.CANCEL);
        this.actions.add(Action.MARKER);

        if (RecapRecorder.isInstantEnabled())
        {
            this.actions.add(Action.INSTANT);
        }

        this.actions.add(Action.FOLD);

        this.compact = screenHeight < 260;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;

        this.layout();
    }

    private static boolean isFolded()
    {
        return BBSSettings.recapPauseBarFolded.get();
    }

    private void layout()
    {
        if (isFolded())
        {
            boolean idle = RecapRecorder.getState() == RecapRecorder.State.IDLE;

            this.place(PADDING * 2 + 32 + (idle ? 0 : FOLDED_TIME), FOLDED_H);

            return;
        }

        int rowWidth = this.offset(this.actions.size() - 1) + BUTTON;
        int timeWidth = this.compact ? 46 : 0;
        int width = rowWidth + timeWidth + PADDING * 2;
        int height = BUTTON_H + PADDING * 2 + (this.compact ? 0 : TIME_H);

        this.place(width, height);

        this.buttonsX = this.getX() + PADDING + timeWidth;
        this.buttonsY = this.getY() + PADDING + (this.compact ? 0 : TIME_H);
    }

    private void place(int width, int height)
    {
        this.setWidth(width);
        this.height = height;
        this.setX((this.screenWidth - width) / 2);
        this.setY(this.screenHeight - height - BOTTOM);
    }

    private boolean startsGroup(int index)
    {
        return index == 4 || index == this.actions.size() - 1;
    }

    private int offset(int index)
    {
        int x = index * (BUTTON + GAP);

        for (int i = 1; i <= index; i++)
        {
            x += this.startsGroup(i) ? GROUP_GAP : 0;
        }

        return x;
    }

    private boolean enabled(Action action)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        RecapRecorder.State state = RecapRecorder.getState();

        if (action == Action.FOLD)
        {
            return true;
        }

        if (mc.world == null)
        {
            return false;
        }

        return switch (action)
        {
            case START -> state != RecapRecorder.State.RECORDING;
            case STOP -> state == RecapRecorder.State.RECORDING;
            case SAVE, CANCEL -> state != RecapRecorder.State.IDLE;
            case MARKER -> state == RecapRecorder.State.RECORDING || state == RecapRecorder.State.IDLE;
            case INSTANT -> RecapRecorder.isInstantEnabled() && RecapRecorder.getInstantTicks() > 0;
            case FOLD -> true;
        };
    }

    private boolean primary(Action action)
    {
        return switch (RecapRecorder.getState())
        {
            case IDLE -> action == Action.START;
            case RECORDING -> action == Action.STOP;
            case STOPPED -> action == Action.SAVE;
        };
    }

    private Action actionAt(double mouseX, double mouseY)
    {
        if (mouseY < this.buttonsY || mouseY >= this.buttonsY + BUTTON_H)
        {
            return null;
        }

        for (int i = 0; i < this.actions.size(); i++)
        {
            int x = this.buttonsX + this.offset(i);

            if (mouseX >= x && mouseX < x + BUTTON)
            {
                return this.actions.get(i);
            }
        }

        return null;
    }

    @Override
    public void onClick(double mouseX, double mouseY)
    {
        if (isFolded())
        {
            this.toggleFold();

            return;
        }

        Action action = this.actionAt(mouseX, mouseY);

        if (action == null || !this.enabled(action))
        {
            return;
        }

        switch (action)
        {
            case START -> RecapRecorder.startWithMessage();
            case STOP -> RecapRecorder.stopWithMessage();
            case SAVE -> RecapRecorder.saveWithMessage();
            case CANCEL -> RecapRecorder.cancelWithMessage();
            case MARKER -> RecapRecorder.markerWithMessage();
            case INSTANT -> RecapRecorder.saveInstantWithMessage();
            case FOLD -> this.toggleFold();
        }
    }

    private void toggleFold()
    {
        BBSSettings.recapPauseBarFolded.set(!isFolded());
        this.layout();
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta)
    {
        this.batcher.setContext(context);

        try
        {
            if (isFolded())
            {
                this.layout();
                this.renderFolded(context, mouseX, mouseY, delta);

                return;
            }

            Batcher2D batcher = this.batcher;
            TextRenderer font = MinecraftClient.getInstance().textRenderer;
            int x = this.getX();
            int y = this.getY();
            int ex = x + this.width;
            int ey = y + this.height;
            int accent = Colors.A100 | BBSSettings.primaryColor.get();

            RecapStyle.surface(batcher, x, y, ex, ey, this.compact ? 0 : PADDING + TIME_H - 1, false);

            this.renderTime(batcher, font, accent, delta);

            Action hovered = this.actionAt(mouseX, mouseY);

            for (int i = 0; i < this.actions.size(); i++)
            {
                Action action = this.actions.get(i);
                int bx = this.buttonsX + this.offset(i);
                boolean enabled = this.enabled(action);
                boolean hover = enabled && action == hovered;

                if (this.startsGroup(i))
                {
                    batcher.box(bx - GROUP_GAP / 2 - 2, this.buttonsY + 3, bx - GROUP_GAP / 2 - 1, this.buttonsY + BUTTON_H - 3, RecapStyle.divider());
                }

                boolean primary = enabled && this.primary(action);

                RecapStyle.button(batcher, bx, this.buttonsY, bx + BUTTON, this.buttonsY + BUTTON_H, primary, hover);

                int color = action == Action.CANCEL && enabled ? RecapStyle.red() : RecapStyle.buttonIcon(primary, enabled);

                batcher.icon(action.icon, color, bx + BUTTON / 2F, this.buttonsY + BUTTON_H / 2F, 0.5F, 0.5F);
            }

            batcher.flush();

            if (hovered != null)
            {
                context.drawTooltip(font, Text.literal(this.tooltipOf(hovered)), mouseX, mouseY);
            }
        }
        finally
        {
            this.batcher.setContext(null);
        }
    }

    private void renderFolded(DrawContext context, int mouseX, int mouseY, float transition)
    {
        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        RecapRecorder.State state = RecapRecorder.getState();
        int x = this.getX();
        int y = this.getY();
        int ex = x + this.width;
        int my = y + this.height / 2;
        boolean hover = mouseX >= x && mouseX < ex && mouseY >= y && mouseY < y + this.height;

        RecapStyle.surface(this.batcher, x, y, ex, y + this.height, 0, false);
        this.batcher.icon(Icons.RECAP_STUDIO, RecapStyle.text(), x + PADDING + 8, my, 0.5F, 0.5F);
        this.batcher.icon(Icons.ARROW_UP, hover ? RecapStyle.text() : RecapStyle.dim(), ex - PADDING - 8, my, 0.5F, 0.5F);

        if (state != RecapRecorder.State.IDLE)
        {
            String time = RecapTime.format((int) RecapRecorder.getTime(transition));
            int dot = state == RecapRecorder.State.RECORDING ? RecapStyle.red() : Colors.A100 | BBSSettings.primaryColor.get();
            float timeX = x + this.width / 2F - (font.getWidth(time) - 6) / 2F;

            this.batcher.box(timeX - 7, my - 2, timeX - 3, my + 2, dot);
            this.batcher.text(time, timeX, my - font.fontHeight / 2, RecapStyle.text(), false);
        }

        this.batcher.flush();

        if (hover)
        {
            context.drawTooltip(font, Text.literal(L10n.lang("bbs.recap.bar.unfold").get()), mouseX, mouseY);
        }
    }

    private void renderTime(Batcher2D batcher, TextRenderer font, int accent, float transition)
    {
        RecapRecorder.State state = RecapRecorder.getState();
        String time = RecapTime.format((int) RecapRecorder.getTime(transition));

        if (!this.compact && state == RecapRecorder.State.RECORDING && MinecraftClient.getInstance().isPaused())
        {
            time += "  " + L10n.lang("bbs.recap.bar.waiting").get();
        }

        int color = this.compact ? (state == RecapRecorder.State.IDLE ? RecapStyle.dim() : RecapStyle.text()) : (state == RecapRecorder.State.IDLE ? 0xb0ffffff : Colors.WHITE);
        int width = font.getWidth(time);
        int centerX = this.compact ? this.getX() + PADDING + 23 : this.getX() + this.width / 2;
        int textY = this.compact ? this.buttonsY + (BUTTON_H - font.fontHeight) / 2 : this.getY() + PADDING;

        batcher.text(time, centerX - width / 2F, textY, color, !this.compact && RecapStyle.headerShadow());

        if (state != RecapRecorder.State.IDLE)
        {
            int dot = state == RecapRecorder.State.RECORDING ? RecapStyle.red() : accent;
            int dx = centerX - width / 2 - 8;

            batcher.box(dx, textY + 2, dx + 4, textY + 6, dot);
        }
    }

    private String tooltipOf(Action action)
    {
        String text = L10n.lang("bbs.recap.bar." + action.id).get();

        if (action == Action.START && RecapRecorder.getState() == RecapRecorder.State.STOPPED)
        {
            return L10n.lang("bbs.recap.bar.resume").get();
        }

        if (action == Action.START)
        {
            return text + "  " + BBSModClient.getKeyRecapRecord().getBoundKeyLocalizedText().getString();
        }

        if (action == Action.INSTANT)
        {
            return text + "  " + RecapTime.format(RecapRecorder.getInstantTicks()) + "  " + BBSModClient.getKeyRecapInstant().getBoundKeyLocalizedText().getString();
        }

        if (action == Action.MARKER)
        {
            return text + "  " + BBSModClient.getKeyRecapMarker().getBoundKeyLocalizedText().getString();
        }

        return text;
    }

    @Override
    protected void appendClickableNarrations(NarrationMessageBuilder builder)
    {
        builder.put(NarrationPart.TITLE, this.getMessage());
    }
}
