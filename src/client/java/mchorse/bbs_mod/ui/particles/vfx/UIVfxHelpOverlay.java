package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;

public class UIVfxHelpOverlay extends UIOverlayPanel
{
    private static final String[][] PAGES = {
        {
            "Hoş geldin",
            "Bu editör parçacık efektlerini katmanlı bir yapıyla kurar. Ekran üç sütundan oluşur.",
            "Solda yayıcıların listesi, sistem ayarları ve Film Studio parametreleri bulunur.",
            "Ortada canlı ön izleme, altında zaman çizelgesi ve oynatma çubuğu vardır.",
            "Sağda seçili yayıcının aşamaları açılır. Asıl ayarları orada yaparsın.",
            "Sütun aralarındaki küçük tutamaçları sürükleyerek panelleri genişletebilirsin."
        },
        {
            "Yayıcılar",
            "Bir efekt bir ya da daha fazla yayıcıdan oluşur. Ateş örneğinde alev, duman ve köz ayrı yayıcılardır.",
            "Yayıcı ekle düğmesiyle yenisini açarsın. Çoğalt kopyasını çıkarır, Sil kaldırır.",
            "Solo seçilen yayıcıyı tek başına gösterir, böylece ayarını net görürsün.",
            "Karttaki küçük renkli kare zaman çizelgesindeki çubuğun rengidir."
        },
        {
            "Aşamalar",
            "Sağ panelde beş aşama vardır. Başlığa tıklayınca aşama açılıp kapanır, sağdaki anahtar aşamayı devre dışı bırakır.",
            "Doğma: parçacıkların nerede ve ne sıklıkla doğduğu.",
            "Başlangıç: ömür, hız, boyut, dönüş ve ilk renk.",
            "Güncelleme: yaşam boyunca etki eden kuvvetler, rüzgâr, çarpışma, renk ve boyut eğrileri.",
            "Çizim: sprite, iz, çizgi ya da model olarak nasıl görüneceği.",
            "Olaylar: doğum, ölüm ya da çarpışmada başka bir yayıcıyı tetikleme."
        },
        {
            "Zaman çizelgesi",
            "Her yayıcı bir satırdır. Renkli çubuk yayıcının ne zaman etkin olduğunu gösterir.",
            "Sürekli yazan çubuk efekt boyunca çalışır. Çerçeveli çubuk yalnızca bir olay tetikleyince doğar.",
            "Küçük pembe işaretler patlama anlarıdır. Pembe dikey çizgi oynatma anını izler.",
            "Satıra tıklayınca o yayıcı seçilir. Tekerlekle satırları kaydırabilirsin."
        },
        {
            "Film Studio parametreleri",
            "Sol panelin altında Bağla düğmesiyle parametre eklersin. Eklediğin adlar Film Studio'da Dope Sheet içinde görünür.",
            "Böylece efektin bir ayarını, örneğin yoğunluğu ya da rengi, film boyunca anahtar karelerle canlandırabilirsin.",
            "Bir değeri parametreye bağlamak için ilgili alandaki ifade seçeneğini kullan."
        },
        {
            "İpuçları",
            "Yeni efektte sıfırdan başlamak yerine bir şablon seç ve ayarlarını değiştir.",
            "Beğenmediğin bir değişikliği geri almak için ön izlemeyi yeniden başlat ve karşılaştır.",
            "Performans için sistem azami parçacık sayısını düşük tut. Gerekmedikçe ikiyi geçen sürekli yayıcı kullanma.",
            "Bir şey karışık görünüyorsa aşamayı kapat. Kapalı aşama etkisini hemen kaybeder, kolayca karşılaştırırsın."
        }
    };

    private int page;

