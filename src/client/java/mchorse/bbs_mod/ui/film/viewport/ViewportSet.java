package mchorse.bbs_mod.ui.film.viewport;

import com.mojang.blaze3d.platform.GlStateManager;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.controller.RunnerCameraController;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.UIFilmPreview;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.context.DisabledContextAction;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.gl.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.List;

public final class ViewportSet
{
    public static final int MAX = 4;

    private static final ViewportPane[] PANES = {new ViewportPane(0), new ViewportPane(1), new ViewportPane(2), new ViewportPane(3)};

    private static final ViewportPane RECORD = new ViewportPane(-1);

    private static final long DOUBLE_CLICK_MS = 350L;

    private static ViewportLayout layout = ViewportLayout.SINGLE;
    private static int focused;
    private static int maximized = -1;
    private static boolean initialized;

    private static int frame;
    private static int turn;
    private static ViewportPane slice;
    private static boolean sliceFocused;
    private static boolean sliceAuxiliary;
    private static int savedPov;
    private static boolean savedEnabled;
    private static mchorse.bbs_mod.ui.utils.camera.OrbitViewportController.OrbitState savedOrbit;
    private static ViewportPane lastSlice;

    private static final Camera focusedCamera = new Camera();

    private static int top;

    private static ViewportPane clickedTitle;
    private static long clickedAt;

    private ViewportSet()
    {}

    public static ViewportLayout getLayout()
    {
        return layout;
    }

    public static ViewportPane getFocused()
    {
        return PANES[focused];
    }

    public static Camera getFocusedCamera()
    {
        return focusedCamera;
    }

    private static boolean recording()
    {
        return BBSModClient.getVideoRecorder().isRecording();
    }

    public static boolean isMulti()
    {
        return layout != ViewportLayout.SINGLE && maximized < 0 && !recording();
    }

    public static boolean showHeaders()
    {
        return layout != ViewportLayout.SINGLE && !recording();
    }

    private static int visibleCount()
    {
        return maximized >= 0 ? 1 : layout.count;
    }

    private static ViewportPane visible(int k)
    {
        return maximized >= 0 ? PANES[maximized] : PANES[k];
    }

    public static Area focusedRect(Area fallback)
    {
        Area rect = PANES[focused].rect;

        return isMulti() && rect.w > 0 && rect.h > 0 ? rect : fallback;
    }

    public static boolean tracksFocusedView()
    {
        return slice == null || sliceFocused;
    }

    public static boolean skipPostEffects()
    {
        return slice != null && sliceAuxiliary;
    }

    public static void reset()
    {
        slice = null;
        lastSlice = null;
        layout = ViewportLayout.SINGLE;
        focused = 0;
        maximized = -1;
        initialized = false;

        for (ViewportPane pane : PANES)
        {
            pane.release();
        }
    }

    public static void setLayout(ViewportLayout next, UIFilmPreview preview)
    {
        if (next == layout)
        {
            return;
        }

        UIFilmController controller = preview.getFilmPanel().getController();

        if (layout == ViewportLayout.SINGLE)
        {
            ViewportPane first = PANES[0];

            first.pov = controller.getPovMode();
            first.clip = null;
            first.orbit = controller.orbit.captureState();
            preview.exportView(first);

            if (!initialized)
            {
                int[] povs = {0, first.pov == UIFilmController.CAMERA_MODE_CAMERA ? UIFilmController.CAMERA_MODE_ORBIT : UIFilmController.CAMERA_MODE_CAMERA, UIFilmController.CAMERA_MODE_ORBIT, UIFilmController.CAMERA_MODE_FIRST_PERSON};

                for (int i = 1; i < MAX; i++)
                {
                    PANES[i].pov = povs[i];
                    PANES[i].orbit = first.orbit.copy();
                }

                initialized = true;
            }

            focused = 0;
        }

        layout = next;
        maximized = -1;

        if (next == ViewportLayout.SINGLE)
        {
            focused = 0;

            for (ViewportPane pane : PANES)
            {
                pane.release();
            }
        }
        else if (focused >= next.count)
        {
            focus(0, preview);
        }
    }

