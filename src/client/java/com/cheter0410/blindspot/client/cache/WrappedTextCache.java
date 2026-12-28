package com.cheter0410.blindspot.client.cache;

import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * A text wrapped into lines, valid as long as the text, width, font and language are the same. The lines are
 * {@code null} if the text can change on its own, see {@link #isFixed}.
 */
public record WrappedTextCache(FormattedText text, int width, Font font, int fontVersion, Language language, List<FormattedCharSequence> lines) {

    public boolean isValidFor(FormattedText text, int width, Font font, int fontVersion, Language language) {
        return this.text == text && this.width == width && this.font == font && this.fontVersion == fontVersion && this.language == language;
    }

    /**
     * Whether a component only consists of literal and translated text. Others can change without a new component,
     * for example the name of a key when it is bound to another one.
     */
    public static boolean isFixed(FormattedText text) {
        if (!(text instanceof Component component)) {
            return false;
        }
        ComponentContents contents = component.getContents();
        if (contents instanceof TranslatableContents translatable) {
            for (Object arg : translatable.getArgs()) {
                if (arg instanceof Component argument && !isFixed(argument)) {
                    return false;
                }
            }
        } else if (!(contents instanceof PlainTextContents)) {
            return false;
        }
        for (Component sibling : component.getSiblings()) {
            if (!isFixed(sibling)) {
                return false;
            }
        }
        return true;
    }

    /** The lines as styled characters, which unlike the lines themselves can be compared. Only for the cache verification. */
    public static List<List<StyledChar>> characters(List<FormattedCharSequence> lines) {
        List<List<StyledChar>> result = new ArrayList<>();
        for (FormattedCharSequence line : lines) {
            List<StyledChar> characters = new ArrayList<>();
            line.accept((position, style, codepoint) -> characters.add(new StyledChar(position, style, codepoint)));
            result.add(characters);
        }
        return result;
    }

    public record StyledChar(int position, Style style, int codepoint) {
    }
}
