package mchorse.bbs_mod.forms.sections;

import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.model.ModelManager;
import mchorse.bbs_mod.forms.FormCategories;
import mchorse.bbs_mod.forms.categories.FormCategory;
import mchorse.bbs_mod.forms.categories.ModelFormCategory;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.resources.CemSourcePack;
import mchorse.bbs_mod.utils.watchdog.WatchDogEvent;

import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class ModelFormSection extends SubFormSection
{
    @Override
    protected Icon getIcon()
    {
        return Icons.POSE;
    }

    public ModelFormSection(FormCategories parent)
    {
        super(parent);
    }

    @Override
    public void initiate()
    {
        this.categories.clear();

        List<String> keys = BBSModClient.getModels().getAvailableKeys();

        keys.sort(String::compareToIgnoreCase);

        for (String key : keys)
        {
            this.add(key);
        }
    }

    @Override
    protected IKey getTitle()
    {
        return UIKeys.FORMS_CATEGORIES_MODELS;
    }

    @Override
    protected Form create(String key)
    {
        ModelForm form = new ModelForm();

        form.model.set(key);

        return form;
    }

    @Override
    protected FormCategory createCategory(IKey uiKey, String id)
    {
        String folder = this.getKey(id);

        if (folder.equals(CemSourcePack.NAME) || folder.startsWith(CemSourcePack.NAME + "/"))
        {
            String rest = folder.substring(CemSourcePack.NAME.length());

            uiKey = IKey.comp(Arrays.asList(this.getTitle(), IKey.constant(" ("), UIKeys.FORMS_CATEGORIES_MODELS_PACKS, IKey.constant(rest + ")")));
        }

        return new ModelFormCategory(uiKey, this.parent.preferences.visible("models_" + id));
    }

    @Override
    protected boolean isEqual(Form form, String key)
    {
        ModelForm modelForm = (ModelForm) form;

        return Objects.equals(modelForm.model.get(), key);
    }

    private long lastStructureScan;

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        File file = path.toFile();
        Link link = BBSMod.getProvider().getLink(file);

        if (link == null || !link.path.startsWith(ModelManager.MODELS_PREFIX))
        {
            return;
        }

        boolean reloadable = BBSModClient.getModels().isRelodable(link);

        if (file.isDirectory() || (event == WatchDogEvent.DELETED && !reloadable))
        {
            long now = System.currentTimeMillis();

            if (now - this.lastStructureScan > 100)
            {
                this.initiate();
            }

            this.lastStructureScan = now;
            this.parent.markDirty();

            return;
        }

        if (!reloadable)
        {
            return;
        }

        String key = StringUtils.parentPath(link.path.substring(ModelManager.MODELS_PREFIX.length()));

        if (key.isEmpty())
        {
            return;
        }

        if (this.hasModel(key))
        {
            this.add(key);
        }
        else
        {
            this.remove(key);
        }

        this.parent.markDirty();
    }

    private boolean hasModel(String key)
    {
        ModelManager models = BBSModClient.getModels();

        for (Link link : BBSMod.getProvider().getLinksFromPath(Link.assets(ModelManager.MODELS_PREFIX + key), true))
        {
            if (models.isRelodable(link))
            {
                return true;
            }
        }

        return false;
    }
}