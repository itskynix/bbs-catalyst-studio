package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.vfx.data.VfxNamespace;
import mchorse.bbs_mod.particles.vfx.data.VfxParameter;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.data.VfxValue;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Supplier;

public class UIVfxValueEditor extends UIElement
{
    private final VfxValue value;
    private final Supplier<VfxSystem> systemSupplier;
    private final Runnable onChange;
    private final UIElement body;

    private UITrackpad constantTrack;
    private UITrackpad minTrack;
    private UITrackpad maxTrack;
    private UITrackpad curveScaleTrack;
    private UITrackpad paramScaleTrack;
    private UITrackpad paramOffsetTrack;

    public UIVfxValueEditor(IKey label, VfxValue value, Supplier<VfxSystem> systemSupplier, Runnable onChange)
    {
        super();

        this.value = value;
        this.systemSupplier = systemSupplier;
        this.onChange = onChange;

        this.column(4).vertical().stretch();

        UIButton modeBtn = new UIButton(IKey.constant(this.getModeLabel()), (b) ->
        {
            b.getContext().replaceContextMenu((menu) ->
            {
                for (VfxValue.Mode m : VfxValue.Mode.values())
                {
                    menu.action(Icons.NONE, IKey.constant(getModeDisplayName(m)), this.value.mode == m, () ->
                    {
                        this.value.mode = m;
                        b.label = IKey.constant(this.getModeLabel());
                        this.rebuildBody();
                        this.fireChange();
                    });
                }
            });
        });
        modeBtn.w(78);

        this.add(UI.row(4, 0, 20, UI.label(label, 20).labelAnchor(0, 0.5F), modeBtn));

        this.body = new UIElement();
        this.body.column(4).vertical().stretch();
        this.add(this.body);

        this.rebuildBody();
    }

    private String getModeLabel()
    {
        return getModeDisplayName(this.value.mode);
    }

    private static String getModeDisplayName(VfxValue.Mode mode)
    {
        return switch (mode)
        {
            case CONSTANT -> "Sabit";
            case RANGE -> "Aralık";
            case CURVE -> "Eğri";
            case PARAM -> "Param";
        };
    }

    private void fireChange()
    {
        if (this.onChange != null)
        {
            this.onChange.run();
        }
    }

