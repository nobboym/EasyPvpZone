package dev.easypvpzone.event;

import dev.easypvpzone.model.Zone;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public final class PlayerKillInZoneEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Player killer, victim;
    private final Zone zone;

    public PlayerKillInZoneEvent(Player killer, Player victim, Zone zone) {
        this.killer = killer;
        this.victim = victim;
        this.zone = zone;
    }

    public Player getKiller() {
        return killer;
    }

    public Player getVictim() {
        return victim;
    }

    public Zone getZone() {
        return zone;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
