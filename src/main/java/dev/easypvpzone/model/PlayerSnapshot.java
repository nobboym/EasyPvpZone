package dev.easypvpzone.model;

import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;

import java.util.Collection;

public record PlayerSnapshot(
        ItemStack[] contents,
        ItemStack[] armor,
        ItemStack offHand,
        double health,
        int food,
        float saturation,
        GameMode gameMode,
        Collection<PotionEffect> effects) {
    public static PlayerSnapshot take(Player player) {
        return new PlayerSnapshot(
                clone(player.getInventory().getContents()),
                clone(player.getInventory().getArmorContents()),
                clone(player.getInventory().getItemInOffHand()),
                player.getHealth(),
                player.getFoodLevel(),
                player.getSaturation(),
                player.getGameMode(),
                ListCopy.copy(player.getActivePotionEffects()));
    }

    public void restore(Player player) {
        player.getInventory().clear();
        player.getInventory().setContents(clone(contents));
        player.getInventory().setArmorContents(clone(armor));
        player.getInventory().setItemInOffHand(clone(offHand));
        player.getActivePotionEffects()
                .forEach(effect -> player.removePotionEffect(effect.getType()));
        effects.forEach(player::addPotionEffect);
        player.setGameMode(gameMode);
        player.setHealth(
                Math.min(
                        health,
                        player.getAttribute(org.bukkit.attribute.Attribute.GENERIC_MAX_HEALTH)
                                .getValue()));
        player.setFoodLevel(food);
        player.setSaturation(saturation);
        player.updateInventory();
    }

    private static ItemStack[] clone(ItemStack[] source) {
        ItemStack[] copy = new ItemStack[source.length];
        for (int i = 0; i < source.length; i++) copy[i] = clone(source[i]);
        return copy;
    }

    private static ItemStack clone(ItemStack item) {
        return item == null ? null : item.clone();
    }

    private static final class ListCopy {
        private static <T> Collection<T> copy(Collection<T> values) {
            return java.util.List.copyOf(values);
        }
    }
}
