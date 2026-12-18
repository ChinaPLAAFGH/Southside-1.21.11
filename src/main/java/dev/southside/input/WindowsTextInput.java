package dev.southside.input;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.BaseTSD.DWORD_PTR;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.win32.StdCallLibrary;
import dev.southside.Southside;
import java.nio.charset.StandardCharsets;
import org.lwjgl.glfw.GLFWNativeWin32;

/** Windows adapter for the text-input lifecycle used by Minecraft 26.4 Snapshot 6. */
public final class WindowsTextInput implements AutoCloseable {
    private static final int WM_KILLFOCUS = 0x0008;
    private static final int WM_NCDESTROY = 0x0082;
    private static final int WM_KEYDOWN = 0x0100;
    private static final int WM_KEYUP = 0x0101;
    private static final int WM_CHAR = 0x0102;
    private static final int WM_IME_STARTCOMPOSITION = 0x010D;
    private static final int WM_IME_ENDCOMPOSITION = 0x010E;
    private static final int WM_IME_COMPOSITION = 0x010F;
    private static final int WM_IME_SETCONTEXT = 0x0281;
    private static final int WM_IME_CHAR = 0x0286;
    private static final int GCS_COMPSTR = 0x0008;
    private static final int GCS_COMPATTR = 0x0010;
    private static final int GCS_CURSORPOS = 0x0080;
    private static final int GCS_RESULTSTR = 0x0800;
    private static final ULONG_PTR SUBCLASS_ID = new ULONG_PTR(0x5353494D);
    private static final LRESULT HANDLED = new LRESULT(0);

    private final TextInputManager manager;
    private final HWND window;
    private final Imm32 imm = Native.load("imm32", Imm32.class);
    private final ComCtl32 controls = Native.load("comctl32", ComCtl32.class);
    private final User32 user = Native.load("user32", User32.class);
    // Keep a strong reference for the entire native subclass lifetime.
    private final SubclassProc callback = this::windowProcedure;
    private final Pointer originalContext;
    private final Pointer inputContext;
    private final boolean ownsContext;
    private boolean installed;
    private boolean managed;
    private boolean textInputEnabled;
    private boolean composing;
    private boolean suppressEnter;
    private boolean suppressEscape;
    private boolean failed;

    WindowsTextInput(long glfwWindow, TextInputManager manager) {
        this.manager = manager;
        window = new HWND(new Pointer(GLFWNativeWin32.glfwGetWin32Window(glfwWindow)));
        originalContext = imm.ImmGetContext(window);
        if (originalContext != null) {
            imm.ImmReleaseContext(window, originalContext);
        }
        ownsContext = originalContext == null;
        inputContext = ownsContext ? imm.ImmCreateContext() : originalContext;
        if (inputContext == null) {
            throw new IllegalStateException("Could not create an IME input context");
        }
        installed = controls.SetWindowSubclass(window, callback, SUBCLASS_ID, new DWORD_PTR(0));
        if (!installed) {
            if (ownsContext) imm.ImmDestroyContext(inputContext);
            throw new IllegalStateException("Could not attach the IME window handler");
        }
    }

    boolean isAvailable() {
        return installed && !failed;
    }

    void manage() {
        if (managed || !isAvailable()) return;
        managed = true;
        textInputEnabled = false;
        imm.ImmAssociateContext(window, null);
    }

    void start() {
        if (!managed || textInputEnabled || !isAvailable()) return;
        textInputEnabled = true;
        suppressEnter = pressed(0x0D);
        suppressEscape = pressed(0x1B);
        imm.ImmAssociateContext(window, inputContext);
        clearComposition();
    }

    void stop() {
        if (!managed || !textInputEnabled) return;
        clearComposition();
        textInputEnabled = false;
        imm.ImmAssociateContext(window, null);
    }

    void restore() {
        if (!managed) return;
        clearComposition();
        textInputEnabled = false;
        managed = false;
        imm.ImmAssociateContext(window, originalContext);
    }

