package mchorse.bbs_mod.ui.film.export;

import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.export.HardwareEncoder;
import mchorse.bbs_mod.camera.export.RenderJob;
import mchorse.bbs_mod.camera.export.RenderQueue;
import mchorse.bbs_mod.camera.export.VideoCodec;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.UITheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.math.MatrixStack;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class UIRenderMonitorHud extends UIElement
{
    private static final int HOLD_NONE = -1;
    private static final int HOLD_ESCAPE = -2;
    private static final int HOLD_SQUARE = 60;

    private static final int PAD = 4;
    private static final int HEADER_H = 20;
    private static final int STRIP_HEADER = 28;
    private static final int STRIP_EDGE = 10;
    private static final int STRIP_LABELS = 17;
    private static final int SAMPLES = 120;
    private static final int SPEED_SAMPLES = 20;
    private static final long SAMPLE_MS = 500L;
    private static final long MORPH_MS = 600L;
    private static final float STAGGER = 0.07F;

    private static final int MUTED = 0xff96999f;
    private static final int STRIP_BLACK = 0xff060607;
    private static final int STRIP_HOLE = 0xff3a3a40;
    private static final int STRIP_EMPTY = 0xff1e1e22;
    private static final int STRIP_NUMBER = 0xff5a5b64;
    private static final int GREEN = 0xff74bb4c;

    private static boolean fullscreen;

    private boolean active;

    private final UIButton cancelButton;
    private final UIIcon fullscreenButton;
    private final RenderFilmstrip filmstrip = new RenderFilmstrip();
    private final Deque<Float> speeds = new ArrayDeque<>();

    private final Area picture = new Area();
    private final Area timeline = new Area();
    private final Area strip = new Area();
    private final Area panel = new Area();

    private int hold = HOLD_NONE;
    private long holdStart;
    private Runnable onAbort;

    private String movieName = "Video";
    private VideoExportProfile profile;
    private Supplier<File> output;
    private boolean ownPicture;

    private int totalFrames = 1;
    private int currentFrame;
    private double fps = 60D;
    private float warmup;

    private long startTimeMs;
    private long lastSampleMs;
    private int lastSampleFrame;
    private double renderFps;

    private long fileSize;
    private long fileCheckedAt;

    private float morph;
    private long morphedAt;

    public UIRenderMonitorHud()
    {
        super();

        this.cancelButton = new UIButton(key("cancel_button"), (b) -> this.startHold(GLFW.GLFW_MOUSE_BUTTON_LEFT));
        this.fullscreenButton = new UIIcon(() -> fullscreen ? Icons.MINIMIZE : Icons.FULLSCREEN, (b) -> fullscreen = !fullscreen);
        this.fullscreenButton.tooltip(key("monitor_fullscreen"));

        this.add(this.cancelButton, this.fullscreenButton);
    }

    private static IKey key(String id)
    {
        return L10n.lang("bbs.ui.deliver." + id);
    }

    private static String shortName(String name)
    {
        return name.substring(name.lastIndexOf('/') + 1);
    }

    public void start(String movieName, VideoExportProfile profile, int totalTicks, int totalFrames, double fps, Runnable onAbort)
    {
        this.active = true;
        this.movieName = movieName != null ? shortName(movieName) : "Video";
        this.profile = profile;
        this.totalFrames = Math.max(1, totalFrames);
        this.fps = fps > 0D ? fps : 60D;
        this.currentFrame = 0;
        this.warmup = 0F;
        this.startTimeMs = System.currentTimeMillis();
        this.lastSampleMs = this.startTimeMs;
        this.lastSampleFrame = 0;
        this.renderFps = 0D;
        this.speeds.clear();
        this.fileSize = 0L;
        this.fileCheckedAt = 0L;
        this.output = null;
        this.ownPicture = false;
        this.onAbort = onAbort;
        this.hold = HOLD_NONE;
        this.morph = fullscreen ? 1F : 0F;
        this.morphedAt = 0L;
        this.filmstrip.reset(0);
    }

    public void finish()
    {
        this.active = false;
        this.filmstrip.delete();
    }

    public void setOutput(Supplier<File> output)
    {
        this.output = output;
    }

    public void setWarmup(float seconds)
    {
        this.warmup = seconds;
    }

    public void holdEscape()
    {
        this.startHold(HOLD_ESCAPE);
    }

    private void startHold(int hold)
    {
        if (this.hold == HOLD_NONE)
        {
            this.hold = hold;
            this.holdStart = System.currentTimeMillis();
        }
    }

    private boolean isHeld()
    {
        return this.hold == HOLD_ESCAPE ? Window.isKeyPressed(GLFW.GLFW_KEY_ESCAPE) : Window.isMouseButtonPressed(this.hold);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
        {
            this.startHold(context.mouseButton);

            return true;
        }

        return super.subMouseClicked(context);
    }

    public void updateProgress(int currentFrame)
    {
        this.warmup = 0F;

        if (this.currentFrame == 0 && currentFrame > 0)
        {
            this.startTimeMs = System.currentTimeMillis();
            this.lastSampleMs = this.startTimeMs;
            this.lastSampleFrame = currentFrame;
        }

        this.currentFrame = currentFrame;

        long now = System.currentTimeMillis();
        long elapsed = now - this.lastSampleMs;

        if (elapsed < SAMPLE_MS)
        {
            return;
        }

        this.speeds.addLast((currentFrame - this.lastSampleFrame) * 1000F / elapsed);
        this.lastSampleMs = now;
        this.lastSampleFrame = currentFrame;

        while (this.speeds.size() > SAMPLES)
        {
            this.speeds.removeFirst();
        }

        int skip = this.speeds.size() - SPEED_SAMPLES;
        double sum = 0D;
        int count = 0;

        for (float speed : this.speeds)
        {
            if (skip-- <= 0)
            {
                sum += speed;
                count += 1;
            }
        }

        this.renderFps = sum / Math.max(1, count);
    }

    public void capture(int fbo, int x, int y, int w, int h)
    {
        this.ownPicture = true;
        this.captureCell(fbo, x, y, w, h);
        this.filmstrip.capturePicture(fbo, x, y, w, h);
    }

    private void captureCell(int fbo, int x, int y, int w, int h)
    {
        this.prepareStrip();
        this.filmstrip.capture(fbo, x, y, w, h, this.getProgress());
    }

    private void prepareStrip()
    {
        if (this.filmstrip.getCount() <= 1 && this.area.w > 0)
        {
            this.filmstrip.reset(MathUtils.clamp(this.area.w / 78, 6, 16));
        }
    }

    private float getProgress()
    {
        return MathUtils.clamp(this.currentFrame / (float) this.totalFrames, 0F, 1F);
    }

    private long getRemaining()
    {
        return this.renderFps > 0.01D ? (long) Math.ceil((this.totalFrames - this.currentFrame) / this.renderFps) : -1L;
    }

    private static int accent()
    {
        return MinecraftTheme.on() ? GREEN : UITheme.accent();
    }

    private static int titleAccent()
    {
        return NostalgiaTheme.on() ? Colors.WHITE : accent();
    }

    private static String time(long seconds)
    {
        if (seconds >= 3600L)
        {
            return key("monitor_hours").format(seconds / 3600L, String.format(Locale.ROOT, "%02d", seconds % 3600L / 60L)).get();
        }

        if (seconds >= 60L)
        {
            return key("monitor_minutes").format(seconds / 60L, String.format(Locale.ROOT, "%02d", seconds % 60L)).get();
        }

        return key("monitor_seconds").format(Math.max(0L, seconds)).get();
    }

    private static String clock(double seconds)
    {
        int total = (int) seconds;

        return total >= 3600
            ? String.format(Locale.ROOT, "%d:%02d:%02d", total / 3600, total % 3600 / 60, total % 60)
            : String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60);
    }

    private String getPercent()
    {
        return key("monitor_percent").format((int) (this.getProgress() * 100F)).get();
    }

    private String getSpeed()
    {
        if (this.renderFps <= 0.01D)
        {
            return "-";
        }

        return this.renderFps >= 10D ? String.valueOf(Math.round(this.renderFps)) : String.format(Locale.ROOT, "%.1f", this.renderFps);
    }

    private String getEncoder()
    {
        if (this.profile == null)
        {
            return "FFmpeg";
        }

        VideoCodec codec = this.profile.getCodec();
        HardwareEncoder encoder = codec.isHardwareAccelerated(this.profile.getHardwareEncoder()) ? this.profile.getHardwareEncoder().resolve() : HardwareEncoder.CPU;

        return encoder.name() + ", " + codec.getId().toUpperCase(Locale.ROOT).replace("H26", "H.26");
    }

    private String getTitle()
    {
        if (this.currentFrame > 0)
        {
            return key("monitor_rendering").format(this.movieName).get();
        }

        return key("monitor_preparing").format(this.movieName).get() + (this.warmup > 0F ? ", " + String.format(Locale.ROOT, "%.1f", this.warmup) : "");
    }

    private void updateMorph()
    {
        long now = System.currentTimeMillis();
        float step = this.morphedAt == 0L ? 0F : (now - this.morphedAt) / (float) MORPH_MS;

        this.morphedAt = now;
        this.morph = MathUtils.clamp(this.morph + (fullscreen ? step : -step), 0F, 1F);
    }

    private static float ease(float x)
    {
        return Interpolations.CUBIC_INOUT.interpolate(0F, 1F, MathUtils.clamp(x, 0F, 1F));
    }

    private static int lerp(int a, int b, float x)
    {
        return Math.round(Lerps.lerp((float) a, (float) b, x));
    }

    private int getCellHeight(int width)
    {
        return Math.max(8, Math.round((width / (float) Math.max(6, this.filmstrip.getCount()) - 4F) * 9F / 16F));
    }

    private int getTimelineHeight(int width)
    {
        return STRIP_HEADER + STRIP_EDGE * 2 + this.getCellHeight(width) + STRIP_LABELS;
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.active || this.area.w <= 0 || this.area.h <= 0)
        {
            return;
        }

        this.prepareStrip();

        if (!this.ownPicture && this.currentFrame > 0 && BBSRendering.getExportFramebuffer() != null)
        {
            Texture texture = BBSRendering.getTexture();

            this.captureCell(BBSRendering.getExportFboId(), 0, 0, texture.width, texture.height);
        }

        this.updateMorph();
        this.updateFileSize();

        Batcher2D batcher = context.batcher;
        float t = ease(this.morph);
        int x = this.area.x;
        int y = this.area.y;
        int right = MathUtils.clamp(this.area.w / 4, 150, 230);
        int smallW = this.area.w - right - PAD * 3;
        int timelineW = lerp(smallW, this.area.w, t);
        int timelineH = this.getTimelineHeight(timelineW);
        int timelineX = lerp(x + PAD, x, t);
        int timelineBottom = lerp(this.area.ey() - PAD, this.area.ey(), t);
        int top = y + PAD + HEADER_H + PAD;
        int pictureBottom = this.area.ey() - PAD - this.getTimelineHeight(smallW) - PAD;

        this.timeline.set(timelineX, timelineBottom - timelineH, timelineW, timelineH);
        this.picture.set(timelineX, lerp(top, y, t), timelineW, 0);
        this.picture.h = Math.max(1, lerp(pictureBottom, this.area.ey(), t) - this.picture.y);

        batcher.clip(this.area, context);
        batcher.box(x, y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());

        this.renderPicture(context, t);

        if (this.morph < 1F)
        {
            this.renderHeader(context);
            this.renderColumn(context, this.area.ex() - PAD - right, top, right);
        }

        this.renderTimeline(context, t, right);

        super.render(context);

        batcher.unclip(context);

        if (this.hold != HOLD_NONE)
        {
            this.renderHold(context);
        }
    }

    private void plate(UIContext context, Area area, int title)
    {
        UITheme.chrome(context, area, title, area.ey(), false);
        UITheme.frame(context, area, false);
    }

    private void renderPicture(UIContext context, float t)
    {
        Batcher2D batcher = context.batcher;

        if (t < 1F)
        {
            this.plate(context, this.picture, 0);
        }

        int border = lerp(3, 0, t);
        int x = this.picture.x + border;
        int y = this.picture.y + border;
        int w = this.picture.w - border * 2;
        int h = this.picture.h - border * 2;
        int texture = 0;
        int textureW = 0;
        int textureH = 0;
        float aspect = 1F;

        if (this.ownPicture)
        {
            texture = this.filmstrip.getPicture();
            textureW = this.filmstrip.getPictureWidth();
            textureH = this.filmstrip.getPictureHeight();
            aspect = textureW / (float) Math.max(1, textureH);
        }
        else if (this.currentFrame > 0 && BBSRendering.getExportFramebuffer() != null)
        {
            Texture source = BBSRendering.getTexture();

            texture = source.id;
            textureW = source.width;
            textureH = source.height;
            aspect = textureW / (float) Math.max(1, textureH);
        }
        else
        {
            Framebuffer framebuffer = BBSRendering.getFramebuffer();

            if (framebuffer != null)
            {
                texture = framebuffer.getColorAttachment();
                textureW = framebuffer.textureWidth;
                textureH = framebuffer.textureHeight;
                aspect = BBSRendering.getVideoWidth() / (float) Math.max(1, BBSRendering.getVideoHeight());
            }
        }

        batcher.box(x, y, w, h, Colors.A100, Colors.A100, Colors.A100, Colors.A100);

        if (texture <= 0 || textureW <= 0 || textureH <= 0 || w <= 0 || h <= 0)
        {
            return;
        }

        float imageW = Math.min(w, h * aspect);
        float imageH = Math.min(h, w / aspect);

        float imageX = x + (w - imageW) / 2F;
        float imageY = y + (h - imageH) / 2F;

        batcher.flush();

        if (this.ownPicture)
        {
            batcher.texturedBox(texture, Colors.WHITE, imageX, imageY, imageW, imageH, 0, textureH, textureW, 0, textureW, textureH);

            return;
        }

        int filter = filter(texture, GL11.GL_LINEAR);

        batcher.opaqueTexturedBox(texture, Colors.WHITE, imageX, imageY, imageW, imageH, 0, textureH, textureW, 0, textureW, textureH);
        filter(texture, filter);
    }

    private static int filter(int texture, int filter)
    {
        int bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

        GlStateManager._bindTexture(texture);

        int previous = GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER);

        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, filter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, filter);
        GlStateManager._bindTexture(bound);

        return previous;
    }

    private void renderHeader(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int offset = Math.round(ease(this.morph * (1F + STAGGER)) * (HEADER_H + PAD * 2));

        this.panel.set(this.area.x + PAD, this.area.y + PAD - offset, this.area.w - PAD * 2, HEADER_H);
        this.plate(context, this.panel, HEADER_H);

        Batcher2D.keepWhite++;
        context.batcher.icon(Icons.FILM, titleAccent(), this.panel.x + 3, this.panel.y + 2);
        context.batcher.textShadow(font.limitToWidth(this.getTitle(), this.panel.w - 130), this.panel.x + 23, this.panel.y + 6);

        List<RenderJob> jobs = RenderQueue.getJobs();
        int index = jobs.indexOf(RenderQueue.getActiveJob());

        if (index >= 0 && jobs.size() > 1)
        {
            this.textRight(context, key("monitor_job").format(index + 1, jobs.size()).get(), this.panel.ex() - 7, this.panel.y + 6, MUTED);
        }

        Batcher2D.keepWhite--;
    }

    private void textRight(UIContext context, String text, int x, int y, int color)
    {
        context.batcher.textShadow(text, x - context.batcher.getFont().getWidth(text), y, color);
    }

    private void textScaled(UIContext context, String text, int cx, int y, int scale, int color)
    {
        MatrixStack stack = context.batcher.getContext().getMatrices();

        context.batcher.flush();
        stack.push();
        stack.translate(cx - context.batcher.getFont().getWidth(text) * scale / 2F, y, 0F);
        stack.scale(scale, scale, 1F);
        context.batcher.textShadow(text, 0, 0, color);
        context.batcher.flush();
        stack.pop();
    }

    private void renderColumn(UIContext context, int x, int y, int w)
    {
        int bottom = this.area.ey() - PAD - 24 - PAD;
        int free = bottom - y;
        int big = free >= 330 ? 5 : 3;
        int progressH = big * 8 + 62;
        int infoH = 6 * 13 + 10;
        int speedH = 90;
        int queueH = free - progressH - infoH - speedH - PAD * 3;

        if (queueH < 44)
        {
            queueH = 0;
            speedH = free - progressH - infoH - PAD * 2;
        }

        int index = 0;

        this.section(x, y, w, progressH, index++);
        this.renderProgress(context, big);
        y += progressH + PAD;

        if (speedH >= 44)
        {
            this.section(x, y, w, speedH, index++);
            this.renderSpeed(context);
            y += speedH + PAD;
        }

        if (y + infoH <= bottom + 1)
        {
            this.section(x, y, w, infoH, index++);
            this.renderInfo(context);
            y += infoH + PAD;
        }

        if (queueH > 0)
        {
            this.section(x, y, w, queueH, index);
            this.renderQueue(context);
        }
    }

    private void section(int x, int y, int w, int h, int index)
    {
        float t = ease(this.morph * (1F + STAGGER * 4F) - index * STAGGER);

        this.panel.set(x + Math.round(t * (w + PAD * 2)), y, w, h);
    }

    private void renderProgress(UIContext context, int big)
    {
        Area area = this.panel;
        int y = area.y + 10;
        int x1 = area.x + 9;
        int x2 = area.ex() - 9;
        int fill = x1 + Math.round((x2 - x1) * this.getProgress());
        int accent = accent();

        this.plate(context, area, 0);
        this.textScaled(context, this.getPercent(), area.mx(), y, big, Colors.WHITE);

        y += big * 8 + 6;

        this.fill(context, x1, y, x2, y + 8, STRIP_BLACK);
        this.fill(context, x1 + 1, y + 1, Math.max(x1 + 1, fill - 1), y + 7, Colors.mulRGB(accent, 0.75F));
        this.fill(context, x1 + 1, y + 1, Math.max(x1 + 1, fill - 1), y + 2, accent);

        long remaining = this.getRemaining();
        String left = remaining < 0L ? key("monitor_estimating").get() : key("monitor_left").format(time(remaining)).get();

        this.textCentered(context, left, y + 15, accent);

        if (remaining >= 0L)
        {
            this.textCentered(context, this.getFinish(remaining), y + 28, MUTED);
        }
    }

    private String getFinish(long remaining)
    {
        return key("monitor_finish").format(LocalTime.now().plusSeconds(remaining).format(DateTimeFormatter.ofPattern("HH:mm"))).get();
    }

    private void textCentered(UIContext context, String text, int y, int color)
    {
        FontRenderer font = context.batcher.getFont();
        String limited = font.limitToWidth(text, this.panel.w - 8);

        context.batcher.textShadow(limited, this.panel.mx(font.getWidth(limited)), y, color);
    }

    private void fill(UIContext context, float x1, float y1, float x2, float y2, int color)
    {
        if (x2 > x1 && y2 > y1)
        {
            context.batcher.box(x1, y1, x2 - x1, y2 - y1, color, color, color, color);
        }
    }

    private void renderSpeed(UIContext context)
    {
        Area area = this.panel;
        int x1 = area.x + 7;
        int x2 = area.ex() - 7;
        int y1 = area.y + 20;
        int y2 = area.ey() - 7;
        int accent = accent();

        this.plate(context, area, 0);
        context.batcher.textShadow(key("monitor_speed").get(), x1, area.y + 7);
        this.textRight(context, this.getSpeed() + " FPS", x2, area.y + 7, accent);
        this.fill(context, x1, y1, x2, y2, STRIP_BLACK);

        int fits = (x2 - x1 - 2) / 3;
        int skip = this.speeds.size() - fits;
        int height = y2 - y1 - 4;
        int x = x1 + 2;
        float max = 1F;

        for (float speed : this.speeds)
        {
            max = Math.max(max, speed);
        }

        for (float speed : this.speeds)
        {
            if (skip-- > 0)
            {
                continue;
            }

            int bar = Math.max(1, Math.round(height * speed / max));

            this.fill(context, x, y2 - 1 - bar, x + 2, y2 - 1, Colors.mulRGB(accent, 0.45F));
            this.fill(context, x, y2 - 1 - bar, x + 2, y2 - bar, accent);

            x += 3;
        }
    }

    private void updateFileSize()
    {
        long now = System.currentTimeMillis();

        if (this.output == null || now - this.fileCheckedAt < 1000L)
        {
            return;
        }

        this.fileCheckedAt = now;

        File file = this.output.get();

        this.fileSize = file == null ? 0L : file.length();
    }

    private void renderInfo(UIContext context)
    {
        Area area = this.panel;
        int width = this.profile != null && this.profile.getWidth() > 0 ? this.profile.getWidth() : BBSRendering.getVideoWidth();
        int height = this.profile != null && this.profile.getHeight() > 0 ? this.profile.getHeight() : BBSRendering.getVideoHeight();
        double rate = this.profile != null && this.profile.getFrameRate() > 0D ? this.profile.getFrameRate() : BBSSettings.videoFrameRate.get();
        boolean audio = this.profile != null ? this.profile.isExportAudio() : BBSSettings.videoExportAudio.get();
        String sound = !this.ownPicture && BBSSettings.videoExportMinecraftSounds.get() ? "monitor_audio_both" : "monitor_audio_on";
        double mb = this.fileSize / 1048576D;
        String size = mb >= 1024D ? String.format(Locale.ROOT, "%.2f GB", mb / 1024D) : String.format(Locale.ROOT, "%.0f MB", mb);

        this.plate(context, area, 0);

        this.info(context, 0, "monitor_elapsed", time(this.currentFrame > 0 ? (System.currentTimeMillis() - this.startTimeMs) / 1000L : 0L));
        this.info(context, 1, "monitor_frame", this.currentFrame + " / " + this.totalFrames);
        this.info(context, 2, "monitor_image", width + "x" + height + ", " + Math.round(rate) + " FPS");
        this.info(context, 3, "monitor_encoder", this.getEncoder());
        this.info(context, 4, "monitor_size", this.fileSize > 0L ? size : "-");
        this.info(context, 5, "monitor_audio", key(audio ? sound : "monitor_audio_off").get());
    }

    private void info(UIContext context, int row, String id, String value)
    {
        FontRenderer font = context.batcher.getFont();
        String label = key(id).get();
        int y = this.panel.y + 7 + row * 13;
        int x = this.panel.x + 7;

        context.batcher.textShadow(label, x, y, MUTED);
        this.textRight(context, font.limitToWidth(value, this.panel.w - 20 - font.getWidth(label)), this.panel.ex() - 7, y, Colors.WHITE);
    }

    private void renderQueue(UIContext context)
    {
        Area area = this.panel;
        List<RenderJob> jobs = new ArrayList<>(RenderQueue.getJobs());
        RenderJob active = RenderQueue.getActiveJob();
        int y = area.y + 20;
        int fits = Math.max(1, (area.h - 24) / 17);

        this.plate(context, area, 0);
        context.batcher.textShadow(key("queue").get(), area.x + 7, area.y + 7);

        if (active == null || !jobs.contains(active))
        {
            this.job(context, y, this.movieName, null);

            return;
        }

        int first = MathUtils.clamp(jobs.indexOf(active) - 1, 0, Math.max(0, jobs.size() - fits));

        for (int i = first; i < Math.min(jobs.size(), first + fits); i++)
        {
            RenderJob job = jobs.get(i);

            this.job(context, y, shortName(job.getTitle()), job == active ? null : job.getStatus());

            y += 17;
        }
    }

    private void job(UIContext context, int y, String name, RenderJob.Status status)
    {
        FontRenderer font = context.batcher.getFont();
        int x1 = this.panel.x + 5;
        int x2 = this.panel.ex() - 5;
        String state = status == null ? this.getPercent() : key("job_" + status.name().toLowerCase(Locale.ROOT)).get();

        this.fill(context, x1, y, x2, y + 16, status == null ? Colors.mulRGB(accent(), 0.45F) : STRIP_EMPTY);
        Batcher2D.keepWhite++;
        context.batcher.textShadow(font.limitToWidth(name, x2 - x1 - font.getWidth(state) - 16), x1 + 5, y + 4);
        this.textRight(context, state, x2 - 5, y + 4, status == null ? Colors.WHITE : MUTED);
        Batcher2D.keepWhite--;
    }

    private void renderTimeline(UIContext context, float t, int right)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        Area area = this.timeline;
        int y = area.y;
        int textY = y + 10;
        int accent = titleAccent();

        this.plate(context, area, STRIP_HEADER);
        Batcher2D.keepWhite++;

        String percent = this.getPercent();
        int percentHalf = font.getWidth(percent);
        int cx = area.mx();

        this.textScaled(context, percent, cx, y + 7, 2, accent);

        int x = area.x + 26;
        String name = font.limitToWidth(this.movieName, cx - percentHalf - 8 - x);

        batcher.icon(Icons.FILM, accent, area.x + 6, y + 6);
        batcher.textShadow(name, x, textY);

        x += font.getWidth(name) + 8;

        String encoder = this.getEncoder();
        int chipW = font.getWidth(encoder) + 9;

        if (x + chipW < cx - percentHalf - 8)
        {
            this.fill(context, x, y + 7, x + chipW, y + 21, STRIP_BLACK);
            batcher.outline(x, y + 7, x + chipW, y + 21, 0xff484850);
            batcher.textShadow(encoder, x + 5, textY);
        }

        int buttonX = area.ex() - 6 - 20;
        int cancelW = font.getWidth(this.cancelButton.label.get()) + 16;
        int slot = buttonX - 4 - cancelW;

        this.fullscreenButton.area.set(buttonX, y + 4, 20, 20);
        this.cancelButton.area.set(
            lerp(this.area.ex() - PAD - right, slot, t), lerp(this.area.ey() - PAD - 24, y + 4, t),
            lerp(right, cancelW, t), lerp(24, 20, t)
        );

        long remaining = this.getRemaining();
        int textRight = lerp(buttonX, slot, t) - 8;

        if (remaining >= 0L)
        {
            String left = key("monitor_left").format(time(remaining)).get() + ", " + this.getSpeed() + " FPS";

            if (textRight - font.getWidth(left) > cx + percentHalf + 8)
            {
                this.textRight(context, left, textRight, textY, Colors.WHITE);
            }
        }

        Batcher2D.keepWhite--;

        this.strip.set(area.x, y + STRIP_HEADER, area.w, area.h - STRIP_HEADER - STRIP_LABELS);
        this.renderStrip(context, remaining);
    }

    private void renderStrip(UIContext context, long remaining)
    {
        Batcher2D batcher = context.batcher;
        FontRenderer font = batcher.getFont();
        Area area = this.strip;
        int count = Math.max(6, this.filmstrip.getCount());
        int cellY = area.y + STRIP_EDGE;
        int cellH = area.h - STRIP_EDGE * 2;

        this.fill(context, area.x, area.y, area.ex(), area.ey(), STRIP_BLACK);

        for (int x = area.x + 3; x + 6 <= area.ex(); x += 12)
        {
            this.fill(context, x, area.y + 3, x + 6, area.y + 7, STRIP_HOLE);
            this.fill(context, x, area.ey() - 7, x + 6, area.ey() - 3, STRIP_HOLE);
        }

        for (int i = 0; i < count; i++)
        {
            float x1 = area.x + area.w * i / (float) count + 2F;
            float x2 = area.x + area.w * (i + 1) / (float) count - 2F;

            this.fill(context, x1, cellY, x2, cellY + cellH, STRIP_EMPTY);

            if (i < this.filmstrip.getCount() && this.filmstrip.isFilled(i) && this.filmstrip.getAtlas() != 0)
            {
                int u = i * this.filmstrip.getCellWidth();

                batcher.texturedBox(this.filmstrip.getAtlas(), Colors.WHITE, x1, cellY, x2 - x1, cellH, u, this.filmstrip.getAtlasHeight(), u + this.filmstrip.getCellWidth(), 0, this.filmstrip.getAtlasWidth(), this.filmstrip.getAtlasHeight());
            }
            else
            {
                String number = String.valueOf(i + 1);

                Batcher2D.keepWhite++;
                batcher.textShadow(number, (x1 + x2 - font.getWidth(number)) / 2F, cellY + (cellH - font.getHeight()) / 2F, STRIP_NUMBER);
                Batcher2D.keepWhite--;
            }
        }

        int cursor = MathUtils.clamp(area.x + Math.round(area.w * this.getProgress()), area.x + 4, area.ex() - 4);

        this.fill(context, cursor - 1, area.y, cursor + 1, area.ey(), Colors.WHITE);
        this.fill(context, cursor - 4, area.y - 3, cursor + 4, area.y, Colors.WHITE);

        double seconds = this.totalFrames / this.fps;
        String current = clock(seconds * this.getProgress());
        String end = clock(seconds);
        int labelY = area.ey() + 5;
        int currentW = font.getWidth(current);
        int endX = area.ex() - 6 - font.getWidth(end);
        int currentX = MathUtils.clamp(cursor - currentW / 2, area.x + 6, area.ex() - 6 - currentW);
        int finishX = endX;

        if (remaining >= 0L)
        {
            String finish = this.getFinish(remaining);

            finishX = endX - 24 - font.getWidth(finish);

            if (currentX + currentW + 10 < finishX)
            {
                batcher.textShadow(finish, finishX, labelY, MUTED);
            }
        }

        if (currentX > area.x + 6 + font.getWidth("0:00") + 6)
        {
            batcher.textShadow("0:00", area.x + 6, labelY, MUTED);
        }

        if (currentX + currentW + 6 < endX)
        {
            batcher.textShadow(end, endX, labelY, MUTED);
        }

        batcher.textShadow(current, currentX, labelY);
    }

    private void renderHold(UIContext context)
    {
        if (!this.isHeld())
        {
            this.hold = HOLD_NONE;

            return;
        }

        long duration = BBSSettings.videoCancelHold.get() * 1000L;
        long elapsed = System.currentTimeMillis() - this.holdStart;
        float progress = Math.min(1F, elapsed / (float) duration);
        int half = HOLD_SQUARE / 2;
        int fill = (int) (half * progress);
        int cx = this.hold == HOLD_ESCAPE ? this.area.mx() : context.mouseX;
        int cy = this.hold == HOLD_ESCAPE ? this.area.my() : context.mouseY;

        cx = Math.max(half, Math.min(context.menu.width - half, cx));
        cy = Math.max(half + 20, Math.min(context.menu.height - half, cy));

        String seconds = String.format(Locale.ROOT, "%.1f", Math.max(0L, duration - elapsed) / 1000F);
        String label = L10n.lang("bbs.ui.deliver.cancel_hold").format(seconds).get();
        int width = context.batcher.getFont().getWidth(label);
        int x = Math.max(6, Math.min(context.menu.width - width - 6, cx - width / 2));

        context.batcher.box(cx - half, cy - half, cx + half, cy + half, Colors.A50 | Colors.NEGATIVE);
        context.batcher.box(cx - fill, cy - fill, cx + fill, cy + fill, Colors.A100 | Colors.NEGATIVE);
        context.batcher.textCard(label, x, cy - half - 14, Colors.WHITE, Colors.A75);

        if (progress >= 1F)
        {
            this.hold = HOLD_NONE;

            if (this.onAbort != null)
            {
                context.render.postRunnable(this.onAbort);
            }
        }
    }
}
