package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.ui.ContentType;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UICRUDOverlayPanel;
import mchorse.bbs_mod.ui.dashboard.panels.overlay.UIDataOverlayPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.onboarding.Onboarding;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.utils.UIDataUtils;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.DataPath;
import net.minecraft.client.MinecraftClient;
import mchorse.bbs_mod.utils.Timer;
import mchorse.bbs_mod.ui.utils.UIUtils;

import java.io.File;
import java.util.Collection;

public abstract class UIDataDashboardPanel <T extends ValueGroup> extends UICRUDDashboardPanel
{
    public UIIcon saveIcon;

    protected T data;

    private Timer savingTimer = new Timer(0);

    public UIDataDashboardPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.saveIcon = new UIIcon(Icons.SAVED, (b) -> this.save());
        this.saveIcon.tooltip(UIKeys.GENERAL_SAVE);

        this.actions().common(this.saveIcon);

        UIElement savePlease = new UIElement().noCulling();

        savePlease.keys().register(Keys.SAVE, () ->
        {
            UIUtils.playClick();
            this.save();
        }).active(() -> this.data != null);
        this.add(savePlease);

        this.onOpen(this::startPeriodicSave);
        this.onClose(this::save);
    }

    @Override
    protected boolean saveInMenu()
    {
        return true;
    }

    private void startPeriodicSave()
    {
        int seconds = BBSSettings.editorPeriodicSave.get();

        if (seconds > 0)
        {
            this.savingTimer.mark(seconds * 1000L);
        }
    }

    @Override
    protected void showTab(String id)
    {
        if (id == null)
        {
            this.fill(null);
        }
        else
        {
            this.requestData(id);
        }
    }

    @Override
    public String getOpenId()
    {
        return this.data == null ? null : this.data.getId();
    }

    @Override
    public void saveOpen()
    {
        this.save();
    }

    public void onDataRenamed(String from, String to)
    {
        if (from == null || to == null || from.equals(to))
        {
            return;
        }

        this.tabs.renameId(from, to);
        BBSSettings.recentData.rename(this.getType().getId(), from, to);
    }

    public void onDataFolderRenamed(String fromPath, String name)
    {
        if (fromPath == null || name == null || name.trim().isEmpty())
        {
            return;
        }

        this.tabs.renameFolder(fromPath, name);
        BBSSettings.recentData.renameFolder(this.getType().getId(), fromPath, name);
    }

    public void onDataRemoved(String id)
    {
        if (id == null)
        {
            return;
        }

        this.tabs.forgetId(id);
        BBSSettings.recentData.forget(this.getType().getId(), id);

        if (this.data != null && id.equals(this.data.getId()))
        {
            this.fill(null);
        }
    }

    public void onDataFolderRemoved(String path)
    {
        if (path == null || path.isEmpty())
        {
            return;
        }

        this.tabs.forgetFolder(path);
        BBSSettings.recentData.forgetFolder(this.getType().getId(), path);

        String id = this.data == null ? null : this.data.getId();
        String prefix = path.endsWith("/") ? path : path + "/";

        if (id != null && id.startsWith(prefix))
        {
            this.fill(null);
        }
    }

    public T getData()
    {
        return this.data;
    }

    public abstract ContentType getType();

    @Override
    public String getRecentType()
    {
        return this.getType().getId();
    }

    @Override
    public File getDataFolder()
    {
        return this.getType().getRepository().getFolder();
    }

    @Override
    public IKey getCreateLabel()
    {
        return this.overlay.canCreate() ? UIKeys.GENERAL_ADD : null;
    }

    @Override
    public void addNewData(UIContext context)
    {
        this.overlay.addNewData(context);
    }

    @Override
    public void showInList(String id)
    {
        this.openDataManager();
        this.overlay.namesList.setCurrentFile(id);
    }

    @Override
    protected UICRUDOverlayPanel createOverlayPanel()
    {
        UIDataOverlayPanel<T> overlay = new UIDataOverlayPanel<>(this.getTitle(), this, this::pickData);

        overlay.namesList.setTimeProvider(this::getModifiedTime);

        return overlay;
    }

    protected Long getModifiedTime(DataPath path)
    {
        File folder = this.getType().getRepository().getFolder();

        if (folder == null && this.getType() == ContentType.FILMS && MinecraftClient.getInstance().isIntegratedServerRunning() && BBSMod.getFilms() != null)
        {
            folder = BBSMod.getFilms().getFolder();
        }

        if (folder == null || path.getLast().equals(".."))
        {
            return 0L;
        }

        String extension = this.getType() == ContentType.FILMS ? ".dat" : ".json";
        File file = new File(folder, path.toString() + (path.folder ? "" : extension));

        if (!file.exists())
        {
            file = new File(folder, path.toString());
        }

        return file.lastModified();
    }

    public void requestData(String id)
    {
        this.loadingId = id;
        this.loadingSince = System.currentTimeMillis();

        this.getType().getRepository().load(id, (data) ->
        {
            if (id.equals(this.loadingId))
            {
                this.loadingId = null;
            }

            this.fill((T) data);

            if (data == null)
            {
                this.onLoadFailed(id);
            }
        });
    }

    protected void onLoadFailed(String id)
    {}

    private String loadingId;
    private long loadingSince;

    private static final long LOADING_TIMEOUT = 15000L;

    private void renderLoading(UIContext context)
    {
        if (this.data != null || this.loadingId == null || this.tabs.getCurrentId() == null)
        {
            return;
        }

        long elapsed = System.currentTimeMillis() - this.loadingSince;
        boolean failed = elapsed > LOADING_TIMEOUT;
        String label = failed
            ? UIKeys.PANELS_LOADING_FAILED.format(this.loadingId).get()
            : UIKeys.PANELS_LOADING.get() + ".".repeat((int) (elapsed / 400 % 4));
        int w = context.batcher.getFont().getWidth(label) + 20;
        int x = this.area.mx() - w / 2;
        int y = this.area.my() - 12;

        context.batcher.box(x, y, x + w, y + 24, 0xDD101010);
        context.batcher.textShadow(label, x + 10, y + 12 - context.batcher.getFont().getHeight() / 2, failed ? 0xFFFF6B6B : 0xFFE0E0E0);
    }

    public void fill(T data)
    {
        this.data = data;

        this.tabs.setOpenId(data == null ? null : data.getId());
        this.syncLanding();

        this.saveIcon.setEnabled(data != null);
        this.editor.setVisible(data != null);
        this.overlay.dupe.setEnabled(data != null);
        this.overlay.rename.setEnabled(data != null);
        this.overlay.remove.setEnabled(data != null);

        this.fillData(data);

        if (data != null)
        {
            Onboarding.dataOpened(this);
        }

        if (data != null && data.getId() != null)
        {
            this.overlay.namesList.setCurrentFile(data.getId());
            BBSSettings.recentData.touch(this.getType().getId(), data.getId());
        }

        this.savingTimer.mark(BBSSettings.editorPeriodicSave.get() * 1000L);
    }

    protected abstract void fillData(T data);

    public void fillDefaultData(T data)
    {}

    @Override
    public void fillNames(Collection<String> names)
    {
        super.fillNames(names);

        String value = this.tabs.getCurrentId();

        if (value == null && this.data != null)
        {
            value = this.data.getId();

            this.tabs.setOpenId(value);
        }

        this.overlay.namesList.fill(names);

        if (value != null)
        {
            this.overlay.namesList.setCurrentFile(value);
        }
    }

    @Override
    public void requestNames()
    {
        UIDataUtils.requestNames(this.getType(), this::fillNames);
    }

    public void save()
    {
        if (!this.update && this.data != null && this.editor.isEnabled())
        {
            this.forceSave();
        }
    }

    public void forceSave()
    {
        this.getType().getRepository().save(this.data.getId(), this.data.toData().asMap());
    }

    @Override
    public void render(UIContext context)
    {
        super.render(context);

        if (!this.editor.isEnabled() && this.data != null)
        {
            this.renderLockedArea(context);
        }

        this.renderLoading(context);

        this.checkPeriodicSave(context);
    }

    private void checkPeriodicSave(UIContext context)
    {
        if (this.data == null)
        {
            return;
        }

        int seconds = BBSSettings.editorPeriodicSave.get();

        if (seconds > 0)
        {
            if (this.savingTimer.check() && this.canSave(context))
            {
                this.savingTimer.mark(seconds * 1000L);

                this.save();
                context.notifySuccess(UIKeys.PANELS_SAVED_NOTIFICATION.format(this.data.getId()));
            }
        }
    }

    protected boolean canSave(UIContext context)
    {
        return true;
    }
}
