package mchorse.bbs_mod.ui.film.audio;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Consumer;

public class UIMicrophoneOverlayPanel extends UIMessageOverlayPanel
{
    private final Consumer<Boolean> callback;
    private final UIToggle remember;

    private Boolean answer;

    public static void ask(UIContext context, Consumer<Boolean> callback)
    {
        if (BBSSettings.recordingMicrophoneRemember.get())
        {
            callback.accept(BBSSettings.recordingMicrophone.get());
        }
        else
        {
            UIOverlay.addOverlay(context, new UIMicrophoneOverlayPanel(callback));
        }
    }

    public static void askInWorld(Consumer<Boolean> callback)
    {
        if (BBSSettings.recordingMicrophoneRemember.get())
        {
            callback.accept(BBSSettings.recordingMicrophone.get());
        }
        else
        {
            UIScreen.open(new Menu(callback));
        }
    }

    public UIMicrophoneOverlayPanel(Consumer<Boolean> callback)
    {
        super(UIKeys.FILM_MICROPHONE_TITLE, UIKeys.FILM_MICROPHONE_QUESTION);

        this.callback = callback;
        this.icon(Icons.MICROPHONE);

        UIElement choices = new UIElement();
        UIButton yes = new UIButton(UIKeys.FILM_MICROPHONE_YES, (b) -> this.answer(true));
        UIButton no = new UIButton(UIKeys.FILM_MICROPHONE_NO, (b) -> this.answer(false));

        this.remember = new UIToggle(UIKeys.FILM_MICROPHONE_REMEMBER, (b) -> {});

        if (BBSSettings.recordingMicrophone.get())
        {
            yes.primary();
        }
        else
        {
            no.primary();
        }

        choices.relative(this.content).x(0.5F).y(1F, -10).w(1F, -40).h(42).anchor(0.5F, 1F);
        this.remember.relative(choices).w(1F).h(14);
        yes.relative(choices).y(22).w(0.5F, -3).h(20);
        no.relative(choices).x(0.5F, 3).y(22).w(0.5F, -3).h(20);
        choices.add(this.remember, yes, no);

        this.content.add(choices);
        this.bottom = choices;
    }

    private void answer(boolean microphone)
    {
        if (this.answer != null)
        {
            return;
        }

        this.answer = microphone;

        if (this.remember.getValue())
        {
            BBSSettings.recordingMicrophone.set(microphone);
            BBSSettings.recordingMicrophoneRemember.set(true);
        }

        this.close();
    }

    @Override
    public void confirm()
    {
        this.answer(BBSSettings.recordingMicrophone.get());
    }

    @Override
    public void onClose()
    {
        super.onClose();

        if (this.answer != null)
        {
            this.callback.accept(this.answer);
        }
    }

    private static class Menu extends UIBaseMenu
    {
        private final Consumer<Boolean> callback;

        public Menu(Consumer<Boolean> callback)
        {
            this.callback = callback;
        }

        @Override
        public boolean canHideHUD()
        {
            return false;
        }

        @Override
        public void onOpen(UIBaseMenu oldMenu)
        {
            super.onOpen(oldMenu);

            UIMicrophoneOverlayPanel panel = new UIMicrophoneOverlayPanel(this.callback);

            panel.onClose((e) -> this.closeThisMenu());

            UIOverlay.addOverlay(this.context, panel);
        }
    }
}
