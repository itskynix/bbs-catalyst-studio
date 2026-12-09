package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.vfx.presets.VfxTemplates;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.BiConsumer;

public class UIVfxTemplateOverlay extends UIOverlayPanel
{
    private final UITextbox nameBox;
    private final UIScrollView gridScroll;
    private final BiConsumer<String, VfxTemplates.Template> onCreate;

    private VfxTemplates.Category activeCategory = VfxTemplates.Category.ALL;
    private VfxTemplates.Template selectedTemplate = VfxTemplates.Template.SPARK_EXPLOSION;

    private final boolean emitterMode;

    public UIVfxTemplateOverlay(String suggestedName, BiConsumer<String, VfxTemplates.Template> onCreate)
    {
        this(suggestedName, onCreate, false);
    }

    public UIVfxTemplateOverlay(java.util.function.Consumer<VfxTemplates.Template> onPick)
    {
        this("", (name, template) -> onPick.accept(template), true);
    }

    private UIVfxTemplateOverlay(String suggestedName, BiConsumer<String, VfxTemplates.Template> onCreate, boolean emitterMode)
    {
        super(UIKeys.VFX_TEMPLATES_TITLE);

        this.onCreate = onCreate;
        this.emitterMode = emitterMode;

        this.nameBox = new UITextbox(100, null).filename();
        this.nameBox.setText(suggestedName == null || suggestedName.isEmpty() ? "vfx_effect" : suggestedName);
        this.nameBox.w(210);

        UIButton catAll = new UIButton(UIKeys.VFX_TEMPLATES_CAT_ALL, (b) -> this.setCategory(VfxTemplates.Category.ALL));
        UIButton catNature = new UIButton(UIKeys.VFX_TEMPLATES_CAT_NATURE, (b) -> this.setCategory(VfxTemplates.Category.NATURE));
        UIButton catFire = new UIButton(UIKeys.VFX_TEMPLATES_CAT_FIRE, (b) -> this.setCategory(VfxTemplates.Category.FIRE));
        UIButton catMagic = new UIButton(UIKeys.VFX_TEMPLATES_CAT_MAGIC, (b) -> this.setCategory(VfxTemplates.Category.MAGIC));

        UIElement topBar = emitterMode
            ? UI.row(6, 8, 22, catAll, catNature, catFire, catMagic)
            : UI.row(6, 8, 22,
                UI.label(UIKeys.VFX_TEMPLATES_NAME, 20).labelAnchor(0, 0.5F),
                this.nameBox,
                catAll, catNature, catFire, catMagic
            );
        topBar.relative(this.content).x(0).y(0).w(1F).h(36);

        this.gridScroll = new UIScrollView();
        this.gridScroll.relative(this.content).x(8).y(40).w(1F, -16).h(1F, -44);
        this.gridScroll.grid(8).width(196).height(110).padding(4);

        this.content.add(topBar, this.gridScroll);

        this.footer(38);
        UIButton cancelBtn = new UIButton(UIKeys.VFX_TEMPLATES_CANCEL, (b) -> this.close());
        UIButton createBtn = new UIButton(emitterMode ? UIKeys.VFX_TEMPLATES_ADD : UIKeys.VFX_TEMPLATES_CREATE, (b) ->
        {
            String name = emitterMode ? "emitter" : this.nameBox.getText().trim();

            if (name.isEmpty())
            {
                this.getContext().notifyError(UIKeys.PANELS_MODALS_EMPTY);

                return;
            }

            this.close();

            if (this.onCreate != null)
            {
                this.onCreate.accept(name, this.selectedTemplate);
            }
        });

        UIElement footerRow = UI.row(8, 8, 24, cancelBtn, createBtn);
        footerRow.relative(this).x(1F, -260).y(1F, -32).w(250).h(24);
        this.add(footerRow);

        this.rebuildGrid();
    }

    private void setCategory(VfxTemplates.Category cat)
    {
        this.activeCategory = cat;
        this.rebuildGrid();
    }

    private void rebuildGrid()
    {
        this.gridScroll.removeAll();

        for (VfxTemplates.Template t : VfxTemplates.Template.values())
        {
            if (this.emitterMode && t == VfxTemplates.Template.EMPTY)
            {
                continue;
            }

            if (this.activeCategory != VfxTemplates.Category.ALL && t.category != this.activeCategory)
            {
                continue;
            }

            this.gridScroll.add(new UITemplateCard(t));
        }

        this.gridScroll.resize();
    }

    private static String getTitle(VfxTemplates.Template t)
    {
        return switch (t)
        {
            case EMPTY -> "Boş Yayıcı";
            case FIRE -> "Ateş";
            case SMOKE -> "Duman";
            case SPARK_EXPLOSION -> "Kıvılcım / Patlama";
            case RAIN -> "Yağmur";
            case SNOW -> "Kar";
            case MAGIC_AURA -> "Büyü / Enerji Aurası";
            case LASER_BEAM -> "Lazer / Işın";
            case TRAIL_PROJECTILE -> "İzi Olan Mermi";
        };
    }

