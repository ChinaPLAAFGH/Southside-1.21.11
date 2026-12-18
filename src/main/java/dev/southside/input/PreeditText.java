package dev.southside.input;

/** Uncommitted text, separate from the value of the focused control. Offsets are UTF-16 indices. */
public record PreeditText(String text, int caret, int selectionStart, int selectionEnd) {
    public PreeditText {
        caret = boundary(text, caret);
        selectionStart = boundary(text, selectionStart);
        selectionEnd = Math.max(selectionStart, boundary(text, selectionEnd));
    }

    private static int boundary(String text, int offset) {
        int index = Math.max(0, Math.min(text.length(), offset));
        if (index > 0 && index < text.length() && Character.isLowSurrogate(text.charAt(index))
                && Character.isHighSurrogate(text.charAt(index - 1))) {
            index--;
        }
        return index;
    }
}
