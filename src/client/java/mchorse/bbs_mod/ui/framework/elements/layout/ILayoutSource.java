package mchorse.bbs_mod.ui.framework.elements.layout;

import mchorse.bbs_mod.settings.values.ui.EditorLayoutNode;

import java.util.Set;

public interface ILayoutSource
{
    EditorLayoutNode getRoot();

    void setRoot(EditorLayoutNode root);

    EditorLayoutNode getDefault();

    Set<String> getHiddenPanels();

    void setHiddenPanels(Set<String> hidden);
}
