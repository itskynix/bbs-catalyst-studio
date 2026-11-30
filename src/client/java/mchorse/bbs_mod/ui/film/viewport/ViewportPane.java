package mchorse.bbs_mod.ui.film.viewport;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.camera.OrbitViewportController;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.SimpleFramebuffer;

public class ViewportPane
{
    public final int index;

    public int pov = UIFilmController.CAMERA_MODE_CAMERA;
    public CameraClip clip;
    public OrbitViewportController.OrbitState orbit;

    public float zoom = 1F;
    public float panX;
    public float panY;

    public final Area rect = new Area();
    public final Area title = new Area();
    public final Area chevron = new Area();

    private Framebuffer target;
    private boolean hasContent;

    public ViewportPane(int index)
    {
        this.index = index;
    }

    public ViewportCameraSource source()
    {
        return ViewportCameraSource.of(this.pov, this.clip != null);
    }

    public Framebuffer getTarget()
    {
        return this.target;
    }

    public boolean hasContent()
    {
        return this.hasContent && this.target != null && this.target.getColorAttachment() > 0;
    }

    public void markContent()
    {
        this.hasContent = true;
    }

    public Framebuffer ensure(int width, int height)
    {
        if (this.target == null)
        {
            this.target = new SimpleFramebuffer(width, height, false, MinecraftClient.IS_SYSTEM_MAC);
            this.hasContent = false;
        }
        else if (this.target.textureWidth != width || this.target.textureHeight != height)
        {
            this.target.resize(width, height, MinecraftClient.IS_SYSTEM_MAC);
            this.hasContent = false;
        }

        return this.target;
    }

    public void release()
    {
        if (this.target != null)
        {
            this.target.delete();
            this.target = null;
        }

        this.hasContent = false;
    }
}
