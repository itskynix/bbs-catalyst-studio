package mchorse.bbs_mod.ui.utils.bones;

import mchorse.bbs_mod.cubic.IBoneHierarchy;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.list.UISearchList;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.BoneMask;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIBoneScope extends UIElement
{
    private static final UIBoneTreeList.Marker[] PICKED = {new UIBoneTreeList.Marker(Colors.A100 | Colors.GREEN, false)};

    public final UIToggle perBone;
    public UIBoneTreeList bones;
    public final UISearchList<String> search;

    private final Supplier<BoneMask> mask;
    private final Consumer<Consumer<BoneMask>> edit;

    public UIBoneScope(Supplier<BoneMask> mask, Consumer<Consumer<BoneMask>> edit)
    {
        this.mask = mask;
        this.edit = edit;

        this.perBone = new UIToggle(UIKeys.FORMS_EDITORS_BONE_SCOPE_PER_BONE, (b) ->
        {
            this.edit.accept((m) -> m.enabled = b.getValue());
            this.refresh();
        });
        this.perBone.tooltip(UIKeys.FORMS_EDITORS_BONE_SCOPE_PER_BONE_TOOLTIP);

        this.bones = new UIBoneTreeList((list) ->
        {
            if (!list.isEmpty())
            {
                String bone = list.get(0);

                this.edit.accept((m) -> m.toggle(bone));
                this.bones.deselect();
            }
        });
        this.bones.background();
        this.bones.markers(this::marker, UIKeys.FORMS_EDITORS_BONE_SCOPE_BONES_TOOLTIP);

        this.search = new UISearchList<>(this.bones);
        this.search.label(UIKeys.GENERAL_SEARCH);
        this.search.h(20 + UIConstants.LIST_ITEM_HEIGHT * 8);

        this.column().vertical().stretch();
        this.add(this.perBone, this.search);
    }

    private UIBoneTreeList.Marker[] marker(String bone)
    {
        BoneMask current = this.mask.get();

        return current != null && current.bones.contains(bone) ? PICKED : null;
    }

    public void fill(IBoneHierarchy hierarchy)
    {
        this.bones.fillBones(hierarchy, null);
        this.setVisible(hierarchy != null && !this.bones.getList().isEmpty());
        this.refresh();
    }

    public void refresh()
    {
        BoneMask current = this.mask.get();
        boolean enabled = current != null && current.enabled;

        this.perBone.setValue(enabled);
        this.search.setVisible(enabled);
    }
}
