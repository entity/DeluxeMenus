package com.extendedclip.deluxemenus.utils;

import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.clip.placeholderapi.PlaceholderAPI;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Color;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class StringUtils {

    private static final char SECTION_CHAR = '§';
    private static final String COLOR_CODES = "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx";

    private final static Pattern HEX_PATTERN = Pattern
            .compile("&(#[a-f0-9]{6})", Pattern.CASE_INSENSITIVE);

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character(SECTION_CHAR)
            .hexCharacter('#')
            .hexColors()
            .useUnusualXRepeatedCharacterHexFormat()
            .build();

    /**
     * Only parses tags that style or insert text. Placeholder values are parsed too, and tags such as
     * {@code <selector>}, {@code <nbt>} and {@code <hover>} accept values that the server cannot encode,
     * which would disconnect everyone viewing the menu.
     */
    private static final MiniMessage MINI_MESSAGE = MiniMessage.builder()
            .tags(TagResolver.resolver(
                    StandardTags.color(),
                    StandardTags.decorations(),
                    StandardTags.gradient(),
                    StandardTags.rainbow(),
                    StandardTags.transition(),
                    StandardTags.font(),
                    StandardTags.reset(),
                    StandardTags.newline(),
                    StandardTags.keybind(),
                    StandardTags.translatable()
            ))
            .build();

    /** MiniMessage names for the color codes 0-9 and a-f, in code order. */
    private static final String[] COLOR_TAGS = {
            "black", "dark_blue", "dark_green", "dark_aqua", "dark_red", "dark_purple", "gold", "gray",
            "dark_gray", "blue", "green", "aqua", "red", "light_purple", "yellow", "white"
    };

    /** MiniMessage names for the format codes k-o, in code order. */
    private static final String[] DECORATION_TAGS = {"obfuscated", "bold", "strikethrough", "underlined", "italic"};

    private static final int SECTION_HEX_LENGTH = 14;

    /**
     * Translates the ampersand color codes like '&7' to their section symbol counterparts like '§7'.
     * <br>
     * It also translates hex colors like '&#aaFF00' to their section symbol counterparts like '§x§a§a§F§F§0§0'.
     *
     * @param input The string in which to translate the color codes.
     * @return The string with the translated colors.
     */
    @NotNull
    public static String legacyColor(@NotNull String input) {
        final Matcher matcher = HEX_PATTERN.matcher(input);
        final StringBuilder builder = new StringBuilder();

        while (matcher.find()) {
            final StringBuilder replacement = new StringBuilder().append(SECTION_CHAR).append('x');
            for (final char character : matcher.group(1).substring(1).toCharArray()) {
                replacement.append(SECTION_CHAR).append(character);
            }
            matcher.appendReplacement(builder, Matcher.quoteReplacement(replacement.toString()));
        }
        matcher.appendTail(builder);

        final char[] characters = builder.toString().toCharArray();
        for (int i = 0; i < characters.length - 1; i++) {
            if (characters[i] != '&' || COLOR_CODES.indexOf(characters[i + 1]) == -1) continue;
            characters[i] = SECTION_CHAR;
            characters[i + 1] = Character.toLowerCase(characters[i + 1]);
        }

        return new String(characters);
    }

    /**
     * Parses a configured string into a component. Section symbols already present in the input,
     * such as those produced by PlaceholderAPI, are honoured alongside the '&' codes.
     */
    @NotNull
    public static Component color(@NotNull final String input) {
        return SERIALIZER.deserialize(legacyColor(input));
    }

    /**
     * Parses a menu title, item name or lore line that may mix MiniMessage tags with legacy color codes.
     * Placeholder values are parsed for tags as well, so this is not used for chat messages.
     */
    @NotNull
    public static Component colorWithTags(@NotNull final String input) {
        return MINI_MESSAGE.deserialize(legacyToTags(legacyColor(input)));
    }

    /**
     * Replaces section symbol codes with MiniMessage tags. As in legacy text, a color code ends the
     * decorations set by earlier codes. Fonts and other MiniMessage tags stay active until {@code &r},
     * which closes every open tag.
     */
    @NotNull
    private static String legacyToTags(@NotNull final String input) {
        final StringBuilder builder = new StringBuilder(input.length());
        final boolean[] activeDecorations = new boolean[DECORATION_TAGS.length];

        int index = 0;
        while (index < input.length()) {
            final char current = input.charAt(index);
            if (current != SECTION_CHAR || index + 1 >= input.length()) {
                builder.append(current);
                index++;
                continue;
            }

            final char code = Character.toLowerCase(input.charAt(index + 1));
            final String hex = code == 'x' ? parseSectionHex(input, index) : null;
            final int color = Character.digit(code, 16);

            escapeTrailingBackslash(builder);
            if (hex != null || color != -1) {
                endDecorations(builder, activeDecorations);
                builder.append('<').append(hex != null ? hex : COLOR_TAGS[color]).append('>');
            } else if (code >= 'k' && code <= 'o') {
                activeDecorations[code - 'k'] = true;
                builder.append('<').append(DECORATION_TAGS[code - 'k']).append('>');
            } else if (code == 'r') {
                Arrays.fill(activeDecorations, false);
                builder.append("<reset>");
            }

            index += hex != null ? SECTION_HEX_LENGTH : 2;
        }

        return builder.toString();
    }

    /** Keeps a literal backslash before a color code from escaping the tag that replaces the code. */
    private static void escapeTrailingBackslash(@NotNull final StringBuilder builder) {
        int backslashes = 0;
        while (backslashes < builder.length() && builder.charAt(builder.length() - 1 - backslashes) == '\\') {
            backslashes++;
        }
        if (backslashes % 2 == 1) builder.append('\\');
    }

    private static void endDecorations(@NotNull final StringBuilder builder, final boolean[] activeDecorations) {
        for (int i = 0; i < activeDecorations.length; i++) {
            if (!activeDecorations[i]) continue;
            builder.append("<!").append(DECORATION_TAGS[i]).append('>');
            activeDecorations[i] = false;
        }
    }

    /**
     * Reads a hex color like '§x§a§a§F§F§0§0' as '#aaFF00', or returns {@code null} if it is malformed.
     */
    @Nullable
    private static String parseSectionHex(@NotNull final String input, final int start) {
        if (start + SECTION_HEX_LENGTH > input.length()) return null;

        final StringBuilder hex = new StringBuilder("#");
        for (int i = start + 2; i < start + SECTION_HEX_LENGTH; i += 2) {
            final char digit = input.charAt(i + 1);
            if (input.charAt(i) != SECTION_CHAR || Character.digit(digit, 16) == -1) return null;
            hex.append(digit);
        }
        return hex.toString();
    }

    /**
     * Parses item display name / lore text, including MiniMessage tags.
     *
     * @param suppressDefaultItalics when {@code true}, italics are turned off for any part of the
     *                               text that does not set them, so item text is non-italic unless
     *                               the author writes {@code &o} or {@code <italic>}. When {@code false} italics are
     *                               left untouched and the server's default applies. On 1.20.6
     *                               that renders unformatted text italic. See
     *                               {@code GeneralConfig#suppressDefaultItalics}.
     */
    @NotNull
    public static Component colorItemText(@NotNull final String input, final boolean suppressDefaultItalics) {
        final Component component = colorWithTags(input);
        return suppressDefaultItalics
                ? component.applyFallbackStyle(TextDecoration.ITALIC.withState(false))
                : component;
    }

    /**
     * Serializes a component back into a legacy section symbol string, for comparison against
     * configured values.
     */
    @NotNull
    public static String legacy(@Nullable final Component component) {
        return component == null ? "" : SERIALIZER.serialize(component);
    }

    @NotNull
    public static String replacePlaceholdersAndArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                                         final @Nullable Player player,
                                                         final boolean parsePlaceholdersInsideArguments,
                                                         final boolean parsePlaceholdersAfterArguments) {
        if (player == null) {
            return replaceArguments(input, arguments, null, parsePlaceholdersInsideArguments);
        }

        if (parsePlaceholdersAfterArguments) {
            return replacePlaceholders(replaceArguments(input, arguments, player, parsePlaceholdersInsideArguments), player);
        }

        return replaceArguments(replacePlaceholders(input, player), arguments, player, parsePlaceholdersInsideArguments);
    }

    @NotNull
    public static String replacePlaceholders(final @NotNull String input, final @NotNull Player player) {
        return PlaceholderAPI.setPlaceholders(player, input);
    }

    @NotNull
    public static String replaceArguments(@NotNull String input, final @Nullable Map<String, String> arguments,
                                          final @Nullable Player player, boolean parsePlaceholdersInsideArguments) {
        if (arguments == null || arguments.isEmpty()) {
            return input;
        }

        for (final Map.Entry<String, String> entry : arguments.entrySet()) {
            final String value = player != null && parsePlaceholdersInsideArguments
                    ? replacePlaceholders(entry.getValue(), player)
                    : entry.getValue();
            input = input.replace("{" + entry.getKey() + "}", value);
        }

        return input;
    }

    @Nullable
    public static Color parseRGBColor(@NotNull final String input) {
        final String[] parts = input.split(",");
        try {
            return Color.fromRGB(
                    Integer.parseInt(parts[0].trim()),
                    Integer.parseInt(parts[1].trim()),
                    Integer.parseInt(parts[2].trim())
            );
        } catch (final Exception exception) {
            return null;
        }
    }
}