    public static void focus(int index, UIFilmPreview preview)
    {
        if (index == focused || index < 0 || index >= MAX)
        {
            return;
        }

        UIFilmPanel panel = preview.getFilmPanel();
        UIFilmController controller = panel.getController();
        ViewportPane old = PANES[focused];
        ViewportPane next = PANES[index];

        old.pov = controller.getPovMode();
        old.orbit = controller.orbit.captureState();

        if (old.pov != UIFilmController.CAMERA_MODE_CAMERA)
        {
            old.clip = null;
        }

        preview.exportView(old);

        focused = index;

        boolean enabled = controller.orbit.enabled;

        controller.applyTransientPov(next.pov);
        controller.orbit.enabled = panel.isFlying() ? enabled : controller.orbit.enabled;
        controller.orbit.restoreState(next.orbit);
        preview.importView(next);
    }

    public static void toggleMaximize(ViewportPane pane, UIFilmPreview preview)
    {
        if (maximized == pane.index)
        {
            maximized = -1;

            return;
        }

        focus(pane.index, preview);
        maximized = pane.index;
    }

    public static void select(ViewportPane pane, ViewportCameraSource source, CameraClip clip, UIFilmPreview preview)
    {
        pane.pov = source.pov;
        pane.clip = source == ViewportCameraSource.SPECIFIC_CLIP ? clip : null;

        if (pane.index == focused)
        {
            preview.getFilmPanel().getController().setPov(source.pov);
        }
    }

    public static void place(Area bounds)
    {
        top = bounds.y;

        if (layout == ViewportLayout.SINGLE)
        {
            return;
        }

        if (maximized >= 0)
        {
            PANES[maximized].rect.copy(bounds);

            return;
        }

        Area[] rects = new Area[MAX];

        for (int i = 0; i < MAX; i++)
        {
            rects[i] = PANES[i].rect;
        }

        layout.place(bounds, rects);
    }

    public static ViewportPane paneAt(int x, int y)
    {
        for (int i = 0; i < visibleCount(); i++)
        {
            ViewportPane pane = visible(i);

            if (pane.rect.isInside(x, y))
            {
                return pane;
            }
        }

        return null;
    }

    public static ViewportPane visiblePane(int k)
    {
        return visible(k);
    }

    public static int getVisibleCount()
    {
        return layout == ViewportLayout.SINGLE ? 1 : visibleCount();
    }

    private static int povOf(ViewportPane pane, UIFilmPreview preview)
    {
        return pane.index == focused ? preview.getFilmPanel().getController().getPovMode() : pane.pov;
    }

    private static ViewportCameraSource sourceOf(ViewportPane pane, UIFilmPreview preview)
    {
        return ViewportCameraSource.of(povOf(pane, preview), pane.clip != null);
    }

    private static String baseName(UIFilmPanel panel, CameraClip clip)
    {
        String title = clip.title.get();

        if (!title.isEmpty())
        {
            return title;
        }

        return UIKeys.C_CLIP.get(panel.cameraEditor.clips.getFactory().getType(clip)).get();
    }

    public static String clipName(UIFilmPanel panel, List<CameraClip> clips, CameraClip clip)
    {
        String name = baseName(panel, clip);
        int same = 0;

        for (CameraClip other : clips)
        {
            if (baseName(panel, other).equals(name))
            {
                same += 1;
            }
        }

        if (same > 1)
        {
            name = UIKeys.FILM_VIEWPORT_SOURCE_CLIP_DETAIL.format(name, clip.layer.get() + 1, clip.tick.get()).get();
        }

        return name;
    }

    private static String titleOf(ViewportPane pane, UIFilmPreview preview)
    {
        ViewportCameraSource source = sourceOf(pane, preview);

        if (source == ViewportCameraSource.SPECIFIC_CLIP && pane.clip != null)
        {
            UIFilmPanel panel = preview.getFilmPanel();

            return clipName(panel, cameraClips(panel), pane.clip);
        }

        return source.label.get();
    }

    private static boolean taken(ViewportPane self, ViewportCameraSource kind, CameraClip clip, UIFilmPreview preview)
    {
        if (kind == ViewportCameraSource.FREE_ORBIT)
        {
            return false;
        }

        for (int i = 0; i < visibleCount(); i++)
        {
            ViewportPane other = visible(i);

            if (other == self)
            {
                continue;
            }

            ViewportCameraSource has = sourceOf(other, preview);

            if (has == kind && (kind != ViewportCameraSource.SPECIFIC_CLIP || other.clip == clip))
            {
                return true;
            }
        }

        return false;
    }

