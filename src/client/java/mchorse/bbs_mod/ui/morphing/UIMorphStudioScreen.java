package mchorse.bbs_mod.ui.morphing;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.RecentFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.landing.LandingBackdrop;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIPromptOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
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
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.resources.PlayerSkins;
import org.lwjgl.glfw.GLFW;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public class UIMorphStudioScreen extends UIElement
{
    public interface Host
    {
        void confirmForm(Form form);

        void editForm(Form form);

        void showClassic();

        default void demorph()
        {}

        default void morphFromMob()
        {}

        default void close()
        {}
    }

    public final Host host;
    private final boolean picker;
    private IKey title;
    private final LandingBackdrop backdrop = new LandingBackdrop();

    private final UIElement leftPanel;
    public final UIMorphPodiumRenderer podium;
    private final UILabel formNameLabel;
    private final UILabel formTypeLabel;
    private final UIIcon favoriteBtn;
    private final UIIcon editBtn;
    private final UIIcon copyBtn;
    private final UIIcon resetBtn;
    private final UIIcon skinBtn;
    private boolean skinLoading;
    private final UIButton morphBtn;

    private final UIElement rightPanel;
    private final UITextbox searchBox;
    private final UIElement pillsRow;
    private final List<UICategoryPill> pills = new ArrayList<>();
    private final UILabel sectionTitle;
    private final UIScrollView cardsScroll;

    private static final Set<String> FOLDED = new HashSet<>();

    private static int cardSize = 104;
    private static final Pattern PLAYER_MODEL = Pattern.compile("^player/(alex|steve)(_[a-z0-9_]+)?$");

    private static final int CARD_MIN = 56;
    private static final int CARD_MAX = 160;
    private static final int CARD_STEP = 8;
    private static final int CARD_GAP = 6;
    private static final int HEADER_HEIGHT = 22;

    private final Set<String> favorites = new HashSet<>();
    private final List<Form> allForms = new ArrayList<>();
    private final List<Form> recentForms = new ArrayList<>();
    private final List<Form> displayedForms = new ArrayList<>();
    private Form selectedForm;
    private UIMorphCategory currentCategory = UIMorphCategory.ALL;
    private String searchQuery = "";

    public UIMorphStudioScreen(Host host, boolean picker)
    {
        super();

        this.host = host;
        this.picker = picker;
        this.title = picker ? UIKeys.MORPH_STUDIO_PICKER_TITLE : UIKeys.MORPH_STUDIO_HEADER;

        this.loadFavorites();

        this.add(new UIRenderable((context) -> this.backdrop.render(context, this.area)));

        UIElement topBar = new UIElement();
        topBar.relative(this).x(10).y(6).w(1F, -20).h(20);

        topBar.add(new UIRenderable(this::renderTopHeader));

        UIIcon closeBtn = new UIIcon(Icons.CLOSE, (b) -> this.host.close());
        closeBtn.tooltip(UIKeys.MORPH_STUDIO_CLOSE, Direction.TOP);
        closeBtn.relative(topBar).x(1F, -44).y(0).wh(20, 20);

        UIIcon demorphBtn = new UIIcon(Icons.POSE, (b) -> this.demorph());
        demorphBtn.tooltip(UIKeys.MORPHING_DEMORPH, Direction.TOP);
        demorphBtn.relative(topBar).x(1F, -68).y(0).wh(20, 20);

        UIIcon fromMobBtn = new UIIcon(Icons.MORPH, (b) -> this.morphFromMob());
        fromMobBtn.tooltip(UIKeys.MORPHING_FROM_MOB, Direction.TOP);
        fromMobBtn.relative(topBar).x(1F, -46).y(0).wh(20, 20);

        UIIcon classicViewBtn = new UIIcon(Icons.MORE, (b) -> this.host.showClassic());
        classicViewBtn.tooltip(UIKeys.MORPH_STUDIO_CLASSIC_VIEW, Direction.TOP);
        classicViewBtn.relative(topBar).x(1F, -22).y(0).wh(20, 20);

        if (this.picker)
        {
            topBar.add(closeBtn, classicViewBtn);
        }
        else
        {
            topBar.add(demorphBtn, fromMobBtn, classicViewBtn);
        }
        this.add(topBar);

        this.leftPanel = new UIElement();
        this.leftPanel.relative(this).x(0).y(28).w(0.38F).h(1F, -28);

        this.leftPanel.add(new UIRenderable((context) ->
        {
            this.renderPanel(context, this.leftPanel.area, 0xf00b0f16);
        }));

        this.podium = new UIMorphPodiumRenderer();
        this.podium.relative(this.leftPanel).x(6).y(6).w(1F, -12).hTo(this.leftPanel.getFlex(), 1F, -114);

        UIElement metaPanel = new UIElement();
        metaPanel.relative(this.leftPanel).x(8).y(1F, -110).w(1F, -16).h(104);

        this.formNameLabel = UI.label(UIKeys.MORPH_STUDIO_NO_FORM).color(NostalgiaTheme.on() ? NostalgiaTheme.DARK_INK : Colors.WHITE);
        this.formNameLabel.labelAnchor(0, 0.5F);
        this.formNameLabel.relative(metaPanel).xy(2, 2).w(1F, -4).h(16);

        this.formTypeLabel = UI.label(IKey.raw("")).color(NostalgiaTheme.on() ? 0xff4a5a70 : Colors.setA(Colors.WHITE, 0.55F));
        this.formTypeLabel.labelAnchor(0, 0.5F);
        this.formTypeLabel.relative(metaPanel).xy(2, 18).w(1F, -4).h(14);

        UIElement metaActions = new UIElement();
        metaActions.relative(metaPanel).x(0).y(36).w(1F).h(20);

        this.favoriteBtn = new UIIcon(Icons.FAVORITE, (b) -> this.toggleFavorite(this.selectedForm));
        this.favoriteBtn.tooltip(UIKeys.MORPH_STUDIO_FAVORITE);
        this.favoriteBtn.relative(metaActions).x(0).y(0).wh(20, 20);

        this.editBtn = new UIIcon(Icons.EDIT, (b) -> this.openEditor(this.selectedForm));
        this.editBtn.tooltip(UIKeys.MORPH_STUDIO_EDIT);
        this.editBtn.relative(metaActions).x(24).y(0).wh(20, 20);

        this.copyBtn = new UIIcon(Icons.COPY, (b) -> this.copyForm(this.selectedForm));
        this.copyBtn.tooltip(UIKeys.MORPH_STUDIO_COPY);
        this.copyBtn.relative(metaActions).x(48).y(0).wh(20, 20);

        this.resetBtn = new UIIcon(Icons.REFRESH, (b) -> this.selectForm(null));
        this.resetBtn.tooltip(UIKeys.MORPH_STUDIO_RESET);
        this.resetBtn.relative(metaActions).x(72).y(0).wh(20, 20);

        this.skinBtn = new UIIcon(Icons.DOWNLOAD, (b) -> this.promptSkin());
        this.skinBtn.tooltip(UIKeys.MORPH_STUDIO_SKIN_TOOLTIP);
        this.skinBtn.relative(metaActions).x(96).y(0).wh(20, 20);

        metaActions.add(this.favoriteBtn, this.editBtn, this.copyBtn, this.resetBtn, this.skinBtn);

        this.morphBtn = new UIButton(picker ? UIKeys.MORPH_STUDIO_PICK_BUTTON : UIKeys.MORPH_STUDIO_MORPH_BUTTON, (b) -> this.morphInto(this.selectedForm))
        {
            @Override
            protected void renderSkin(UIContext context)
            {
                if (ClassicTheme.on())
                {
                    ClassicTheme.button(context.batcher, this.area, true, this.hover);
                    super.renderSkin(context);

                    return;
                }

                if (NostalgiaTheme.on())
                {
                    NostalgiaTheme.button(context.batcher, this.area, true, this.hover);
                    super.renderSkin(context);

                    return;
                }

                int primary = BBSSettings.primaryColor.get();
                int bg = this.hover ? (0xf0000000 | primary) : (0xcc000000 | primary);

                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), bg);
                context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.WHITE);

                super.renderSkin(context);
            }
        };
        this.morphBtn.relative(metaPanel).x(0).y(62).w(1F).h(26);

        metaPanel.add(this.formNameLabel, this.formTypeLabel, metaActions, this.morphBtn);
        this.leftPanel.add(this.podium, metaPanel);
        this.add(this.leftPanel);

        this.rightPanel = new UIElement()
        {
            @Override
            protected IUIElement childrenMouseScrolled(UIContext context)
            {
                if (Window.isCtrlPressed() && context.mouseWheel != 0 && cardsScroll.area.isInside(context))
                {
                    zoomCards(context.mouseWheel > 0 ? CARD_STEP : -CARD_STEP);

                    return this;
                }

                return super.childrenMouseScrolled(context);
            }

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
        this.rightPanel.relative(this).x(0.38F).y(28).w(0.62F).h(1F, -28);

        this.rightPanel.add(new UIRenderable((context) ->
        {
            this.renderPanel(context, this.rightPanel.area, 0xf00c1017);
        }));

        UIElement searchContainer = new UIElement();
        searchContainer.relative(this.rightPanel).x(8).y(8).w(1F, -16).h(22);

        this.searchBox = new UITextbox(this::onSearchChanged).placeholder(UIKeys.MORPH_STUDIO_SEARCH);
        this.searchBox.background(false);
        this.searchBox.relative(searchContainer).x(2).y(0).w(1F, -22).h(1F);

        searchContainer.add(new UIRenderable((context) ->
        {
            Area a = searchContainer.area;

            if (ClassicTheme.on())
            {
                ClassicTheme.textbox(context.batcher, a, this.searchBox.isFocused());
                context.batcher.icon(Icons.SEARCH, a.ex() - 19, a.y + 3);

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.textbox(context.batcher, a, this.searchBox.isFocused());
                context.batcher.icon(Icons.SEARCH, a.ex() - 19, a.y + 3);

                return;
            }

            int bg = 0xd010141e;
            int border = this.searchBox.isFocused() ? (Colors.A100 | BBSSettings.primaryColor.get()) : 0x38ffffff;

            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);
            context.batcher.icon(Icons.SEARCH, a.ex() - 19, a.y + 3, Colors.setA(Colors.WHITE, 0.7F));
        }));
        searchContainer.add(this.searchBox);

        this.pillsRow = new UIElement();
        this.pillsRow.relative(this.rightPanel).x(8).y(34).w(1F, -16).h(20);

        for (UIMorphCategory cat : UIMorphCategory.values())
        {
            UICategoryPill pill = new UICategoryPill(this, cat);
            pill.relative(this.pillsRow);
            this.pills.add(pill);
            this.pillsRow.add(pill);
        }

        this.sectionTitle = UI.label(UIKeys.MORPH_STUDIO_RECENT_TITLE).color(Colors.setA(Colors.WHITE, 0.65F));
        this.sectionTitle.labelAnchor(0, 0.5F);
        this.sectionTitle.relative(this.rightPanel).xy(10, 58).w(1F, -20).h(16);

        this.cardsScroll = new UIScrollView();
        this.cardsScroll.relative(this.rightPanel).x(6).y(76).w(1F, -12).h(1F, -82);
        this.cardsScroll.scroll.scrollSpeed = 24;
        this.cardsScroll.scroll.scrollItemSize = 1;

        this.rightPanel.add(searchContainer, this.pillsRow, this.sectionTitle, this.cardsScroll);
        this.rightPanel.add(new UIRenderable(this::renderEmptyHint));
        this.add(this.rightPanel);
        this.add(new UIRenderable(this::renderDivider));

        this.refresh();
    }

    public void setTitle(IKey title)
    {
        this.title = title;
    }

    public void setCategory(UIMorphCategory category)
    {
        this.currentCategory = category;
        this.refresh();
    }

    private void onSearchChanged(String query)
    {
        this.searchQuery = query == null ? "" : query.trim();
        this.refresh();
    }

    public void selectForm(Form form)
    {
        this.selectedForm = form;
        this.podium.setForm(form);
        this.updatePodiumMetadata();
    }

    public void morphInto(Form form)
    {
        if (form != null)
        {
            this.selectForm(form);
            this.host.confirmForm(form);
            UIUtils.playClick();
        }
    }

    public void demorph()
    {
        this.selectForm(null);
        this.host.demorph();
        UIUtils.playClick();
    }

    public void morphFromMob()
    {
        this.host.morphFromMob();
    }

    public void openEditor(Form form)
    {
        if (form != null)
        {
            this.host.editForm(form);
        }
    }

    public void copyForm(Form form)
    {
        if (form != null)
        {
            Window.setClipboard(FormUtils.toData(form));
        }
    }

    public void promptSkin()
    {
        if (this.skinLoading)
        {
            return;
        }

        UIPromptOverlayPanel panel = new UIPromptOverlayPanel(UIKeys.MORPH_STUDIO_SKIN_TITLE, UIKeys.MORPH_STUDIO_SKIN_MESSAGE, (name) ->
        {
            String nickname = name == null ? "" : name.trim();

            if (!PlayerSkins.isNickname(nickname))
            {
                this.skinError(UIKeys.MORPH_STUDIO_SKIN_INVALID);

                return;
            }

            this.downloadSkin(nickname);
        });

        UIOverlay.addOverlay(this.getContext(), panel);
    }

    private void downloadSkin(String nickname)
    {
        this.skinLoading = true;
        this.skinBtn.setEnabled(false);

        boolean queued = PlayerSkins.request(PlayerSkins.link(nickname), nickname, (loaded) -> this.finishSkin(nickname, loaded));

        if (!queued)
        {
            this.finishSkin(nickname, PlayerSkins.getFile(nickname) != null);
        }
    }

    private void finishSkin(String nickname, boolean loaded)
    {
        this.skinLoading = false;
        this.skinBtn.setEnabled(true);

        File file = PlayerSkins.getFile(nickname);

        if (!loaded || file == null)
        {
            this.skinError(UIKeys.MORPH_STUDIO_SKIN_NOT_FOUND.format(nickname));

            return;
        }

        this.wearSkin(nickname, isSlim(file));
    }

    private void wearSkin(String nickname, boolean slim)
    {
        String wanted = slim ? "alex" : "steve";
        ModelForm form;

        if (this.selectedForm instanceof ModelForm current && PLAYER_MODEL.matcher(current.model.get()).matches())
        {
            form = (ModelForm) FormUtils.copy(current);
            form.model.set(current.model.get().replaceFirst("^player/(alex|steve)", "player/" + wanted));
        }
        else
        {
            form = new ModelForm();
            form.model.set("player/" + wanted);
        }

        form.texture.set(PlayerSkins.link(nickname));

        this.selectForm(form);
        UIUtils.playClick();
    }

    private void skinError(IKey message)
    {
        UIOverlay.addOverlay(this.getContext(), new UIMessageOverlayPanel(UIKeys.MORPH_STUDIO_SKIN_TITLE, message));
    }

    private static boolean isSlim(File file)
    {
        try
        {
            BufferedImage image = ImageIO.read(file);

            if (image == null || image.getWidth() != image.getHeight() || image.getWidth() < 64)
            {
                return false;
            }

            int unit = image.getWidth() / 64;
            int[][] pixels = {{54, 20}, {55, 20}, {54, 31}, {55, 31}};

            for (int[] pixel : pixels)
            {
                if ((image.getRGB(pixel[0] * unit, pixel[1] * unit) >>> 24) != 0)
                {
                    return false;
                }
            }

            return true;
        }
        catch (Exception e)
        {
            return false;
        }
    }

    public Form getSelectedForm()
    {
        return this.selectedForm;
    }

    public boolean isFavorite(Form form)
    {
        if (form == null)
        {
            return false;
        }

        return this.favorites.contains(UIMorphCategory.getFormKey(form));
    }

    public void toggleFavorite(Form form)
    {
        if (form == null)
        {
            return;
        }

        String key = UIMorphCategory.getFormKey(form);

        if (this.favorites.contains(key))
        {
            this.favorites.remove(key);
        }
        else
        {
            this.favorites.add(key);
        }

        this.saveFavorites();
        this.updatePodiumMetadata();
    }

    public void setSelectedForm(Form form)
    {
        this.selectedForm = form;
        this.podium.setForm(form);
        this.updatePodiumMetadata();
    }

    private void updatePodiumMetadata()
    {
        if (this.selectedForm == null)
        {
            this.formNameLabel.label = UIKeys.MORPH_STUDIO_NO_FORM;
            this.formTypeLabel.label = IKey.raw("");
            this.favoriteBtn.setEnabled(false);
            this.editBtn.setEnabled(false);
            this.copyBtn.setEnabled(false);
            this.resetBtn.setEnabled(false);
            this.morphBtn.setEnabled(false);

            return;
        }

        this.formNameLabel.label = IKey.raw(UIMorphNaming.title(this.selectedForm));

        String detail = UIMorphCategory.getFormTypeShort(this.selectedForm) + " - " + UIMorphNaming.code(this.selectedForm);
        int room = Math.max(120, this.leftPanel.area.w - 24);

        this.formTypeLabel.label = IKey.raw(Batcher2D.getDefaultTextRenderer().limitToWidth(detail, "...", room));
        this.favoriteBtn.setEnabled(true);
        this.editBtn.setEnabled(true);
        this.copyBtn.setEnabled(true);
        this.resetBtn.setEnabled(true);
        this.morphBtn.setEnabled(true);

        boolean fav = this.isFavorite(this.selectedForm);
        this.favoriteBtn.tooltip(fav ? UIKeys.MORPH_STUDIO_UNFAVORITE : UIKeys.MORPH_STUDIO_FAVORITE);
    }

    public void setupForms(FormCategories formCategories)
    {
        this.allForms.clear();
        this.recentForms.clear();

        if (formCategories == null)
        {
            return;
        }

        for (FormCategory category : formCategories.getRecentForms().getCategories())
        {
            for (Form f : category.getForms())
            {
                if (!this.recentForms.contains(f))
                {
                    this.recentForms.add(f);
                }
            }
        }

        for (FormCategory category : formCategories.getAllCategories())
        {
            if (category instanceof RecentFormCategory)
            {
                continue;
            }

            for (Form f : category.getForms())
            {
                if (!this.allForms.contains(f))
                {
                    this.allForms.add(f);
                }
            }
        }

        this.refresh();
    }

    public void refresh()
    {
        this.cardsScroll.removeAll();
        this.displayedForms.clear();

        String query = this.searchQuery.toLowerCase();

        for (Form form : this.allForms)
        {
            if (!this.currentCategory.matches(form, this.favorites, this.recentForms))
            {
                continue;
            }

            if (!query.isEmpty())
            {
                boolean matchName = form.getDisplayName().toLowerCase().contains(query) || UIMorphNaming.title(form).toLowerCase().contains(query);
                boolean matchCustom = form.name.get().toLowerCase().contains(query);
                boolean matchId = form.getFormId().toLowerCase().contains(query);

                if (!matchName && !matchCustom && !matchId)
                {
                    continue;
                }
            }

            this.displayedForms.add(form);
        }

        if (this.currentCategory == UIMorphCategory.RECENT)
        {
            this.displayedForms.sort((a, b) ->
            {
                int ia = this.recentForms.indexOf(a);
                int ib = this.recentForms.indexOf(b);

                if ((ia >= 0) != (ib >= 0))
                {
                    return ia >= 0 ? -1 : 1;
                }

                if (ia != ib)
                {
                    return Integer.compare(ia, ib);
                }

                return UIMorphNaming.title(a).compareToIgnoreCase(UIMorphNaming.title(b));
            });
        }
        else
        {
            this.displayedForms.sort((a, b) -> UIMorphNaming.title(a).compareToIgnoreCase(UIMorphNaming.title(b)));
        }

        if (!query.isEmpty())
        {
            this.sectionTitle.label = UIKeys.MORPH_STUDIO_SEARCH_TITLE.format(this.searchQuery);
        }
        else
        {
            this.sectionTitle.label = this.currentCategory.title;
        }

        if (this.currentCategory == UIMorphCategory.MODELS || this.currentCategory == UIMorphCategory.ALL)
        {
            this.addGrouped(!query.isEmpty());
        }
        else
        {
            for (Form form : this.displayedForms)
            {
                this.addCard(form);
            }
        }

        this.layoutCards();
        this.cardsScroll.resize();
        this.cardsScroll.scroll.clamp();
    }

    private void addCard(Form form)
    {
        this.cardsScroll.add(new UIMorphFormCard(this, form).relative(this.cardsScroll));
    }

    private void addGrouped(boolean searching)
    {
        java.util.TreeMap<String, List<Form>> groups = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<Form> loose = new ArrayList<>();

        for (Form form : this.displayedForms)
        {
            String folder = UIMorphCategory.classify(form) == UIMorphCategory.MODELS ? UIMorphCategory.modelFolder(form) : null;

            if (folder == null)
            {
                loose.add(form);
            }
            else
            {
                groups.computeIfAbsent(folder, (k) -> new ArrayList<>()).add(form);
            }
        }

        for (Form form : loose)
        {
            this.addCard(form);
        }

        List<String> order = new ArrayList<>(groups.keySet());

        if (order.remove(""))
        {
            order.add("");
        }

        for (String folder : order)
        {
            List<Form> forms = groups.get(folder);
            boolean folded = !searching && FOLDED.contains(folder);

            this.cardsScroll.add(new UIFolderHeader(this, folder, forms.size(), folded).relative(this.cardsScroll));

            if (!folded)
            {
                for (Form form : forms)
                {
                    this.addCard(form);
                }
            }
        }
    }

    public void toggleFolder(String folder)
    {
        if (!FOLDED.remove(folder))
        {
            FOLDED.add(folder);
        }

        this.refresh();
    }

    private void zoomCards(int delta)
    {
        int size = Math.max(CARD_MIN, Math.min(CARD_MAX, cardSize + delta));

        if (size == cardSize)
        {
            return;
        }

        double ratio = this.cardsScroll.scroll.getScroll() / Math.max(1D, this.cardsScroll.scroll.scrollSize);

        cardSize = size;
        this.layoutCards();
        this.cardsScroll.resize();
        this.cardsScroll.scroll.setScroll(ratio * this.cardsScroll.scroll.scrollSize);
        this.cardsScroll.scroll.clamp();
    }

    private void layoutPills()
    {
        int gap = 4;
        int available = Math.max(40, this.rightPanel.area.w - 16);
        int x = 0;
        int row = 0;

        for (UICategoryPill pill : this.pills)
        {
            int w = Math.min(available, pill.naturalWidth());

            if (x > 0 && x + w > available)
            {
                x = 0;
                row += 1;
            }

            pill.x(x).y(row * 24).w(w).h(20);
            x += w + gap;
        }

        int rows = row + 1;

        this.pillsRow.h(rows * 24 - 4);
        this.sectionTitle.y(34 + rows * 24);
        this.cardsScroll.y(52 + rows * 24).h(1F, -(58 + rows * 24));

        this.pillsRow.resize();
        this.sectionTitle.resize();
        this.cardsScroll.resize();
    }

    private void layoutCards()
    {
        int size = cardSize;
        int width = Math.max(size, this.cardsScroll.area.w);
        int cols = Math.max(1, (width - 8 + CARD_GAP) / (size + CARD_GAP));
        int totalW = cols * size + (cols - 1) * CARD_GAP;
        int padX = Math.max(4, (width - totalW) / 2);
        int y = 4;
        int col = 0;

        for (IUIElement child : this.cardsScroll.getChildren())
        {
            if (!(child instanceof UIElement element))
            {
                continue;
            }

            if (child instanceof UIFolderHeader)
            {
                if (col > 0)
                {
                    y += size + CARD_GAP;
                    col = 0;
                }

                element.x(4).y(y).w(width - 8).h(HEADER_HEIGHT);
                y += HEADER_HEIGHT + 4;

                continue;
            }

            element.x(padX + col * (size + CARD_GAP)).y(y).w(size).h(size);
            col += 1;

            if (col == cols)
            {
                col = 0;
                y += size + CARD_GAP;
            }
        }

        if (col > 0)
        {
            y += size + CARD_GAP;
        }

        this.cardsScroll.scroll.scrollItemSize = 1;
        this.cardsScroll.scroll.setSize(y + 2);
        this.cardsScroll.scroll.clamp();
    }

    @Override
    public void resize()
    {
        super.resize();

        this.layoutPills();
        this.layoutCards();
        this.cardsScroll.resize();
        this.cardsScroll.scroll.clamp();
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.getKeyCode() == GLFW.GLFW_KEY_ENTER && context.getKeyAction() == KeyAction.PRESSED)
        {
            for (IUIElement first : this.cardsScroll.getChildren())
            {
                if (first instanceof UIMorphFormCard card)
                {
                    this.morphInto(card.form);

                    return true;
                }
            }
        }

        return super.subKeyPressed(context);
    }

    private void renderPanel(UIContext context, Area a, int bg)
    {
        if (ClassicTheme.on())
        {
            context.batcher.box(a.x, a.y, a.ex(), a.ey(), ClassicTheme.BODY);

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.panel(context.batcher, a);

            return;
        }

        int border = BBSSettings.color(BBSSettings.dividerColor(), Colors.A12);

        context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
        context.batcher.box(a.x, a.y, a.ex(), a.y + 1, border);
        context.batcher.box(a.x, a.ey() - 1, a.ex(), a.ey(), border);

        if (a == this.leftPanel.area)
        {
            context.batcher.box(a.x, a.y, a.x + 1, a.ey(), border);
        }
        else
        {
            context.batcher.box(a.ex() - 1, a.y, a.ex(), a.ey(), border);
        }
    }

    private void renderDivider(UIContext context)
    {
        if (ClassicTheme.on())
        {
            return;
        }

        Area a = this.rightPanel.area;
        int border = BBSSettings.color(BBSSettings.dividerColor(), Colors.A12);

        context.batcher.gradientHBox(a.x + 1, a.y + 1, a.x + 8, a.ey() - 1, Colors.A50, 0);
        context.batcher.box(a.x - 1, a.y, a.x + 1, a.ey(), border);
    }

    private void renderTopHeader(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        String title = this.title.get();

        context.batcher.text(title, this.area.mx() - font.getWidth(title) / 2, this.area.y + 10, Colors.WHITE, true);
    }

    private void renderEmptyHint(UIContext context)
    {
        if (this.cardsScroll.getChildren().isEmpty())
        {
            Area a = this.rightPanel.area;
            IKey key = this.searchQuery.isEmpty() ? UIKeys.MORPH_STUDIO_EMPTY.format("") : UIKeys.MORPH_STUDIO_EMPTY.format(this.searchQuery);
            String msg = key.get();
            FontRenderer font = context.batcher.getFont();
            int w = font.getWidth(msg);

            context.batcher.text(msg, a.mx() - w / 2, a.my(), Colors.setA(Colors.WHITE, 0.45F));
        }
    }

    private void loadFavorites()
    {
        try
        {
            File file = new File(BBSMod.getSettingsFolder(), "morph_favorites.json");

            if (file.exists())
            {
                BaseType base = DataToString.read(file);

                if (base != null && base.isMap())
                {
                    ListType list = base.asMap().getList("favorites");

                    for (BaseType element : list)
                    {
                        this.favorites.add(element.asString());
                    }
                }
            }
        }
        catch (Exception e)
        {
        }
    }

    private void saveFavorites()
    {
        try
        {
            File file = new File(BBSMod.getSettingsFolder(), "morph_favorites.json");
            MapType data = new MapType();
            ListType list = new ListType();

            for (String fav : this.favorites)
            {
                list.add(new StringType(fav));
            }

            data.put("favorites", list);
            DataToString.writeSilently(file, data, true);
        }
        catch (Exception e)
        {
        }
    }

    public static class UICategoryPill extends UIClickable<UICategoryPill>
    {
        private final UIMorphStudioScreen studio;
        public final UIMorphCategory category;

        public UICategoryPill(UIMorphStudioScreen studio, UIMorphCategory category)
        {
            super((c) ->
            {
                UIUtils.playClick();
                studio.setCategory(category);
            });

            this.studio = studio;
            this.category = category;
            this.h(20);
            this.w(this.naturalWidth());
        }

        public int naturalWidth()
        {
            return Batcher2D.getDefaultTextRenderer().getWidth(this.category.label.get()) + 14;
        }

        @Override
        protected UICategoryPill get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            boolean active = this.studio.currentCategory == this.category;
            boolean hover = this.hover;

            if (ClassicTheme.on())
            {
                FontRenderer cf = context.batcher.getFont();
                String cl = cf.limitToWidth(this.category.label.get(), a.w - 6);

                ClassicTheme.tab(context.batcher, a, active, hover);
                context.batcher.text(cl, a.mx() - cf.getWidth(cl) / 2, a.my() - cf.getHeight() / 2, Colors.WHITE, false);

                return;
            }

            if (NostalgiaTheme.on())
            {
                NostalgiaTheme.tab(context.batcher, a, active, hover);

                FontRenderer xf = context.batcher.getFont();
                String xl = xf.limitToWidth(this.category.label.get(), a.w - 6);

                context.batcher.text(xl, a.mx() - xf.getWidth(xl) / 2, a.my() - xf.getHeight() / 2, active ? NostalgiaTheme.NEAR_WHITE : NostalgiaTheme.DARK_INK, false);

                return;
            }

            int primary = BBSSettings.primaryColor.get();

            int bg = active ? (0xd8000000 | (this.category.color & 0x223246)) : (hover ? 0xc0141a24 : 0x700e121a);
            int border = active ? (Colors.A100 | this.category.color) : (hover ? 0x60ffffff : 0x24ffffff);
            int textColor = active ? Colors.WHITE : (hover ? 0xe0ffffff : 0x90ffffff);

            if (active || hover)
            {
                context.batcher.dropShadow(a.x, a.y, a.ex(), a.ey(), 4, active ? Colors.setA(this.category.color, 0.4F) : Colors.A50, 0);
            }

            context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.outline(a.x, a.y, a.ex(), a.ey(), border);

            FontRenderer font = context.batcher.getFont();
            String label = font.limitToWidth(this.category.label.get(), a.w - 6);
            int tw = font.getWidth(label);

            context.batcher.text(label, a.mx() - tw / 2, a.my() - font.getHeight() / 2, textColor, false);
        }
    }

    public static class UIFolderHeader extends UIClickable<UIFolderHeader>
    {
        private final String text;
        private final String count;
        private final boolean folded;

        public UIFolderHeader(UIMorphStudioScreen studio, String folder, int count, boolean folded)
        {
            super((c) ->
            {
                UIUtils.playClick();
                studio.toggleFolder(folder);
            });

            this.text = folder.isEmpty() ? UIKeys.MORPH_FOLDER_UNCATEGORIZED.get() : UIMorphNaming.folderTitle(folder);
            this.count = String.valueOf(count);
            this.folded = folded;
        }

        @Override
        protected UIFolderHeader get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            Area a = this.area;
            int color = UIMorphCategory.MODELS.color;
            boolean xp = NostalgiaTheme.on();
            int bg = this.hover ? 0xc0141a24 : 0x900e121a;

            if (ClassicTheme.on())
            {
                ClassicTheme.row(context.batcher, a.x, a.y, a.w, a.h, false, this.hover, false);
            }
            else if (xp)
            {
                NostalgiaTheme.row(context.batcher, a.x, a.y, a.w, a.h, true, this.hover, false);
            }
            else
            {
                context.batcher.box(a.x, a.y, a.ex(), a.ey(), bg);
            context.batcher.box(a.x, a.y, a.x + 2, a.ey(), Colors.A100 | color);
            context.batcher.box(a.x, a.ey() - 1, a.ex(), a.ey(), 0x24ffffff);
            }

            FontRenderer font = context.batcher.getFont();
            int textY = a.my() - font.getHeight() / 2;
            int countW = font.getWidth(this.count);

            context.batcher.icon(this.folded ? Icons.ARROW_RIGHT : Icons.ARROW_DOWN, Colors.setA(Colors.WHITE, 0.8F), a.x + 4, a.my(), 0F, 0.5F);
            context.batcher.icon(Icons.POSE, Colors.A100 | color, a.x + 22, a.my(), 0F, 0.5F);
            context.batcher.text(font.limitToWidth(this.text, "...", a.w - 64 - countW), a.x + 42, textY, xp ? NostalgiaTheme.DARK_INK : Colors.WHITE, false);
            context.batcher.text(this.count, a.ex() - 8 - countW, textY, xp ? 0xff4a5a70 : Colors.setA(Colors.WHITE, 0.55F), false);
        }
    }
}
