package dev.easypvpzone.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

import java.util.Map;

/** Converts familiar ampersand colors to MiniMessage so both formats work in config files. */
public final class MessageFormatter {
    private static final Map<Character, String> LEGACY_CODES =
            Map.ofEntries(
                    Map.entry('0', "black"),
                    Map.entry('1', "dark_blue"),
                    Map.entry('2', "dark_green"),
                    Map.entry('3', "dark_aqua"),
                    Map.entry('4', "dark_red"),
                    Map.entry('5', "dark_purple"),
                    Map.entry('6', "gold"),
                    Map.entry('7', "gray"),
                    Map.entry('8', "dark_gray"),
                    Map.entry('9', "blue"),
                    Map.entry('a', "green"),
                    Map.entry('b', "aqua"),
                    Map.entry('c', "red"),
                    Map.entry('d', "light_purple"),
                    Map.entry('e', "yellow"),
                    Map.entry('f', "white"),
                    Map.entry('k', "obfuscated"),
                    Map.entry('l', "bold"),
                    Map.entry('m', "strikethrough"),
                    Map.entry('n', "underlined"),
                    Map.entry('o', "italic"),
                    Map.entry('r', "reset"));

    private MessageFormatter() {}

    public static Component parse(String message) {
        return MiniMessage.miniMessage().deserialize(toMiniMessage(message));
    }

    private static String toMiniMessage(String message) {
        StringBuilder result = new StringBuilder(message.length());
        for (int index = 0; index < message.length(); index++) {
            char current = message.charAt(index);
            if (current != '&' || index + 1 >= message.length()) {
                result.append(current);
                continue;
            }
            char code = Character.toLowerCase(message.charAt(++index));
            if (code == '#' && index + 6 < message.length()) {
                String hex = message.substring(index + 1, index + 7);
                if (hex.matches("[0-9a-fA-F]{6}")) {
                    result.append("<#").append(hex).append('>');
                    index += 6;
                    continue;
                }
            }
            String tag = LEGACY_CODES.get(code);
            if (tag == null) result.append('&').append(code);
            else result.append('<').append(tag).append('>');
        }
        return result.toString();
    }
}