    private void rebuildBody()
    {
        this.body.removeAll();

        switch (this.value.mode)
        {
            case CONSTANT ->
            {
                this.constantTrack = new UITrackpad((v) ->
                {
                    this.value.constant = v.floatValue();
                    this.fireChange();
                });
                this.constantTrack.setValue(this.value.constant);
                this.body.add(this.constantTrack);
            }
            case RANGE ->
            {
                this.minTrack = new UITrackpad((v) ->
                {
                    this.value.min = v.floatValue();
                    this.fireChange();
                });
                this.minTrack.setValue(this.value.min);

                this.maxTrack = new UITrackpad((v) ->
                {
                    this.value.max = v.floatValue();
                    this.fireChange();
                });
                this.maxTrack.setValue(this.value.max);

                this.body.add(UI.row(4, 0, 20, this.minTrack, this.maxTrack));
            }
            case CURVE ->
            {
                if (this.value.curve.isEmpty())
                {
                    this.value.curve.add(new VfxValue.CurvePoint(0F, 1F));
                    this.value.curve.add(new VfxValue.CurvePoint(1F, 0F));
                }

                UICurveCanvas canvas = new UICurveCanvas();
                canvas.h(64);
                this.body.add(canvas);

                UIButton pUp = new UIButton(IKey.constant("↗"), (b) ->
                {
                    this.applyPreset(VfxValue.presetLinearUp());
                });
                UIButton pDown = new UIButton(IKey.constant("↘"), (b) ->
                {
                    this.applyPreset(VfxValue.presetLinearDown());
                });
                UIButton pBell = new UIButton(IKey.constant("⌒"), (b) ->
                {
                    this.applyPreset(VfxValue.presetBell());
                });
                UIButton pWave = new UIButton(IKey.constant("∿"), (b) ->
                {
                    this.applyPreset(VfxValue.presetWave());
                });

                this.curveScaleTrack = new UITrackpad((v) ->
                {
                    this.value.curveScale = v.floatValue();
                    this.fireChange();
                });
                this.curveScaleTrack.setValue(this.value.curveScale);
                this.curveScaleTrack.tooltip(IKey.constant("Eğri Çarpanı"));

                this.body.add(UI.row(3, 0, 18, pUp, pDown, pBell, pWave));
                this.body.add(UI.row(4, 0, 20, UI.label(IKey.constant("Çarpan"), 20).labelAnchor(0, 0.5F), this.curveScaleTrack));
            }
            case PARAM ->
            {
                UIButton paramBtn = new UIButton(IKey.constant(this.getParamDisplayLabel()), (b) ->
                {
                    b.getContext().replaceContextMenu((menu) ->
                    {
                        for (VfxNamespace ns : VfxNamespace.values())
                        {
                            menu.action(Icons.NONE, IKey.constant(this.formatNamespace(ns)), this.value.parameter == ns, () ->
                            {
                                this.value.parameter = ns;
                                b.label = IKey.constant(this.getParamDisplayLabel());
                                this.fireChange();
                            });
                        }
                    });
                });

                this.paramScaleTrack = new UITrackpad((v) ->
                {
                    this.value.paramScale = v.floatValue();
                    this.fireChange();
                });
                this.paramScaleTrack.setValue(this.value.paramScale);
                this.paramScaleTrack.tooltip(IKey.constant("Ölçek"));

                this.paramOffsetTrack = new UITrackpad((v) ->
                {
                    this.value.paramOffset = v.floatValue();
                    this.fireChange();
                });
                this.paramOffsetTrack.setValue(this.value.paramOffset);
                this.paramOffsetTrack.tooltip(IKey.constant("Ofset"));

                this.body.add(paramBtn);
                this.body.add(UI.row(4, 0, 20, this.paramScaleTrack, this.paramOffsetTrack));
            }
        }

        UIElement root = this.getRoot();

        if (root != null)
        {
            root.resize();
        }
    }

    private void applyPreset(VfxValue preset)
    {
        this.value.curve.clear();

        for (VfxValue.CurvePoint p : preset.curve)
        {
            this.value.curve.add(p.copy());
        }

        this.value.sortCurve();
        this.fireChange();
    }

    private String getParamDisplayLabel()
    {
        return this.formatNamespace(this.value.parameter);
    }

    private String formatNamespace(VfxNamespace ns)
    {
        if (ns.isUserParam() && this.systemSupplier != null)
        {
            VfxSystem sys = this.systemSupplier.get();

            if (sys != null)
            {
                VfxParameter p = sys.getParameterBySlot(ns.getUserSlot());

                if (p != null && p.name != null && !p.name.isEmpty())
                {
                    return "user" + ns.getUserSlot() + " (" + p.name + ")";
                }
            }
        }

        return ns.getId();
    }

    private class UICurveCanvas extends UIElement
    {
        private int selected = -1;
        private boolean dragging = false;
        private long lastClickMs = 0L;

        private float getMaxY()
        {
            float max = 1.2F;

            for (VfxValue.CurvePoint p : value.curve)
            {
                if (p.value > max)
                {
                    max = p.value * 1.15F;
                }
            }

            return Math.max(1.0F, max);
        }

