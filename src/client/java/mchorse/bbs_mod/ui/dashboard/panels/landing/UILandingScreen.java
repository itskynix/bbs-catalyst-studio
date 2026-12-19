package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.dev.BuildInfo;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.core.ValueRecentData.Entry;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.fabricmc.loader.api.FabricLoader;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class UILandingScreen extends UIElement
{
    private static final int CARD_W = 440;
    private static final int CARD_H = 360;

    private static final int BANNER_H = CARD_H / 2;
    private static final int BANNER_MARGIN = 12;
    private static final int PADDING = 10;
    private static final int HEADER_H = 16;
    private static final int HEADER_MARGIN = 6;
    private static final int MENU_W = 150;
    private static final int GUTTER = 20;
    private static final int GROUP_GAP = 10;

    private static final int RECENT_X = PADDING + MENU_W + GUTTER;
    private static final int CONTENT_Y = BANNER_H + BANNER_MARGIN;
    private static final int LIST_Y = CONTENT_Y + HEADER_H + HEADER_MARGIN;

    private static final int DIMMED = Colors.setA(Colors.WHITE, 0.7F);
    private static final int MUTED = Colors.setA(Colors.WHITE, 0.5F);

    private static final String BANNER_BRAND = "\u00a7lBlockbuster Catalyst Studio";
    private static final String BANNER_VERSION = BuildInfo.get().modVersion + "-" + BuildInfo.get().mcVersion;

    public static final String WIKI_LINK = "https://github.com/itskynix/bbs-catalyst-studio/wiki";

    private final ILandingHost host;
    private final LandingBackdrop backdrop = new LandingBackdrop();
    private final UIElement card;
    private final UIElement banner;
    private final UILabel title;
    private final UILabel recentTitle;
    private final UIElement menu;
    private final UILandingRow folder;
    private final UIRecentDataList recent;

    private Set<String> known;

    public UILandingScreen(ILandingHost host)
    {
        this.host = host;

        this.card = new UIElement();
        this.card.relative(this).xy(0.5F, 0.5F).wh(CARD_W, CARD_H).anchor(0.5F);

        this.banner = new UIElement();
        this.banner.relative(this.card).xy(0, 0).w(1F).h(BANNER_H);
        this.banner.add(new UIRenderable((context) -> this.renderBanner(context, this.banner.area)));

        this.title = UI.label(host.getTitle()).color(DIMMED);
        this.title.labelAnchor(0, 0.5F);
        this.title.relative(this.card).xy(PADDING, CONTENT_Y).w(MENU_W).h(HEADER_H);

        this.recentTitle = UI.label(UIKeys.PANELS_LANDING_RECENT).color(DIMMED);
        this.recentTitle.labelAnchor(0, 0.5F);
        this.recentTitle.relative(this.card).xy(RECENT_X, CONTENT_Y).w(CARD_W - RECENT_X - PADDING).h(HEADER_H);

        IKey createLabel = host.getCreateLabel();
        UILandingRow list = new UILandingRow(Icons.MORE, host.getListLabel(), (b) -> host.openDataManager());
        UIElement gap = new UIElement();
        UILandingRow wiki = new UILandingRow(Icons.HELP, UIKeys.SUPPORTERS_WIKI, (b) -> UIUtils.openWebLink(WIKI_LINK));

        this.folder = new UILandingRow(Icons.FOLDER, UIKeys.PANELS_CONTEXT_OPEN, (b) -> this.openFolder());

        gap.h(GROUP_GAP);

        List<UIElement> rows = new ArrayList<>();

        if (createLabel == null)
        {
            list.accent();
        }
        else
        {
            UILandingRow create = new UILandingRow(Icons.ADD, createLabel, (b) -> host.addNewData(this.getContext()));

            create.accent();
            rows.add(create);
        }

        rows.add(list);
        rows.add(this.folder);
        rows.add(gap);
        rows.add(wiki);

        this.menu = UI.column(0, rows.toArray(new UIElement[0]));
        this.menu.relative(this.card).xy(PADDING, LIST_Y).w(MENU_W).h(1F, -(LIST_Y + PADDING));

        this.recent = new UIRecentDataList((entries) -> this.open(entries.get(0)), host::getTabIcon);
        this.recent.relative(this.card).xy(RECENT_X, LIST_Y).w(CARD_W - RECENT_X - PADDING).h(1F, -(LIST_Y + PADDING));
        this.recent.context(this::fillRecentMenu);

        this.card.add(new UIRenderable((context) -> this.renderCard(context, this.card.area)));
        this.card.add(this.banner, this.title, this.recentTitle, this.menu);
        this.card.add(new UIRenderable(this::renderEmptyHint), this.recent);
        this.add(new UIRenderable(this::renderBackdrop), this.card);

        this.refresh();
    }

    public UIElement getCard()
    {
        return this.card;
    }

    @Override
    public void resize()
    {
        if (ClassicTheme.on())
        {
            this.banner.setVisible(false);
            this.title.setVisible(false);
            this.recentTitle.setVisible(false);

            this.card.relative(this).x(0).y(0).w(1F).h(1F).anchor(0F);
            this.recent.relative(this.card).x(4).y(24).w(1F, -312).h(1F, -28);
            this.menu.relative(this.card).x(1F, -304).y(24).w(300).h(1F, -28);
        }
        else
        {
            this.banner.setVisible(true);
            this.title.setVisible(true);
            this.recentTitle.setVisible(true);

            this.card.relative(this).xy(0.5F, 0.5F).wh(CARD_W, CARD_H).anchor(0.5F);
            this.recent.relative(this.card).xy(RECENT_X, LIST_Y).w(CARD_W - RECENT_X - PADDING).h(1F, -(LIST_Y + PADDING));
            this.menu.relative(this.card).xy(PADDING, LIST_Y).w(MENU_W).h(1F, -(LIST_Y + PADDING));
        }

        super.resize();
    }

    public static String getVersion()
    {
        String version = getReleaseVersion();

        return "Blockbuster Catalyst Studio" + (version.isEmpty() ? "" : " " + version);
    }

    private static String getReleaseVersion()
    {
        return FabricLoader.getInstance().getModContainer(BBSMod.MOD_ID)
            .map((mod) ->
            {
                String version = mod.getMetadata().getVersion().getFriendlyString();
                int dash = version.lastIndexOf('-');

                return dash > 0 ? version.substring(0, dash) : version;
            })
            .orElse("");
    }

    @Override
    public void setVisible(boolean visible)
    {
        boolean wasVisible = this.isVisible();

        super.setVisible(visible);

        if (visible && !wasVisible)
        {
            this.refresh();
            this.host.requestNames();
        }
    }

    public void fillNames(Collection<String> names)
    {
        this.known = new HashSet<>(names);

        this.refresh();
    }

    private void refresh()
    {
        boolean hasFolder = this.host.getDataFolder() != null;

        if (this.folder.isVisible() != hasFolder)
        {
            this.folder.setVisible(hasFolder);
            this.menu.resize();
        }

        List<Entry> entries = new ArrayList<>();

        for (Entry entry : BBSSettings.recentData.get(this.host.getRecentType()))
        {
            if (this.known == null || this.known.contains(entry.id))
            {
                entries.add(entry);
            }
        }

        this.recent.setList(entries);
        this.recent.deselect();
    }

    private void open(Entry entry)
    {
        this.host.pickData(entry.id);
    }

    private void openFolder()
    {
        File folder = this.host.getDataFolder();

        if (folder != null)
        {
            UIUtils.openFolder(folder);
        }
    }

    private void fillRecentMenu(ContextMenuManager menu)
    {
        Entry entry = this.recent.getEntryAtCursor(this.getContext());

        if (entry == null)
        {
            return;
        }

        menu.action(this.host.getTabIcon(entry.id), UIKeys.PANELS_LANDING_OPEN, () -> this.open(entry));
        menu.action(Icons.MORE, UIKeys.PANELS_LANDING_SHOW_IN_MANAGER, () -> this.host.showInList(entry.id));
        menu.action(Icons.REMOVE, UIKeys.PANELS_LANDING_FORGET, () -> this.forget(entry));
    }

    private void forget(Entry entry)
    {
        BBSSettings.recentData.forget(this.host.getRecentType(), entry.id);
        this.refresh();
    }

    private void renderBackdrop(UIContext context)
    {
        if (ClassicTheme.on())
        {
            FontRenderer font = context.batcher.getFont();
            String name = this.host.getTitle().get();

            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), ClassicTheme.BODY);
            ClassicTheme.header(context.batcher, this.area, ClassicHub.ROW);
            context.batcher.text(name, this.area.x + 6, this.area.y + (ClassicHub.ROW - font.getHeight()) / 2, Colors.WHITE, true);

            return;
        }

        this.backdrop.render(context, this.area);
    }

    private void renderCard(UIContext context, Area area)
    {
        if (ClassicTheme.on())
        {
            return;
        }

        int bg = BBSSettings.raisedSurface();
        int border = BBSSettings.color(BBSSettings.dividerColor(), Colors.A12);

        context.batcher.dropShadow(area.x, area.y, area.ex(), area.ey(), 14, Colors.A50, 0);
        context.batcher.box(area.x, area.y, area.ex(), area.ey(), bg);
        context.batcher.outline(area.x, area.y, area.ex(), area.ey(), border);
    }

    private void renderEmptyHint(UIContext context)
    {
        if (!this.recent.getList().isEmpty())
        {
            return;
        }

        FontRenderer font = context.batcher.getFont();
        Area area = this.recent.area;
        List<String> lines = font.wrap(UIKeys.PANELS_LANDING_RECENT_EMPTY.get(), area.w - PADDING * 2);
        int lineH = font.getHeight() + 2;
        int y = area.my() - lines.size() * lineH / 2;

        for (String line : lines)
        {
            context.batcher.text(line, area.mx() - font.getWidth(line) / 2, y, MUTED, false);

            y += lineH;
        }
    }

    private void renderBanner(UIContext context, Area area)
    {
        FontRenderer font = context.batcher.getFont();
        int brandWidth = font.getWidth(BANNER_BRAND);
        int versionWidth = font.getWidth(BANNER_VERSION) + 16;
        int x = area.x + PADDING;
        int height = font.getHeight() + 14;
        int y = area.ey() - PADDING - height;
        int width = brandWidth + versionWidth + 18;
        int textY = y + 7;
        int dividerX = x + 9 + brandWidth + 7;

        int ink = 0xfff2f4f8;
        int secondary = 0xffb4bccb;

        context.batcher.gradientVBox(area.x, area.y, area.ex(), area.ey(), 0xff0b0e16, 0xff141a28);
        context.batcher.box(area.x, area.ey() - 2, area.ex(), area.ey(), Colors.A100 | BBSSettings.primaryColor.get());
        context.batcher.box(x, y, x + width, y + height, 0xc010141d);
        context.batcher.outline(x, y, x + width, y + height, 0x28f2f4f8);
        context.batcher.box(x, y + 4, x + 2, y + height - 4, Colors.A100 | BBSSettings.primaryColor.get());
        context.batcher.text(BANNER_BRAND, x + 9, textY, ink, false);
        context.batcher.box(dividerX, textY, dividerX + 1, textY + font.getHeight(), 0x40b4bccb);
        context.batcher.text(BANNER_VERSION, dividerX + 8, textY, secondary, false);
    }
}
