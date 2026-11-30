package mchorse.bbs_mod.ui.model_editor;

public enum ModelSlotKind
{
    ITEM_MAIN(false, false),
    ITEM_OFF(false, true),
    ARMOR(false, false),
    FIRST_PERSON_MAIN(true, false),
    FIRST_PERSON_OFF(true, true),

    POSE(false, false),

    ANCHOR(false, false),

    CUBE(false, false);

    public final boolean firstPerson;
    public final boolean offHand;

    ModelSlotKind(boolean firstPerson, boolean offHand)
    {
        this.firstPerson = firstPerson;
        this.offHand = offHand;
    }
}
