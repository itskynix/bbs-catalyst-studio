package mchorse.bbs_mod.settings.ui;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.videodance.DanceFiles;

import java.util.List;
import java.util.Locale;

public class UIDanceModelsRow extends UIElement
{
    private static final int BLOCK = 44;
    private static final int BUTTON_WIDTH = 120;
    private static final int MUTED = 0xFFA8B0B8;
    private static final int GOOD = 0xFF37D67A;
    private static final int BAD = 0xFFFF6B5E;
    private static final float MEGABYTE = 1048576F;

    private final UIButton core;
    private final UIButton folder;

    public static class Row implements UISettingsLayout.IValueRow
    {
        @Override
        public List<BaseValue> getValues()
        {
            return List.of(BBSSettings.danceModels);
        }

        @Override
        public List<UIElement> create(UIElement ui)
        {
            return List.of(UIValueFactory.label(BBSSettings.danceModels), new UIDanceModelsRow());
        }
    }

    public UIDanceModelsRow()
    {
        this.h(BLOCK + 30);

        this.core = new UIButton(IKey.EMPTY, (b) -> this.toggleCore());
        this.folder = new UIButton(L10n.lang("bbs.ui.video_dance.models.folder"), (b) ->
        {
            DanceFiles.getFolder().mkdirs();
            UIUtils.openFolder(DanceFiles.getFolder());
        });

        this.core.relative(this).x(1F, -BUTTON_WIDTH).y(6).w(BUTTON_WIDTH).h(20);
        this.folder.relative(this).x(0).y(BLOCK + 6).w(BUTTON_WIDTH + 40).h(20);
        this.folder.tooltip(L10n.lang("bbs.ui.video_dance.models.folder_tooltip"));

        this.add(this.core, this.folder);
    }

    private void toggleCore()
    {
        if (DanceFiles.isDownloading())
        {
            DanceFiles.cancel();
        }
        else if (!DanceFiles.isInstalled())
        {
            DanceFiles.install();
        }
    }

    private void refresh()
    {
        boolean supported = DanceFiles.isSupported();
        boolean busy = DanceFiles.isDownloading();
        boolean installed = DanceFiles.isInstalled();

        this.core.label = busy ? L10n.lang("bbs.ui.video_dance.models.stop") : installed ? L10n.lang("bbs.ui.video_dance.models.ready") : L10n.lang("bbs.ui.video_dance.models.download");
        this.core.setEnabled(supported && (busy || !installed));
    }

    private void block(UIContext context, FontRenderer font, int y, IKey title, IKey info, IKey status, int statusColor, boolean downloading)
    {
        int x = this.area.x;
        int width = this.area.w - BUTTON_WIDTH - 12;

        context.batcher.text(font.limitToWidth(title.get(), width), x, y + 5, Colors.WHITE, false);
        context.batcher.text(font.limitToWidth(info.get(), width), x, y + 17, MUTED, false);
        context.batcher.text(font.limitToWidth(status.get(), width), x, y + 28, statusColor, false);

        if (downloading)
        {
            float done = DanceFiles.getDownloaded() / (float) Math.max(1L, DanceFiles.getTotal());
            int bar = this.area.w - BUTTON_WIDTH - 12;

            context.batcher.box(x, y + BLOCK - 4, x + bar, y + BLOCK - 1, 0x60000000);
            context.batcher.box(x, y + BLOCK - 4, x + (int) (bar * Math.min(1F, done)), y + BLOCK - 1, GOOD);
        }
    }

    private IKey status(boolean installed, boolean downloading, boolean failed, long bytes)
    {
        if (!DanceFiles.isSupported())
        {
            return L10n.lang("bbs.ui.video_dance.models.unsupported");
        }

        if (downloading)
        {
            return L10n.lang("bbs.ui.video_dance.status.downloading").format(
                String.format(Locale.ROOT, "%.0f", DanceFiles.getDownloaded() / MEGABYTE),
                String.format(Locale.ROOT, "%.0f", DanceFiles.getTotal() / MEGABYTE)
            );
        }

        if (installed)
        {
            return L10n.lang("bbs.ui.video_dance.models.installed");
        }

        if (failed)
        {
            return L10n.lang("bbs.ui.video_dance.status.download_failed");
        }

        return L10n.lang("bbs.ui.video_dance.models.missing").format(String.format(Locale.ROOT, "%.0f", bytes / MEGABYTE));
    }

    @Override
    public void render(UIContext context)
    {
        this.refresh();

        FontRenderer font = context.batcher.getFont();
        boolean busy = DanceFiles.isDownloading();
        boolean installed = DanceFiles.isInstalled();
        boolean failed = DanceFiles.hasFailed() && !busy;

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0x30000000);

        this.block(
            context, font, this.area.y,
            L10n.lang(DanceFiles.useDepth() ? "bbs.ui.video_dance.models.with_depth" : "bbs.ui.video_dance.models.core"),
            L10n.lang(DanceFiles.useDepth() ? "bbs.ui.video_dance.models.depth_info" : "bbs.ui.video_dance.models.core_info"),
            this.status(installed, busy, failed, DanceFiles.getMissingBytes()),
            installed ? GOOD : failed ? BAD : MUTED,
            busy
        );

        super.render(context);
    }
}
