package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.ui.film.export.UIRenderMonitorHud;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import org.lwjgl.glfw.GLFW;

/**
 * What is on screen while a video of a recap is made, as in the film studio: the studio out of the
 * way, the picture being rendered across the screen, the render monitor along the bottom and Escape
 * to abort. One is made for each video.
 */
public class UIRecapRenderOverlay extends UIElement
{
    private final UIRecapEditor editor;
    private final RecapVideoExport export;
    private final UIRenderMonitorHud monitor = new UIRenderMonitorHud();
    private final Keys keys = new Keys();

    private UIContext attached;

    public UIRecapRenderOverlay(UIRecapEditor editor, RecapVideoExport export)
    {
        super();

        this.editor = editor;
        this.export = export;

        this.add(this.monitor);
        this.noCulling();
    }

    public void attach(UIContext context, String movieName)
    {
        int ticks = Math.max(1, this.export.getEndTick() - this.export.getStartTick());
        double fps = BBSRendering.getVideoFrameRate();

        this.attached = context;
        this.monitor.start(movieName, this.export.getProfile(), ticks, (int) (ticks * (fps / 20D)), fps, this.export::cancel);

        context.menu.main.setEnabled(false);
        context.menu.main.setVisible(false);

        this.full(context.menu.overlay);
        this.monitor.full(this);
        context.menu.overlay.add(this);
        context.menu.getRoot().add(this.keys);
        context.menu.overlay.resize();
    }

    /** Gives the studio back; the elements leave after the frame, which may be drawing them now. */
    public void detach()
    {
        UIContext context = this.attached;

        if (context == null)
        {
            return;
        }

        this.attached = null;
        context.menu.main.setVisible(true);
        context.menu.main.setEnabled(true);
        context.render.postRunnable(this.keys::removeFromParent);
        context.render.postRunnable(this::removeFromParent);
    }

    @Override
    public void resize()
    {
        super.resize();
        this.monitor.full(this);
    }

    @Override
    public void render(UIContext context)
    {
        if (BBSSettings.recordingOverlays.get())
        {
            if (this.export.isWarmingUp())
            {
                int countdown = Math.max(0, (int) Math.ceil(this.export.getWarmupRemainingMs() / 50D));

                BBSRendering.renderRecordingTimerOverlay(context.batcher, String.valueOf(TimeUtils.toSeconds(countdown)), 5, 5);
            }
            else if (this.export.isRecording())
            {
                this.monitor.updateProgress(BBSModClient.getVideoRecorder().getCounter(), Math.max(0, this.editor.getCursor() - this.export.getStartTick()));
            }
        }

        this.monitor.setVisible(this.export.isExporting());

        super.render(context);
    }

    /** Ahead of everything else for the keyboard: Escape aborts, and F1 does nothing meanwhile. */
    private class Keys extends UIElement
    {
        @Override
        protected boolean subKeyPressed(UIContext context)
        {
            if (context.isPressed(GLFW.GLFW_KEY_F1))
            {
                return true;
            }

            if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
            {
                UIRecapRenderOverlay.this.export.cancel();

                return true;
            }

            return super.subKeyPressed(context);
        }
    }
}
