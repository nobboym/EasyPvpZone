package dev.easypvpzone.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public final class PlayerStreakChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player player;
    private final long oldStreak, newStreak;

    public PlayerStreakChangeEvent(Player player, long oldStreak, long newStreak) {
        this.player = player;
        this.oldStreak = oldStreak;
        this.newStreak = newStreak;
    }

    public Player getPlayer() {
        return player;
    }

    public long getOldStreak() {
        return oldStreak;
    }

    public long getNewStreak() {
        return newStreak;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
