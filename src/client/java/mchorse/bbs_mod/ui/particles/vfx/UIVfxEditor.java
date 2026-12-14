package mchorse.bbs_mod.ui.particles.vfx;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.particles.ParticleScheme;
import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;
import mchorse.bbs_mod.particles.vfx.data.VfxEventRule;
import mchorse.bbs_mod.particles.vfx.data.VfxParameter;
import mchorse.bbs_mod.particles.vfx.data.VfxSystem;
import mchorse.bbs_mod.particles.vfx.runtime.VfxEmitterState;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITexturePicker;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.utils.UISplitter;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.particles.UIParticleSchemeRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Supplier;

public class UIVfxEditor extends UIElement
{
    private static final int HEADER_HEIGHT = 20;
    private static final int TIMELINE_HEIGHT = 124;

    public final UIParticleSchemeRenderer preview;

    private final UIElement leftPane;
    private final UIElement rightPane;
    private final UIScrollView leftScroll;
    private final UIScrollView rightScroll;
    private final UIElement centerArea;
    private final UIElement playbackBar;
    private final UISplitter leftSplitter;
    private final UISplitter rightSplitter;

    private ParticleScheme scheme;
    private VfxSystem system;
    private int selectedEmitterIndex = 0;

    private boolean spawnOpen = true;
    private boolean initOpen = true;
    private boolean updateOpen = true;
    private boolean renderOpen = true;
    private boolean eventsOpen = true;

    public UIVfxEditor()
    {
        super();

        this.leftPane = this.createFramedPane();
        this.leftScroll = UI.scrollView(6, 6);
        this.leftScroll.scroll.scrollSpeed *= 2;
        this.leftScroll.relative(this.leftPane).x(0).y(HEADER_HEIGHT).w(1F).h(1F, -HEADER_HEIGHT);
        this.leftPane.add(this.createPaneHeader(this.leftPane, Icons.PARTICLE, () -> UIKeys.VFX_EMITTERS.get()), this.leftScroll);

        this.rightPane = this.createFramedPane();
        this.rightScroll = UI.scrollView(6, 6);
        this.rightScroll.scroll.scrollSpeed *= 2;
        this.rightScroll.relative(this.rightPane).x(0).y(HEADER_HEIGHT).w(1F).h(1F, -HEADER_HEIGHT);
        this.rightPane.add(this.createPaneHeader(this.rightPane, Icons.MATERIAL, this::getRightHeaderTitle), this.rightScroll);

        UIIcon helpBtn = new UIIcon(Icons.HELP, (b) -> UIOverlay.addOverlay(b.getContext(), new UIVfxHelpOverlay(), 680, 380));
        helpBtn.relative(this.rightPane).x(1F, -HEADER_HEIGHT).y(0).wh(HEADER_HEIGHT, HEADER_HEIGHT);
        this.rightPane.add(helpBtn);

        this.centerArea = this.createFramedPane();

        this.preview = new UIParticleSchemeRenderer();
        this.preview.solidBackdrop = true;
        this.preview.relative(this.centerArea).x(0).y(HEADER_HEIGHT).w(1F).h(1F, -HEADER_HEIGHT - 34 - TIMELINE_HEIGHT);

        UIVfxTimeline timeline = new UIVfxTimeline(() -> this.system, () -> this.preview.vfxRunner, () -> this.selectedEmitterIndex, (index) ->
        {
            this.selectedEmitterIndex = index;
            this.rebuildAll();
        });

        timeline.relative(this.centerArea).x(0).y(1F, -34 - TIMELINE_HEIGHT).w(1F).h(TIMELINE_HEIGHT);

        this.playbackBar = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.y + 1, Colors.setA(Colors.WHITE, 0.12F));