    private static void demote(ViewportPane pane, UIFilmPreview preview)
    {
        pane.pov = UIFilmController.CAMERA_MODE_ORBIT;
        pane.clip = null;

        if (pane.index == focused)
        {
            preview.getFilmPanel().getController().setPov(UIFilmController.CAMERA_MODE_ORBIT);
        }
    }

    private static void validate(UIFilmPreview preview)
    {
        List<CameraClip> clips = cameraClips(preview.getFilmPanel());
        List<Object> claimed = new java.util.ArrayList<>();
        int n = visibleCount();

        for (int step = 0; step < n; step++)
        {
            ViewportPane pane = null;

            if (step == 0)
            {
                for (int i = 0; i < n; i++)
                {
                    if (visible(i).index == focused)
                    {
                        pane = visible(i);
                    }
                }

                if (pane == null)
                {
                    continue;
                }
            }
            else
            {
                int seen = 0;

                for (int i = 0; i < n; i++)
                {
                    if (visible(i).index != focused && ++seen == step)
                    {
                        pane = visible(i);
                    }
                }

                if (pane == null)
                {
                    continue;
                }
            }

            if (pane.clip != null)
            {
                boolean exists = false;

                for (CameraClip clip : clips)
                {
                    exists |= clip == pane.clip;
                }

                if (!exists)
                {
                    demote(pane, preview);
                }
            }

            ViewportCameraSource source = sourceOf(pane, preview);

            if (source == ViewportCameraSource.FREE_ORBIT)
            {
                continue;
            }

            Object key = source == ViewportCameraSource.SPECIFIC_CLIP ? pane.clip : source;
            boolean clash = false;

            for (Object other : claimed)
            {
                clash |= other == key;
            }

            if (clash)
            {
                demote(pane, preview);
            }
            else
            {
                claimed.add(key);
            }
        }
    }

    public static void layoutHeaders(UIContext context, UIFilmPreview preview, Area toolbar)
    {
        validate(preview);

        int h = 14;
        int offset = 0;

        for (int i = 0; i < visibleCount(); i++)
        {
            ViewportPane pane = visible(i);
            String label = titleOf(pane, preview);
            int w = Math.min(context.batcher.getFont().getWidth(label) + 10, Math.max(0, pane.rect.w - 26));

            pane.title.set(pane.rect.x + 4, pane.rect.y + 4, w, h);

            if (pane.rect.y <= top + 1 && pane.title.x < toolbar.ex() + 4 && pane.title.x + w + 14 > toolbar.x - 4)
            {
                offset = Math.max(offset, toolbar.ey() + 4 - (pane.rect.y + 4));
            }
        }

        for (int i = 0; i < visibleCount(); i++)
        {
            ViewportPane pane = visible(i);

            if (pane.rect.y <= top + 1)
            {
                pane.title.y += offset;
            }

            pane.chevron.set(pane.title.ex(), pane.title.y, 14, h);
        }
    }

    public static void renderHeader(UIContext context, ViewportPane pane, UIFilmPreview preview)
    {
        boolean live = pane.index == focused;
        Area rect = pane.rect;
        String label = titleOf(pane, preview);
        int h = pane.title.h;

        context.batcher.box(pane.title.x, pane.title.y, pane.chevron.ex(), pane.chevron.ey(), Colors.A75 | 0x0B0F19);

        int color = live ? Colors.WHITE : 0xFFB8BCC6;

        context.batcher.text(context.batcher.getFont().limitToWidth(label, Math.max(0, pane.title.w - 8)), pane.title.x + 5, pane.title.y + (h - context.batcher.getFont().getHeight()) / 2, color);
        context.batcher.icon(Icons.ARROW_DOWN, color, pane.chevron.mx() - 8, pane.chevron.my() - 8);

        if (pane.chevron.isInside(context))
        {
            context.batcher.box(pane.chevron.x, pane.chevron.y, pane.chevron.ex(), pane.chevron.ey(), Colors.A12);
        }

        if (live && layout != ViewportLayout.SINGLE)
        {
            int accent = BBSSettings.primaryColor(Colors.A100);

            context.batcher.outline(rect.x, rect.y, rect.ex(), rect.ey(), accent);
            context.batcher.outline(rect.x + 1, rect.y + 1, rect.ex() - 1, rect.ey() - 1, Colors.setA(accent, 0.5F));
        }
    }