    public UIVfxHelpOverlay()
    {
        super(IKey.constant("Parçacık Editörü Öğreticisi"));

        UIElement body = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UIVfxHelpOverlay.this.renderPage(context, this);

                super.render(context);
            }
        };

        body.relative(this.content).x(0).y(0).w(1F).h(1F);
        this.content.add(body);

        this.footer(38);

        UIButton back = new UIButton(IKey.constant("Geri"), (b) -> this.page = Math.max(0, this.page - 1));
        UIButton next = new UIButton(IKey.constant("İleri"), (b) ->
        {
            if (this.page >= PAGES.length - 1)
            {
                this.close();
            }
            else
            {
                this.page += 1;
            }
        });

        back.relative(this).x(1F, -180).y(1F, -32).w(80).h(24);
        next.relative(this).x(1F, -92).y(1F, -32).w(80).h(24);
        this.add(back, next);
    }

    private static final int ART_W = 180;
    private static final int ART_H = 150;

    private void renderArt(UIContext context, int x, int y)
    {
        FontRenderer font = context.batcher.getFont();
        int w = ART_W;
        int h = ART_H;
        int accent = BBSSettings.primaryColor(Colors.A100);

        context.batcher.box(x, y, x + w, y + h, 0xFF0A1017);
        context.batcher.outline(x, y, x + w, y + h, 0xFF1E2E3E);

        switch (this.page)
        {
            case 0 ->
            {
                this.panel(context, x + 6, y + 6, 40, h - 12, accent);
                this.panel(context, x + 50, y + 6, 76, 82, accent);
                this.panel(context, x + 50, y + 92, 76, 24, accent);
                this.panel(context, x + 50, y + 120, 76, h - 126, accent);
                this.panel(context, x + 130, y + 6, 44, h - 12, accent);

                for (int i = 0; i < 14; i++)
                {
                    int px = x + 70 + (i * 37) % 38;
                    int py = y + 30 + (i * 53) % 50;

                    context.batcher.box(px, py, px + 2, py + 2, i % 2 == 0 ? 0xFFFFB02E : 0xFFFF7A3D);
                }

                context.batcher.text("Yayıcı", x + 9, y + 12, 0xFF6D8296, false);
                context.batcher.text("Ayar", x + 134, y + 12, 0xFF6D8296, false);
            }
            case 1 ->
            {
                for (int i = 0; i < 3; i++)
                {
                    int cy = y + 10 + i * 34;
                    int color = UIVfxTimeline.PALETTE[i];

                    context.batcher.box(x + 10, cy, x + w - 10, cy + 28, i == 1 ? Colors.setA(color, 0.2F) : 0xFF121B26);
                    context.batcher.outline(x + 10, cy, x + w - 10, cy + 28, i == 1 ? color : 0xFF1E2E3E);
                    context.batcher.box(x + 18, cy + 10, x + 26, cy + 18, color);
                    context.batcher.box(x + 34, cy + 7, x + 84, cy + 11, 0xFFB4C4D4);
                    context.batcher.box(x + 34, cy + 16, x + 70, cy + 19, 0xFF556677);
                    context.batcher.box(x + w - 54, cy + 8, x + w - 18, cy + 20, Colors.setA(color, 0.3F));
                }

                for (int i = 0; i < 3; i++)
                {
                    int bx = x + 10 + i * 54;

                    context.batcher.box(bx, y + 118, bx + 50, y + 136, 0xFF1E2E3E);
                    context.batcher.outline(bx, y + 118, bx + 50, y + 136, 0xFF3A4E63);
                }
            }
            case 2 ->
            {
                int[] colors = {0xFF4C8DFF, 0xFF37D67A, 0xFFFFB02E, 0xFFA45CFF, 0xFFFF3D81};

                for (int i = 0; i < 5; i++)
                {
                    int cy = y + 8 + i * 28;

                    context.batcher.box(x + 8, cy, x + w - 8, cy + 22, Colors.setA(colors[i], 0.18F));
                    context.batcher.box(x + 8, cy, x + 11, cy + 22, colors[i]);
                    context.batcher.box(x + 20, cy + 9, x + 20 + 40 + i * 8, cy + 13, 0xFFE6EFF7);
                    context.batcher.box(x + w - 36, cy + 6, x + w - 14, cy + 16, i == 3 ? 0xFF2A3B4C : accent);
                    context.batcher.box(i == 3 ? x + w - 34 : x + w - 26, cy + 7, i == 3 ? x + w - 26 : x + w - 16, cy + 15, 0xFFFFFFFF);
                }
            }
            case 3 ->
            {
                for (int t = 0; t < 6; t++)
                {
                    context.batcher.box(x + 40 + t * 22, y + 12, x + 41 + t * 22, y + 18, 0xFF556677);
                }

                int[][] bars = {{0, 110}, {20, 90}, {44, 20}};

                for (int i = 0; i < 3; i++)
                {
                    int cy = y + 28 + i * 30;
                    int color = UIVfxTimeline.PALETTE[i];

                    context.batcher.box(x + 8, cy + 7, x + 32, cy + 11, 0xFFB4C4D4);
                    context.batcher.box(x + 40 + bars[i][0], cy + 3, x + 40 + bars[i][0] + bars[i][1], cy + 17, i == 2 ? Colors.setA(color, 0.35F) : Colors.setA(color, 0.85F));

                    if (i == 2)
                    {
                        context.batcher.outline(x + 40 + bars[i][0], cy + 3, x + 40 + bars[i][0] + bars[i][1], cy + 17, color);
                    }
                }

                context.batcher.box(x + 52, y + 24, x + 59, y + 28, 0xFFFF3D81);
                context.batcher.box(x + 100, y + 8, x + 102, y + h - 8, 0xFFFF3D81);
            }
            case 4 ->
            {
                context.batcher.box(x + 8, y + 10, x + 76, y + 26, 0xFF132B35);
                context.batcher.box(x + 12, y + 16, x + 60, y + 20, accent);
                context.batcher.box(x + 8, y + 32, x + 76, y + 46, 0xFF1E2E3E);
                context.batcher.text("+", x + 38, y + 35, 0xFFE6EFF7, false);

                for (int i = 0; i < 3; i++)
                {
                    context.batcher.box(x + 10, y + 56 + i * 16, x + 64, y + 62 + i * 16, 0xFF556677);
                }

                context.batcher.box(x + 80, y + 76, x + 96, y + 79, accent);
                context.batcher.box(x + 94, y + 73, x + 98, y + 82, accent);

                context.batcher.box(x + 102, y + 10, x + w - 8, y + h - 10, 0xFF0F1823);

                for (int i = 0; i < 3; i++)
                {
                    int cy = y + 28 + i * 30;

                    context.batcher.box(x + 106, cy + 5, x + w - 12, cy + 6, 0xFF1E2E3E);

                    for (int k = 0; k < 3; k++)
                    {
                        int kx = x + 112 + k * 18 + i * 4;

                        context.batcher.box(kx, cy + 2, kx + 6, cy + 9, 0xFFFFB02E);
                    }
                }
            }
            default ->
            {
                for (int i = 0; i < 4; i++)
                {
                    int cx = x + 10 + (i % 2) * 86;
                    int cy = y + 10 + (i / 2) * 66;
                    int color = UIVfxTimeline.PALETTE[i];

                    context.batcher.box(cx, cy, cx + 76, cy + 58, i == 0 ? 0xFF132B35 : 0xFF121B26);
                    context.batcher.outline(cx, cy, cx + 76, cy + 58, i == 0 ? accent : 0xFF1E2E3E);
                    context.batcher.box(cx + 4, cy + 4, cx + 72, cy + 34, 0xFF0A1017);
                    context.batcher.box(cx + 32, cy + 14, cx + 44, cy + 26, Colors.setA(color, 0.9F));
                    context.batcher.box(cx + 6, cy + 40, cx + 50, cy + 43, 0xFFB4C4D4);
                    context.batcher.box(cx + 6, cy + 48, cx + 34, cy + 50, 0xFF556677);
                }
            }
        }
    }

    private void panel(UIContext context, int x, int y, int w, int h, int accent)
    {
        context.batcher.box(x, y, x + w, y + h, 0xFF121B26);
        context.batcher.outline(x, y, x + w, y + h, 0xFF1E2E3E);
        context.batcher.box(x, y, x + w, y + 4, Colors.setA(accent, 0.45F));
    }

    private void renderPage(UIContext context, UIElement body)
    {
        FontRenderer font = context.batcher.getFont();
        String[] data = PAGES[this.page];
        int x = body.area.x + 18;
        int y = body.area.y + 16;
        int w = body.area.w - 36 - ART_W - 16;
        int accent = BBSSettings.primaryColor(Colors.A100);

        context.batcher.box(body.area.x + 10, y - 2, body.area.x + 13, y + font.getHeight() + 4, accent);
        context.batcher.textShadow(data[0], x, y + 1, 0xFFE6EFF7);

        y += 26;

        for (int i = 1; i < data.length; i++)
        {
            List<String> lines = font.wrap(data[i], w - 14);

            context.batcher.box(x, y + 4, x + 4, y + 8, accent);

            for (String line : lines)
            {
                context.batcher.text(line, x + 14, y, 0xFFB4C4D4, false);

                y += font.getHeight() + 3;
            }

            y += 8;
        }

        this.renderArt(context, body.area.ex() - 18 - ART_W, body.area.y + 16);

        String counter = (this.page + 1) + " / " + PAGES.length;
        int dots = PAGES.length;
        int dx = body.area.x + 18;
        int dy = body.area.ey() - 14;

        for (int i = 0; i < dots; i++)
        {
            context.batcher.box(dx + i * 14, dy, dx + i * 14 + 8, dy + 4, i == this.page ? accent : 0xFF2A3B4C);
        }

        context.batcher.text(counter, body.area.ex() - 18 - font.getWidth(counter), dy - 3, 0xFF6D8296, false);
    }
}