    void clearComposition() {
        composing = false;
        if (textInputEnabled) {
            imm.ImmNotifyIME(inputContext, 0x0015, 0x0004, 0); // NI_COMPOSITIONSTR / CPS_CANCEL
        }
        manager.preedit(null);
    }

    void setArea(int left, int top, int right, int bottom) {
        if (!textInputEnabled || !isAvailable()) return;
        CandidateForm candidate = new CandidateForm();
        candidate.style = 0x0080; // CFS_EXCLUDE: do not cover the preedit/caret rectangle.
        candidate.position.x = left;
        candidate.position.y = bottom;
        candidate.area.left = left;
        candidate.area.top = top;
        candidate.area.right = Math.max(left + 1, right);
        candidate.area.bottom = Math.max(top + 1, bottom);
        imm.ImmSetCandidateWindow(inputContext, candidate);
        CompositionForm composition = new CompositionForm();
        composition.style = 0x0002; // CFS_POINT, also used by TSF's IMM compatibility layer.
        composition.position.x = left;
        composition.position.y = top;
        imm.ImmSetCompositionWindow(inputContext, composition);
    }

    private LRESULT windowProcedure(HWND hwnd, int message, WPARAM wParam, LPARAM lParam,
                                    ULONG_PTR subclassId, DWORD_PTR reference) {
        try {
            if (message == WM_NCDESTROY) {
                close();
            } else if (message == WM_KILLFOCUS) {
                manager.suspendTextInput();
            } else if (managed && textInputEnabled && !failed) {
                switch (message) {
                    case WM_IME_SETCONTEXT:
                        // Render preedit ourselves; keep the system's candidate window.
                        return controls.DefSubclassProc(hwnd, message, wParam,
                                new LPARAM(lParam.longValue() & ~0x80000000L));
                    case WM_IME_STARTCOMPOSITION:
                        composing = true;
                        return HANDLED;
                    case WM_IME_ENDCOMPOSITION:
                        suppressEnter |= pressed(0x0D);
                        suppressEscape |= pressed(0x1B);
                        composing = false;
                        manager.preedit(null);
                        return HANDLED;
                    case WM_IME_COMPOSITION:
                        onComposition(lParam.intValue());
                        return HANDLED;
                    case WM_IME_CHAR:
                        // The result string was already delivered once from WM_IME_COMPOSITION.
                        return HANDLED;
                    case WM_CHAR:
                        if (composing || wParam.intValue() == 0x0D && suppressEnter) return HANDLED;
                        break;
                    case WM_KEYDOWN:
                        int key = wParam.intValue();
                        if (key == 0x0D && (composing || suppressEnter)) {
                            suppressEnter = true;
                            return HANDLED;
                        }
                        if (key == 0x1B && (composing || suppressEscape)) {
                            suppressEscape = true;
                            return HANDLED;
                        }
                        if (composing && (key == 0x08 || key == 0x09 || key == 0x2E
                                || key >= 0x21 && key <= 0x28)) return HANDLED;
                        break;
                    case WM_KEYUP:
                        if (wParam.intValue() == 0x0D) suppressEnter = false;
                        if (wParam.intValue() == 0x1B) suppressEscape = false;
                        break;
                    default:
                        break;
                }
            }
        } catch (Throwable exception) {
            failed = true;
            // Never let a Java exception cross the native window callback boundary.
            try {
                restore();
            } catch (Throwable ignored) {
            }
            Southside.LOGGER.warn("IME integration disabled after a window callback failure", exception);
        }
        return controls.DefSubclassProc(hwnd, message, wParam, lParam);
    }

    private boolean pressed(int key) {
        return (user.GetKeyState(key) & 0x8000) != 0;
    }