    public static boolean click(UIContext context, UIFilmPreview preview)
    {
        if (!showHeaders() || context.mouseButton > 1)
        {
            return false;
        }

        ViewportPane pane = paneAt(context.mouseX, context.mouseY);

        if (pane == null)
        {
            return false;
        }

        if (context.mouseButton == 0 && pane.chevron.isInside(context))
        {
            focus(pane.index, preview);
            openMenu(context, pane, preview);

            return true;
        }

        if (context.mouseButton == 0 && pane.title.isInside(context))
        {
            long now = System.currentTimeMillis();

            if (clickedTitle == pane && now - clickedAt <= DOUBLE_CLICK_MS)
            {
                clickedTitle = null;
                toggleMaximize(pane, preview);
            }
            else
            {
                clickedTitle = pane;
                clickedAt = now;
                focus(pane.index, preview);
            }

            return true;
        }

        if (pane.index != focused)
        {
            focus(pane.index, preview);

            return true;
        }

        return false;
    }

    public static void focusUnder(UIContext context, UIFilmPreview preview)
    {
        if (!isMulti())
        {
            return;
        }

        ViewportPane pane = paneAt(context.mouseX, context.mouseY);

        if (pane != null && pane.index != focused)
        {
            focus(pane.index, preview);
        }
    }

    private static List<CameraClip> cameraClips(UIFilmPanel panel)
    {
        List<CameraClip> list = new java.util.ArrayList<>();

        if (panel.getData() != null && panel.getData().camera != null)
        {
            for (Clip clip : panel.getData().camera.get())
            {
                if (clip instanceof CameraClip camera)
                {
                    list.add(camera);
                }
            }
        }

        return list;
    }

    private static void openMenu(UIContext context, ViewportPane pane, UIFilmPreview preview)
    {
        ViewportCameraSource current = sourceOf(pane, preview);
        UIFilmPanel panel = preview.getFilmPanel();
        List<CameraClip> clips = cameraClips(panel);

        context.replaceContextMenu((menu) ->
        {
            for (ViewportCameraSource kind : new ViewportCameraSource[] {ViewportCameraSource.RENDER_CAMERA, ViewportCameraSource.FREE_ORBIT, ViewportCameraSource.ACTOR_POV})
            {
                if (taken(pane, kind, null, preview))
                {
                    menu.action(new DisabledContextAction(kind.icon, kind.label));
                }
                else
                {
                    menu.action(kind.icon, kind.label, current == kind, () -> select(pane, kind, null, preview));
                }
            }

            for (int i = 0; i < clips.size() && i < 24; i++)
            {
                CameraClip clip = clips.get(i);
                IKey label = IKey.constant(clipName(panel, clips, clip));

                if (taken(pane, ViewportCameraSource.SPECIFIC_CLIP, clip, preview))
                {
                    menu.action(new DisabledContextAction(ViewportCameraSource.SPECIFIC_CLIP.icon, label));
                }
                else
                {
                    menu.action(ViewportCameraSource.SPECIFIC_CLIP.icon, label, current == ViewportCameraSource.SPECIFIC_CLIP && pane.clip == clip, () -> select(pane, ViewportCameraSource.SPECIFIC_CLIP, clip, preview));
                }
            }
        });
    }

    public static void openLayoutMenu(UIContext context, UIFilmPreview preview)
    {
        context.replaceContextMenu((menu) ->
        {
            for (ViewportLayout option : ViewportLayout.values())
            {
                menu.action(layoutIcon(option), option.label, layout == option, () -> setLayout(option, preview));
            }
        });
    }

    private static Icon layoutIcon(ViewportLayout option)
    {
        return switch (option)
        {
            case SINGLE -> Icons.VIEWPORT_1X;
            case SPLIT_VERTICAL, SPLIT_HORIZONTAL -> Icons.VIEWPORT_2X;
            case SPLIT_THREE -> Icons.VIEWPORT_3X;
            case QUAD -> Icons.VIEWPORT_4X;
        };
    }

