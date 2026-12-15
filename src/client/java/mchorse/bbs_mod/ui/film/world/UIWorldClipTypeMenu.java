package mchorse.bbs_mod.ui.film.world;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.windows.RoundedDraw;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.context.UIContextMenu;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.Locale;
import java.util.function.Consumer;

public class UIWorldClipTypeMenu extends UIContextMenu
{
    private static final int MENU_WIDTH = 240;
    private static final int MAX_MENU_HEIGHT = 270;
    private static final int TOP_HEIGHT = 22;
    private static final int SEARCH_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;

    private static final Set<String> COLLAPSED = new HashSet<>();

    private final Consumer<WorldTimelineAddonRegistry.OperationEntry> callback;
    private final Runnable onBack;

    private UITextbox searchBox;
    private UIScrollView scrollArea;

    private String searchQuery = "";

    public UIWorldClipTypeMenu(Consumer<WorldTimelineAddonRegistry.OperationEntry> callback)
    {
        this(callback, null);
    }

    public UIWorldClipTypeMenu(Consumer<WorldTimelineAddonRegistry.OperationEntry> callback, Runnable onBack)
    {
        super();

        this.callback = callback;
        this.onBack = onBack;

        WorldTimelineAddonRegistry.ensureInitialized();

        int backW = this.onBack != null ? TOP_HEIGHT : 0;

        if (this.onBack != null)
        {
            UIIcon back = new UIIcon(Icons.ARROW_LEFT, (b) -> this.onBack.run());

            back.tooltip(UIKeys.GENERAL_BACK);
            back.relative(this).x(0).y(0).w(backW).h(TOP_HEIGHT);
            this.add(back);
        }

        this.searchBox = new UITextbox(100, (text) ->
        {
            this.searchQuery = text.trim().toLowerCase(Locale.ROOT);
            this.rebuildList();
        });
        this.searchBox.placeholder(L10n.lang("bbs.ui.camera.fx.search"));
        this.searchBox.relative(this).x(backW + 4).y(1).w(1F, -backW - 8).h(SEARCH_HEIGHT);
        this.add(this.searchBox);

        this.scrollArea = UI.scrollView(2, 4);
        this.scrollArea.relative(this).x(0).y(TOP_HEIGHT + 2).w(1F).h(1F, -TOP_HEIGHT - 2);
        this.add(this.scrollArea);

        this.rebuildList();
    }

    private void rebuildList()
    {
        this.scrollArea.removeAll();

        boolean searching = !this.searchQuery.isEmpty();
        int shown = 0;

        for (WorldTimelineAddonRegistry.AddonDescriptor addon : WorldTimelineAddonRegistry.getAddons())
        {
            List<WorldTimelineAddonRegistry.OperationEntry> entries = new ArrayList<>();

            for (WorldTimelineAddonRegistry.OperationEntry entry : WorldTimelineAddonRegistry.getOperationsForTab(WorldTimelineAddonRegistry.CATEGORY_ADDONS, addon.id))
            {
                if (searching)
                {
                    String name = entry.title.get().toLowerCase(Locale.ROOT);

                    if (!name.contains(this.searchQuery) && !entry.id.toLowerCase(Locale.ROOT).contains(this.searchQuery))
                    {
                        continue;
                    }
                }

                entries.add(entry);
            }

            if (entries.isEmpty())
            {
                continue;
            }

            this.scrollArea.add(new UIAddonHeader(addon, () -> !COLLAPSED.contains(addon.id) || searching, () ->
            {
                if (!COLLAPSED.remove(addon.id))
                {
                    COLLAPSED.add(addon.id);
                }

                this.rebuildList();
                UIUtils.playClick();
            }));
            shown++;

            if (COLLAPSED.contains(addon.id) && !searching)
            {
                continue;
            }

            for (WorldTimelineAddonRegistry.OperationEntry entry : entries)
            {
                this.scrollArea.add(new UIOperationRow(entry, () ->
                {
                    if (this.callback != null)
                    {
                        this.callback.accept(entry);
                    }

                    this.removeFromParent();
                    UIUtils.playClick();
                }));
                shown++;
            }
        }

        if (shown == 0)
        {
            this.scrollArea.add(new UIEmptyRow());
        }

        this.resize();
    }

    @Override
    public boolean isEmpty()
    {
        return false;
    }

