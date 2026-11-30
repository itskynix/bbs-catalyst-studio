package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.panels.UIDataDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Consumer;

public class UIModelOverlayPanel extends UIDataOverlayPanel<ModelConfig>
{
    public UIModelOverlayPanel(IKey title, UIDataDashboardPanel<ModelConfig> panel, Consumer<String> callback)
    {
        super(title, panel, callback);

        this.namesList.setFileIcon(Icons.POSE);
    }

    @Override
    public boolean showActionButtons()
    {
        return false;
    }

    @Override
    public boolean canCreate()
    {
        return true;
    }

    @Override
    protected void addNewData(UIContext context, String name, MapType mapType)
    {
        if (name.trim().isEmpty())
        {
            context.notifyError(UIKeys.PANELS_MODALS_EMPTY);

            return;
        }

        this.panel.save();

        if (this.namesList.hasInHierarchy(name) || !BBSModClient.getModels().createModel(name))
        {
            context.notifyError(UIKeys.MODEL_EDITOR_CREATE_TAKEN.format(name));

            return;
        }

        this.namesList.addFile(name);
        this.panel.pickData(name);
    }
}
