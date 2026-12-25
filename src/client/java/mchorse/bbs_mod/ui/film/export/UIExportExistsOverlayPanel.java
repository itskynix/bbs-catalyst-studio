package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.utils.UI;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.function.Consumer;

public class UIExportExistsOverlayPanel extends UIMessageOverlayPanel
{
    private final Consumer<Boolean> callback;

    private Boolean overwrite;

    public UIExportExistsOverlayPanel(File existing, String copyName, Consumer<Boolean> callback)
    {
        super(key("exists_title"), key("exists_message").format(
            existing.getName(),
            new SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date(existing.lastModified())),
            String.format(Locale.ROOT, "%.1f", existing.length() / 1048576D),
            copyName
        ));

        this.callback = callback;

        UIButton copy = new UIButton(key("exists_copy"), (b) -> this.choose(false)).primary();
        UIButton replace = new UIButton(key("exists_overwrite"), (b) -> this.choose(true));

        this.bottom = UI.row(copy, replace);
        this.bottom.relative(this.content).x(0.5F).y(1F, -10).w(240).h(20).anchor(0.5F, 1F);
        this.content.add(this.bottom);
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.ui.deliver." + id);
    }

    private void choose(boolean overwrite)
    {
        this.overwrite = overwrite;

        this.close();
    }

    @Override
    public void confirm()
    {
        this.choose(false);
    }

    @Override
    public void onClose()
    {
        super.onClose();

        if (this.overwrite != null)
        {
            this.callback.accept(this.overwrite);
        }
    }
}