                super.render(context);
            }
        };
        this.playbackBar.relative(this.centerArea).x(0).y(1F, -34).w(1F).h(34);
        this.buildPlaybackBar();

        this.centerArea.add(this.createPaneHeader(this.centerArea, Icons.VIDEO_CAMERA, () -> UIKeys.SNOWSTORM_PANELS_PREVIEW.get()), this.preview, timeline, this.playbackBar);

        this.leftSplitter = new UISplitter("vfx_editor.left_split", false, 232);
        this.rightSplitter = new UISplitter("vfx_editor.right_split", false, 316).fromEnd();

        this.leftSplitter.measure(this).range(170, () -> Math.max(200F, (float) (this.area.w - this.rightSplitter.getPixels() - 220))).onChange(() ->
        {
            this.layoutPanes();
            this.resize();
        });

        this.rightSplitter.measure(this).range(220, () -> Math.max(240F, (float) (this.area.w - this.leftSplitter.getPixels() - 220))).onChange(() ->
        {
            this.layoutPanes();
            this.resize();
        });

        this.add(this.leftPane, this.centerArea, this.rightPane, this.leftSplitter, this.rightSplitter);
        this.layoutPanes();
    }

    private UIElement createFramedPane()
    {
        return new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());

                super.render(context);

                if (MinecraftTheme.on())
                {
                    MinecraftTheme.frame(context.batcher, this.area.x, this.area.y, this.area.ex(), this.area.ey(), false);
                }
                else
                {
                    context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.setA(Colors.WHITE, 0.08F));
                }
            }
        };
    }

    private UIElement createPaneHeader(UIElement parent, Icon icon, Supplier<String> titleSupplier)
    {
        UIElement header = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                Area a = this.area;

                context.batcher.box(a.x, a.y, a.ex(), a.ey(), BBSSettings.chromeSurface());
                context.batcher.box(a.x, a.ey() - 1, a.ex(), a.ey(), Colors.setA(Colors.WHITE, 0.14F));
                SlantedShapes.header(context, a, icon, titleSupplier.get(), a.h);
            }
        };
        header.relative(parent).x(0).y(0).w(1F).h(HEADER_HEIGHT);

        return header;
    }

    private String getRightHeaderTitle()
    {
        VfxEmitter sel = this.getSelectedEmitter();

        return sel == null ? "Modül Yığını" : sel.name;
    }

    private void layoutPanes()
    {
        int leftW = this.leftSplitter.getPixels();
        int rightW = this.rightSplitter.getPixels();

        this.leftPane.relative(this).x(0).y(0).w(leftW).h(1F);
        this.rightPane.relative(this).x(1F, -rightW).y(0).w(rightW).h(1F);
        this.centerArea.relative(this).x(leftW).y(0).w(1F, -leftW - rightW).h(1F);

        this.leftSplitter.relative(this).x(leftW).y(0.5F).w(6).h(44).anchor(0.5F, 0.5F);
        this.rightSplitter.relative(this).x(1F, -rightW).y(0.5F).w(6).h(44).anchor(0.5F, 0.5F);
    }

    @Override
    public void resize()
    {
        this.layoutPanes();
        super.resize();
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.deepSurface());

        boolean prevLight = BBSSettings.lightInputs;
        BBSSettings.lightInputs = true;

        try
        {
            super.render(context);
        }
        finally
        {
            BBSSettings.lightInputs = prevLight;
        }
    }

    private void buildPlaybackBar()
    {
        UIButton restartBtn = new UIButton(UIKeys.VFX_PLAYBACK_RESTART, (b) -> this.preview.restartVfx());
        UIIcon playPause = new UIIcon(() -> this.preview.vfxPaused ? Icons.PLAY : Icons.PAUSE, (b) -> this.preview.vfxPaused = !this.preview.vfxPaused);
        UIButton stepBtn = new UIButton(UIKeys.VFX_PLAYBACK_STEP, (b) ->
        {
            this.preview.vfxPaused = true;
            this.preview.stepOnceVfx();
        });

        UIButton speedBtn = new UIButton(IKey.constant("1.0x"), (b) ->
        {
            if (this.preview.vfxSpeed < 0.4F) this.preview.vfxSpeed = 0.5F;
            else if (this.preview.vfxSpeed < 0.8F) this.preview.vfxSpeed = 1.0F;
            else if (this.preview.vfxSpeed < 1.5F) this.preview.vfxSpeed = 2.0F;
            else this.preview.vfxSpeed = 0.25F;

            b.label = IKey.constant(this.preview.vfxSpeed + "x");
        });

        UIToggle groundToggle = new UIToggle(UIKeys.VFX_PLAYBACK_GROUND, this.preview.showGround, (b) -> this.preview.showGround = b.getValue());
        UIToggle axesToggle = new UIToggle(UIKeys.VFX_PLAYBACK_AXES, this.preview.showAxes, (b) -> this.preview.showAxes = b.getValue());

        UIElement timeLabel = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                VfxSystem sys = UIVfxEditor.this.system;
                float age = UIVfxEditor.this.preview.vfxRunner == null ? 0F : UIVfxEditor.this.preview.vfxRunner.systemAge;
                float total = sys == null ? 0F : sys.duration;

                if (sys != null && sys.looping && total > 0F)
                {
                    age = age % total;
                }

                String text = String.format("%02d:%05.2f / %05.2f", (int) (age / 60F), age % 60F, total);

                context.batcher.text(text, this.area.x + 4, this.area.y + (this.area.h - context.batcher.getFont().getHeight()) / 2 + 1, BBSSettings.primaryColor(Colors.A100), false);

                super.render(context);
            }
        };

        timeLabel.w(104);

        UIElement row = UI.row(4, 6, 22, restartBtn, playPause, stepBtn, timeLabel, speedBtn, groundToggle, axesToggle);
        row.relative(this.playbackBar).x(6).y(6).w(1F, -12).h(22);
        this.playbackBar.add(row);
    }

    public void setScheme(ParticleScheme scheme)
    {
        this.scheme = scheme;
        this.system = (scheme != null && scheme.isVfx()) ? scheme.vfxSystem : null;
        this.selectedEmitterIndex = 0;

        this.preview.setScheme(scheme);
        this.rebuildAll();
    }

    public void restartPreview()
    {
        this.preview.restartVfx();
    }

    public void clearParticles()
    {
        if (this.preview.vfxRunner != null)
        {
            for (VfxEmitterState st : this.preview.vfxRunner.states)
            {
                st.count = 0;
            }
        }
    }

    private VfxEmitter getSelectedEmitter()
    {
        if (this.system == null || this.system.emitters.isEmpty())
        {
            return null;
        }

        this.selectedEmitterIndex = Math.max(0, Math.min(this.selectedEmitterIndex, this.system.emitters.size() - 1));

        return this.system.emitters.get(this.selectedEmitterIndex);
    }

    private void onStructureChanged()
    {
        if (this.preview.vfxRunner != null)
        {
            this.preview.vfxRunner.syncEmittersStructure();
        }

        this.rebuildAll();
    }

    private void onPropertyChanged()
    {
        if (this.preview.vfxRunner != null)
        {
            this.preview.vfxRunner.syncEmittersStructure();
        }
    }

    private void rebuildAll()
    {
        this.rebuildLeftPanel();
        this.rebuildRightPanel();
        this.resize();
    }

    private void rebuildLeftPanel()
    {
        this.leftScroll.removeAll();

        if (this.system == null)
        {
            return;
        }

        UIButton addEmitterBtn = new UIButton(UIKeys.VFX_EMITTERS_ADD, (b) ->
        {
            b.getContext().replaceContextMenu((menu) ->
            {
                menu.action(Icons.ADD, UIKeys.VFX_EMITTERS_ADD_EMPTY, this::addEmptyEmitter);
                menu.action(Icons.GALLERY, UIKeys.VFX_EMITTERS_ADD_PRESET, () ->
                    mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay.addOverlay(b.getContext(), new UIVfxTemplateOverlay(this::addTemplateEmitters), 660, 460));
            });
        });

        this.leftScroll.add(addEmitterBtn);

        for (int i = 0; i < this.system.emitters.size(); i++)
        {
            this.leftScroll.add(new UIEmitterRow(i, this.system.emitters.get(i)));
        }

        UIButton dupeBtn = new UIButton(UIKeys.VFX_EMITTERS_DUPE, (b) ->
        {
            VfxEmitter sel = this.getSelectedEmitter();

            if (sel != null)
            {
                VfxEmitter copy = sel.copy();
                copy.id = this.system.ensureUniqueEmitterId(sel.id + "_copy");
                copy.name = sel.name + " Kopya";
                this.system.emitters.add(copy);
                this.selectedEmitterIndex = this.system.emitters.size() - 1;
                this.onStructureChanged();
            }
        });
        UIButton soloBtn = new UIButton(UIKeys.VFX_EMITTERS_SOLO, (b) ->
        {
            VfxEmitter sel = this.getSelectedEmitter();

            if (sel != null)
            {
                sel.solo = !sel.solo;
                this.onPropertyChanged();
            }
        });
        UIButton delBtn = new UIButton(UIKeys.VFX_EMITTERS_DELETE, (b) ->
        {
            if (this.system.emitters.size() > 1)
            {
                this.system.emitters.remove(this.selectedEmitterIndex);
                this.selectedEmitterIndex = Math.max(0, this.selectedEmitterIndex - 1);
                this.onStructureChanged();
            }
        });

        this.leftScroll.add(UI.row(4, 0, 20, dupeBtn, soloBtn, delBtn).marginBottom(8));

        this.leftScroll.add(new UISectionHeader(UIKeys.VFX_SECTION_SYSTEM.get(), Icons.GEAR));

        UITrackpad sysDur = new UITrackpad((v) -> this.system.duration = Math.max(0.05F, v.floatValue())).limit(0.05, 600);
        sysDur.setValue(this.system.duration);
        this.leftScroll.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_SYSTEM_DURATION, 20).labelAnchor(0, 0.5F), sysDur));

        UIToggle sysLoop = new UIToggle(UIKeys.VFX_SYSTEM_LOOP, this.system.looping, (b) -> this.system.looping = b.getValue());
        this.leftScroll.add(sysLoop);

        UITrackpad sysWarmup = new UITrackpad((v) -> this.system.warmupTime = Math.max(0F, v.floatValue())).limit(0, 60);
        sysWarmup.setValue(this.system.warmupTime);
        this.leftScroll.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_SYSTEM_WARMUP, 20).labelAnchor(0, 0.5F), sysWarmup));

        UITrackpad sysSeed = new UITrackpad((v) ->
        {
            this.system.seed = v.intValue();
            if (this.preview.vfxRunner != null)
            {
                this.preview.vfxRunner.activeSeed = this.system.seed;
                this.preview.restartVfx();
            }
        }).integer();
        sysSeed.setValue(this.system.seed);
        this.leftScroll.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_SYSTEM_SEED, 20).labelAnchor(0, 0.5F), sysSeed));

        UITrackpad sysMax = new UITrackpad((v) -> this.system.maxParticles = Math.max(1, v.intValue())).limit(1, 20000).integer();
        sysMax.setValue(this.system.maxParticles);
        this.leftScroll.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_SYSTEM_MAX_PARTICLES, 20).labelAnchor(0, 0.5F), sysMax).marginBottom(8));

        UIButton addParamBtn = new UIButton(UIKeys.VFX_PARAMS_ADD, (b) ->
        {
            if (this.system.parameters.size() >= 6)
            {
                return;
            }

            int nextSlot = 1;

            while (nextSlot <= 6 && this.system.getParameterBySlot(nextSlot) != null)
            {
                nextSlot++;
            }

            if (nextSlot <= 6)
            {
                this.system.parameters.add(new VfxParameter(nextSlot, "Parametre " + nextSlot, 1.0F, 0F, 10F));
                this.rebuildLeftPanel();
                this.resize();
            }
        });
        addParamBtn.h(20);

        this.leftScroll.add(new UISectionHeader(UIKeys.VFX_SECTION_PARAMS.get(), Icons.GRAPH), addParamBtn);

        for (int i = 0; i < this.system.parameters.size(); i++)
        {
            VfxParameter p = this.system.parameters.get(i);
            final int idx = i;

            UIButton slotBtn = new UIButton(IKey.constant("u" + p.slot), (b) ->
            {
                p.slot = (p.slot % 6) + 1;
                b.label = IKey.constant("u" + p.slot);
            });
            slotBtn.w(28);

            UITextbox nameBox = new UITextbox(40, (s) -> p.name = s);
            nameBox.setText(p.name);

            UITrackpad defTrack = new UITrackpad((v) ->
            {
                p.defaultValue = v.floatValue();
                if (this.preview.vfxRunner != null && p.slot >= 1 && p.slot <= 6)
                {
                    this.preview.vfxRunner.userParams[p.slot - 1] = p.defaultValue;
                }
            });
            defTrack.setValue(p.defaultValue);
            defTrack.w(54);

            UIIcon remBtn = new UIIcon(Icons.REMOVE, (b) ->
            {
                this.system.parameters.remove(idx);
                this.rebuildLeftPanel();
                this.resize();
            });

            this.leftScroll.add(UI.row(3, 0, 20, slotBtn, nameBox, defTrack, remBtn));
        }

        this.leftScroll.add(UI.label(UIKeys.VFX_PARAMS_HINT, 16).color(0xFF6D8296, false));
    }

    private void rebuildRightPanel()
    {
        this.rightScroll.removeAll();

        VfxEmitter e = this.getSelectedEmitter();

        if (e == null)
        {
            return;
        }

        UITextbox nameBox = new UITextbox(64, (s) ->
        {
            e.name = s;
            this.rebuildLeftPanel();
        });
        nameBox.setText(e.name);
        this.rightScroll.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_EMITTERS_NAME, 20).labelAnchor(0, 0.5F), nameBox));

        UIToggle localSpace = new UIToggle(UIKeys.VFX_EMITTERS_LOCAL_SPACE, e.localSpace, (b) ->
        {
            e.localSpace = b.getValue();
            this.onPropertyChanged();
        });
        UIToggle emitLoop = new UIToggle(UIKeys.VFX_EMITTERS_LOOP, e.looping, (b) -> e.looping = b.getValue());
        this.rightScroll.add(UI.row(4, 0, 20, localSpace, emitLoop));

        UITrackpad delayTr = new UITrackpad((v) -> e.delay = Math.max(0F, v.floatValue())).limit(0, 600);
        delayTr.setValue(e.delay);
        UITrackpad durTr = new UITrackpad((v) -> e.duration = Math.max(0.05F, v.floatValue())).limit(0.05, 600);
        durTr.setValue(e.duration);
        UITrackpad maxTr = new UITrackpad((v) -> e.maxParticles = Math.max(1, v.intValue())).limit(1, 10000).integer();
        maxTr.setValue(e.maxParticles);
        this.rightScroll.add(UI.row(4, 0, 20, delayTr, durTr, maxTr).marginBottom(6));

        UIElement spawnStage = this.createStageCard(UIKeys.VFX_STAGE_SPAWN, 0xFF4C8DFF, this.spawnOpen, () ->
        {
            this.spawnOpen = !this.spawnOpen;
            this.rebuildRightPanel();
            this.resize();
        }, e.spawnEnabled, (val) -> e.spawnEnabled = val);

        if (this.spawnOpen)
        {
            spawnStage.add(new UIToggle(UIKeys.VFX_SPAWN_TRIGGERED_ONLY, e.triggeredOnly, (b) -> e.triggeredOnly = b.getValue()));
            spawnStage.add(new UIVfxValueEditor(UIKeys.VFX_SPAWN_RATE, e.spawnRate, () -> this.system, this::onPropertyChanged));

            UIButton addBurst = new UIButton(UIKeys.VFX_SPAWN_BURST_ADD, (b) ->
            {
                e.bursts.add(new VfxBurst(0F, 30, 1, 1F, 1F));
                this.rebuildRightPanel();
                this.resize();
            });
            addBurst.w(78);
            spawnStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_SPAWN_BURSTS, 20).labelAnchor(0, 0.5F), addBurst));

            for (int bi = 0; bi < e.bursts.size(); bi++)
            {
                VfxBurst burst = e.bursts.get(bi);
                final int bIdx = bi;

                UITrackpad bTime = new UITrackpad((v) -> burst.time = Math.max(0F, v.floatValue())).limit(0, 600);
                bTime.setValue(burst.time);
                bTime.tooltip(IKey.constant("Zaman (sn)"));

                UITrackpad bCount = new UITrackpad((v) -> burst.count = Math.max(1, v.intValue())).limit(1, 5000).integer();
                bCount.setValue(burst.count);
                bCount.tooltip(IKey.constant("Adet"));

                UIIcon bDel = new UIIcon(Icons.REMOVE, (b) ->
                {
                    e.bursts.remove(bIdx);
                    this.rebuildRightPanel();
                    this.resize();
                });

                spawnStage.add(UI.row(3, 0, 20, bTime, bCount, bDel));
            }
        }
        this.rightScroll.add(spawnStage);

        UIElement initStage = this.createStageCard(UIKeys.VFX_STAGE_INIT, 0xFF37D67A, this.initOpen, () ->
        {
            this.initOpen = !this.initOpen;
            this.rebuildRightPanel();
            this.resize();
        }, e.initEnabled, (val) -> e.initEnabled = val);

        if (this.initOpen)
        {
            UIButton shapeBtn = new UIButton(IKey.constant(getShapeLabel(e.shape)), (b) ->
            {
                b.getContext().replaceContextMenu((menu) ->
                {
                    for (VfxEmitter.Shape s : VfxEmitter.Shape.values())
                    {
                        menu.action(Icons.NONE, IKey.constant(getShapeLabel(s)), e.shape == s, () ->
                        {
                            e.shape = s;
                            this.rebuildRightPanel();
                            this.resize();
                        });
                    }
                });
            });
            initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_SHAPE, 20).labelAnchor(0, 0.5F), shapeBtn));

            switch (e.shape)
            {
                case SPHERE, DISC ->
                {
                    UITrackpad rTr = new UITrackpad((v) -> e.shapeRadius = Math.max(0.01F, v.floatValue())).limit(0.01, 100);
                    rTr.setValue(e.shapeRadius);
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_RADIUS, 20).labelAnchor(0, 0.5F), rTr));
                    initStage.add(new UIToggle(UIKeys.VFX_INIT_SURFACE_ONLY, e.shapeSurfaceOnly, (b) -> e.shapeSurfaceOnly = b.getValue()));
                }
                case CONE ->
                {
                    UITrackpad rTr = new UITrackpad((v) -> e.shapeRadius = Math.max(0F, v.floatValue())).limit(0, 100);
                    rTr.setValue(e.shapeRadius);
                    UITrackpad aTr = new UITrackpad((v) -> e.shapeAngle = Math.max(1F, Math.min(89F, v.floatValue()))).limit(1, 89);
                    aTr.setValue(e.shapeAngle);
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_RADIUS, 20).labelAnchor(0, 0.5F), rTr));
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_ANGLE, 20).labelAnchor(0, 0.5F), aTr));
                }
                case BOX ->
                {
                    UITrackpad bx = new UITrackpad((v) -> e.shapeBoxX = Math.max(0.01F, v.floatValue())).limit(0.01, 200);
                    bx.setValue(e.shapeBoxX);
                    UITrackpad by = new UITrackpad((v) -> e.shapeBoxY = Math.max(0.01F, v.floatValue())).limit(0.01, 200);
                    by.setValue(e.shapeBoxY);
                    UITrackpad bz = new UITrackpad((v) -> e.shapeBoxZ = Math.max(0.01F, v.floatValue())).limit(0.01, 200);
                    bz.setValue(e.shapeBoxZ);
                    initStage.add(UI.row(3, 0, 20, bx, by, bz));
                    initStage.add(new UIToggle(UIKeys.VFX_INIT_SURFACE_ONLY, e.shapeSurfaceOnly, (b) -> e.shapeSurfaceOnly = b.getValue()));
                }
                case MODEL_SURFACE ->
                {
                    UITextbox boneBox = new UITextbox(64, (s) -> e.modelBone = s);
                    boneBox.setText(e.modelBone);
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_MODEL_BONE, 20).labelAnchor(0, 0.5F), boneBox));

                    UIButton modeBtn = new UIButton(IKey.constant(getSampleModeLabel(e.modelSampleMode)), (b) ->
                    {
                        b.getContext().replaceContextMenu((menu) ->
                        {
                            for (VfxEmitter.ModelSampleMode m : VfxEmitter.ModelSampleMode.values())
                            {
                                menu.action(Icons.NONE, IKey.constant(getSampleModeLabel(m)), e.modelSampleMode == m, () ->
                                {
                                    e.modelSampleMode = m;
                                    b.label = IKey.constant(getSampleModeLabel(m));
                                });
                            }
                        });
                    });
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_MODEL_MODE, 20).labelAnchor(0, 0.5F), modeBtn));

                    UITrackpad inhTr = new UITrackpad((v) -> e.inheritBoneVelocity = v.floatValue()).limit(-5, 5);
                    inhTr.setValue(e.inheritBoneVelocity);
                    initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_INHERIT_VEL, 20).labelAnchor(0, 0.5F), inhTr));
                }
                default -> {}
            }

            initStage.add(new UIVfxValueEditor(UIKeys.VFX_INIT_LIFETIME, e.lifetime, () -> this.system, this::onPropertyChanged));
            initStage.add(new UIVfxValueEditor(UIKeys.VFX_INIT_SPEED, e.initialSpeed, () -> this.system, this::onPropertyChanged));

            UITrackpad vx = new UITrackpad((v) -> e.velX = v.floatValue());
            vx.setValue(e.velX);
            UITrackpad vy = new UITrackpad((v) -> e.velY = v.floatValue());
            vy.setValue(e.velY);
            UITrackpad vz = new UITrackpad((v) -> e.velZ = v.floatValue());
            vz.setValue(e.velZ);
            initStage.add(UI.label(UIKeys.VFX_INIT_DIR, 16));
            initStage.add(UI.row(3, 0, 20, vx, vy, vz));

            UITrackpad spreadTr = new UITrackpad((v) -> e.velSpread = Math.max(0F, v.floatValue())).limit(0, 10);
            spreadTr.setValue(e.velSpread);
            initStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_INIT_SPREAD, 20).labelAnchor(0, 0.5F), spreadTr));

            initStage.add(new UIVfxValueEditor(UIKeys.VFX_INIT_SIZE, e.initialSize, () -> this.system, this::onPropertyChanged));
            initStage.add(new UIVfxValueEditor(UIKeys.VFX_INIT_ROTATION, e.initialRotation, () -> this.system, this::onPropertyChanged));
            initStage.add(new UIVfxValueEditor(UIKeys.VFX_INIT_ANG_VEL, e.angularVelocity, () -> this.system, this::onPropertyChanged));
            initStage.add(new UIVfxGradientEditor(UIKeys.VFX_INIT_COLOR, e.initialColor, this::onPropertyChanged));
        }
        this.rightScroll.add(initStage);

        UIElement updateStage = this.createStageCard(UIKeys.VFX_STAGE_UPDATE, 0xFFFFB02E, this.updateOpen, () ->
        {
            this.updateOpen = !this.updateOpen;
            this.rebuildRightPanel();
            this.resize();
        }, e.updateEnabled, (val) -> e.updateEnabled = val);

        if (this.updateOpen)
        {
            UITrackpad gravTr = new UITrackpad((v) -> e.gravity = v.floatValue());
            gravTr.setValue(e.gravity);
            updateStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_UPDATE_GRAVITY, 20).labelAnchor(0, 0.5F), gravTr));

            UITrackpad dragTr = new UITrackpad((v) -> e.drag = Math.max(0F, v.floatValue())).limit(0, 20);
            dragTr.setValue(e.drag);
            updateStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_UPDATE_DRAG, 20).labelAnchor(0, 0.5F), dragTr));

            UITrackpad wx = new UITrackpad((v) -> e.windX = v.floatValue());
            wx.setValue(e.windX);
            UITrackpad wy = new UITrackpad((v) -> e.windY = v.floatValue());
            wy.setValue(e.windY);
            UITrackpad wz = new UITrackpad((v) -> e.windZ = v.floatValue());
            wz.setValue(e.windZ);
            updateStage.add(UI.label(UIKeys.VFX_UPDATE_WIND, 16));
            updateStage.add(UI.row(3, 0, 20, wx, wy, wz));

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_TURBULENCE, e.turbulenceEnabled, (b) ->
            {
                e.turbulenceEnabled = b.getValue();
                this.rebuildRightPanel();
                this.resize();
            }));

            if (e.turbulenceEnabled)
            {
                UITrackpad ts = new UITrackpad((v) -> e.turbulenceStrength = v.floatValue());
                ts.setValue(e.turbulenceStrength);
                ts.tooltip(IKey.constant("Güç"));
                UITrackpad tf = new UITrackpad((v) -> e.turbulenceFrequency = v.floatValue());
                tf.setValue(e.turbulenceFrequency);
                tf.tooltip(IKey.constant("Frekans"));
                UITrackpad tscr = new UITrackpad((v) -> e.turbulenceScrollSpeed = v.floatValue());
                tscr.setValue(e.turbulenceScrollSpeed);
                tscr.tooltip(IKey.constant("Akış Hızı"));
                updateStage.add(UI.row(3, 0, 20, ts, tf, tscr));
            }

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_VORTEX, e.vortexEnabled, (b) ->
            {
                e.vortexEnabled = b.getValue();
                this.rebuildRightPanel();
                this.resize();
            }));

            if (e.vortexEnabled)
            {
                UITrackpad vs = new UITrackpad((v) -> e.vortexStrength = v.floatValue());
                vs.setValue(e.vortexStrength);
                vs.tooltip(IKey.constant("Dönüş Gücü"));
                UITrackpad vp = new UITrackpad((v) -> e.vortexPull = v.floatValue());
                vp.setValue(e.vortexPull);
                vp.tooltip(IKey.constant("Çekim Gücü"));
                updateStage.add(UI.row(4, 0, 20, vs, vp));

                UITrackpad ax = new UITrackpad((v) -> e.attractorX = v.floatValue());
                ax.setValue(e.attractorX);
                UITrackpad ay = new UITrackpad((v) -> e.attractorY = v.floatValue());
                ay.setValue(e.attractorY);
                UITrackpad az = new UITrackpad((v) -> e.attractorZ = v.floatValue());
                az.setValue(e.attractorZ);
                updateStage.add(UI.row(3, 0, 20, ax, ay, az));
            }

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_SIZE_LIFE, e.sizeOverLifeEnabled, (b) -> e.sizeOverLifeEnabled = b.getValue()));
            updateStage.add(new UIVfxValueEditor(UIKeys.VFX_UPDATE_SIZE_LIFE, e.sizeOverLife, () -> this.system, this::onPropertyChanged));

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_COLOR_LIFE, e.colorOverLifeEnabled, (b) -> e.colorOverLifeEnabled = b.getValue()));
            updateStage.add(new UIVfxGradientEditor(UIKeys.VFX_UPDATE_COLOR_LIFE, e.colorOverLife, this::onPropertyChanged));

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_ROT_LIFE, e.rotationOverLifeEnabled, (b) -> e.rotationOverLifeEnabled = b.getValue()));

            updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_COLLISION, e.collisionEnabled, (b) ->
            {
                e.collisionEnabled = b.getValue();
                this.rebuildRightPanel();
                this.resize();
            }));

            if (e.collisionEnabled)
            {
                UITrackpad bounce = new UITrackpad((v) -> e.collisionBounce = Math.max(0F, v.floatValue())).limit(0, 2);
                bounce.setValue(e.collisionBounce);
                bounce.tooltip(UIKeys.VFX_UPDATE_BOUNCE);

                UITrackpad fric = new UITrackpad((v) -> e.collisionFriction = Math.max(0F, Math.min(1F, v.floatValue()))).limit(0, 1);
                fric.setValue(e.collisionFriction);
                fric.tooltip(UIKeys.VFX_UPDATE_FRICTION);

                UITrackpad loss = new UITrackpad((v) -> e.collisionLifetimeLoss = Math.max(0F, Math.min(1F, v.floatValue()))).limit(0, 1);
                loss.setValue(e.collisionLifetimeLoss);
                loss.tooltip(UIKeys.VFX_UPDATE_LIFE_LOSS);

                UITrackpad rad = new UITrackpad((v) -> e.collisionRadius = Math.max(0.01F, v.floatValue())).limit(0.01, 2);
                rad.setValue(e.collisionRadius);
                rad.tooltip(UIKeys.VFX_UPDATE_COLLISION_RADIUS);

                updateStage.add(UI.row(3, 0, 20, bounce, fric, loss, rad));
                updateStage.add(new UIToggle(UIKeys.VFX_UPDATE_COLLISION_KILL, e.collisionKill, (b) -> e.collisionKill = b.getValue()));
            }
        }
        this.rightScroll.add(updateStage);

        UIElement renderStage = this.createStageCard(UIKeys.VFX_STAGE_RENDER, 0xFFA45CFF, this.renderOpen, () ->
        {
            this.renderOpen = !this.renderOpen;
            this.rebuildRightPanel();
            this.resize();
        }, e.renderEnabled, (val) -> e.renderEnabled = val);

        if (this.renderOpen)
        {
            UIButton rSprite = new UIButton(IKey.constant("Sprite"), (b) -> this.setRenderMode(e, VfxEmitter.RenderMode.SPRITE));
            UIButton rTrail = new UIButton(IKey.constant("İz"), (b) -> this.setRenderMode(e, VfxEmitter.RenderMode.TRAIL));
            UIButton rLine = new UIButton(IKey.constant("Çizgi"), (b) -> this.setRenderMode(e, VfxEmitter.RenderMode.LINE));
            UIButton rModel = new UIButton(IKey.constant("Model"), (b) -> this.setRenderMode(e, VfxEmitter.RenderMode.MODEL));
            renderStage.add(UI.row(3, 0, 20, rSprite, rTrail, rLine, rModel));

            UIButton texBtn = new UIButton(UIKeys.VFX_RENDER_TEXTURE, (b) ->
            {
                UITexturePicker.open(this.getContext(), e.texture, (link) ->
                {
                    e.texture = link;
                    this.rebuildRightPanel();
                    this.resize();
                });
            });
            UIButton blendBtn = new UIButton(IKey.constant(getBlendLabel(e.blendMode)), (b) ->
            {
                b.getContext().replaceContextMenu((menu) ->
                {
                    for (VfxEmitter.BlendMode m : VfxEmitter.BlendMode.values())
                    {
                        menu.action(Icons.NONE, IKey.constant(getBlendLabel(m)), e.blendMode == m, () ->
                        {
                            e.blendMode = m;
                            b.label = IKey.constant(getBlendLabel(m));
                        });
                    }
                });
            });
            renderStage.add(UI.row(4, 0, 20, texBtn, blendBtn));
            renderStage.add(this.createTextureCard(e));
            renderStage.add(new UIToggle(UIKeys.VFX_RENDER_LIT, e.lit, (b) -> e.lit = b.getValue()));

            switch (e.renderMode)
            {
                case SPRITE ->
                {
                    UIButton facingBtn = new UIButton(IKey.constant(getFacingLabel(e.facingMode)), (b) ->
                    {
                        b.getContext().replaceContextMenu((menu) ->
                        {
                            for (VfxEmitter.FacingMode f : VfxEmitter.FacingMode.values())
                            {
                                menu.action(Icons.NONE, IKey.constant(getFacingLabel(f)), e.facingMode == f, () ->
                                {
                                    e.facingMode = f;
                                    this.rebuildRightPanel();
                                    this.resize();
                                });
                            }
                        });
                    });
                    renderStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_RENDER_FACING, 20).labelAnchor(0, 0.5F), facingBtn));

                    if (e.facingMode == VfxEmitter.FacingMode.VELOCITY_STRETCHED)
                    {
                        UITrackpad stTr = new UITrackpad((v) -> e.velocityStretch = Math.max(0F, v.floatValue())).limit(0, 5);
                        stTr.setValue(e.velocityStretch);
                        renderStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_RENDER_STRETCH, 20).labelAnchor(0, 0.5F), stTr));
                    }

                    renderStage.add(new UIToggle(UIKeys.VFX_RENDER_FLIPBOOK, e.flipbookEnabled, (b) ->
                    {
                        e.flipbookEnabled = b.getValue();
                        this.rebuildRightPanel();
                        this.resize();
                    }));

                    if (e.flipbookEnabled)
                    {
                        UITrackpad cols = new UITrackpad((v) -> e.flipbookCols = Math.max(1, v.intValue())).limit(1, 32).integer();
                        cols.setValue(e.flipbookCols);
                        cols.tooltip(IKey.constant("Sütun"));
                        UITrackpad rows = new UITrackpad((v) -> e.flipbookRows = Math.max(1, v.intValue())).limit(1, 32).integer();
                        rows.setValue(e.flipbookRows);
                        rows.tooltip(IKey.constant("Satır"));
                        UITrackpad fps = new UITrackpad((v) -> e.flipbookFps = Math.max(0.1F, v.floatValue())).limit(0.1, 120);
                        fps.setValue(e.flipbookFps);
                        fps.tooltip(IKey.constant("FPS"));
                        renderStage.add(UI.row(3, 0, 20, cols, rows, fps));
                    }
                }
                case TRAIL ->
                {
                    UITrackpad len = new UITrackpad((v) ->
                    {
                        e.trailLength = Math.max(2, Math.min(64, v.intValue()));
                        this.onPropertyChanged();
                    }).limit(2, 64).integer();
                    len.setValue(e.trailLength);
                    renderStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_RENDER_TRAIL_LEN, 20).labelAnchor(0, 0.5F), len));

                    UITrackpad tw = new UITrackpad((v) -> e.trailWidth = Math.max(0.005F, v.floatValue())).limit(0.005, 10);
                    tw.setValue(e.trailWidth);
                    renderStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_RENDER_TRAIL_WIDTH, 20).labelAnchor(0, 0.5F), tw));
                    renderStage.add(new UIVfxValueEditor(UIKeys.VFX_RENDER_TRAIL_CURVE, e.trailWidthCurve, () -> this.system, this::onPropertyChanged));
                }
                case LINE ->
                {
                    UITrackpad tx = new UITrackpad((v) -> e.lineTargetX = v.floatValue());
                    tx.setValue(e.lineTargetX);
                    UITrackpad ty = new UITrackpad((v) -> e.lineTargetY = v.floatValue());
                    ty.setValue(e.lineTargetY);
                    UITrackpad tz = new UITrackpad((v) -> e.lineTargetZ = v.floatValue());
                    tz.setValue(e.lineTargetZ);
                    renderStage.add(UI.label(UIKeys.VFX_RENDER_LINE_TARGET, 16));
                    renderStage.add(UI.row(3, 0, 20, tx, ty, tz));

                    UITrackpad lw = new UITrackpad((v) -> e.lineWidth = Math.max(0.005F, v.floatValue())).limit(0.005, 10);
                    lw.setValue(e.lineWidth);
                    lw.tooltip(UIKeys.VFX_RENDER_LINE_WIDTH);
                    UITrackpad ls = new UITrackpad((v) -> e.lineSegments = Math.max(1, v.intValue())).limit(1, 64).integer();
                    ls.setValue(e.lineSegments);
                    ls.tooltip(UIKeys.VFX_RENDER_LINE_SEGS);
                    UITrackpad ln = new UITrackpad((v) -> e.lineNoise = Math.max(0F, v.floatValue())).limit(0, 10);
                    ln.setValue(e.lineNoise);
                    ln.tooltip(UIKeys.VFX_RENDER_LINE_NOISE);
                    renderStage.add(UI.row(3, 0, 20, lw, ls, ln));
                }
                case MODEL ->
                {
                    UITextbox modelBox = new UITextbox(100, (s) -> e.modelId = s);
                    modelBox.setText(e.modelId);
                    renderStage.add(UI.row(4, 0, 20, UI.label(UIKeys.VFX_RENDER_MODEL_ID, 20).labelAnchor(0, 0.5F), modelBox));
                }
            }
        }
        this.rightScroll.add(renderStage);

        UIElement eventsStage = this.createStageCard(UIKeys.VFX_STAGE_EVENTS, 0xFFFF3D81, this.eventsOpen, () ->
        {
            this.eventsOpen = !this.eventsOpen;
            this.rebuildRightPanel();
            this.resize();
        }, e.eventsEnabled, (val) -> e.eventsEnabled = val);

        if (this.eventsOpen)
        {
            UIButton addRule = new UIButton(UIKeys.VFX_EVENTS_ADD, (b) ->
            {
                String targetId = this.system.emitters.size() > 1
                    ? this.system.emitters.get((this.selectedEmitterIndex + 1) % this.system.emitters.size()).id
                    : "";

                e.events.add(new VfxEventRule(VfxEventRule.Trigger.ON_COLLISION, targetId, 3, 0.25F, 1F));
                this.rebuildRightPanel();
                this.resize();
            });
            eventsStage.add(addRule);

            if (e.events.isEmpty())
            {
                eventsStage.add(UI.label(UIKeys.VFX_EVENTS_EMPTY, 20).color(0xFF6D8296, false));
            }
            else
            {
                for (int ri = 0; ri < e.events.size(); ri++)
                {
                    VfxEventRule rule = e.events.get(ri);
                    final int rIdx = ri;

                    UIButton trigBtn = new UIButton(IKey.constant(getTriggerLabel(rule.trigger)), (b) ->
                    {
                        b.getContext().replaceContextMenu((menu) ->
                        {
                            for (VfxEventRule.Trigger t : VfxEventRule.Trigger.values())
                            {
                                menu.action(Icons.NONE, IKey.constant(getTriggerLabel(t)), rule.trigger == t, () ->
                                {
                                    rule.trigger = t;
                                    b.label = IKey.constant(getTriggerLabel(t));
                                });
                            }
                        });
                    });

                    VfxEmitter targetEm = this.system.getEmitterById(rule.targetEmitterId);
                    UIButton targetBtn = new UIButton(IKey.constant(targetEm != null ? targetEm.name : "Hedef Seç"), (b) ->
                    {
                        b.getContext().replaceContextMenu((menu) ->
                        {
                            for (VfxEmitter cand : this.system.emitters)
                            {
                                if (!cand.id.equals(e.id))
                                {
                                    menu.action(Icons.NONE, IKey.constant(cand.name), cand.id.equals(rule.targetEmitterId), () ->
                                    {
                                        rule.targetEmitterId = cand.id;
                                        b.label = IKey.constant(cand.name);
                                    });
                                }
                            }

                            menu.action(Icons.ADD, UIKeys.VFX_EVENTS_NEW_TARGET, () ->
                            {
                                VfxEmitter created = new VfxEmitter();

                                created.id = this.system.ensureUniqueEmitterId("emitter");
                                created.name = "Yayıcı " + (this.system.emitters.size() + 1);
                                created.triggeredOnly = true;
                                this.system.emitters.add(created);
                                rule.targetEmitterId = created.id;
                                this.onStructureChanged();
                                this.rebuildRightPanel();
                                this.resize();
                            });
                        });
                    });

                    UITrackpad cntTr = new UITrackpad((v) -> rule.spawnCount = Math.max(1, v.intValue())).limit(1, 200).integer();
                    cntTr.setValue(rule.spawnCount);
                    cntTr.tooltip(IKey.constant("Adet"));

                    UITrackpad inhTr = new UITrackpad((v) -> rule.inheritVelocity = v.floatValue()).limit(-2, 2);
                    inhTr.setValue(rule.inheritVelocity);
                    inhTr.tooltip(IKey.constant("Hız Aktarımı"));

                    UIIcon delRule = new UIIcon(Icons.REMOVE, (b) ->
                    {
                        e.events.remove(rIdx);
                        this.rebuildRightPanel();
                        this.resize();
                    });

                    eventsStage.add(UI.row(3, 0, 20, trigBtn, targetBtn));
                    eventsStage.add(UI.row(3, 0, 20, cntTr, inhTr, delRule));
                }
            }
        }
        this.rightScroll.add(eventsStage);
    }

    private void addEmptyEmitter()
    {
        VfxEmitter next = new VfxEmitter();

        next.id = this.system.ensureUniqueEmitterId("emitter");
        next.name = "Yayıcı " + (this.system.emitters.size() + 1);
        this.system.emitters.add(next);
        this.selectedEmitterIndex = this.system.emitters.size() - 1;
        this.onStructureChanged();
    }

    private void addTemplateEmitters(mchorse.bbs_mod.particles.vfx.presets.VfxTemplates.Template template)
    {
        VfxSystem source = mchorse.bbs_mod.particles.vfx.presets.VfxTemplates.create(template, "template");
        java.util.Map<String, String> ids = new java.util.HashMap<>();
        java.util.List<VfxEmitter> added = new java.util.ArrayList<>();

        for (VfxEmitter emitter : source.emitters)
        {
            String id = this.system.ensureUniqueEmitterId(emitter.id);

            ids.put(emitter.id, id);
            emitter.id = id;
            this.system.emitters.add(emitter);
            added.add(emitter);
        }

        for (VfxEmitter emitter : added)
        {
            for (VfxEventRule rule : emitter.events)
            {
                rule.targetEmitterId = ids.getOrDefault(rule.targetEmitterId, rule.targetEmitterId);
            }
        }

        if (!added.isEmpty())
        {
            this.selectedEmitterIndex = this.system.emitters.indexOf(added.get(0));
            this.onStructureChanged();
        }
    }

    private void setRenderMode(VfxEmitter e, VfxEmitter.RenderMode mode)
    {
        e.renderMode = mode;
        this.onPropertyChanged();
        this.rebuildRightPanel();
        this.resize();
    }

    private UIElement createTextureCard(VfxEmitter e)
    {
        UIElement card = new UIElement();
        UIElement preview = new UIElement()
        {
            @Override
            public void render(mchorse.bbs_mod.ui.framework.UIContext context)
            {
                context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100 | 0x101018);
                context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.ey(), 0xFF3A3A48);

                mchorse.bbs_mod.graphics.texture.Texture texture = e.texture == null ? null : mchorse.bbs_mod.BBSModClient.getTextures().getTexture(e.texture);

                if (texture == null || texture == mchorse.bbs_mod.BBSModClient.getTextures().getError())
                {
                    context.batcher.icon(Icons.IMAGE, Colors.GRAY, this.area.mx(), this.area.my(), 0.5F, 0.5F);
                }
                else
                {
                    int pad = 3;
                    int pw = this.area.w - pad * 2;
                    int ph = this.area.h - pad * 2;
                    float scale = Math.min(pw / (float) Math.max(1, texture.width), ph / (float) Math.max(1, texture.height));
                    int fw = Math.max(1, Math.round(texture.width * scale));
                    int fh = Math.max(1, Math.round(texture.height * scale));
                    int fx = this.area.x + pad + (pw - fw) / 2;
                    int fy = this.area.y + pad + (ph - fh) / 2;

                    context.batcher.iconArea(Icons.CHECKBOARD, fx, fy, fw, fh);
                    context.batcher.fullTexturedBox(texture, fx, fy, fw, fh);
                }

                super.render(context);
            }
        };

        String name = e.texture == null ? UIKeys.VFX_RENDER_TEXTURE_DEFAULT.get() : e.texture.path.substring(e.texture.path.lastIndexOf('/') + 1);

        UIButton remove = new UIButton(UIKeys.VFX_RENDER_TEXTURE_REMOVE, (b) ->
        {
            e.texture = null;
            this.rebuildRightPanel();
            this.resize();
        });

        remove.setEnabled(e.texture != null);

        preview.relative(card).x(0).y(0).w(48).h(48);
        mchorse.bbs_mod.ui.framework.elements.utils.UILabel label = UI.label(IKey.constant(name), 20);

        label.labelAnchor(0, 0.5F).relative(card).x(56).y(2).w(1F, -56).h(20);
        remove.relative(card).x(56).y(26).w(1F, -56).h(20);

        card.h(52);
        card.add(preview, label, remove);

        return card;
    }

    private UIElement createStageCard(IKey title, int accentColor, boolean open, Runnable onToggleOpen, boolean enabled, java.util.function.Consumer<Boolean> onToggleEnabled)
    {
        UIElement card = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                int x = this.area.x;
                int y = this.area.y;
                int ex = this.area.ex();
                int ey = this.area.ey();

                context.batcher.box(x, y, ex, ey, BBSSettings.chromeSurface());
                context.batcher.outline(x, y, ex, ey, Colors.setA(Colors.WHITE, 0.10F));
                context.batcher.box(x + 1, y + 1, x + 4, ey - 1, accentColor);

                super.render(context);
            }
        };
        card.column(4).vertical().stretch().padding(6);
        card.marginBottom(6);

        UIStageHeader headBtn = new UIStageHeader((open ? "▾ " : "▸ ") + title.get(), accentColor, enabled, onToggleOpen);
        UIToggle enToggle = new UIToggle(IKey.EMPTY, enabled, (b) -> onToggleEnabled.accept(b.getValue()));
        enToggle.w(28);

        card.add(UI.row(4, 0, 20, headBtn, enToggle));

        return card;
    }

    private static String getShapeLabel(VfxEmitter.Shape s)
    {
        return switch (s)
        {
            case POINT -> "Nokta";
            case SPHERE -> "Küre";
            case CONE -> "Koni";
            case BOX -> "Kutu";
            case DISC -> "Disk / Çember";
            case MODEL_SURFACE -> "Model yüzeyi ve kemik";
        };
    }

    private static String getSampleModeLabel(VfxEmitter.ModelSampleMode m)
    {
        return switch (m)
        {
            case BONE_VOLUME -> "Kemik Hacmi";
            case FULL_SURFACE -> "Tüm Yüzey";
            case EDGES -> "Kenarlar";
        };
    }

    private static String getBlendLabel(VfxEmitter.BlendMode m)
    {
        return switch (m)
        {
            case ALPHA -> "Normal (Alpha)";
            case ADDITIVE -> "Toplamalı (Additive)";
            case MULTIPLY -> "Çarpım (Multiply)";
        };
    }

    private static String getFacingLabel(VfxEmitter.FacingMode f)
    {
        return switch (f)
        {
            case CAMERA -> "Kamera (Billboard)";
            case VELOCITY_STRETCHED -> "Hıza Hizalı";
            case HORIZONTAL -> "Yatay (XZ)";
            case AXIS_Y -> "Dikey (Y Ekseni)";
        };
    }

    private static String getTriggerLabel(VfxEventRule.Trigger t)
    {
        return switch (t)
        {
            case ON_SPAWN -> "Doğum (OnSpawn)";
            case ON_DEATH -> "Ölüm (OnDeath)";
            case ON_COLLISION -> "Çarpışma (OnCollision)";
        };
    }

    private static class UISectionHeader extends UIElement
    {
        private final String title;
        private final Icon icon;

        public UISectionHeader(String title, Icon icon)
        {
            super();

            this.title = title;
            this.icon = icon;
            this.h(20);
        }

        @Override
        public void render(UIContext context)
        {
            SlantedShapes.header(context, this.area, this.icon, this.title, this.area.h);

            super.render(context);
        }
    }

    private static class UIStageHeader extends UIClickable<UIStageHeader>
    {
        private final String title;
        private final int accent;
        private final boolean enabled;

        public UIStageHeader(String title, int accent, boolean enabled, Runnable toggle)
        {
            super((b) -> toggle.run());

            this.title = title;
            this.accent = accent;
            this.enabled = enabled;
            this.h(22);
        }

        @Override
        protected UIStageHeader get()
        {
            return this;
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            int x = this.area.x;
            int y = this.area.y;
            int ex = this.area.ex();
            int ey = this.area.ey();
            int alpha = this.enabled ? (this.hover ? 90 : 56) : 28;

            context.batcher.box(x, y, ex, ey, Colors.setA(this.accent, alpha / 255F));
            context.batcher.box(x, y, x + 4, ey, this.enabled ? this.accent : Colors.setA(this.accent, 0.35F));

            int color = this.enabled ? this.accent : 0xFF6D8296;

            context.batcher.textShadow(this.title, x + 10, y + (this.area.h - context.batcher.getFont().getHeight()) / 2 + 1, color);
        }
    }

    private class UIEmitterRow extends UIClickable<UIEmitterRow>
    {
        private final int index;
        private final VfxEmitter emitter;

        public UIEmitterRow(int index, VfxEmitter emitter)
        {
            super((b) ->
            {
                selectedEmitterIndex = index;
                rebuildAll();
            });
            this.index = index;
            this.emitter = emitter;
            this.h(34);
        }

        @Override
        protected UIEmitterRow get()
        {
            return this;
        }

        @Override
        public boolean subMouseClicked(UIContext context)
        {
            if (this.area.isInside(context) && context.mouseButton == 1)
            {
                this.emitter.enabled = !this.emitter.enabled;

                return true;
            }

            return super.subMouseClicked(context);
        }

        @Override
        protected void renderSkin(UIContext context)
        {
            boolean sel = selectedEmitterIndex == this.index;
            int x = this.area.x;
            int y = this.area.y;
            int ex = this.area.ex();
            int ey = this.area.ey();
            int accent = BBSSettings.primaryColor(Colors.A100);
            int bg = sel ? BBSSettings.primaryColor(Colors.A25) : BBSSettings.chromeSurface();
            int border = sel ? accent : Colors.setA(Colors.WHITE, 0.08F);

            context.batcher.box(x, y, ex, ey, bg);
            context.batcher.outline(x, y, ex, ey, border);

            if (sel)
            {
                context.batcher.box(x, y + 2, x + 3, ey - 2, accent);
            }

            int dotCol = this.emitter.enabled ? (this.emitter.solo ? 0xFFF59E0B : accent) : 0xFF556677;
            context.batcher.box(x + 8, y + 13, x + 14, y + 19, dotCol);

            context.batcher.textShadow(this.emitter.name, x + 20, y + 6, sel ? 0xFFE6EFF7 : 0xFFB4C4D4);

            int liveCount = 0;

            if (preview.vfxRunner != null)
            {
                VfxEmitterState st = preview.vfxRunner.findStateById(this.emitter.id);

                if (st != null)
                {
                    liveCount = st.count;
                }
            }

            int tone = UIVfxTimeline.PALETTE[this.index % UIVfxTimeline.PALETTE.length];
            String state = !this.emitter.enabled ? "pasif" : (this.emitter.solo ? "solo" : "etkin");
            String sub = liveCount + " parçacık · " + state;

            context.batcher.box(x + 8, y + 13, x + 14, y + 19, this.emitter.enabled ? tone : 0xFF556677);
            context.batcher.text(sub, x + 20, y + 20, 0xFF6D8296, false);

            String chip = this.emitter.triggeredOnly ? "Olay" : this.emitter.renderMode.id;
            int chipW = context.batcher.getFont().getWidth(chip) + 10;
            int cx = ex - chipW - 6;

            context.batcher.box(cx, y + 9, cx + chipW, y + 23, Colors.setA(this.emitter.triggeredOnly ? 0xFFFF3D81 : tone, 0.22F));
            context.batcher.text(chip, cx + 5, y + 13, this.emitter.triggeredOnly ? 0xFFFF8DA6 : tone, false);
        }
    }
}
