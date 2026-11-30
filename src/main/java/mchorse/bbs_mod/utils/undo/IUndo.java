package mchorse.bbs_mod.utils.undo;

public interface IUndo <T>
{
    public IUndo<T> noMerging();

    public boolean isMergeable(IUndo<T> undo);

    public void merge(IUndo<T> undo);

    public void undo(T context);

    public void redo(T context);
}
