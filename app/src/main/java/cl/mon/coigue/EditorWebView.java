package cl.mon.coigue;

import android.content.Context;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputType;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.webkit.WebView;

/** WebView que entiende Ctrl/Alt/Shift "pegajosos" combinados con el teclado táctil. */
public class EditorWebView extends WebView {
    // El teclado de Android puede llamar desde otro hilo: por eso son volatile.
    volatile boolean ctrl, alt, shift;
    Runnable alSoltarModificadores = () -> { };
    private volatile InputConnection conexion;

    public EditorWebView(Context c) { super(c); }

    @Override
    public InputConnection onCreateInputConnection(EditorInfo info) {
        InputConnection original = super.onCreateInputConnection(info);
        if (original == null) { conexion = null; return null; }
        // Evita autocorrección y texto predictivo, que estropean el código.
        if ((info.inputType & InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_TEXT) {
            info.inputType |= InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;
        }
        conexion = original;
        return new InputConnectionWrapper(original, true) {
            @Override public boolean commitText(CharSequence t, int pos) {
                return atajo(t) || super.commitText(t, pos);
            }
            @Override public boolean setComposingText(CharSequence t, int pos) {
                return atajo(t) || super.setComposingText(t, pos);
            }
        };
    }

    /** Con Ctrl o Alt activos, convierte la letra escrita en un atajo. */
    private boolean atajo(CharSequence t) {
        if (!(ctrl || alt) || t == null || t.length() != 1) return false;
        KeyEvent[] ev = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
                .getEvents(new char[]{Character.toLowerCase(t.charAt(0))});
        if (ev == null) return false;
        int codigo = 0;
        for (KeyEvent e : ev) if (!KeyEvent.isModifierKey(e.getKeyCode())) codigo = e.getKeyCode();
        if (codigo == 0) return false;
        final int c = codigo;
        post(() -> tecla(c, 0));
        return true;
    }

    /** Envía una tecla sumando los modificadores activos y luego los suelta. */
    void tecla(int codigo, int meta) {
        if (ctrl) meta |= KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        if (alt) meta |= KeyEvent.META_ALT_ON | KeyEvent.META_ALT_LEFT_ON;
        if (shift) meta |= KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        long t = SystemClock.uptimeMillis();
        dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, codigo, 0, meta));
        dispatchKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, codigo, 0, meta));
        ctrl = alt = shift = false;
        alSoltarModificadores.run();
    }

    /** Inserta texto donde está el cursor (editor o terminal). Falso si no hay cursor. */
    boolean insertar(String texto) {
        InputConnection ic = conexion;
        if (ic == null) return false;
        Handler h = ic.getHandler();
        Runnable r = () -> ic.commitText(texto, 1);
        if (h != null) h.post(r); else r.run();
        return true;
    }
}
