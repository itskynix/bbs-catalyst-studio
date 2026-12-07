package mchorse.bbs_mod.ui.model_editor.studio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.model.config.ModelConfig;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Mixamo-style interactive Auto-Rigger overlay allowing joint marker placement
 * (Chin, Wrists, Elbows, Knees, Groin), symmetry toggle, Skeleton LOD selection,
 * animated geometry scan & proportion analysis, and diagnostic feedback.
 */
public class UIMixamoAutoRigOverlay extends UIOverlayPanel
{
    private static final int FOOTER_H = 34;
    private static final long SCAN_DURATION_NANOS = 2_400_000_000L;

    private static final int COLOR_CHIN = 0xFF00E5FF;
    private static final int COLOR_WRISTS = 0xFF8BC34A;
    private static final int COLOR_ELBOWS = 0xFFFFEB3B;
    private static final int COLOR_KNEES = 0xFFFF9800;
    private static final int COLOR_GROIN = 0xFFE91E63;

    private final Model model;
    private final ModelConfig config;
    private final Consumer<AutoRigHelper.AnalysisResult> onSuccess;
    private final AutoRigHelper.MixamoMarkers markers;
    private final List<ModelCube> cubes;

    private final UIToggle symmetryToggle;
    private final UICirculate lodButton;
    private final UIButton cancelBtn;
    private final UIButton backBtn;
    private final UIButton nextBtn;

    private AutoRigHelper.SkeletonLOD lod = AutoRigHelper.SkeletonLOD.STANDARD;
    private Phase phase = Phase.PLACE_MARKERS;
    private MarkerType dragging;
    private MarkerType hovered;

    private long scanStartNanos;
    private AutoRigHelper.AnalysisResult pendingResult;

    /* Viewport projection bounds computed each frame */
    private int vpX;
    private int vpY;
    private int vpW;
    private int vpH;
    private float viewCenterX;
    private float viewMinY;
    private float viewScale = 1F;

    private enum Phase
    {
        PLACE_MARKERS,
        ANALYZING,
        FAILED
    }

    private enum MarkerType
    {
        CHIN(COLOR_CHIN),
        WRIST_L(COLOR_WRISTS),
        WRIST_R(COLOR_WRISTS),
        ELBOW_L(COLOR_ELBOWS),
        ELBOW_R(COLOR_ELBOWS),
        KNEE_L(COLOR_KNEES),
        KNEE_R(COLOR_KNEES),
        GROIN(COLOR_GROIN);

        public final int color;

        MarkerType(int color)
        {
            this.color = color;
        }
    }

    public UIMixamoAutoRigOverlay(Model model, ModelConfig config, Consumer<AutoRigHelper.AnalysisResult> onSuccess)
    {
        super(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_TITLE);

        this.model = model;
        this.config = config;
        this.onSuccess = onSuccess;
        this.cubes = new ArrayList<>(AutoRigHelper.collectAllCubes(model));
        this.markers = AutoRigHelper.computeDefaultMarkers(model);

        this.content.relative(this).xy(0, TITLE_HEIGHT).w(1F).h(1F, -TITLE_HEIGHT);
        this.icons.setVisible(false);

        this.cancelBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_CANCEL, (b) -> this.close());
        this.cancelBtn.relative(this.content).x(12).y(1F, -27).w(86).h(20);