    private static UIFilmPanel panel()
    {
        if (UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel film && film.preview != null && film.getController() != null)
        {
            return film;
        }

        return null;
    }

    public static void worldBegin()
    {
        worldEnd();

        if (layout == ViewportLayout.SINGLE)
        {
            return;
        }

        UIFilmPanel panel = panel();

        if (panel == null || panel.getData() == null)
        {
            return;
        }

        UIFilmController controller = panel.getController();
        boolean multi = visibleCount() > 1 && !panel.isFlying();
        ViewportPane target;

        if (recording())
        {
            target = RECORD;
        }
        else if (!multi)
        {
            target = PANES[focused];
        }
        else
        {
            target = schedule();
        }

        slice = target;
        sliceFocused = target == PANES[focused];
        savedPov = controller.getPovMode();
        savedEnabled = controller.orbit.enabled;
        savedOrbit = null;

        int pov;
        CameraClip clip;

        if (target == RECORD)
        {
            controller.applyTransientPov(UIFilmController.CAMERA_MODE_CAMERA);

            pov = UIFilmController.CAMERA_MODE_CAMERA;
            clip = null;
            sliceAuxiliary = false;
        }
        else if (sliceFocused)
        {
            pov = savedPov;
            clip = target.clip;
            sliceAuxiliary = multi && (pov != UIFilmController.CAMERA_MODE_CAMERA || clip != null);
        }
        else
        {
            savedOrbit = controller.orbit.captureState();

            controller.orbit.restoreState(target.orbit);
            controller.applyTransientPov(target.pov);

            pov = target.pov;
            clip = target.clip;
            sliceAuxiliary = pov != UIFilmController.CAMERA_MODE_CAMERA || clip != null;
        }

        RunnerCameraController runner = panel.getRunner();

        runner.ticksOverride = pov == UIFilmController.CAMERA_MODE_CAMERA && clip != null ? clipTick(panel, clip) : -1;
    }

    private static ViewportPane schedule()
    {
        int n = visibleCount();
        int f = frame++;

        if (f % 3 != 2 || n < 2)
        {
            return PANES[focused];
        }

        int others = n - 1;

        turn = (turn + 1) % others;

        int seen = 0;

        for (int i = 0; i < n; i++)
        {
            ViewportPane pane = visible(i);

            if (pane.index == focused)
            {
                continue;
            }

            if (seen++ == turn)
            {
                return pane;
            }
        }

        return PANES[focused];
    }

    private static int clipTick(UIFilmPanel panel, CameraClip clip)
    {
        int start = clip.tick.get();
        int end = start + Math.max(1, clip.duration.get()) - 1;

        return Math.max(start, Math.min(end, panel.getCursor()));
    }

    public static void worldEnd()
    {
        if (slice == null)
        {
            return;
        }

        UIFilmPanel panel = panel();

        if (panel != null)
        {
            UIFilmController controller = panel.getController();

            if (savedOrbit != null)
            {
                slice.orbit = controller.orbit.captureState();

                controller.orbit.restoreState(savedOrbit);
            }

            controller.applyTransientPov(savedPov);
            controller.orbit.enabled = savedEnabled;
            panel.getRunner().ticksOverride = -1;

            if (sliceFocused && slice != RECORD)
            {
                focusedCamera.copy(panel.getWorldCamera());
            }
        }

        lastSlice = slice == RECORD ? null : slice;
        slice = null;
        sliceAuxiliary = false;
        savedOrbit = null;
    }

    public static void capture(Framebuffer source)
    {
        worldEnd();

        ViewportPane pane = lastSlice;

        lastSlice = null;

        if (pane == null || source == null || !isMulti() || source.fbo <= 0)
        {
            return;
        }

        Framebuffer target = pane.ensure(source.textureWidth, source.textureHeight);
        int previous = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        if (scissor)
        {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target.fbo);
        GL30.glBlitFramebuffer(0, 0, source.textureWidth, source.textureHeight, 0, 0, target.textureWidth, target.textureHeight, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, previous);

        if (scissor)
        {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
        }

        pane.markContent();
    }
}