    private void onComposition(int flags) {
        if ((flags & GCS_RESULTSTR) != 0) {
            suppressEnter |= pressed(0x0D);
            manager.preedit(null);
            manager.commit(readString(GCS_RESULTSTR));
        }
        if ((flags & (GCS_COMPSTR | GCS_COMPATTR | GCS_CURSORPOS)) != 0) {
            String text = readString(GCS_COMPSTR);
            composing = !text.isEmpty();
            if (!composing) {
                manager.preedit(null);
                return;
            }
            int caret = imm.ImmGetCompositionStringW(inputContext, GCS_CURSORPOS, null, 0);
            byte[] attributes = readBytes(GCS_COMPATTR);
            int start = -1;
            int end = -1;
            for (int i = 0; i < Math.min(text.length(), attributes.length); i++) {
                if (attributes[i] == 1 || attributes[i] == 3) {
                    if (start < 0) start = i;
                    end = i + 1;
                }
            }
            manager.preedit(new PreeditText(text, caret, Math.max(0, start), Math.max(0, end)));
        } else if (flags == 0 || (flags & GCS_RESULTSTR) != 0) {
            composing = false;
            manager.preedit(null);
        }
    }

    private String readString(int kind) {
        return new String(readBytes(kind), StandardCharsets.UTF_16LE);
    }

    private byte[] readBytes(int kind) {
        int length = imm.ImmGetCompositionStringW(inputContext, kind, null, 0);
        if (length <= 0 || length > 65536) return new byte[0];
        try (Memory memory = new Memory(length)) {
            int copied = imm.ImmGetCompositionStringW(inputContext, kind, memory, length);
            return copied <= 0 ? new byte[0] : memory.getByteArray(0, Math.min(copied, length));
        }
    }

    @Override
    public void close() {
        if (!installed) return;
        restore();
        if (controls.RemoveWindowSubclass(window, callback, SUBCLASS_ID)) {
            installed = false;
            if (ownsContext) imm.ImmDestroyContext(inputContext);
        }
    }

    public interface Imm32 extends StdCallLibrary {
        Pointer ImmGetContext(HWND window);
        boolean ImmReleaseContext(HWND window, Pointer context);
        Pointer ImmCreateContext();
        boolean ImmDestroyContext(Pointer context);
        Pointer ImmAssociateContext(HWND window, Pointer context);
        boolean ImmNotifyIME(Pointer context, int action, int index, int value);
        int ImmGetCompositionStringW(Pointer context, int kind, Pointer buffer, int length);
        boolean ImmSetCandidateWindow(Pointer context, CandidateForm form);
        boolean ImmSetCompositionWindow(Pointer context, CompositionForm form);
    }

    public interface ComCtl32 extends StdCallLibrary {
        boolean SetWindowSubclass(HWND window, SubclassProc callback, ULONG_PTR id, DWORD_PTR data);
        boolean RemoveWindowSubclass(HWND window, SubclassProc callback, ULONG_PTR id);
        LRESULT DefSubclassProc(HWND window, int message, WPARAM wParam, LPARAM lParam);
    }

    public interface User32 extends StdCallLibrary {
        short GetKeyState(int key);
    }

    public interface SubclassProc extends StdCallLibrary.StdCallCallback {
        LRESULT callback(HWND window, int message, WPARAM wParam, LPARAM lParam, ULONG_PTR id, DWORD_PTR data);
    }

    @Structure.FieldOrder({"x", "y"})
    public static class Point extends Structure {
        public int x;
        public int y;
    }

    @Structure.FieldOrder({"left", "top", "right", "bottom"})
    public static class Rect extends Structure {
        public int left;
        public int top;
        public int right;
        public int bottom;
    }

    @Structure.FieldOrder({"index", "style", "position", "area"})
    public static class CandidateForm extends Structure {
        public int index;
        public int style;
        public Point position = new Point();
        public Rect area = new Rect();
    }

    @Structure.FieldOrder({"style", "position", "area"})
    public static class CompositionForm extends Structure {
        public int style;
        public Point position = new Point();
        public Rect area = new Rect();
    }
}