    private static String getSubtitle(VfxTemplates.Template t)
    {
        return switch (t)
        {
            case EMPTY -> "Temiz başlangıç · 1 yayıcı";
            case FIRE -> "Alev + duman + köz · 3 yayıcı";
            case SMOKE -> "Türbülanslı yumuşak bulut";
            case SPARK_EXPLOSION -> "Çarpışmalı kıvılcım + olaylı duman";
            case RAIN -> "Hıza hizalı çizgi + sıçrama";
            case SNOW -> "Rüzgâr ve yumuşak salınım";
            case MAGIC_AURA -> "Girdap + toplama karışımlı";
            case LASER_BEAM -> "Çizgi (Beam) ışın efekti";
            case TRAIL_PROJECTILE -> "Şerit (Trail) + bitiş kıvılcımı";
        };
    }

    private class UITemplateCard extends UIClickable<UITemplateCard>
    {
        private final VfxTemplates.Template template;

        public UITemplateCard(VfxTemplates.Template template)
        {
            super((b) -> selectedTemplate = template);
            this.template = template;
            this.wh(196, 110);
        }

        @Override
        protected UITemplateCard get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            boolean sel = selectedTemplate == this.template;
            int x = this.area.x;
            int y = this.area.y;
            int w = this.area.w;
            int h = this.area.h;
            int accent = Colors.A100 | BBSSettings.primaryColor.get();

            context.batcher.box(x, y, x + w, y + h, sel ? 0xFF132B35 : 0xFF121B26);
            context.batcher.outline(x, y, x + w, y + h, sel ? accent : 0xFF1E2E3E);

            int px = x + 6;
            int py = y + 6;
            int pw = w - 12;
            int ph = 58;

            context.batcher.box(px, py, px + pw, py + ph, 0xFF0A1017);
            context.batcher.outline(px, py, px + pw, py + ph, 0xFF172431);
            this.renderPreviewArt(context, px, py, pw, ph);

            context.batcher.textShadow(getTitle(this.template), x + 8, y + 72, 0xFFE6EFF7);
            context.batcher.text(getSubtitle(this.template), x + 8, y + 90, 0xFF6D8296, false);
        }

        private void renderPreviewArt(UIContext context, int px, int py, int pw, int ph)
        {
            int cx = px + pw / 2;
            int cy = py + ph / 2;

            switch (this.template)
            {
                case EMPTY ->
                {
                    context.batcher.box(cx - 10, cy, cx + 10, cy + 1, 0xFF2BC8D6);
                    context.batcher.box(cx, cy - 10, cx + 1, cy + 10, 0xFF2BC8D6);
                    context.batcher.box(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF);
                }
                case FIRE ->
                {
                    context.batcher.box(cx - 14, cy - 2, cx + 14, cy + 18, 0x88FF6611);
                    context.batcher.box(cx - 8, cy - 10, cx + 8, cy + 12, 0xCCFFA020);
                    context.batcher.box(cx - 4, cy + 2, cx + 4, cy + 10, 0xFFFFF4A8);
                }
                case SMOKE ->
                {
                    context.batcher.box(cx - 18, cy - 10, cx + 4, cy + 12, 0x668FA0B4);
                    context.batcher.box(cx - 4, cy - 16, cx + 18, cy + 6, 0x557A8C9E);
                }
                case SPARK_EXPLOSION ->
                {
                    context.batcher.box(cx - 5, cy - 5, cx + 5, cy + 5, 0xFFFFE699);
                    context.batcher.box(cx - 24, cy - 1, cx - 10, cy + 1, 0xFFFFA830);
                    context.batcher.box(cx + 10, cy - 1, cx + 24, cy + 1, 0xFFFFA830);
                    context.batcher.box(cx - 1, cy - 18, cx + 1, cy - 8, 0xFFFFD060);
                    context.batcher.box(cx - 16, cy + 8, cx - 6, cy + 14, 0xFFFF9020);
                    context.batcher.box(cx + 8, cy - 14, cx + 18, cy - 8, 0xFFFFD060);
                }
                case RAIN ->
                {
                    for (int i = -3; i <= 3; i++)
                    {
                        int rx = cx + i * 16;
                        int ry = cy - 12 + Math.abs(i * 5) % 10;

                        context.batcher.box(rx, ry, rx + 2, ry + 14, 0xBB64C3F5);
                    }
                }
                case SNOW ->
                {
                    for (int i = -3; i <= 3; i++)
                    {
                        int sx = cx + i * 17;
                        int sy = cy - 10 + (Math.abs(i * 11) % 22);

                        context.batcher.box(sx, sy, sx + 3, sy + 3, 0xDDE8F5FF);
                    }
                }
                case MAGIC_AURA ->
                {
                    context.batcher.outline(cx - 20, cy - 12, cx + 20, cy + 12, 0xFFA855F7);
                    context.batcher.outline(cx - 12, cy - 16, cx + 12, cy + 16, 0xFF2BC8D6);
                    context.batcher.box(cx - 3, cy - 3, cx + 3, cy + 3, 0xFFE6FFFF);
                }
                case LASER_BEAM ->
                {
                    context.batcher.box(px + 14, cy - 3, px + pw - 14, cy + 3, 0x552BC8D6);
                    context.batcher.box(px + 14, cy - 1, px + pw - 14, cy + 1, 0xFFE0FFFF);
                    context.batcher.box(px + pw - 18, cy - 5, px + pw - 10, cy + 5, 0xFFFFFFFF);
                }
                case TRAIL_PROJECTILE ->
                {
                    context.batcher.gradientHBox(px + 16, cy + 2, cx + 14, cy + 5, 0x002BC8D6, 0xFF2BC8D6);
                    context.batcher.box(cx + 14, cy - 1, cx + 22, cy + 7, 0xFFFFFFFF);
                }
            }
        }
    }
}
