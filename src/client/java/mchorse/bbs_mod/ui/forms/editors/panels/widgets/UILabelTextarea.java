package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextarea;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.Cursor;
import mchorse.bbs_mod.ui.framework.elements.input.text.utils.TextLine;

import java.util.function.Consumer;

public class UILabelTextarea extends UITextarea<TextLine>
{
    private int start;
    private int end;

    public UILabelTextarea(Consumer<String> callback)
    {
        super(callback);

        this.background().wrap(true);
    }

    @Override
    public void setText(String text)
    {
        super.setText(text);

        int trailing = 0;

        for (int i = text.length() - 1; i >= 0 && text.charAt(i) == '\n'; i--)
        {
            trailing++;
        }

        if (trailing > 0 && !this.getText().equals(text))
        {
            while (this.getText().length() < text.length())
            {
                this.getLines().add(this.createTextLine(""));
            }
        }

        this.start = this.end = 0;
    }

    public int getSelectionStart()
    {
        return this.start;
    }

    public int getSelectionEnd()
    {
        return this.end;
    }

    @Override
    public boolean isUserEditing()
    {
        return this.isFocused();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.isFocused())
        {
            this.remember();
        }

        super.render(context);
    }

    private void remember()
    {
        if (!this.isSelected())
        {
            this.start = this.end = 0;

            return;
        }

        int a = this.offsetOf(this.cursor);
        int b = this.offsetOf(this.selection);

        this.start = Math.min(a, b);
        this.end = Math.max(a, b);
    }

    private int offsetOf(Cursor cursor)
    {
        int offset = 0;

        for (int i = 0; i < this.getLines().size(); i++)
        {
            String line = this.getLines().get(i).text;

            if (i == cursor.line)
            {
                return offset + Math.max(0, Math.min(cursor.offset, line.length()));
            }

            offset += line.length() + 1;
        }

        return Math.max(0, offset - 1);
    }
}
