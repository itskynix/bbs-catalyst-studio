package mchorse.bbs_mod.ui.dashboard.panels.motion;

import java.util.Comparator;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIScopeToggle;
import mchorse.bbs_mod.ui.dashboard.panels.landing.StudioSidebar;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.landing.LandingBackdrop;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UILandingScreen;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UIRecentDataList;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIHubCreateButton;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.dashboard.panels.landing.ClassicHub;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.ui.utils.resizers.layout.GridResizer;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.Pixels;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class UIMMotionHubScreen extends UILandingScreen
{
    private static final Map<String, Texture> THUMBNAILS = new HashMap<>();
    private static final Set<String> FAILED_THUMBNAILS = new HashSet<>();

    public final UIMMotionPanel panel;
    private final LandingBackdrop backdrop = new LandingBackdrop();
    private final UIElement card;
    private final UIElement searchContainer;
    private UIHubCreateButton createBtn;
    private StudioSidebar sidebar;
    private UIScopeToggle scope;
    private final UITextbox searchBox;
    private final UIElement projectsPanel;
    private final UILabel recentTitle;
    private final UIScrollView cardsScroll;
    private final GridResizer cardsGrid;
    private UIIcon openFolderBtn;
    private UIIcon refreshBtn;

    private final List<UIMMotionPanel.MotionScene> scenes = new ArrayList<>();
    private String searchQuery = "";

    public UIMMotionHubScreen(UIMMotionPanel panel)
    {
        super(panel);

        this.panel = panel;
        this.removeAll();

        this.card = new UIElement();
        this.card.relative(this).wh(1F, 1F);

        this.sidebar = new StudioSidebar(UIMMotionPanel.class);
        this.sidebar.relative(this.card).w(180).h(1F);

        this.searchContainer = new UIElement();
        this.searchContainer.relative(this.card).x(14).y(134).w(132).h(22);

        this.searchBox = new UITextbox(this::onSearchChanged).placeholder(UIKeys.MMOTION_HUB_SEARCH);
        this.searchBox.background(false);
        this.searchBox.relative(this.searchContainer).x(24).y(0).w(1F, -30).h(1F);

        this.createBtn = new UIHubCreateButton(UIKeys.HUB_CREATE_PROJECT, (b) -> this.openNewSceneDialog());
        this.createBtn.relative(this.card).x(14).y(104).w(132).h(24);

        this.searchContainer.add(new UIRenderable((context) ->
        {
            Area a = this.searchContainer.area;

            if (ClassicTheme.on())
            {
                ClassicTheme.textbox(context.batcher, a, this.searchBox.isFocused());

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.textbox(context.batcher, a, this.searchBox.isFocused());
                context.batcher.icon(Icons.SEARCH, Colors.WHITE, a.x + 6, a.my(), 0F, 0.5F);

                return;
            }

            int bg = 0xd010141e;
            int border = this.searchBox.isFocused() ? (Colors.A100 | BBSSettings.primaryColor.get()) : 0x38ffffff;

            context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 6, Colors.A50, 0);
            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
            context.batcher.icon(Icons.SEARCH, 0x80ffffff, a.x + 6, a.my(), 0F, 0.5F);
        }));

        this.searchContainer.add(this.searchBox);

        this.projectsPanel = new UIElement()
        {
            @Override
            protected boolean subMouseScrolled(UIContext context)
            {
                if (this.area.isInside(context) && context.mouseWheel != 0)
                {
                    double speed = cardsScroll.scroll.scrollSpeed * BBSSettings.scrollingSensitivity.get();
                    cardsScroll.scroll.scrollBy((int) (-Math.copySign(speed, context.mouseWheel)));
                    return true;
                }

                return false;
            }
        };
        this.projectsPanel.relative(this.card).x(184).y(10).w(1F, -196).h(1F, -20);
        this.recentTitle = UI.label(UIKeys.MMOTION_HUB_RECENT_PROJECTS).color(Colors.setA(Colors.WHITE, 0.65F));
        this.recentTitle.labelAnchor(0, 0.5F);
        this.recentTitle.relative(this.projectsPanel).xy(128, 4).w(1F, -184).h(16);

        this.openFolderBtn = new UIIcon(Icons.FOLDER, (b) -> UIUtils.openFolder(getScenesFolder()));
        this.openFolderBtn.tooltip(UIKeys.MMOTION_HUB_OPEN_FOLDER);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);

        this.refreshBtn = new UIIcon(Icons.REFRESH, (b) -> this.refresh());
        this.refreshBtn.tooltip(UIKeys.MMOTION_HUB_REFRESH);
        this.refreshBtn.relative(this.projectsPanel).x(1F, -22).y(4).wh(18, 18);

        this.cardsScroll = new UIScrollView();
        this.cardsScroll.relative(this.projectsPanel).x(6).y(24).w(1F, -12).h(1F, -30);
        this.cardsScroll.scroll.scrollSpeed = 24;
        this.cardsScroll.scroll.scrollItemSize = 1;
        this.cardsGrid = this.cardsScroll.grid(8);
        this.cardsGrid.padding(4);
        this.cardsGrid.center();
        this.cardsGrid.scroll();
        this.cardsGrid.width(136).height(108);

        this.scope = new UIScopeToggle(this::refresh);
        this.scope.relative(this.projectsPanel).xy(8, 4).wh(112, 16);

        this.projectsPanel.add(this.scope, this.recentTitle, this.openFolderBtn, this.refreshBtn, this.cardsScroll);
        this.projectsPanel.add(new UIRenderable(this::renderEmptyHint));

        this.card.add(this.sidebar, this.searchContainer, this.createBtn, this.projectsPanel);
        this.add(this.card);

        this.initDefaultScenes();
        this.refresh();
    }

    public static File getScenesFolder()
    {
        File folder = BBSMod.getAssetsPath("motion_scenes");
        if (!folder.exists())
        {
            folder.mkdirs();
        }
        return folder;
    }

    private void initDefaultScenes()
    {
        this.scenes.clear();
        this.scenes.addAll(MotionSceneIO.loadAll());
    }

    public List<UIMMotionPanel.MotionScene> getScenes()
    {
        return this.scenes;
    }

    public UIMMotionPanel.MotionScene getScene(String id)
    {
        if (id == null)
        {
            return null;
        }

        for (UIMMotionPanel.MotionScene s : this.scenes)
        {
            if (id.equals(s.id))
            {
                return s;
            }
        }

        return null;
    }

    @Override
    public void setVisible(boolean visible)
    {
        boolean wasVisible = this.isVisible();
        super.setVisible(visible);

        if (visible && !wasVisible)
        {
            this.refresh();
            this.panel.requestNames();
        }
    }

    @Override
    public void fillNames(Collection<String> names)
    {
        this.refresh();
    }

    @Override
    public void render(UIContext context)
    {
        if (ClassicTheme.on())
        {
            ClassicHub.backdrop(context, this.area, UIMMotionPanel.class);
        }
        else
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), NostalgiaTheme.on() ? 0xfff1f3f8 : 0xFF10141D);

            if (this.area.w > 0 && this.area.h > 0)
            {
                this.backdrop.render(context, this.area);
            }
        }

        super.render(context);
    }

    private void onSearchChanged(String query)
    {
        this.searchQuery = query == null ? "" : query.trim();
        this.refresh();
    }

    public void openNewSceneDialog()
    {
        UIOverlay.addOverlay(this.getContext(), new UIMMotionNewProjectDialog(this.panel), 420, 340);
    }

    public void duplicateScene(UIMMotionPanel.MotionScene scene)
    {
        UIMMotionPanel.MotionScene copy = scene.copy();
        MotionSceneIO.save(copy, copy.layers);
        invalidateThumbnail(copy.id);
        int idx = this.scenes.indexOf(scene);
        if (idx >= 0)
        {
            this.scenes.add(idx + 1, copy);
        }
        else
        {
            this.scenes.add(copy);
        }
        this.refresh();
        UIUtils.playClick();
    }

    public void deleteScene(UIMMotionPanel.MotionScene scene)
    {
        this.scenes.remove(scene);
        MotionSceneIO.delete(scene);
        invalidateThumbnail(scene.id);

        for (int i = this.panel.tabs.size() - 1; i >= 0; i--)
        {
            if (scene.id.equals(this.panel.tabs.get(i).dataId))
            {
                this.panel.tabs.closeTab(i);
            }
        }

        this.refresh();
        UIUtils.playClick();
    }

    public void refresh()
    {
        this.cardsScroll.removeAll();

        this.recentTitle.label = this.searchQuery.isEmpty() ? IKey.EMPTY : UIKeys.HUB_SEARCHING.format(this.searchQuery);

        String q = this.searchQuery.toLowerCase(Locale.ROOT);

        List<UIMMotionPanel.MotionScene> shown = new ArrayList<>(this.scenes);

        if (q.isEmpty() && this.scope.isRecent(!shown.isEmpty()))
        {
            shown.sort(Comparator.comparingLong((UIMMotionPanel.MotionScene value) -> value.lastModified).reversed());
            shown = shown.subList(0, Math.min(8, shown.size()));
        }
        else
        {
            shown.sort(Comparator.comparing((UIMMotionPanel.MotionScene value) -> value.name, String.CASE_INSENSITIVE_ORDER));
        }

        for (UIMMotionPanel.MotionScene scene : shown)
        {
            if (q.isEmpty() || scene.name.toLowerCase(Locale.ROOT).contains(q))
            {
                this.cardsScroll.add(new UIMMotionCard(this, scene));
            }
        }

        this.updateGridCentering();
        this.cardsScroll.resize();
        this.updateGridCentering();
        this.cardsScroll.scroll.clamp();
    }

    private void updateGridCentering()
    {
        boolean classic = ClassicTheme.on();
        int cardW = classic ? Math.max(40, this.cardsScroll.area.w - 8) : 136;
        int cardH = classic ? ClassicHub.ROW : 108;
        int gap = classic ? 0 : 8;

        this.cardsGrid.margin = gap;
        this.cardsGrid.width(cardW).height(cardH);

        int scrollW = Math.max(cardW, this.cardsScroll.area.w);
        int cols = Math.max(1, (scrollW + gap) / (cardW + gap));
        int totalW = cols * cardW + (cols - 1) * gap;
        int padX = Math.max(4, (scrollW - totalW) / 2);

        this.cardsGrid.padding(padX, 4);

        int count = this.cardsScroll.getChildren().size();
        int rows = count == 0 ? 0 : (count + cols - 1) / cols;
        int totalH = rows == 0 ? 0 : rows * cardH + (rows - 1) * gap + 8;

        this.cardsScroll.scroll.scrollItemSize = 1;
        this.cardsScroll.scroll.setSize(totalH);
        this.cardsScroll.scroll.clamp();
    }

    private void layoutModern(int side, int inner)
    {
        this.sidebar.setVisible(true);
        this.recentTitle.setVisible(true);

        this.sidebar.w(side);
        this.searchContainer.relative(this.card).x(14).y(134).w(inner).h(22);
        this.searchBox.relative(this.searchContainer).x(24).y(0).w(1F, -30).h(1F);
        this.createBtn.relative(this.card).x(14).y(104).w(inner).h(24);
        this.projectsPanel.relative(this.card).x(side + 4).y(10).w(1F, -(side + 16)).h(1F, -20);
        this.recentTitle.relative(this.projectsPanel).xy(128, 4).w(1F, -184).h(16);
        this.scope.relative(this.projectsPanel).xy(8, 4).wh(112, 16);
        this.cardsScroll.relative(this.projectsPanel).x(6).y(24).w(1F, -12).h(1F, -30);
        this.openFolderBtn.relative(this.projectsPanel).x(1F, -44).y(4).wh(18, 18);
        this.refreshBtn.relative(this.projectsPanel).x(1F, -22).y(4).wh(18, 18);
    }

    @Override
    public void resize()
    {
        if (this.area.w <= 0 || this.area.h <= 0)
        {
            super.resize();
            return;
        }

        int side = StudioSidebar.widthFor(this.area.w);
        int inner = side - StudioSidebar.SLANT - 24;

        if (ClassicTheme.on())
        {
            ClassicHub.layout(this.card, this.sidebar, this.recentTitle, this.searchContainer, this.searchBox, this.createBtn, this.projectsPanel, this.scope, this.cardsScroll, this.openFolderBtn, this.refreshBtn);
        }
        else
        {
            this.layoutModern(side, inner);
        }

        super.resize();

        this.updateGridCentering();
        this.cardsScroll.resize();
        this.cardsScroll.scroll.clamp();
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.getKeyCode() == GLFW.GLFW_KEY_ENTER && context.getKeyAction() == KeyAction.PRESSED)
        {
            if (!this.cardsScroll.getChildren().isEmpty())
            {
                IUIElement first = this.cardsScroll.getChildren().get(0);
                if (first instanceof UIMMotionCard card)
                {
                    UIUtils.playClick();
                    this.panel.openScene(card.scene);
                    return true;
                }
            }
        }

        return super.subKeyPressed(context);
    }

    private void renderEmptyHint(UIContext context)
    {
        if (!this.cardsScroll.getChildren().isEmpty())
        {
            return;
        }

        Area a = this.cardsScroll.area;
        FontRenderer font = context.batcher.getFont();
        boolean searching = !this.searchQuery.isEmpty();
        String text = searching
            ? UIKeys.CATALYST_HUB_NO_SEARCH_RESULTS.format(this.searchQuery).get()
            : UIKeys.CATALYST_HUB_EMPTY_RECENT.get();

        int iconY = a.my() - 16;
        context.batcher.icon(searching ? Icons.SEARCH : Icons.CURVES, Colors.setA(Colors.WHITE, 0.35F), a.mx(), iconY, 0.5F, 0.5F);

        int textY = iconY + 14;
        List<String> lines = font.wrap(text, Math.max(120, a.w - 30));
        int lineH = font.getHeight() + 2;

        for (String line : lines)
        {
            context.batcher.text(line, a.mx() - font.getWidth(line) / 2, textY, Colors.setA(Colors.WHITE, 0.45F), false);
            textY += lineH;
        }
    }

    public static void invalidateThumbnail(String sceneId)
    {
        if (sceneId == null)
        {
            return;
        }

        FAILED_THUMBNAILS.remove(sceneId);
        THUMBNAILS.remove(sceneId);
    }

    public static Texture getThumbnail(String sceneId)
    {
        if (sceneId == null || sceneId.isEmpty() || FAILED_THUMBNAILS.contains(sceneId))
        {
            return null;
        }

        Texture existing = THUMBNAILS.get(sceneId);
        if (existing != null)
        {
            return existing;
        }

        File folder = getScenesFolder();
        File found = new File(folder, "thumbnails/" + sceneId + ".png");
        if (!found.exists() || !found.isFile() || found.length() == 0)
        {
            found = new File(folder, sceneId + ".png");
        }

        if (!found.exists() || !found.isFile() || found.length() == 0)
        {
            FAILED_THUMBNAILS.add(sceneId);
            return null;
        }

        try (InputStream in = new FileInputStream(found))
        {
            Link link = new Link("mmotion_thumb", sceneId.replace('/', '_') + "_" + found.getName());
            Texture tex = BBSModClient.getTextures().createTexture(link);
            tex.bind();
            tex.uploadTexture(Pixels.fromPNGStream(in));
            THUMBNAILS.put(sceneId, tex);
            return tex;
        }
        catch (Exception e)
        {
            FAILED_THUMBNAILS.add(sceneId);
            return null;
        }
    }

    public static class UIMMotionCard extends UIClickable<UIMMotionCard>
    {
        private final UIMMotionHubScreen hub;
        public final UIMMotionPanel.MotionScene scene;

        public UIMMotionCard(UIMMotionHubScreen hub, UIMMotionPanel.MotionScene scene)
        {
            super((c) ->
            {
                UIUtils.playClick();
                hub.panel.openScene(scene);
            });

            this.hub = hub;
            this.scene = scene;

            String layersStr = UIKeys.MMOTION_HUB_LAYERS.format(scene.layers.size()).get();
            String durStr = (scene.duration / Math.max(1, scene.fps)) + "s";
            String ago = scene.lastModified > 0 ? UIRecentDataList.ago(scene.lastModified) : "";
            String tooltipStr = scene.name + "\n" + layersStr + " • " + durStr + (ago.isEmpty() ? "" : " • " + ago);
            this.tooltip(IKey.raw(tooltipStr));

            this.context((menu) ->
            {
                menu.action(Icons.PLAY, UIKeys.MMOTION_HUB_OPEN_SCENE, () ->
                {
                    hub.panel.openScene(scene);
                });
                menu.action(Icons.COPY, UIKeys.MMOTION_HUB_DUPLICATE_SCENE, () ->
                {
                    hub.duplicateScene(scene);
                });
                menu.action(Icons.FOLDER, UIKeys.MMOTION_HUB_OPEN_FOLDER, () ->
                {
                    UIUtils.openFolder(UIMMotionHubScreen.getScenesFolder());
                });
                menu.action(Icons.REMOVE, UIKeys.MMOTION_HUB_DELETE_SCENE, () ->
                {
                    UIOverlay.addOverlay(hub.getContext(), new UIConfirmOverlayPanel(
                        UIKeys.MMOTION_HUB_DELETE_SCENE,
                        UIKeys.MMOTION_HUB_DELETE_CONFIRM.format(scene.name),
                        (confirmed) ->
                        {
                            if (confirmed)
                            {
                                hub.deleteScene(scene);
                            }
                        }
                    ));
                });
            });
        }

        @Override
        protected UIMMotionCard get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            boolean hovered = this.hover;
            int primary = BBSSettings.primaryColor.get();

            if (ClassicTheme.on())
            {
                String meta = UIKeys.MMOTION_HUB_LAYERS.format(this.scene.layers.size()).get() + " \u2022 " + (this.scene.duration / Math.max(1, this.scene.fps)) + "s";
                ClassicHub.row(context, a, hovered, UIMMotionHubScreen.getThumbnail(this.scene.id), Icons.CURVES, this.scene.name, meta);

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.card(context.batcher, a, hovered);
            }
            else
            {
                int bg = hovered ? 0xe01a2232 : 0xc010141d;
                int border = hovered ? (Colors.A100 | primary) : 0x2affffff;

                if (hovered)
                {
                    context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 8, Colors.setA(primary, 0.35F), 0);
                }
                else
                {
                    context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 4, Colors.A50, 0);
                }

                context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
                context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
            }

            int pad = 5;
            int px = a.x + pad;
            int py = a.y + pad;
            int pw = a.w - pad * 2;
            int ph = Math.max(30, (pw * 9) / 16);

            context.batcher.box(px, py, px + pw, py + ph, NostalgiaTheme.on() ? 0xffdfe6ef : 0xf0080a10);
            context.batcher.outline(px, py, px + pw, py + ph, NostalgiaTheme.on() ? NostalgiaTheme.FIELD_LINE : (hovered ? 0x40ffffff : 0x18ffffff));

            Texture thumb = UIMMotionHubScreen.getThumbnail(this.scene.id);
            if (thumb != null)
            {
                context.batcher.texturedBox(thumb, Colors.WHITE, px, py, pw, ph, 0, 0, thumb.width, thumb.height, thumb.width, thumb.height);
            }
            else
            {
                int iconColor = hovered ? (Colors.A100 | primary) : Colors.setA(Colors.WHITE, 0.55F);
                context.batcher.icon(Icons.CURVES, iconColor, px + pw / 2, py + ph / 2, 0.5F, 0.5F);

                context.batcher.box(px + 3, py + ph - 12, px + 42, py + ph - 2, 0x88000000);
                FontRenderer font = context.batcher.getFont();
                context.batcher.text(this.scene.layers.size() + " L", px + 6, py + ph - 11, 0xFFE0E0E0, false);
            }

            FontRenderer font = context.batcher.getFont();
            String trimmed = font.limitToWidth(this.scene.name, a.w - 12);
            int nameX = a.x + pad;
            int nameY = py + ph + 3;
            int nameColor = hovered ? Colors.WHITE : Colors.setA(Colors.WHITE, 0.9F);
            context.batcher.text(trimmed, nameX, nameY, nameColor, false);

            String meta = UIKeys.MMOTION_HUB_LAYERS.format(this.scene.layers.size()).get() + " • " + (this.scene.duration / Math.max(1, this.scene.fps)) + "s";
            String trimmedMeta = font.limitToWidth(meta, a.w - 12);
            int metaY = nameY + font.getHeight() + 1;
            context.batcher.text(trimmedMeta, nameX, metaY, Colors.setA(Colors.WHITE, 0.5F), false);
        }
    }
}
