package mchorse.bbs_mod.ui.film;

public interface IFilmDetailsTool
{
    public void closeTool();

    public default boolean yieldsToSelection()
    {
        return false;
    }
}