        @Override
        protected boolean subMouseClicked(UIContext context)
        {
            if (!this.area.isInside(context))
            {
                return false;
            }

            float maxY = this.getMaxY();
            float nt = MathUtils.clamp((context.mouseX - this.area.x) / (float) Math.max(1, this.area.w), 0F, 1F);
            float nv = MathUtils.clamp((1F - (context.mouseY - this.area.y) / (float) Math.max(1, this.area.h)) * maxY, 0F, maxY);

            int hit = -1;
            double bestDist = 100.0;

            for (int i = 0; i < value.curve.size(); i++)
            {
                VfxValue.CurvePoint pt = value.curve.get(i);
                float px = this.area.x + pt.t * this.area.w;
                float py = this.area.ey() - (pt.value / maxY) * this.area.h;
                double d = (context.mouseX - px) * (context.mouseX - px) + (context.mouseY - py) * (context.mouseY - py);

                if (d < 64.0 && d < bestDist)
                {
                    bestDist = d;
                    hit = i;
                }
            }

            if (context.mouseButton == 1)
            {
                if (hit >= 0 && value.curve.size() > 2)
                {
                    value.curve.remove(hit);
                    this.selected = -1;
                    fireChange();

                    return true;
                }

                return false;
            }

            if (context.mouseButton == 0)
            {
                long now = System.currentTimeMillis();

                if (hit >= 0)
                {
                    this.selected = hit;
                    this.dragging = true;
                }
                else if (now - this.lastClickMs < 350L || value.curve.size() < 2)
                {
                    VfxValue.CurvePoint added = new VfxValue.CurvePoint(nt, nv);
                    value.curve.add(added);
                    value.sortCurve();
                    this.selected = value.curve.indexOf(added);
                    this.dragging = true;
                    fireChange();
                }

                this.lastClickMs = now;

                return true;
            }

            return false;
        }

        @Override
        protected boolean subMouseReleased(UIContext context)
        {
            this.dragging = false;

            return super.subMouseReleased(context);
        }

        @Override
        public void render(UIContext context)
        {
            super.render(context);

            int x = this.area.x;
            int y = this.area.y;
            int w = this.area.w;
            int h = this.area.h;
            float maxY = this.getMaxY();

            if (this.dragging && this.selected >= 0 && this.selected < value.curve.size())
            {
                VfxValue.CurvePoint pt = value.curve.get(this.selected);

                pt.t = MathUtils.clamp((context.mouseX - x) / (float) Math.max(1, w), 0F, 1F);
                pt.value = MathUtils.clamp((1F - (context.mouseY - y) / (float) Math.max(1, h)) * maxY, 0F, maxY);
                value.sortCurve();
                this.selected = value.curve.indexOf(pt);
                fireChange();
            }

            context.batcher.box(x, y, x + w, y + h, 0xFF0A1017);
            context.batcher.outline(x, y, x + w, y + h, 0xFF1E2E3E);

            context.batcher.box(x + 1, y + h / 2, x + w - 1, y + h / 2 + 1, 0x331E2E3E);
            context.batcher.box(x + w / 2, y + 1, x + w / 2 + 1, y + h - 1, 0x331E2E3E);

            int accent = Colors.A100 | BBSSettings.primaryColor.get();
            int fillAccent = Colors.setA(accent, 0.18F);

            int steps = Math.max(16, Math.min(w, 120));

            for (int s = 0; s < steps; s++)
            {
                float t0 = s / (float) steps;
                float t1 = (s + 1) / (float) steps;
                float v0 = MathUtils.clamp(value.evaluateCurve((t0 + t1) * 0.5F) / maxY, 0F, 1F);

                int sx0 = x + (int) (t0 * w);
                int sx1 = x + (int) (t1 * w) + 1;
                int sy = y + h - (int) (v0 * (h - 6)) - 3;

                context.batcher.box(sx0, sy, sx1, y + h - 1, fillAccent);
                context.batcher.box(sx0, sy - 1, sx1, sy + 1, accent);
            }

            for (int i = 0; i < value.curve.size(); i++)
            {
                VfxValue.CurvePoint pt = value.curve.get(i);
                int px = x + (int) (pt.t * (w - 6)) + 3;
                int py = y + h - (int) (MathUtils.clamp(pt.value / maxY, 0F, 1F) * (h - 6)) - 3;
                int col = i == this.selected ? 0xFFF59E0B : 0xFFFFFFFF;

                context.batcher.box(px - 3, py - 3, px + 3, py + 3, col);
                context.batcher.outline(px - 3, py - 3, px + 3, py + 3, 0xFF090E14);
            }
        }
    }
}
