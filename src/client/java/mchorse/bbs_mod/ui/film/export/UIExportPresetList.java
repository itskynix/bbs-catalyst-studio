package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.camera.export.AudioCodec;
import mchorse.bbs_mod.camera.export.ExportFiles;
import mchorse.bbs_mod.camera.export.ExportPresetGroup;
import mchorse.bbs_mod.camera.export.ExportPresets;
import mchorse.bbs_mod.camera.export.RateControl;
import mchorse.bbs_mod.camera.export.VideoCodec;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class UIExportPresetList extends UIElement
{
    private static final int HEADER_HEIGHT = 18;
    private static final int ROW_HEIGHT = 26;
    private static final int ACTION_SIZE = 18;

    private final Scroll scroll = new Scroll(this.area, ROW_HEIGHT);
    private final List<Row> rows = new ArrayList<>();
    private final List<Action> actions = new ArrayList<>();
    private final Consumer<VideoExportProfile> callback;

    private IKey empty = IKey.EMPTY;
    private String selected = "";
    private VideoExportProfile hovered;
    private Action hoveredAction;
    private boolean revealed;

    public UIExportPresetList(Consumer<VideoExportProfile> callback)
    {
        this.callback = callback;
    }

    public UIExportPresetList empty(IKey empty)
    {
        this.empty = empty;

        return this;
    }

    public UIExportPresetList action(Icon icon, IKey label, Consumer<VideoExportProfile> callback)
    {
        this.actions.add(new Action(icon, label, callback));

        return this;
    }

    public void select(String id)
    {
        this.selected = id;
    }

    public void setBuiltIn()
    {
        this.rows.clear();

        for (ExportPresetGroup group : ExportPresetGroup.values())
        {
            this.add(group, null, HEADER_HEIGHT);

            for (VideoExportProfile profile : ExportPresets.get(group))
            {
                this.add(group, profile, ROW_HEIGHT);
            }
        }
    }

    public void setProfiles(List<VideoExportProfile> profiles)
    {
        this.rows.clear();

        for (VideoExportProfile profile : profiles)
        {
            this.add(null, profile, ROW_HEIGHT);
        }

        this.scroll.scrollSize = this.getContentHeight();
        this.scroll.clamp();
    }

    private void add(ExportPresetGroup group, VideoExportProfile profile, int height)
    {
        this.rows.add(new Row(group, profile, this.getContentHeight(), height));
    }

    private int getContentHeight()
    {
        if (this.rows.isEmpty())
        {
            return 0;
        }

        Row last = this.rows.get(this.rows.size() - 1);

        return last.y + last.height;
    }

    public VideoExportProfile getHovered()
    {
        return this.hovered;
    }

    public IKey getHoveredAction()
    {
        return this.hoveredAction == null ? null : this.hoveredAction.label;
    }

    @Override
    public void resize()
    {
        super.resize();

        this.scroll.scrollSize = this.getContentHeight();
        this.scroll.clamp();

        if (!this.revealed && this.area.h > 0)
        {
            this.revealed = true;
            this.reveal();
        }
    }

    private void reveal()
    {
        for (Row row : this.rows)
        {
            if (row.profile != null && row.profile.getId().equals(this.selected))
            {
                this.scroll.setScroll(row.y - (this.area.h - row.height) / 2D);
                this.scroll.clamp();
            }
        }
    }

    private int getRight()
    {
        return this.area.ex() - (this.scroll.hasScrollbar() ? this.scroll.getScrollbarWidth() : 0);
    }

    private Row getRow(UIContext context)
    {
        if (!this.area.isInside(context) || context.mouseX >= this.getRight())
        {
            return null;
        }

        int y = context.mouseY - this.area.y + (int) this.scroll.getScroll();

        for (Row row : this.rows)
        {
            if (row.profile != null && y >= row.y && y < row.y + row.height)
            {
                return row;
            }
        }

        return null;
    }

    private Action getAction(UIContext context)
    {
        int index = (this.getRight() - 3 - context.mouseX - 1) / ACTION_SIZE;

        if (context.mouseX >= this.getRight() - 3 || index >= this.actions.size())
        {
            return null;
        }

        return this.actions.get(this.actions.size() - 1 - index);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.scroll.mouseClicked(context))
        {
            return true;
        }

        Row row = context.mouseButton == 0 ? this.getRow(context) : null;

        if (row == null)
        {
            return super.subMouseClicked(context);
        }

        Action action = this.getAction(context);

        if (action == null)
        {
            this.callback.accept(row.profile);
        }
        else
        {
            action.callback.accept(row.profile);
        }

        return true;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return this.scroll.mouseScroll(context) || super.subMouseScrolled(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.scroll.drag(context);

        Row hoveredRow = this.getRow(context);

        this.hovered = hoveredRow == null ? null : hoveredRow.profile;
        this.hoveredAction = hoveredRow == null ? null : this.getAction(context);

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A50);
        context.batcher.clip(this.area, context);

        for (Row row : this.rows)
        {
            int y = this.area.y + row.y - (int) this.scroll.getScroll();

            if (y + row.height > this.area.y && y < this.area.ey())
            {
                this.renderRow(context, row, y, row == hoveredRow);
            }
        }

        if (this.rows.isEmpty())
        {
            this.renderEmpty(context);
        }

        context.batcher.unclip(context);
        this.scroll.renderScrollbar(context.batcher);

        super.render(context);
    }

    private void renderRow(UIContext context, Row row, int y, boolean hover)
    {
        FontRenderer font = context.batcher.getFont();
        int x = this.area.x;
        int w = this.getRight() - x;

        if (row.profile == null)
        {
            RowStyle.row(context.batcher, x, y, w, row.height, row.group.getColor(), true, false, false);
            context.batcher.icon(row.group.getIcon(), Colors.A100 | row.group.getColor(), x + 12, y + row.height / 2F, 0.5F, 0.5F);
            context.batcher.textShadow(font.limitToWidth(row.group.getLabel().get(), w - 28), x + 24, y + 5, Colors.WHITE);

            return;
        }

        boolean picked = row.profile.getId().equals(this.selected);
        boolean buttons = hover && !this.actions.isEmpty();
        int left = x + (row.group == null ? 8 : 24);
        int limit = x + w - 6 - left - (buttons ? this.actions.size() * ACTION_SIZE + 2 : 0);

        RowStyle.row(context.batcher, x, y, w, row.height, 0, false, hover, picked);
        context.batcher.textShadow(font.limitToWidth(ExportPresets.getTitle(row.profile), limit), left, y + 4, RowStyle.textColor(hover || picked));
        context.batcher.text(font.limitToWidth(getSummary(row.profile, false), limit), left, y + 15, Colors.LIGHTER_GRAY);

        if (buttons)
        {
            for (int i = 0; i < this.actions.size(); i++)
            {
                Action action = this.actions.get(i);
                float ix = this.getRight() - 3 - (this.actions.size() - i) * ACTION_SIZE + ACTION_SIZE / 2F;

                context.batcher.icon(action.icon, action == this.hoveredAction ? Colors.WHITE : Colors.GRAY, ix, y + row.height / 2F, 0.5F, 0.5F);
            }
        }
    }

    private void renderEmpty(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        List<String> lines = font.wrap(this.empty.get(), Math.max(20, this.area.w - 30));
        int y = this.area.my() - lines.size() * 6;

        for (String line : lines)
        {
            context.batcher.textShadow(line, this.area.mx() - font.getWidth(line) / 2F, y, Colors.LIGHTER_GRAY);

            y += 12;
        }
    }

    public static String getSummary(VideoExportProfile profile, boolean full)
    {
        List<String> parts = new ArrayList<>();

        if (ExportFiles.isAudioOnly(profile))
        {
            parts.add(ExportFiles.audioExtension(profile.getAudioCodec()));
            parts.add(getAudio(profile));

            return String.join(", ", parts);
        }

        boolean sized = profile.getWidth() > 0 && profile.getHeight() > 0;
        boolean gif = profile.getFormat().isGif();
        double fps = gif ? profile.getGifFps() : profile.getFrameRate();

        parts.add(sized ? profile.getWidth() + "x" + profile.getHeight() : key("film_size").get());

        if (fps > 0D)
        {
            parts.add(Math.round(fps) + " FPS");
        }

        parts.add(getCodec(profile.getCodec()));

        if (!full)
        {
            return String.join(", ", parts);
        }

        parts.add(profile.getFormat().getExtension());

        if (gif)
        {
            parts.add(key("colors").format(profile.getGifMaxColors()).get());
        }
        else if (!profile.getFormat().isImageSequence())
        {
            parts.add(getRate(profile));
            parts.add(profile.isExportAudio() ? key("sound").format(getAudio(profile)).get() : key("no_sound").get());
        }

        return String.join(", ", parts);
    }

    private static String getRate(VideoExportProfile profile)
    {
        if (profile.getCodec() == VideoCodec.PRORES || profile.getRateControl() == RateControl.LOSSLESS)
        {
            return key("master").get();
        }

        if (profile.getRateControl() == RateControl.CRF)
        {
            return key("quality").format(profile.getQuality()).get();
        }

        return String.format(Locale.ROOT, "%.1f Mbps", profile.getBitrate() / 1000F);
    }

    private static String getCodec(VideoCodec codec)
    {
        if (codec == VideoCodec.H264)
        {
            return "H.264";
        }

        if (codec == VideoCodec.H265)
        {
            return "H.265";
        }

        return codec == VideoCodec.PRORES ? "ProRes" : codec.name();
    }

    private static String getAudio(VideoExportProfile profile)
    {
        AudioCodec codec = profile.getAudioCodec();

        if (codec == AudioCodec.AAC || codec == AudioCodec.MP3 || codec == AudioCodec.OPUS)
        {
            return (codec == AudioCodec.OPUS ? "Opus" : codec.name()) + " " + profile.getAudioBitrate() + " kbps";
        }

        return codec == AudioCodec.PCM_16 ? "PCM 16 bit" : key("no_sound").get();
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.ui.deliver.presets.spec_" + id);
    }

    private static class Row
    {
        private final ExportPresetGroup group;
        private final VideoExportProfile profile;
        private final int y;
        private final int height;

        private Row(ExportPresetGroup group, VideoExportProfile profile, int y, int height)
        {
            this.group = group;
            this.profile = profile;
            this.y = y;
            this.height = height;
        }
    }

    private static class Action
    {
        private final Icon icon;
        private final IKey label;
        private final Consumer<VideoExportProfile> callback;

        private Action(Icon icon, IKey label, Consumer<VideoExportProfile> callback)
        {
            this.icon = icon;
            this.label = label;
            this.callback = callback;
        }
    }
}
