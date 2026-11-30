package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.joml.Vectors;
import org.joml.Vector2i;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIContext;

/**
 * Recap Studio: the picker of saved recaps, and the editor of the one that was picked. It needs no
 * world to list, rename or delete recaps.
 */
public class UIRecapPanel extends UIDashboardPanel implements mchorse.bbs_mod.ui.dashboard.utils.IUIOrbitKeysHandler, mchorse.bbs_mod.ui.dashboard.menu.IGlobalMenuProvider
{
    public final UIRecapHome home;
    public final UIRecapEditor editor;

    public UIRecapPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.home = new UIRecapHome(this);
        this.editor = new UIRecapEditor(this);

        this.home.relative(this).w(1F).h(1F);
        this.editor.relative(this).w(1F).h(1F);
        this.editor.setVisible(false);

        this.add(this.home, this.editor);

        this.onAppear(this::refresh);
        this.onDisappear(() ->
        {
            this.editor.stopPlayback();
            this.editor.hideScene();
        });
    }

    private void refresh()
    {
        if (this.home.isVisible())
        {
            this.home.refresh();
        }
        else if (this.editor.isVisible())
        {
            this.editor.showScene();
        }
    }

    public void openEditor(RecapRecord record)
    {
        this.editor.open(record);
        this.home.setVisible(false);
        this.editor.setVisible(true);
        this.editor.resize();
        this.editor.showScene();
    }

    public void openHome()
    {
        this.editor.stopPlayback();
        this.editor.hideScene();
        this.editor.setVisible(false);
        this.home.setVisible(true);
        this.home.refresh();
    }

    @Override
    public void update()
    {
        super.update();

        if (this.editor.isVisible())
        {
            this.editor.tick();
        }
    }

    /**
     * The editor keeps the world running, as the film studio does: the viewport shows it live and
     * the recap plays on the game's ticks. The picker pauses as any menu.
     */
    /** The window and layout menu of the bar on top: the editor's panels and layouts, as the film studio's. */
    @Override
    public boolean hasWindowMenu()
    {
        return true;
    }

    @Override
    public void fillWindowMenu(mchorse.bbs_mod.ui.utils.context.ContextMenuManager menu)
    {
        this.editor.fillWindowMenu(menu);
    }

    /** The File menu: save, the video, and the way to the dimension of the cursor's moment, while a recap is open. */
    @Override
    public void fillFileMenu(mchorse.bbs_mod.ui.utils.context.ContextMenuManager menu)
    {
        if (this.editor.isVisible() && this.editor.getRecord() != null)
        {
            this.editor.fillFileMenu(menu);
        }
    }

    /** Escape lands a flight first, pointer given back, rather than closing the studio from under it. */
    @Override
    public boolean handleKeyPressed(UIContext context)
    {
        if (this.dashboard.orbitUI.isFreeLook() && context.isPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE))
        {
            this.editor.setFlight(false);

            return true;
        }

        return false;
    }

    @Override
    public boolean canPause()
    {
        return !this.editor.isVisible();
    }

    @Override
    public void renderPanelBackground(UIContext context)
    {
        if (this.editor.isExporting())
        {
            mchorse.bbs_mod.utils.GuiState.restoreInMenu();
        }

        super.renderPanelBackground(context);

        if (this.editor.isExporting())
        {
            this.renderExportedPicture(context);
        }
    }

    /** The picture being rendered, fitted to the screen on black, behind the render monitor. */
    private void renderExportedPicture(UIContext context)
    {
        net.minecraft.client.gl.Framebuffer world = BBSRendering.getFramebuffer();

        context.batcher.box(0, 0, context.menu.width, context.menu.height, Colors.A100);

        if (world == null || world.getColorAttachment() <= 0 || world.textureWidth <= 0 || world.textureHeight <= 0)
        {
            return;
        }

        float aspect = BBSRendering.getVideoWidth() > 0 && BBSRendering.getVideoHeight() > 0
            ? BBSRendering.getVideoWidth() / (float) BBSRendering.getVideoHeight()
            : world.textureWidth / (float) world.textureHeight;
        Vector2i size = Vectors.resize(aspect, context.menu.width, context.menu.height);
        int x = (context.menu.width - size.x) / 2;
        int y = (context.menu.height - size.y) / 2;

        context.batcher.opaqueTexturedBox(world.getColorAttachment(), Colors.WHITE, x, y, size.x, size.y, 0, world.textureHeight, world.textureWidth, 0, world.textureWidth, world.textureHeight);
    }

    /** F1 does not take the studio away from a video being made. */
    @Override
    public boolean canToggleVisibility()
    {
        return !this.editor.isExporting();
    }
}
