package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.camera.export.ExportPresets;
import mchorse.bbs_mod.camera.export.ExportProfiles;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIExportPresetsOverlayPanel extends UIOverlayPanel
{
    private static final int INFO_HEIGHT = 56;

    public final UILabel builtInLabel;
    public final UILabel customLabel;
    public final UIExportPresetList builtIn;
    public final UIExportPresetList custom;
    public final UIButton save;

    private final Supplier<VideoExportProfile> current;
    private final Consumer<VideoExportProfile> callback;

    private VideoExportProfile shown;

    public UIExportPresetsOverlayPanel(Supplier<VideoExportProfile> current, Consumer<VideoExportProfile> callback)
    {
        super(key("title"));

        this.icon(Icons.LIST);

        this.current = current;
        this.callback = callback;
        this.shown = current.get();

        this.builtInLabel = UI.label(key("built_in"));
        this.customLabel = UI.label(key("custom"));

        this.builtIn = new UIExportPresetList(this::pick);
        this.builtIn.setBuiltIn();
        this.builtIn.select(this.shown.getId());

        this.custom = new UIExportPresetList(this::pick)
            .empty(key("empty"))
            .action(Icons.SAVED, key("update"), this::update)
            .action(Icons.EDIT, key("rename"), this::rename)
            .action(Icons.TRASH, key("remove"), this::remove);
        this.custom.setProfiles(ExportProfiles.getCustomProfiles());
        this.custom.select(this.shown.getId());

        this.save = new UIButton(key("save"), (b) -> promptSave(this.getContext(), this.current, (profile) -> this.refresh(profile)));

        this.content.add(this.builtInLabel, this.customLabel, this.builtIn, this.custom, this.save);
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.ui.deliver.presets." + id);
    }

    public static void promptSave(UIContext context, Supplier<VideoExportProfile> current, Consumer<VideoExportProfile> callback)
    {
        UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(L10n.lang("bbs.ui.deliver.save_preset"), L10n.lang("bbs.ui.deliver.save_preset_prompt"), (name) ->
        {
            if (name == null || name.trim().isEmpty())
            {
                return;
            }

            VideoExportProfile profile = current.get();

            profile.setId("custom_" + StringUtils.createTimestampFilename());
            profile.setName(name.trim());
            ExportProfiles.addProfile(profile.copy());
            callback.accept(profile);
        });

        UIOverlay.addOverlay(context, prompt);
    }

    private void refresh(VideoExportProfile profile)
    {
        this.custom.setProfiles(ExportProfiles.getCustomProfiles());

        if (profile != null)
        {
            this.shown = profile;
            this.builtIn.select(profile.getId());
            this.custom.select(profile.getId());
        }
    }

    private void pick(VideoExportProfile profile)
    {
        this.callback.accept(profile);
        this.close();
    }

    private void update(VideoExportProfile profile)
    {
        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(key("update"), key("update_message").format(profile.getName()), (confirmed) ->
        {
            if (confirmed)
            {
                VideoExportProfile replacement = this.current.get().copy();

                ExportProfiles.replaceProfile(profile, replacement);
                this.pick(replacement);
            }
        }));
    }

    private void rename(VideoExportProfile profile)
    {
        UIPromptOverlayPanel prompt = new UIPromptOverlayPanel(key("rename"), L10n.lang("bbs.ui.deliver.save_preset_prompt"), (name) ->
        {
            if (name == null || name.trim().isEmpty())
            {
                return;
            }

            ExportProfiles.renameProfile(profile, name.trim());

            VideoExportProfile current = this.current.get();

            if (current.getId().equals(profile.getId()))
            {
                current.setName(profile.getName());
            }

            this.refresh(null);
        });

        prompt.text.setText(profile.getName());
        UIOverlay.addOverlay(this.getContext(), prompt);
    }

    private void remove(VideoExportProfile profile)
    {
        UIOverlay.addOverlay(this.getContext(), new UIConfirmOverlayPanel(key("remove"), key("remove_message").format(profile.getName()), (confirmed) ->
        {
            if (confirmed)
            {
                ExportProfiles.removeProfile(profile);
                this.refresh(null);
            }
        }));
    }

    @Override
    public void resize()
    {
        int listHeight = -INFO_HEIGHT - 30;

        this.builtInLabel.relative(this.content).xy(8, 8).w(0.5F, -12).h(12);
        this.customLabel.relative(this.content).x(0.5F, 5).y(8).w(0.5F, -12).h(12);
        this.builtIn.relative(this.content).xy(6, 22).w(0.5F, -9).h(1F, listHeight);
        this.custom.relative(this.content).x(0.5F, 3).y(22).w(0.5F, -9).h(1F, listHeight - 24);
        this.save.relative(this.content).x(0.5F, 3).y(1F, -INFO_HEIGHT - 28).w(0.5F, -9).h(20);

        super.resize();
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        IKey action = this.custom.getHoveredAction();
        VideoExportProfile hovered = this.builtIn.getHovered() != null ? this.builtIn.getHovered() : this.custom.getHovered();
        VideoExportProfile profile = hovered == null ? this.shown : hovered;

        this.renderInfo(context, profile, action);
    }

    private void renderInfo(UIContext context, VideoExportProfile profile, IKey action)
    {
        FontRenderer font = context.batcher.getFont();
        int x = this.content.area.x + 6;
        int y = this.content.area.ey() - INFO_HEIGHT - 2;
        int right = this.content.area.ex() - 6;
        int width = right - x - 12;

        context.batcher.box(x, y, right, y + INFO_HEIGHT - 4, Colors.A50);
        context.batcher.textShadow(font.limitToWidth(ExportPresets.getTitle(profile), width), x + 6, y + 5, Colors.WHITE);

        String info = action == null ? ExportPresets.getInfo(profile) : action.get();
        List<String> lines = font.wrap(info.isEmpty() ? key("custom_info").get() : info, Math.max(20, width));

        for (int i = 0; i < Math.min(2, lines.size()); i++)
        {
            context.batcher.textShadow(lines.get(i), x + 6, y + 17 + i * 10, Colors.LIGHTEST_GRAY);
        }

        context.batcher.textShadow(font.limitToWidth(UIExportPresetList.getSummary(profile, true), width), x + 6, y + 40, Colors.LIGHTER_GRAY);
    }
}
