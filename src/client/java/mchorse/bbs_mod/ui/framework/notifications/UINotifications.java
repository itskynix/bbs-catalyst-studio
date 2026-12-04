package mchorse.bbs_mod.ui.framework.notifications;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;

public class UINotifications
{
    private static final int MIN_AGE = 16;
    private static final int MAX_QUEUE = 4;

    public List<Notification> notifications = new ArrayList<>();

    private final NotificationIsland island = new NotificationIsland();

    public void post(IKey message, int background)
    {
        this.post(message, background, Colors.WHITE);
    }

    public void post(IKey message, int background, int color)
    {
        this.notifications.add(new Notification(message, background, color));
    }

    public void update()
    {
        if (this.notifications.isEmpty())
        {
            return;
        }

        Notification head = this.notifications.get(0);

        head.update();

        if (head.isExpired() || (this.notifications.size() > 1 && head.age >= MIN_AGE))
        {
            this.notifications.remove(0);
        }

        while (this.notifications.size() > MAX_QUEUE)
        {
            this.notifications.remove(1);
        }
    }

    public void render(UIContext context)
    {
        this.island.render(context, this.notifications.isEmpty() ? null : this.notifications.get(0));
    }
}
