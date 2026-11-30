package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.recap.RecapData;
import mchorse.bbs_mod.recap.RecapEntities;
import mchorse.bbs_mod.recap.RecapLook;
import mchorse.bbs_mod.recap.RecapRecord;
import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIConstants;
import net.minecraft.client.MinecraftClient;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The players of a recap, the one who recorded and everyone seen around them, on a server as in
 * single player: going to one, looking out of their eyes, taking them off the stage and bringing
 * them back, one at a time or all at once.
 */
public class UIRecapPlayersPanel extends UIOverlayPanel
{
    private final UIRecapEditor editor;
    private final UITextbox search;
    private final UIScrollView rows;

    public UIRecapPlayersPanel(UIRecapEditor editor)
    {
        super(UIRecapKeys.key("players.title"));

        this.editor = editor;
        this.search = new UITextbox(40, (text) -> this.fill());
        this.search.placeholder(UIRecapKeys.key("players.search"));

        UIButton showAll = new UIButton(UIRecapKeys.key("players.show_all"), (b) -> this.setAll(false));
        UIButton hideAll = new UIButton(UIRecapKeys.key("players.hide_all"), (b) -> this.setAll(true));
        UIElement both = UI.row(2, 0, UIConstants.CONTROL_HEIGHT, showAll, hideAll);
        RecapRecord record = editor.getRecord();
        UIToggle spectators = new UIToggle(UIRecapKeys.key("players.hide_spectators"), record != null && record.hideSpectators, (t) ->
        {
            RecapRecord current = editor.getRecord();

            if (current != null)
            {
                current.hideSpectators = t.getValue();
                editor.visibilityChanged();
            }
        });

        this.rows = new UIScrollView();
        this.rows.column(4).vertical().stretch().scroll().padding(4);

        this.search.relative(this.content).x(6).y(4).w(1F, -12).h(UIConstants.CONTROL_HEIGHT);
        both.relative(this.content).x(6).y(8 + UIConstants.CONTROL_HEIGHT).w(1F, -12).h(UIConstants.CONTROL_HEIGHT);
        spectators.relative(this.content).x(6).y(12 + UIConstants.CONTROL_HEIGHT * 2).w(1F, -12).h(14);
        this.rows.relative(this.content).x(2).y(30 + UIConstants.CONTROL_HEIGHT * 2).w(1F, -4).h(1F, -(32 + UIConstants.CONTROL_HEIGHT * 2));

        this.content.add(this.search, both, spectators, this.rows);
        this.fill();
    }

    /** The recorded players, id to name, the one who recorded first. */
    private Map<String, String> players()
    {
        Map<String, String> players = new LinkedHashMap<>();
        MinecraftClient mc = MinecraftClient.getInstance();
        RecapData data = this.editor.getData();
        String self = mc.player == null ? "" : mc.player.getName().getString();

        players.put(RecapScene.RECORDER, UIRecapKeys.key("players.recorder").format(self).get());

        if (data.entities != null)
        {
            for (RecapEntities.Track track : data.entities.getTracks())
            {
                if (track.player)
                {
                    players.putIfAbsent(track.uuid, track.name.isEmpty() ? track.uuid : track.name);
                }
            }
        }

        return players;
    }

    private void fill()
    {
        this.rows.removeAll();

        RecapRecord record = this.editor.getRecord();

        if (record == null)
        {
            return;
        }

        String query = this.search.getText().trim().toLowerCase(Locale.ROOT);

        for (Map.Entry<String, String> player : this.players().entrySet())
        {
            String id = player.getKey();
            String name = player.getValue();

            if (!query.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(query))
            {
                continue;
            }

            RecapLook look = record.looks.get(id);
            boolean hidden = look != null && look.hidden;
            boolean eyes = id.equals(RecapScene.lookingThrough());

            UILabel label = new UILabel(IKey.constant(name));

            label.h(10);

            UIButton visit = new UIButton(UIRecapKeys.key("players.visit"), (b) ->
            {
                this.editor.visitPlayer(id);
                this.close();
            });
            UIButton through = new UIButton(UIRecapKeys.key(eyes ? "players.leave_eyes" : "players.eyes"), (b) ->
            {
                if (eyes)
                {
                    RecapScene.clearOwnView();
                    this.fill();
                }
                else
                {
                    this.editor.lookThroughPlayer(id);
                    this.close();
                }
            });
            UIButton hide = new UIButton(UIRecapKeys.key(hidden ? "players.show" : "players.hide"), (b) ->
            {
                this.setHidden(id, !hidden);
                this.editor.visibilityChanged();
                this.fill();
            });

            this.rows.add(label, UI.row(2, 0, UIConstants.CONTROL_HEIGHT, visit, through, hide));
        }

        this.rows.resize();
    }

    private void setHidden(String id, boolean hidden)
    {
        RecapRecord record = this.editor.getRecord();
        RecapLook look = record.looks.computeIfAbsent(id, (k) -> new RecapLook());

        look.hidden = hidden;

        if (look.isPlain())
        {
            record.looks.remove(id);
        }
    }

    private void setAll(boolean hidden)
    {
        if (this.editor.getRecord() == null)
        {
            return;
        }

        for (String id : this.players().keySet())
        {
            this.setHidden(id, hidden);
        }

        this.editor.visibilityChanged();
        this.fill();
    }
}
