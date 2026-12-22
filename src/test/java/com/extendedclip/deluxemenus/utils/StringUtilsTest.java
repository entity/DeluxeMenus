package com.extendedclip.deluxemenus.utils;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StringUtilsTest {

    private static final Key SMALL = Key.key("content", "small");

    /** Style of the text run containing {@code text}, with inherited styles applied. */
    private static Style styleOf(final Component component, final String text) {
        final Style style = find(component, Style.empty(), text);
        if (style == null) throw new AssertionError("'" + text + "' not found in " + component);
        return style;
    }

    private static Style find(final Component component, final Style inherited, final String text) {
        final Style style = component.style().merge(inherited, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        if (component instanceof net.kyori.adventure.text.TextComponent run && run.content().contains(text)) return style;
        for (final Component child : component.children()) {
            final Style found = find(child, style, text);
            if (found != null) return found;
        }
        return null;
    }

    @Test
    void legacyColorKeepsFontAndEndsEarlierBold() {
        final Component text = StringUtils.colorWithTags("&c&l✘ <font:content:small>&cLocked");

        assertEquals(TextDecoration.State.TRUE, styleOf(text, "✘").decoration(TextDecoration.BOLD));
        final Style locked = styleOf(text, "Locked");
        assertEquals(SMALL, locked.font());
        assertEquals(NamedTextColor.RED, locked.color());
        assertEquals(TextDecoration.State.FALSE, locked.decoration(TextDecoration.BOLD));
    }

    @Test
    void parsesEveryLegacyColorLikeTheLegacyParser() {
        for (final char code : "0123456789abcdefABCDEF".toCharArray()) {
            final String input = "&" + code + "text";
            assertEquals(styleOf(StringUtils.color(input), "text"), styleOf(StringUtils.colorWithTags(input), "text"), input);
        }
    }

    @Test
    void parsesEveryLegacyDecorationLikeTheLegacyParser() {
        for (final char code : "klmnoKLMNO".toCharArray()) {
            final String input = "&" + code + "text";
            assertEquals(styleOf(StringUtils.color(input), "text"), styleOf(StringUtils.colorWithTags(input), "text"), input);
        }
    }

    @Test
    void parsesHexFromConfigAndPlaceholders() {
        assertEquals(TextColor.color(0xFFB329), styleOf(StringUtils.colorWithTags("&#FFB329Orange"), "Orange").color());
        assertEquals(TextColor.color(0xFFB329), styleOf(StringUtils.colorWithTags("§x§F§F§B§3§2§9Orange"), "Orange").color());
        assertEquals(TextColor.color(0xFFB329), styleOf(StringUtils.colorWithTags("<#FFB329>Orange"), "Orange").color());
    }

    @Test
    void resetClearsColorDecorationAndFont() {
        assertEquals(Style.empty(), styleOf(StringUtils.colorWithTags("&a&l<font:content:small>one&rtwo"), "two"));
    }

    @Test
    void unknownTagsStayAsText() {
        assertEquals(Component.text("/pay <player> <amount>"), StringUtils.colorWithTags("/pay <player> <amount>"));
    }

    @Test
    void tagsThatCanBreakTheMenuPacketStayAsText() {
        for (final String input : new String[]{
                "<selector:'@zzz['>", "<nbt:entity:'@zzz[':a>", "<nbt:storage:foo:'a[['>", "<score:a:b>",
                "<hover:show_item:foo>x", "<click:open_file:foo>x", "<insertion:foo>x"
        }) {
            assertEquals(Component.text(input), StringUtils.colorWithTags(input), input);
        }
    }

    @Test
    void backslashBeforeLegacyCodeStaysAsText() {
        final Component text = StringUtils.colorWithTags("&8C:\\&aFoo");

        assertEquals(NamedTextColor.DARK_GRAY, styleOf(text, "C:\\").color());
        assertEquals(NamedTextColor.GREEN, styleOf(text, "Foo").color());
        assertEquals("C:\\Foo", PlainTextComponentSerializer.plainText().serialize(text));
    }

    @Test
    void parsesGradientKeybindAndTranslatableTags() {
        assertEquals(NamedTextColor.RED, styleOf(StringUtils.colorWithTags("<gradient:red:blue>ab</gradient>"), "a").color());
        assertEquals(Component.keybind("key.jump"), StringUtils.colorWithTags("<key:key.jump>"));
        assertEquals(Component.translatable("block.minecraft.stone"), StringUtils.colorWithTags("<lang:block.minecraft.stone>"));
    }

    @Test
    void itemTextIsOnlyItalicWhenRequested() {
        assertEquals(TextDecoration.State.FALSE, styleOf(StringUtils.colorItemText("<white>plain", true), "plain").decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.TRUE, styleOf(StringUtils.colorItemText("<italic>slanted", true), "slanted").decoration(TextDecoration.ITALIC));
        assertEquals(TextDecoration.State.NOT_SET, styleOf(StringUtils.colorItemText("<white>plain", false), "plain").decoration(TextDecoration.ITALIC));
    }

    @Test
    void chatTextDoesNotParseTags() {
        assertEquals(Component.text("<red>hello"), StringUtils.color("<red>hello"));
    }
}
