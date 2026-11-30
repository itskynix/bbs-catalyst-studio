package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

public class UIUndoKeys extends UIElement
{
    public UIUndoKeys(Runnable undo, Runnable redo)
    {
        this.keys().ignoreFocus();
        this.keys().register(Keys.UNDO, undo).strict().category(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_TITLE);
        this.keys().register(Keys.REDO, redo).strict().category(UIKeys.CAMERA_EDITOR_KEYS_EDITOR_TITLE);
        this.noCulling();
    }
}