        this.backBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_BACK, (b) -> this.returnToMarkers());
        this.backBtn.relative(this.content).x(12).y(1F, -27).w(86).h(20);
        this.backBtn.setVisible(false);

        this.symmetryToggle = new UIToggle(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SYMMETRY, (b) -> {});
        this.symmetryToggle.setValue(true);
        this.symmetryToggle.relative(this.content).x(0.32F).y(1F, -25).w(124).h(18);

        this.lodButton = new UICirculate((b) -> this.lod = AutoRigHelper.SkeletonLOD.values()[b.getValue()]);

        for (AutoRigHelper.SkeletonLOD option : AutoRigHelper.SkeletonLOD.values())
        {
            this.lodButton.addLabel(option.label);
        }

        this.lodButton.setValue(this.lod.ordinal());
        this.lodButton.relative(this.content).x(0.32F, 134).y(1F, -27).w(170).h(20);

        this.nextBtn = new UIButton(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_NEXT, (b) -> this.startAnalysis());
        this.nextBtn.primary();
        this.nextBtn.relative(this.content).x(1F, -102).y(1F, -27).w(90).h(20);

        this.content.add(this.cancelBtn, this.backBtn, this.symmetryToggle, this.lodButton, this.nextBtn);
    }

    private void startAnalysis()
    {
        this.phase = Phase.ANALYZING;
        this.dragging = null;
        this.hovered = null;
        this.scanStartNanos = System.nanoTime();
        this.pendingResult = AutoRigHelper.analyzeMarkers(this.model, this.markers);

        this.syncButtons();
    }

    private void returnToMarkers()
    {
        this.phase = Phase.PLACE_MARKERS;
        this.pendingResult = null;
        this.syncButtons();
    }

    private void syncButtons()
    {
        boolean placing = this.phase == Phase.PLACE_MARKERS;
        boolean failed = this.phase == Phase.FAILED;

        this.cancelBtn.setVisible(placing || failed);
        this.backBtn.setVisible(failed);
        this.symmetryToggle.setVisible(placing);
        this.lodButton.setVisible(placing);
        this.nextBtn.setVisible(placing);

        if (failed)
        {
            this.cancelBtn.relative(this.content).x(1F, -102).y(1F, -27).w(86).h(20);
        }
        else
        {
            this.cancelBtn.relative(this.content).x(12).y(1F, -27).w(86).h(20);
        }

        this.content.resize();
    }

    private void computeProjection(int x, int y, int w, int h)
    {
        this.vpX = x;
        this.vpY = y;
        this.vpW = w;
        this.vpH = h;

        float minX = -10F;
        float maxX = 10F;
        float minY = 0F;
        float maxY = 34F;

        for (ModelCube c : this.cubes)
        {
            minX = Math.min(minX, Math.min(c.origin.x, c.origin.x + c.size.x));
            maxX = Math.max(maxX, Math.max(c.origin.x, c.origin.x + c.size.x));
            minY = Math.min(minY, Math.min(c.origin.y, c.origin.y + c.size.y));
            maxY = Math.max(maxY, Math.max(c.origin.y, c.origin.y + c.size.y));
        }

        minX = Math.min(minX, Math.min(this.markers.wristRX, this.markers.wristLX) - 2F);
        maxX = Math.max(maxX, Math.max(this.markers.wristRX, this.markers.wristLX) + 2F);
        minY = Math.min(minY, this.markers.minY);
        maxY = Math.max(maxY, this.markers.chinY + 8F);

        float spanX = Math.max(12F, maxX - minX);
        float spanY = Math.max(16F, maxY - minY);
        float scaleX = (w - 90F) / spanX;
        float scaleY = (h - 44F) / spanY;

        this.viewScale = Math.max(2F, Math.min(scaleX, scaleY));
        this.viewCenterX = (minX + maxX) * 0.5F;
        this.viewMinY = minY;
    }

    private float toScreenX(float modelX)
    {
        return this.vpX + this.vpW * 0.5F + (modelX - this.viewCenterX) * this.viewScale;
    }

    private float toScreenY(float modelY)
    {
        return this.vpY + this.vpH - 22F - (modelY - this.viewMinY) * this.viewScale;
    }

    private float toModelX(int screenX)
    {
        return this.viewCenterX + (screenX - (this.vpX + this.vpW * 0.5F)) / this.viewScale;
    }

    private float toModelY(int screenY)
    {
        return this.viewMinY + ((this.vpY + this.vpH - 22F) - screenY) / this.viewScale;
    }

    private float getMarkerX(MarkerType type)
    {
        return switch (type)
        {
            case CHIN -> this.markers.chinX;
            case WRIST_L -> this.markers.wristLX;
            case WRIST_R -> this.markers.wristRX;
            case ELBOW_L -> this.markers.elbowLX;
            case ELBOW_R -> this.markers.elbowRX;
            case KNEE_L -> this.markers.kneeLX;
            case KNEE_R -> this.markers.kneeRX;
            case GROIN -> this.markers.groinX;
        };
    }

    private float getMarkerY(MarkerType type)
    {
        return switch (type)
        {
            case CHIN -> this.markers.chinY;
            case WRIST_L -> this.markers.wristLY;
            case WRIST_R -> this.markers.wristRY;
            case ELBOW_L -> this.markers.elbowLY;
            case ELBOW_R -> this.markers.elbowRY;
            case KNEE_L -> this.markers.kneeLY;
            case KNEE_R -> this.markers.kneeRY;
            case GROIN -> this.markers.groinY;
        };
    }

    private void setMarkerPosition(MarkerType type, float mx, float my)
    {
        boolean symmetry = this.symmetryToggle.getValue();

        switch (type)
        {
            case CHIN ->
            {
                this.markers.chinX = symmetry ? 0F : mx;
                this.markers.chinY = my;
            }
            case GROIN ->
            {
                this.markers.groinX = symmetry ? 0F : mx;
                this.markers.groinY = my;
            }
            case WRIST_L ->
            {
                this.markers.wristLX = symmetry ? Math.max(1F, mx) : mx;
                this.markers.wristLY = my;

                if (symmetry)
                {
                    this.markers.wristRX = -this.markers.wristLX;
                    this.markers.wristRY = my;
                }
            }
            case WRIST_R ->
            {
                this.markers.wristRX = symmetry ? Math.min(-1F, mx) : mx;
                this.markers.wristRY = my;

                if (symmetry)
                {
                    this.markers.wristLX = -this.markers.wristRX;
                    this.markers.wristLY = my;
                }
            }
            case ELBOW_L ->
            {
                this.markers.elbowLX = symmetry ? Math.max(1F, mx) : mx;
                this.markers.elbowLY = my;

                if (symmetry)
                {
                    this.markers.elbowRX = -this.markers.elbowLX;
                    this.markers.elbowRY = my;
                }
            }
            case ELBOW_R ->
            {
                this.markers.elbowRX = symmetry ? Math.min(-1F, mx) : mx;
                this.markers.elbowRY = my;

                if (symmetry)
                {
                    this.markers.elbowLX = -this.markers.elbowRX;
                    this.markers.elbowLY = my;
                }
            }
            case KNEE_L ->
            {
                this.markers.kneeLX = symmetry ? Math.max(0.5F, mx) : mx;
                this.markers.kneeLY = my;

                if (symmetry)
                {
                    this.markers.kneeRX = -this.markers.kneeLX;
                    this.markers.kneeRY = my;
                }
            }
            case KNEE_R ->
            {
                this.markers.kneeRX = symmetry ? Math.min(-0.5F, mx) : mx;
                this.markers.kneeRY = my;

                if (symmetry)
                {
                    this.markers.kneeLX = -this.markers.kneeRX;
                    this.markers.kneeLY = my;
                }
            }
        }
    }

    private MarkerType pickMarker(int mouseX, int mouseY)
    {
        MarkerType best = null;
        double bestDist = 14D;

        for (MarkerType type : MarkerType.values())
        {
            float sx = this.toScreenX(this.getMarkerX(type));
            float sy = this.toScreenY(this.getMarkerY(type));
            double d = Math.hypot(mouseX - sx, mouseY - sy);

            if (d < bestDist)
            {
                bestDist = d;
                best = type;
            }
        }

        return best;
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (super.subMouseClicked(context))
        {
            return true;
        }

        if (this.phase == Phase.PLACE_MARKERS && context.mouseButton == 0)
        {
            MarkerType hit = this.pickMarker(context.mouseX, context.mouseY);

            if (hit != null)
            {
                this.dragging = hit;

                return true;
            }
        }

        return false;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (this.dragging != null)
        {
            this.dragging = null;

            return true;
        }

        return super.subMouseReleased(context);
    }

    @Override
    protected void renderBackground(UIContext context)
    {
        int x1 = this.area.x;
        int y1 = this.area.y;
        int x2 = this.area.ex();
        int y2 = this.area.ey();

        context.batcher.box(x1, y1, x2, y2, BBSSettings.deepSurface());
        context.batcher.box(x1, y1, x2, y1 + TITLE_HEIGHT, BBSSettings.chromeSurface());
        context.batcher.outline(x1, y1, x2, y2, Colors.setA(Colors.WHITE, 0.16F));
    }

    @Override
    public void render(UIContext context)
    {
        int cx = this.content.area.x;
        int cy = this.content.area.y;
        int cw = this.content.area.w;
        int ch = this.content.area.h - FOOTER_H;
        int fy = this.content.area.ey() - FOOTER_H;

        this.renderBackground(context);

        if (this.phase == Phase.PLACE_MARKERS)
        {
            this.renderPlacePhase(context, cx, cy, cw, ch);
        }
        else if (this.phase == Phase.ANALYZING)
        {
            this.renderAnalyzePhase(context, cx, cy, cw, ch);
        }
        else
        {
            this.renderFailedPhase(context, cx, cy, cw, ch);
        }

        /* Footer bar behind footer widgets */
        context.batcher.box(cx, fy, cx + cw, fy + FOOTER_H, BBSSettings.chromeSurface());
        context.batcher.box(cx, fy, cx + cw, fy + 1, Colors.setA(Colors.WHITE, 0.1F));

        this.renderSuperContent(context);
        this.renderChrome(context);
    }

    private void renderSuperContent(UIContext context)
    {
        for (UIElement child : this.getChildren(UIElement.class))
        {
            if (child.isVisible())
            {
                child.render(context);
            }
        }
    }

    private void renderPlacePhase(UIContext context, int cx, int cy, int cw, int ch)
    {
        int leftW = Math.round(cw * 0.62F);
        int rightX = cx + leftW;
        int rightW = cw - leftW;

        /* Left interactive model & marker canvas */
        context.batcher.box(cx, cy, rightX, cy + ch, 0xFF565B63);
        context.batcher.box(rightX, cy, rightX + 1, cy + ch, Colors.setA(Colors.WHITE, 0.14F));

        this.computeProjection(cx, cy, leftW, ch);

        if (this.dragging != null)
        {
            this.setMarkerPosition(this.dragging, this.toModelX(context.mouseX), this.toModelY(context.mouseY));
        }

        this.hovered = this.dragging != null ? this.dragging : this.pickMarker(context.mouseX, context.mouseY);

        /* Symmetry centerline */
        if (this.symmetryToggle.getValue())
        {
            float centerScreenX = this.toScreenX(0F);

            context.batcher.box(centerScreenX - 0.5F, cy + 12, centerScreenX + 0.5F, cy + ch - 12, Colors.setA(Colors.WHITE, 0.72F));
        }

        this.renderProjectedModel(context.batcher, false, 0F);

        /* Left color legend labels */
        String[] labels = {
            UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_CHIN.get(),
            UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_WRISTS.get(),
            UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_ELBOWS.get(),
            UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_KNEES.get(),
            UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_GROIN.get()
        };
        int[] legendColors = {COLOR_CHIN, COLOR_WRISTS, COLOR_ELBOWS, COLOR_KNEES, COLOR_GROIN};

        for (int i = 0; i < labels.length; i++)
        {
            int ly = cy + ch / 2 - 58 + i * 26;

            context.batcher.box(cx + 12, ly + 1, cx + 18, ly + 7, legendColors[i]);
            context.batcher.textShadow(labels[i], cx + 24, ly, Colors.WHITE);
        }

        /* Draggable circular marker rings */
        for (MarkerType type : MarkerType.values())
        {
            float sx = this.toScreenX(this.getMarkerX(type));
            float sy = this.toScreenY(this.getMarkerY(type));
            boolean lit = type == this.hovered || type == this.dragging;
            float radius = lit ? 11.5F : 9.5F;

            drawRing(context.batcher, sx, sy, radius, lit ? 2.5F : 2F, type.color);
            context.batcher.box(sx - 1.5F, sy - 1.5F, sx + 1.5F, sy + 1.5F, Colors.WHITE);
        }

        /* Right instruction & Mixamo-style reference card */
        context.batcher.box(rightX + 1, cy, cx + cw, cy + ch, BBSSettings.chromeSurface());

        int pad = 16;
        int rx = rightX + pad;
        int rw = rightW - pad * 2;
        int ry = cy + 14;

        context.batcher.textShadow(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_PLACE_TITLE.get(), rx, ry, Colors.WHITE);
        ry += 16;
        ry = this.drawWrappedText(context.batcher, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_PLACE_DESC.get(), rx, ry, rw, Colors.setA(Colors.WHITE, 0.72F));
        ry += 10;

        /* Stylized reference diagram box */
        int cardH = Math.min(164, Math.max(108, cy + ch - ry - 92));

        this.renderReferenceDiagram(context.batcher, rx, ry, rw, cardH, labels, legendColors);
        ry += cardH + 14;

        context.batcher.textShadow(UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_TITLE.get(), rx, ry, Colors.WHITE);
        ry += 14;
        this.drawWrappedText(context.batcher, UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_LOD_DESC.get(), rx, ry, rw, Colors.setA(Colors.WHITE, 0.68F));
    }

    private void renderReferenceDiagram(Batcher2D batcher, int x, int y, int w, int h, String[] labels, int[] colors)
    {
        batcher.box(x, y, x + w, y + h, 0xFF1B1E23);
        batcher.outline(x, y, x + w, y + h, Colors.setA(Colors.WHITE, 0.12F));

        /* Legend on left inside dark reference card */
        for (int i = 0; i < labels.length; i++)
        {
            int ly = y + 18 + i * Math.max(16, (h - 32) / 5);

            drawRing(batcher, x + w * 0.36F, ly + 4, 4.5F, 1.5F, colors[i]);
            batcher.textShadow(labels[i], x + 10, ly, Colors.setA(Colors.WHITE, 0.78F));
        }

        /* Stylized T-pose mannequin silhouette on right inside card */
        float figX = x + w * 0.70F;
        float topY = y + 16F;
        float scale = (h - 28F) / 100F;

        int skin = 0xFFD9A37C;
        int shirt = 0xFFC66B2B;
        int shorts = 0xFF7B6155;

        /* Head */
        batcher.box(figX - 6F * scale, topY, figX + 6F * scale, topY + 14F * scale, skin);
        /* Torso */
        batcher.box(figX - 9F * scale, topY + 15F * scale, figX + 9F * scale, topY + 46F * scale, shirt);
        /* Arms in T-pose */
        batcher.box(figX - 36F * scale, topY + 16F * scale, figX + 36F * scale, topY + 23F * scale, skin);
        /* Hips / Shorts */
        batcher.box(figX - 8F * scale, topY + 46F * scale, figX + 8F * scale, topY + 56F * scale, shorts);
        /* Legs */
        batcher.box(figX - 7F * scale, topY + 56F * scale, figX - 1.5F * scale, topY + 95F * scale, skin);
        batcher.box(figX + 1.5F * scale, topY + 56F * scale, figX + 7F * scale, topY + 95F * scale, skin);

        /* Reference rings matching Mixamo diagram */
        drawRing(batcher, figX, topY + 13F * scale, 5F, 1.5F, COLOR_CHIN);
        drawRing(batcher, figX - 28F * scale, topY + 19.5F * scale, 4.5F, 1.5F, COLOR_WRISTS);
        drawRing(batcher, figX + 28F * scale, topY + 19.5F * scale, 4.5F, 1.5F, COLOR_WRISTS);
        drawRing(batcher, figX - 18F * scale, topY + 19.5F * scale, 4.5F, 1.5F, COLOR_ELBOWS);
        drawRing(batcher, figX + 18F * scale, topY + 19.5F * scale, 4.5F, 1.5F, COLOR_ELBOWS);
        drawRing(batcher, figX - 4.5F * scale, topY + 72F * scale, 4.5F, 1.5F, COLOR_KNEES);
        drawRing(batcher, figX + 4.5F * scale, topY + 72F * scale, 4.5F, 1.5F, COLOR_KNEES);
        drawRing(batcher, figX, topY + 51F * scale, 5F, 1.5F, COLOR_GROIN);
    }

    private void renderAnalyzePhase(UIContext context, int cx, int cy, int cw, int ch)
    {
        long elapsed = System.nanoTime() - this.scanStartNanos;
        float progress = Math.min(1F, elapsed / (float) SCAN_DURATION_NANOS);

        context.batcher.box(cx, cy, cx + cw, cy + ch, 0xFF20252C);
        this.computeProjection(cx, cy, cw, ch - 44);
        this.renderProjectedModel(context.batcher, true, progress);

        /* Draw animated skeleton links emerging with progress */
        float chinX = this.toScreenX(this.markers.chinX);
        float chinY = this.toScreenY(this.markers.chinY);
        float groinX = this.toScreenX(this.markers.groinX);
        float groinY = this.toScreenY(this.markers.groinY);
        float shoulderY = groinY + (chinY - groinY) * 0.84F;

        int boneColor = Colors.setA(0xFF00E5FF, 0.85F);

        if (progress > 0.15F)
        {
            drawLine(context.batcher, groinX, groinY, chinX, chinY, 2F, boneColor);
            drawLine(context.batcher, this.toScreenX(this.markers.elbowRX), this.toScreenY(this.markers.elbowRY), this.toScreenX(this.markers.wristRX), this.toScreenY(this.markers.wristRY), 2F, boneColor);
            drawLine(context.batcher, this.toScreenX(this.markers.elbowLX), this.toScreenY(this.markers.elbowLY), this.toScreenX(this.markers.wristLX), this.toScreenY(this.markers.wristLY), 2F, boneColor);
            drawLine(context.batcher, groinX, shoulderY, this.toScreenX(this.markers.elbowRX), this.toScreenY(this.markers.elbowRY), 2F, boneColor);
            drawLine(context.batcher, groinX, shoulderY, this.toScreenX(this.markers.elbowLX), this.toScreenY(this.markers.elbowLY), 2F, boneColor);
        }

        if (progress > 0.35F)
        {
            drawLine(context.batcher, groinX, groinY, this.toScreenX(this.markers.kneeRX), this.toScreenY(this.markers.kneeRY), 2F, boneColor);
            drawLine(context.batcher, groinX, groinY, this.toScreenX(this.markers.kneeLX), this.toScreenY(this.markers.kneeLY), 2F, boneColor);
        }

        /* Sweeping holographic laser scan band */
        float sweepY = cy + 16 + (ch - 72) * (0.5F - 0.5F * (float) Math.cos(progress * Math.PI * 3D));

        context.batcher.box(cx + 32, sweepY - 12, cx + cw - 32, sweepY + 12, Colors.setA(0xFF00E5FF, 0.08F));
        context.batcher.box(cx + 24, sweepY - 1, cx + cw - 24, sweepY + 1, 0xFF00E5FF);

        /* Status & smooth progress bar at bottom of scan canvas */
        IKey stage = progress < 0.35F
            ? UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SCAN_GEOMETRY
            : (progress < 0.72F ? UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SCAN_PROPORTIONS : UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_SCAN_SKELETON);
        String msg = stage.get() + "  " + Math.round(progress * 100F) + "%";
        int msgW = context.batcher.getFont().getWidth(msg);

        context.batcher.textShadow(msg, cx + (cw - msgW) / 2, cy + ch - 42, Colors.WHITE);

        int barW = Math.min(360, cw - 80);
        int bx = cx + (cw - barW) / 2;
        int by = cy + ch - 24;

        context.batcher.box(bx, by, bx + barW, by + 8, Colors.setA(Colors.WHITE, 0.14F));
        context.batcher.box(bx, by, bx + Math.round(barW * progress), by + 8, 0xFF00E5FF);

        if (progress >= 1F && this.pendingResult != null)
        {
            if (this.pendingResult.success)
            {
                AutoRigHelper.applyMixamoRig(this.model, this.config, this.markers, this.lod);

                if (this.onSuccess != null)
                {
                    this.onSuccess.accept(this.pendingResult);
                }

                this.close();
            }
            else
            {
                this.phase = Phase.FAILED;
                this.syncButtons();
            }
        }
    }

    private void renderFailedPhase(UIContext context, int cx, int cy, int cw, int ch)
    {
        context.batcher.box(cx, cy, cx + cw, cy + ch, 0xFF1F2228);

        int cardW = Math.min(440, cw - 48);
        int cardH = 156;
        int x1 = cx + (cw - cardW) / 2;
        int y1 = cy + (ch - cardH) / 2;

        context.batcher.box(x1, y1, x1 + cardW, y1 + cardH, BBSSettings.chromeSurface());
        context.batcher.outline(x1, y1, x1 + cardW, y1 + cardH, Colors.setA(0xFFFF6B6B, 0.65F));

        String title = UIKeys.MODEL_EDITOR_STUDIO_MIXAMO_FAIL_TITLE.get();
        int ty = y1 + 18;

        context.batcher.textShadow(title, x1 + 18, ty, 0xFFFF7A7A);
        ty += 22;

        if (this.pendingResult != null)
        {
            ty = this.drawWrappedText(context.batcher, this.pendingResult.message.get(), x1 + 18, ty, cardW - 36, Colors.WHITE);
            ty += 12;

            if (this.pendingResult.suggestion != null)
            {
                this.drawWrappedText(context.batcher, this.pendingResult.suggestion.get(), x1 + 18, ty, cardW - 36, Colors.setA(Colors.WHITE, 0.72F));
            }
        }
    }

    private void renderProjectedModel(Batcher2D batcher, boolean hologram, float pulse)
    {
        int fill = hologram ? Colors.setA(0xFF3A7B99, 0.55F + 0.15F * (float) Math.sin(pulse * 12D)) : 0xFF9399A2;
        int border = hologram ? 0xFF00E5FF : Colors.setA(Colors.WHITE, 0.45F);

        for (ModelCube cube : this.cubes)
        {
            float minX = Math.min(cube.origin.x, cube.origin.x + cube.size.x);
            float maxX = Math.max(cube.origin.x, cube.origin.x + cube.size.x);
            float minY = Math.min(cube.origin.y, cube.origin.y + cube.size.y);
            float maxY = Math.max(cube.origin.y, cube.origin.y + cube.size.y);

            float sx1 = this.toScreenX(minX);
            float sx2 = this.toScreenX(maxX);
            float sy1 = this.toScreenY(maxY);
            float sy2 = this.toScreenY(minY);

            batcher.box(sx1, sy1, sx2, sy2, fill);
            batcher.outline(sx1, sy1, sx2, sy2, border);
        }
    }

    private int drawWrappedText(Batcher2D batcher, String text, int x, int y, int maxWidth, int color)
    {
        String[] words = text.split("\\s+");
        StringBuilder line = new StringBuilder();
        int curY = y;

        for (String word : words)
        {
            String candidate = line.isEmpty() ? word : line + " " + word;

            if (batcher.getFont().getWidth(candidate) > maxWidth && !line.isEmpty())
            {
                batcher.textShadow(line.toString(), x, curY, color);
                curY += 12;
                line.setLength(0);
                line.append(word);
            }
            else
            {
                line.setLength(0);
                line.append(candidate);
            }
        }

        if (!line.isEmpty())
        {
            batcher.textShadow(line.toString(), x, curY, color);
            curY += 12;
        }

        return curY;
    }

    private static void drawRing(Batcher2D batcher, float cx, float cy, float radius, float thickness, int color)
    {
        int segments = 24;
        float half = thickness * 0.5F;

        for (int i = 0; i < segments; i++)
        {
            double a = (Math.PI * 2D * i) / segments;
            float px = cx + (float) Math.cos(a) * radius;
            float py = cy + (float) Math.sin(a) * radius;

            batcher.box(px - half, py - half, px + half, py + half, color);
        }
    }

    private static void drawLine(Batcher2D batcher, float x1, float y1, float x2, float y2, float thickness, int color)
    {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(x2 - x1, y2 - y1) / 2D));
        float half = thickness * 0.5F;

        for (int i = 0; i <= steps; i++)
        {
            float t = i / (float) steps;
            float px = x1 + (x2 - x1) * t;
            float py = y1 + (y2 - y1) * t;

            batcher.box(px - half, py - half, px + half, py + half, color);
        }
    }
}
