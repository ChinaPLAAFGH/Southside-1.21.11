package dev.southside.input;

public interface TextInputTarget {
    void commitText(String text);

    default void releaseTextInputFocus() {
    }
}
