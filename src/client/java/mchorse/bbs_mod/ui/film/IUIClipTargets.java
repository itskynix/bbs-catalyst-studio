package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.ui.framework.UIContext;

import java.util.Map;
import java.util.function.Consumer;

public interface IUIClipTargets
{
    void showTargets(UIContext context, String current, Consumer<String> callback);

    void showTargetBones(UIContext context, String target, String current, Consumer<String> callback);

    String targetName(String target);

    Map<String, IEntity> targetEntities();
}
