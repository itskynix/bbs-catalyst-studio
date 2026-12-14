package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.camera.data.Placement;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.ui.film.clips.UIDialogueClip;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;

public final class DialogueGuide
{
    private record Row(String text, int color, boolean separator)
    {}

    private static final class Card
    {
        private final List<Row> rows = new ArrayList<>();
        private final Placement placement;
        private final int accent;
        private final int width;
        private float progress;

        private Card(DialogueClip cue, int width)
        {
            this.placement = cue.placement.get();
            this.accent = Colors.A100 | cue.accent.get();
            this.width = width;
        }

        private void add(FontRenderer font, String text, int color, boolean separator)
        {
            if (!text.isBlank())
            {
                for (String line : font.wrap(text, this.width - 18))
                {
                    this.rows.add(new Row(line, color, separator));
                    separator = false;
                }
            }
        }

        private void render(Batcher2D batcher, Area area)
        {
            int lineHeight = batcher.getFont().getHeight() + 3;
            int height = 10 + this.rows.size() * lineHeight;

            for (Row row : this.rows)
            {
                if (row.separator)
                {
                    height += 7;
                }
            }

            Placement p = this.placement;
            float sx = Math.min(p.scaleX, (area.w - 12F) / this.width);
            float sy = Math.min(p.scaleY, (area.h - 12F) / height);
            float ratio = area.h / Placement.HEIGHT;
            float x = area.x + area.w * p.windowX - this.width * sx * p.anchorX + ratio * p.offsetX;
            float y = area.y + area.h * p.windowY - height * sy * p.anchorY + ratio * p.offsetY;
            int top = area.h > height * sy + 44 ? 28 : 6;
            int bottom = area.h > height * sy + 84 ? 45 : 7;

            x = Math.max(area.x + 6, Math.min(area.ex() - 6 - this.width * sx, x));
            y = Math.max(area.y + top, Math.min(area.ey() - bottom - height * sy, y));

            MatrixStack stack = batcher.getContext().getMatrices();
            stack.push();
            try
            {
                stack.translate(Math.round(x), Math.round(y), 0);
                stack.scale(sx, sy, 1F);
                batcher.box(0, 0, this.width, height, 0xe7081721);
                batcher.box(0, 0, 2, height, this.accent);
                batcher.box(0, height - 1, Math.round(this.width * this.progress), height, this.accent);
                int rowY = 6;

                for (Row row : this.rows)
                {
                    if (row.separator)
                    {
                        batcher.box(9, rowY + 1, this.width - 9, rowY + 2, 0xff324754);
                        rowY += 7;
                    }

                    batcher.text(row.text, 9, rowY, row.color);
                    rowY += lineHeight;
                }
            }
            finally
            {
                stack.pop();
            }
        }
    }

    private static final int OTHER_LINE = 0xff7d8e99;

    private static boolean isOwn(DialogueClip cue, String actor)
    {
        return actor == null || cue.actor.get().isBlank() || cue.actor.get().equals(actor);
    }

    public static void render(Batcher2D batcher, Area area, Film film, int tick, boolean recording)
    {
        render(batcher, area, film, tick, recording, null);
    }

    public static void render(Batcher2D batcher, Area area, Film film, int tick, boolean recording, String actor)
    {
        if (film == null || area.w < 100 || area.h < 64 || BBSModClient.getVideoRecorder().isRecording())
        {
            return;
        }

        DialogueClip.Cues cues = DialogueClip.at(film.camera.get(), tick, recording);

        if (cues == null)
        {
            return;
        }

        FontRenderer font = batcher.getFont();
        int width = Math.min(260, Math.min(area.w - 12, Math.max(160, area.w * 2 / 3)));
        List<Card> cards = new ArrayList<>();

        for (DialogueClip cue : cues.active())
        {
            Card card = null;
            for (Card other : cards)
            {
                if (other.placement.equals(cue.placement.get()))
                {
                    card = other;
                    break;
                }
            }

            if (card == null)
            {
                card = new Card(cue, width);
                card.progress = (tick - cue.tick.get()) / (float) cue.duration.get();
                cards.add(card);
            }

            boolean split = !card.rows.isEmpty();
            card.add(font, cue.speaker.get(), Colors.A100 | cue.accent.get(), split);
            card.add(font, cue.line.get(), isOwn(cue, actor) ? Colors.WHITE : OTHER_LINE, split && cue.speaker.get().isBlank());
            if (cue.showNote.get())
            {
                card.add(font, cue.note.get(), 0xffffd184, false);
            }
        }

        DialogueClip next = cues.next();
        if (next != null && (cards.isEmpty() || cues.active().get(0).showNext.get()))
        {
            if (cards.isEmpty())
            {
                cards.add(new Card(next, width));
            }

            Card card = cards.get(0);
            int tenths = (next.tick.get() - tick + 1) / 2;
            String time = UIDialogueClip.key("remaining").format(tenths / 10 + "." + tenths % 10).get();
            String speaker = next.speaker.get().isBlank() ? "" : " · " + next.speaker.get();

            card.add(font, UIDialogueClip.key("upcoming").get() + speaker + "   " + time, Colors.A100 | next.accent.get(), !card.rows.isEmpty());
            card.add(font, next.line.get(), isOwn(next, actor) ? 0xffcadbe6 : OTHER_LINE, false);
        }

        for (Card card : cards)
        {
            card.render(batcher, area);
        }
    }
}