    @Override
    public void setMouse(UIContext context)
    {
        int itemCount = Math.max(1, this.scrollArea.getChildren().size());
        int contentH = TOP_HEIGHT + 12 + itemCount * (ROW_HEIGHT + 2);
        int finalH = Math.min(MAX_MENU_HEIGHT, Math.max(70, contentH));

        this.xy(context.mouseX(), context.mouseY()).w(MENU_WIDTH).h(finalH).bounds(context.menu.overlay, 5);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.removeFromParent();
            UIUtils.playClick();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void renderBackground(UIContext context)
    {
        super.renderBackground(context);

        int lineY = this.area.y + TOP_HEIGHT;

        context.batcher.box(this.area.x, lineY, this.area.ex(), lineY + 1, Colors.A50);
    }

    private static class UIEmptyRow extends UIElement
    {
        public UIEmptyRow()
        {
            super();

            this.h(ROW_HEIGHT * 2);
        }

        @Override
        public void render(UIContext context)
        {
            FontRenderer font = context.batcher.getFont();
            String label = font.limitToWidth(UIKeys.WORLD_TIMELINE_MENU_EMPTY.get(), this.area.w - 16);

            context.batcher.textShadow(label, this.area.x + 8, this.area.my() - font.getHeight() / 2, Colors.GRAY);

            super.render(context);
        }
    }

    private static class UIAddonHeader extends UIElement
    {
        private final WorldTimelineAddonRegistry.AddonDescriptor addon;
        private final BooleanSupplier expanded;
        private final Runnable toggle;

        public UIAddonHeader(WorldTimelineAddonRegistry.AddonDescriptor addon, BooleanSupplier expanded, Runnable toggle)
        {
            super();

            this.addon = addon;
            this.expanded = expanded;
            this.toggle = toggle;
            this.h(ROW_HEIGHT);
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (this.area.isInside(context) && context.mouseButton == 0)
            {
                this.toggle.run();

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        public void render(UIContext context)
        {
            boolean hovered = this.area.isInside(context);
            FontRenderer font = context.batcher.getFont();
            int primary = BBSSettings.primaryColor.get();

            context.batcher.box(this.area.x + 2, this.area.y + 1, this.area.ex() - 2, this.area.ey() - 1, Colors.setA(primary, hovered ? 0.35F : 0.22F));
            context.batcher.icon(this.addon.icon, Colors.WHITE, this.area.x + 12, this.area.my(), 0.5F, 0.5F);
            context.batcher.textShadow(font.limitToWidth(this.addon.title.get(), Math.max(20, this.area.w - 52)), this.area.x + 24, this.area.my() - font.getHeight() / 2, Colors.WHITE);
            context.batcher.icon(this.expanded.getAsBoolean() ? Icons.ARROW_DOWN : Icons.ARROW_RIGHT, Colors.LIGHTEST_GRAY, this.area.ex() - 12, this.area.my(), 0.5F, 0.5F);

            super.render(context);
        }
    }

    private static class UIOperationRow extends UIElement
    {
        private final WorldTimelineAddonRegistry.OperationEntry entry;
        private final Runnable onPick;

        public UIOperationRow(WorldTimelineAddonRegistry.OperationEntry entry, Runnable onPick)
        {
            super();

            this.entry = entry;
            this.onPick = onPick;
            this.h(ROW_HEIGHT);
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (this.area.isInside(context) && context.mouseButton == 0)
            {
                this.onPick.run();

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        public void render(UIContext context)
        {
            boolean hovered = this.area.isInside(context);
            FontRenderer font = context.batcher.getFont();

            if (hovered)
            {
                RoundedDraw.fill(context.batcher, this.area.x + 4, this.area.y + 1, this.area.ex() - 4, this.area.ey() - 1, 4, RoundedDraw.ALL, Colors.setA(Colors.WHITE, 0.10F));
            }

            context.batcher.box(this.area.x, this.area.y + 2, this.area.x + 3, this.area.ey() - 2, Colors.A100 | this.entry.color);

            int iconColor = hovered ? Colors.WHITE : (Colors.A100 | this.entry.color);

            context.batcher.icon(this.entry.icon, iconColor, this.area.x + 12, this.area.my(), 0.5F, 0.5F);

            String label = font.limitToWidth(this.entry.title.get(), Math.max(20, this.area.w - 30));
            int textColor = hovered ? Colors.WHITE : Colors.LIGHTEST_GRAY;

            context.batcher.textShadow(label, this.area.x + 24, this.area.my() - font.getHeight() / 2, textColor);

            super.render(context);
        }
    }
}
