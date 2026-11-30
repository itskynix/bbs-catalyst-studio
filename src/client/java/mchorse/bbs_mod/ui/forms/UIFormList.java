package mchorse.bbs_mod.ui.forms;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.UserFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.sections.UserFormSection;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.categories.UIFormCategory;
import mchorse.bbs_mod.ui.forms.categories.UIRecentFormCategory;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.morphing.UIMorphFormCategoryFilterOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.input.items.ItemDrag;
import mchorse.bbs_mod.ui.framework.elements.input.items.Selection;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Marquee;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.UIStrip;
import mchorse.bbs_mod.ui.utils.cells.DragGhost;
import mchorse.bbs_mod.ui.utils.ScrollZoomAnchor;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.render.DiffuseLighting;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class UIFormList extends UIElement
{
    public static final int ZOOM_STEP = 8;
    public static final int BAR_HEIGHT = 20;
    public static final int STATUS_HEIGHT = 16;

    public IUIFormList palette;

    public UIScrollView forms;

    public UIStrip bar;
    public UITextbox search;
    public UIIcon edit;
    public UIIcon close;
    public UIIcon categoryFilter;
    public UIIcon collapseAll;
    public UIIcon expandAll;

    public final Selection<Form> selection = new Selection<>((a, b) -> a == b);
    public final ItemDrag<Form> drag = new ItemDrag<>((a, b) -> a == b);

    public final ItemDrag<UserFormCategory> categoryDrag = new ItemDrag<>();

    public final Marquee marquee = new Marquee();

    private UIFormCategory marqueeCategory;
    private Form marqueeForm;

    private final List<Form> marqueeBase = new ArrayList<>();

    private UIFormCategory recent;
    private List<UIFormCategory> categories = new ArrayList<>();

    private long lastUpdate;
    private int lastScroll;
    private boolean pendingScrollToSelected;

    private UIFormCategory pressedHeader;

    public UIFormList(IUIFormList palette)
    {
        this.palette = palette;

        this.forms = UI.scrollView(0, 0);
        this.forms.scroll.cancelScrolling();
        this.bar = new UIStrip(BAR_HEIGHT);
        this.search = new UITextbox(100, this::onSearchQuery).placeholder(UIKeys.FORMS_LIST_SEARCH);
        this.edit = new UIIcon(Icons.EDIT, this::edit);
        this.edit.tooltip(UIKeys.FORMS_LIST_EDIT, Direction.TOP);
        this.close = new UIIcon(Icons.CLOSE, this::close);

        this.bar.relative(this).xy(0, 0).w(1F).h(BAR_HEIGHT);
        this.forms.relative(this).xy(0, BAR_HEIGHT + STATUS_HEIGHT).w(1F).h(1F, -BAR_HEIGHT - STATUS_HEIGHT);
        this.close.w(20);

        this.categoryFilter = new UIIcon(Icons.FILTER, this::openMorphCategoryFilter);
        this.categoryFilter.tooltip(UIKeys.MORPHING_FILTER_CATEGORIES, Direction.TOP);
        this.categoryFilter.w(20);
        this.collapseAll = new UIIcon(Icons.COLLAPSE_ALL, (b) -> this.setAllExpanded(false));
        this.collapseAll.tooltip(UIKeys.FORMS_LIST_COLLAPSE_ALL, Direction.TOP);
        this.collapseAll.w(20);
        this.expandAll = new UIIcon(Icons.EXPAND_ALL, (b) -> this.setAllExpanded(true));
        this.expandAll.tooltip(UIKeys.FORMS_LIST_EXPAND_ALL, Direction.TOP);
        this.expandAll.w(20);
        this.bar.add(this.categoryFilter, this.collapseAll, this.expandAll, this.search, this.edit, this.close);

        this.add(this.forms, this.bar);

        this.search.keys().register(Keys.FORMS_FOCUS, this::focusSearchInput);

        this.markContainer();
        this.setupForms(BBSModClient.getFormCategories());
    }

    private void openMorphCategoryFilter(UIIcon b)
    {
        Set<String> disabled = BBSSettings.disabledMorphFormCategories.get();
        FormCategories formCategories = BBSModClient.getFormCategories();
        UIMorphFormCategoryFilterOverlayPanel panel = new UIMorphFormCategoryFilterOverlayPanel(
            disabled,
            formCategories.getAllCategories()
        );

        UIOverlay.addOverlay(this.getContext(), panel, 240, 0.9F);

        panel.onClose(e ->
        {
            BBSSettings.disabledMorphFormCategories.set(disabled);
            Form selected = this.getSelected();
            this.setupForms(formCategories);
            this.setSelected(selected);
        });
    }

    public void focusSearchInput()
    {
        UIContext context = this.getContext();

        if (context != null)
        {
            this.search.clickItself(context);
        }
    }

    public int getCellSize()
    {
        return BBSSettings.formCellSize.get();
    }

    public void setupForms(FormCategories forms)
    {
        this.categories.clear();
        this.forms.removeAll();

        for (FormCategory category : forms.getAllCategories())
        {
            if (BBSSettings.disabledMorphFormCategories.get().contains(category.visible.getId()))
            {
                continue;
            }

            UIFormCategory uiCategory = category.createUI(this);

            this.forms.add(uiCategory);
            this.categories.add(uiCategory);

            if (uiCategory instanceof UIRecentFormCategory)
            {
                this.recent = uiCategory;
            }
        }

        if (!this.categories.isEmpty())
        {
            this.categories.get(this.categories.size() - 1).marginBottom(20);
        }

        this.resize();

        this.lastUpdate = forms.getLastUpdate();
        this.applySearchFromTextbox();
        this.reconcile();
    }

    private void onSearchQuery(String search)
    {
        this.applySearchFilter(search);
    }

    private void applySearchFromTextbox()
    {
        this.applySearchFilter(this.search.getText());
    }

    private void applySearchFilter(String raw)
    {
        String s = raw == null ? "" : raw.trim();

        for (UIFormCategory category : this.categories)
        {
            category.search(s);
        }

        this.afterSearchLayout();
    }

    private void afterSearchLayout()
    {
        for (UIFormCategory category : this.categories)
        {
            category.setCellSize(this.getCellSize());
        }

        this.resize();
        this.resize();
    }

    private void edit(UIIcon b)
    {
        this.palette.toggleEditor();
    }

    private void close(UIIcon b)
    {
        this.palette.exit();
    }

    @Override
    protected IUIElement childrenMouseScrolled(UIContext context)
    {
        if (Window.isCtrlPressed() && context.mouseWheel != 0 && this.forms.area.isInside(context))
        {
            this.zoom(context, context.mouseWheel > 0 ? ZOOM_STEP : -ZOOM_STEP);

            return this;
        }

        return super.childrenMouseScrolled(context);
    }

    private void zoom(UIContext context, int delta)
    {
        int old = this.getCellSize();
        int size = MathUtils.clamp(old + delta, FormGridLayout.MIN_CELL, FormGridLayout.MAX_CELL);

        if (size == old)
        {
            return;
        }

        ScrollZoomAnchor.keep(this.forms.scroll, context.mouseY - this.forms.area.y, this::rowAt, this::rowPlacement, () ->
        {
            BBSSettings.formCellSize.set(size);
            this.afterSearchLayout();
        });
    }

    private record Row(UIFormCategory category, int row)
    {}

    private Row rowAt(int contentY)
    {
        for (UIFormCategory category : this.categories)
        {
            int top = category.area.y - this.forms.area.y;

            if (contentY < top || contentY >= top + category.area.h)
            {
                continue;
            }

            FormGridLayout layout = category.getLayout();
            int y = contentY - top;

            if (y >= layout.getRowY(0) && layout.getRows() > 0)
            {
                return new Row(category, Math.min(layout.getRows() - 1, (y - layout.getRowY(0)) / (layout.getCellHeight() + FormGridLayout.GAP)));
            }

            return new Row(category, -1);
        }

        return null;
    }

    private ScrollZoomAnchor.Placement rowPlacement(Row row)
    {
        FormGridLayout layout = row.category().getLayout();
        int top = row.category().area.y - this.forms.area.y;

        if (row.row() < 0)
        {
            return new ScrollZoomAnchor.Placement(top, FormGridLayout.HEADER);
        }

        return new ScrollZoomAnchor.Placement(top + layout.getRowY(row.row()), layout.getCellHeight());
    }

    private void setAllExpanded(boolean expanded)
    {
        for (UIFormCategory category : this.categories)
        {
            category.category.visible.set(expanded);
        }
    }

    public void selectCategory(UIFormCategory category, Form form, boolean notify)
    {
        this.deselect();

        category.selected = form;

        if (notify)
        {
            this.palette.accept(form);
        }
    }

    public void deselect()
    {
        for (UIFormCategory category : this.categories)
        {
            category.selected = null;
        }
    }

    public UIFormCategory getSelectedCategory()
    {
        for (UIFormCategory category : this.categories)
        {
            if (category.selected != null)
            {
                return category;
            }
        }

        return null;
    }

    public Form getSelected()
    {
        UIFormCategory category = this.getSelectedCategory();

        return category == null ? null : category.selected;
    }

    public void setSelected(Form form)
    {
        boolean found = false;

        this.deselect();

        for (UIFormCategory category : this.categories)
        {
            int index = category.category.getForms().indexOf(form);

            if (index == -1)
            {
                category.selected = null;
            }
            else
            {
                found = true;

                category.select(category.category.getForms().get(index), false);
            }
        }

        if (!found && form != null && this.recent != null)
        {
            Form copy = FormUtils.copy(form);

            this.recent.category.addForm(copy);
            this.recent.select(copy, false);
        }
    }

    public FormCategory categoryOf(Form form)
    {
        for (UIFormCategory category : this.categories)
        {
            if (this.selection.indexOf(category.category.getForms(), form) != -1)
            {
                return category.category;
            }
        }

        return null;
    }

    public boolean canModifySelection()
    {
        for (Form form : this.selection.getItems())
        {
            FormCategory category = this.categoryOf(form);

            if (category == null || !category.canModify(form))
            {
                return false;
            }
        }

        return !this.selection.isEmpty();
    }

    public void copySelectionTo(FormCategory to, boolean move)
    {
        for (Form form : new ArrayList<>(this.selection.getItems()))
        {
            FormCategory from = this.categoryOf(form);

            if (move && from != null && from.canModify(form) && from != to)
            {
                from.removeForm(form);
                to.addForm(form);
            }
            else if (!move)
            {
                to.addForm(FormUtils.copy(form));
            }
        }

        this.reconcile();
    }

    public void removeSelection()
    {
        for (Form form : new ArrayList<>(this.selection.getItems()))
        {
            FormCategory from = this.categoryOf(form);

            if (from != null && from.canModify(form))
            {
                from.removeForm(form);
            }
        }

        this.reconcile();
    }

    public void reconcile()
    {
        for (UIFormCategory category : this.categories)
        {
            if (category.selected != null && this.selection.indexOf(category.category.getForms(), category.selected) == -1)
            {
                category.selected = null;
            }
        }

        this.selection.retain((form) -> this.categoryOf(form) != null);
    }

    public void pressMarquee(UIFormCategory category, Form form, UIContext context)
    {
        this.marqueeCategory = category;
        this.marqueeForm = form;
        this.marqueeBase.clear();
        this.marqueeBase.addAll(this.selection.getItems());
        this.marquee.press(context.mouseX - this.forms.area.x, context.mouseY - this.forms.area.y);
    }

    private void applyMarquee()
    {
        if (!this.marquee.isActive())
        {
            return;
        }

        this.selection.clear();

        for (Form form : this.marqueeBase)
        {
            this.selection.add(form, this.categoryOf(form));
        }

        Area band = this.marquee.getArea();
        Area local = new Area();

        for (UIFormCategory category : this.categories)
        {
            local.copy(band);
            local.x -= category.area.x - this.forms.area.x;
            local.y -= category.area.y - this.forms.area.y;

            for (Form form : category.getFormsIn(local))
            {
                this.selection.add(form, category.category);
            }
        }
    }

    private void releaseMarquee()
    {
        if (!this.marquee.isActive() && this.marqueeForm != null && this.marqueeCategory != null)
        {
            this.selection.range(this.marqueeForm, this.marqueeCategory.category, this.marqueeCategory.getForms());
        }

        this.marquee.reset();
        this.marqueeCategory = null;
        this.marqueeForm = null;
        this.marqueeBase.clear();
    }

    public void pressHeader(UIFormCategory category, UIContext context)
    {
        this.pressedHeader = category;

        if (category.category instanceof UserFormCategory user)
        {
            this.categoryDrag.start(Collections.singletonList(user), context.globalX(context.mouseX), context.globalY(context.mouseY));
        }
    }

    public UIFormCategory getPressedHeader()
    {
        return this.pressedHeader;
    }

    private void release()
    {
        if (this.marquee.isPressed())
        {
            this.releaseMarquee();
        }

        if (this.categoryDrag.isActive())
        {
            this.dropCategory();
        }

        this.pressedHeader = null;
        this.categoryDrag.reset();
    }

    @Override
    protected boolean subMouseReleased(UIContext context)
    {
        this.release();

        return false;
    }

    public void dropForms(UIFormCategory target, int insertion, List<Form> forms)
    {
        FormCategory into = target.category;

        if (!into.canModify(null) || insertion < 0)
        {
            return;
        }

        List<Form> view = target.getForms();
        Form before = null;

        for (int i = insertion; i < view.size(); i++)
        {
            if (this.selection.indexOf(forms, view.get(i)) == -1)
            {
                before = view.get(i);

                break;
            }
        }

        boolean copy = Window.isCtrlPressed();

        for (Form form : forms)
        {
            FormCategory from = this.categoryOf(form);
            int index = before == null ? into.getForms().size() : this.selection.indexOf(into.getForms(), before);

            if (from == into && !copy)
            {
                into.moveForm(form, index);

                continue;
            }

            if (!copy && from != null && from.canModify(form))
            {
                from.removeForm(form);
                into.insertForm(index, form);
            }
            else
            {
                into.insertForm(index, FormUtils.copy(form));
            }
        }

        this.reconcile();
    }

    private void dropCategory()
    {
        if (!(this.categoryDrag.getTarget() instanceof UIFormCategory target) || !(target.category instanceof UserFormCategory user))
        {
            return;
        }

        UserFormSection section = BBSModClient.getFormCategories().getUserForms();

        section.moveUserCategory(this.categoryDrag.getItems().get(0), section.categories.indexOf(user) + this.categoryDrag.getInsertion());
    }

    public void scrollToSelected()
    {
        this.pendingScrollToSelected = true;
    }

    private void scrollToSelectedForm()
    {
        UIFormCategory category = this.getSelectedCategory();

        if (category == null)
        {
            return;
        }

        this.afterSearchLayout();

        int contentY = category.area.y - this.forms.area.y;
        int formY = category.getFormY(category.selected);
        int itemHeight = FormGridLayout.HEADER;

        if (formY > 0)
        {
            contentY += formY;
            itemHeight = category.getLayout().getCellHeight();
        }

        this.forms.scroll.setScroll(contentY - (this.forms.area.h - itemHeight) / 2);
    }

    private void autoScroll(UIContext context)
    {
        if (this.drag.isActive() || this.categoryDrag.isActive())
        {
            this.forms.scroll.autoScrollAt(context.mouseX, context.mouseY, Scroll.AUTO_SCROLL_EDGE, Scroll.AUTO_SCROLL_SPEED);
        }
    }

    @Override
    public void render(UIContext context)
    {
        FormCategories categories = BBSModClient.getFormCategories();

        if (this.lastScroll >= 0)
        {
            this.forms.scroll.scrollTo(this.lastScroll);

            this.lastScroll = -1;
        }

        if (this.lastUpdate != categories.getLastUpdate())
        {
            this.lastScroll = (int) this.forms.scroll.getScroll();

            Form selected = this.getSelected();

            this.setupForms(categories);
            this.setSelected(selected);
        }

        if ((this.categoryDrag.isPressed() || this.pressedHeader != null || this.marquee.isPressed()) && !Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_LEFT))
        {
            this.release();
        }

        this.marquee.update(context.mouseX - this.forms.area.x, context.mouseY - this.forms.area.y + (int) this.forms.scroll.getScroll());
        this.applyMarquee();
        this.categoryDrag.update(context.mouseX, context.mouseY);
        this.categoryDrag.clearTarget();
        this.autoScroll(context);

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.y + BAR_HEIGHT, BBSSettings.color(BBSSettings.chromeSurface(), Colors.A50));
        this.renderStatus(context);

        DiffuseLighting.enableGuiDepthLighting();

        super.render(context);

        DiffuseLighting.disableGuiDepthLighting();

        if (this.pendingScrollToSelected && this.forms.area.w > 0)
        {
            this.scrollToSelectedForm();

            this.pendingScrollToSelected = false;
        }

        if (this.marquee.isActive())
        {
            context.batcher.clip(this.forms.area, context);
            this.marquee.render(context, this.forms.area.x, this.forms.area.y - (int) this.forms.scroll.getScroll());
            context.batcher.unclip(context);
        }

        if (this.drag.isActive() || this.categoryDrag.isActive())
        {
            this.renderGhost(context);
        }
    }

    private void renderStatus(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        int y = this.area.y + BAR_HEIGHT;
        int textY = y + (STATUS_HEIGHT - font.getHeight()) / 2 + 1;
        int x = this.area.x + 4;

        batcher.box(this.area.x, y, this.area.ex(), y + STATUS_HEIGHT, BBSSettings.color(BBSSettings.chromeSurface(), Colors.A50));

        Form selected = this.getSelected();

        if (this.selection.isGroup())
        {
            batcher.textShadow(UIKeys.FORMS_LIST_STATUS_SELECTED.format(String.valueOf(this.selection.size())).get(), x, textY, Colors.LIGHTEST_GRAY);

            return;
        }

        if (selected == null)
        {
            return;
        }

        batcher.icon(selected.getIcon(), x, y + STATUS_HEIGHT / 2, 0F, 0.5F);
        x += 20;

        String name = selected.getDisplayName();

        batcher.textShadow(name, x, textY);
        x += font.getWidth(name) + 8;

        String id = selected.getFormId();

        batcher.text(id, x, textY, Colors.GRAY);
        x += font.getWidth(id) + 8;

        if (selected.hotkey.get() > 0)
        {
            batcher.textCard(KeyCodes.getName(selected.hotkey.get()), x + 2, textY, Colors.WHITE, Colors.A50, 2);
        }
    }

    private void renderGhost(UIContext context)
    {
        Batcher2D batcher = context.batcher;
        int primary = BBSSettings.primaryColor.get();
        int x = context.mouseX + 10;
        int y = context.mouseY + 10;

        if (this.categoryDrag.isActive())
        {
            boolean landing = this.categoryDrag.getTarget() != null;

            batcher.textCard(this.categoryDrag.getItems().get(0).getProcessedTitle(), x + 4, y + 4, Colors.WHITE, landing ? Colors.A100 | primary : Colors.A75, 4);

            return;
        }

        List<Form> forms = this.drag.getItems();
        boolean landing = this.drag.getTarget() != null;
        int size = Math.min(this.getCellSize(), 48);
        int h = FormGridLayout.cellHeightFor(size);

        DragGhost.render(context, context.mouseX, context.mouseY, size, h, forms.size(), landing, (ctx, gx, gy, gw, gh) ->
        {
            FormUtilsClient.renderPreview(forms.get(0), ctx, gx, gy, gx + gw, gy + gh);
        });

        if (landing && this.isCopyDrop())
        {
            batcher.textCard("+", x - 4, y - 4, Colors.WHITE, Colors.A100 | primary, 3);
        }
    }

    private boolean isCopyDrop()
    {
        if (Window.isCtrlPressed())
        {
            return true;
        }

        for (Form form : this.drag.getItems())
        {
            FormCategory from = this.categoryOf(form);

            if (from == null || !from.canModify(form))
            {
                return true;
            }
        }

        return false;
    }
}
