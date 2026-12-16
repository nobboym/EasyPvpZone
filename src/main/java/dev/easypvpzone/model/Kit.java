package dev.easypvpzone.model;

import org.bukkit.inventory.ItemStack;

public record Kit(String name, ItemStack[] contents, ItemStack[] armor) {
    public Kit {
        contents = clone(contents, 36);
        armor = clone(armor, 4);
    }

    private static ItemStack[] clone(ItemStack[] source, int length) {
        ItemStack[] copy = new ItemStack[length];
        if (source != null)
            for (int i = 0; i < Math.min(source.length, length); i++)
                copy[i] = source[i] == null ? null : source[i].clone();
        return copy;
    }

    @Override
    public ItemStack[] contents() {
        return clone(contents, 36);
    }

    public ItemStack[] hotbar() {
        return java.util.Arrays.copyOf(contents(), 9);
    }

    @Override
    public ItemStack[] armor() {
        return clone(armor, 4);
    }
}
