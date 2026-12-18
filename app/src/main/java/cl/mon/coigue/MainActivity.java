package cl.mon.coigue;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;

public class MainActivity extends Activity {
    static final int PUERTO = 8377;
    static final String BASE = "http://127.0.0.1:" + PUERTO + "/";
    static final String PERMISO = "com.termux.permission.RUN_COMMAND";
    static final String CASA = "/data/data/com.termux/files/home";
    static final int FONDO = Color.parseColor("#16201C");
    static final int TECLA = Color.parseColor("#24322C");
    static final int VERDE = Color.parseColor("#8FCB9B");
    static final int TEXTO = Color.parseColor("#E8EFEA");
    static final int PEDIR_ARCHIVO = 1, PEDIR_PERMISO = 2;

    private LinearLayout raiz, editor;
    private ScrollView inicio;
    private EditorWebView web;
    private TextView estado;
    private EditText campoClave;
    private Button bCtrl, bAlt, bShift;
    private SharedPreferences datos;
    private ValueCallback<Uri[]> archivos;
    private boolean conectando, abierto, claveProbada;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        datos = getSharedPreferences("coigue", MODE_PRIVATE);
        raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(FONDO);
        crearInicio();
        crearEditor();
        setContentView(raiz);
        recibirClave(getIntent());
        if (!datos.getString("clave", "").isEmpty()) conectar();
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        recibirClave(i);
    }

    /** El instalador de Termux manda la clave; tú la confirmas con "Guardar y abrir". */
    private void recibirClave(Intent i) {
        String c = i.getStringExtra("clave");
        if (c != null && !abierto) campoClave.setText(c);
    }

    // ---------- Pantalla de inicio ----------

    private void crearInicio() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(24), dp(40), dp(24), dp(24));
        col.addView(texto("Coigüe", 34, VERDE));
        col.addView(texto("VS Code en tu celular", 16, TEXTO));
        estado = texto("1. Ejecuta el instalador en Termux.\n"
                + "2. Pega aquí la clave que te muestra.", 16, TEXTO);
        estado.setPadding(0, dp(28), 0, dp(20));
        col.addView(estado);

        campoClave = new EditText(this);
        campoClave.setHint("Clave del instalador");
        campoClave.setTextColor(TEXTO);
        campoClave.setHintTextColor(Color.parseColor("#9DB0A5"));
        campoClave.setSingleLine(true);
        campoClave.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        campoClave.setText(datos.getString("clave", ""));
        col.addView(campoClave);

        col.addView(boton("Guardar y abrir", v -> {
            String c = campoClave.getText().toString().trim();
            if (c.isEmpty()) { aviso("Falta la clave"); return; }
            datos.edit().putString("clave", c).apply();
            claveProbada = false;
            conectar();
        }));
        col.addView(boton("Abrir Termux", v -> {
            Intent t = getPackageManager().getLaunchIntentForPackage("com.termux");
            if (t == null) abrirAfuera(Uri.parse("https://f-droid.org/packages/com.termux/"));
            else startActivity(t);
        }));
        inicio = new ScrollView(this);
        inicio.addView(col);
        raiz.addView(inicio, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void mostrarInicio(String mensaje) {
        conectando = false;
        abierto = false;
        estado.setText(mensaje);
        inicio.setVisibility(View.VISIBLE);
        editor.setVisibility(View.GONE);
    }

    // ---------- Conexión con el servidor ----------

    private void conectar() {
        if (conectando) return;
        conectando = true;
        estado.setText("Buscando el editor…");
        new Thread(() -> {
            if (responde()) { runOnUiThread(this::abrirEditor); return; }
            runOnUiThread(this::encenderServidor);
        }).start();
    }

    private boolean responde() {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(BASE + "healthz").openConnection();
            c.setConnectTimeout(1500);
            c.setReadTimeout(3000);
            return c.getResponseCode() == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void encenderServidor() {
        if (getPackageManager().getLaunchIntentForPackage("com.termux") == null) {
            mostrarInicio("Falta Termux. Instálalo desde F-Droid y después reinstala esta app, "
                    + "para que Android le permita comunicarse con Termux.");
            return;
        }
        if (checkSelfPermission(PERMISO) != PackageManager.PERMISSION_GRANTED) {
            conectando = false;
            requestPermissions(new String[]{PERMISO}, PEDIR_PERMISO);
            return;
        }
        try {
            Intent i = new Intent("com.termux.RUN_COMMAND");
            i.setClassName("com.termux", "com.termux.app.RunCommandService");
            i.putExtra("com.termux.RUN_COMMAND_PATH", CASA + "/.coigue/iniciar.sh");
            i.putExtra("com.termux.RUN_COMMAND_WORKDIR", CASA);
            i.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true);
            startForegroundService(i);
        } catch (RuntimeException e) {
            mostrarInicio("No pude encender el editor desde aquí.\nAbre Termux y escribe: coigue");
            return;
        }
        estado.setText("Encendiendo el editor… puede tardar hasta un minuto.");
        new Thread(() -> {
            for (int n = 0; n < 60; n++) {
                if (responde()) { runOnUiThread(this::abrirEditor); return; }
                try { Thread.sleep(1000); } catch (InterruptedException e) { return; }
            }
            runOnUiThread(() -> mostrarInicio("El editor no respondió.\n"
                    + "Abre Termux, escribe: coigue\ny vuelve a tocar «Guardar y abrir»."));
        }).start();
    }

    @Override
    public void onRequestPermissionsResult(int cod, String[] p, int[] r) {
        if (cod != PEDIR_PERMISO) return;
        if (r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) conectar();
        else mostrarInicio("Sin ese permiso no puedo encender el editor solo.\n"
                + "Puedes abrir Termux, escribir: coigue\ny volver aquí. Si nunca apareció "
                + "la pregunta, reinstala esta app con Termux ya instalado.");
    }

    private void abrirEditor() {
        if (isDestroyed()) return;
        conectando = false;
        abierto = true;
        inicio.setVisibility(View.GONE);
        editor.setVisibility(View.VISIBLE);
        web.loadUrl(BASE);
        web.requestFocus();
    }

    // ---------- Editor ----------

    private void crearEditor() {
        editor = new LinearLayout(this);
        editor.setOrientation(LinearLayout.VERTICAL);
        editor.setVisibility(View.GONE);
        web = new EditorWebView(this);
        web.setBackgroundColor(FONDO);
        web.setFocusableInTouchMode(true);
        web.alSoltarModificadores = this::pintarModificadores;
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        web.setWebViewClient(new Cliente());
        web.setWebChromeClient(new Ventanas());
        web.setDownloadListener((url, ua, disp, mime, largo) ->
                aviso("Tus archivos ya están en el celular: cópialos a /sdcard desde la terminal"));
        editor.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        editor.addView(crearBarra());
        raiz.addView(editor, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private View crearBarra() {
        final int C = KeyEvent.META_CTRL_ON | KeyEvent.META_CTRL_LEFT_ON;
        final int S = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON;
        LinearLayout acciones = fila();
        tecla(acciones, "☰", "Menú de la app", this::menu);
        tecla(acciones, "Comandos", null, () -> web.tecla(KeyEvent.KEYCODE_F1, 0));
        tecla(acciones, "Archivo", "Abrir archivo", () -> web.tecla(KeyEvent.KEYCODE_P, C));
        tecla(acciones, "Guardar", null, () -> web.tecla(KeyEvent.KEYCODE_S, C));
        tecla(acciones, "Pegar", null, this::pegar);
        tecla(acciones, "Deshacer", null, () -> web.tecla(KeyEvent.KEYCODE_Z, C));
        tecla(acciones, "Terminal", null, () -> web.tecla(KeyEvent.KEYCODE_GRAVE, C));
        tecla(acciones, "Buscar", "Buscar en el proyecto", () -> web.tecla(KeyEvent.KEYCODE_F, C | S));
        tecla(acciones, "Git", "Control de código fuente", () -> web.tecla(KeyEvent.KEYCODE_G, C | S));
        tecla(acciones, "Depurar", null, () -> web.tecla(KeyEvent.KEYCODE_F5, 0));

        LinearLayout teclas = fila();
        tecla(teclas, "Esc", null, () -> web.tecla(KeyEvent.KEYCODE_ESCAPE, 0));
        tecla(teclas, "Tab", null, () -> web.tecla(KeyEvent.KEYCODE_TAB, 0));
        bCtrl = tecla(teclas, "Ctrl", null, () -> { web.ctrl = !web.ctrl; pintarModificadores(); });
        bShift = tecla(teclas, "Shift", null, () -> { web.shift = !web.shift; pintarModificadores(); });
        bAlt = tecla(teclas, "Alt", null, () -> { web.alt = !web.alt; pintarModificadores(); });
        tecla(teclas, "←", "Izquierda", () -> web.tecla(KeyEvent.KEYCODE_DPAD_LEFT, 0));
        tecla(teclas, "↑", "Arriba", () -> web.tecla(KeyEvent.KEYCODE_DPAD_UP, 0));
        tecla(teclas, "↓", "Abajo", () -> web.tecla(KeyEvent.KEYCODE_DPAD_DOWN, 0));
        tecla(teclas, "→", "Derecha", () -> web.tecla(KeyEvent.KEYCODE_DPAD_RIGHT, 0));
        for (String x : new String[]{"{", "}", "(", ")", "[", "]", "<", ">", "/", "=", ":", ";",
                "\"", "'", "_", "-", "%", "|", "&", "$", "#"}) {
            tecla(teclas, x, null, () -> insertar(x));
        }
        LinearLayout barra = new LinearLayout(this);
        barra.setOrientation(LinearLayout.VERTICAL);
        barra.addView(deslizable(acciones));
        barra.addView(deslizable(teclas));
        return barra;
    }

    private void pintarModificadores() {
        pintar(bCtrl, web.ctrl);
        pintar(bAlt, web.alt);
        pintar(bShift, web.shift);
    }

    private void insertar(String t) {
        if (!web.insertar(t)) aviso("Toca primero dónde quieres escribir");
    }

    private void pegar() {
        ClipData clip = getSystemService(ClipboardManager.class).getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) { aviso("No hay nada copiado"); return; }
        insertar(clip.getItemAt(0).coerceToText(this).toString());
    }

    private void menu() {
        String[] op = {"Tamaño normal", "Más pequeño", "Muy pequeño", "Recargar editor", "Cambiar clave"};
        new AlertDialog.Builder(this).setItems(op, (d, n) -> {
            if (n < 3) {
                datos.edit().putInt("zoom", n).apply();
                aplicarTamano();
            } else if (n == 3) {
                web.reload();
            } else {
                mostrarInicio("Escribe la clave. La ves en Termux con:\ncat ~/.coigue/clave");
            }
        }).show();
    }

    /** Agranda el ancho virtual de la página, así cabe más código en pantalla. */
    private void aplicarTamano() {
        int n = datos.getInt("zoom", 0);
        String ancho = n == 0 ? "device-width"
                : String.valueOf(Math.round(getResources().getConfiguration().screenWidthDp * (n == 1 ? 1.25 : 1.6)));
        web.evaluateJavascript("(function(){var m=document.querySelector('meta[name=viewport]');"
                + "if(m)m.content='width=" + ancho + ", user-scalable=no';})()", null);
    }

    private class Cliente extends WebViewClient {
        @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!r.isForMainFrame() || esEditor(u)) return false;
            abrirAfuera(u);
            return true;
        }
        @Override public void onPageFinished(WebView v, String url) {
            Uri u = Uri.parse(url);
            if (!esEditor(u)) return;
            aplicarTamano();
            if (u.getPath() == null || !u.getPath().startsWith("/login")) {
                claveProbada = false;
                return;
            }
            // Un solo intento: code-server bloquea tras varias claves erradas.
            String entrar = claveProbada ? "" : "var i=document.querySelector('input[type=password]');"
                    + "if(i){i.value=" + JSONObject.quote(datos.getString("clave", ""))
                    + ";i.form.submit();}";
            claveProbada = true;
            v.evaluateJavascript("(function(){if(document.querySelector('.error'))return true;"
                    + entrar + "return false;})()", r -> {
                if ("true".equals(r)) mostrarInicio("La clave no funcionó. Mírala en Termux con:\ncat ~/.coigue/clave");
            });
        }
        @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
            recreate();
            return true;
        }
    }

    private class Ventanas extends WebChromeClient {
        /** Enlaces nuevos (login de Claude, vista previa de Django…) van al navegador. */
        @Override public boolean onCreateWindow(WebView v, boolean dialogo, boolean gesto, Message m) {
            WebView temporal = new WebView(MainActivity.this);
            temporal.setWebViewClient(new WebViewClient() {
                private boolean listo;
                private void salir(WebView w, Uri u) {
                    if (listo || "about".equals(u.getScheme())) return;
                    listo = true;
                    abrirAfuera(u);
                    w.post(w::destroy);
                }
                @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                    salir(w, r.getUrl());
                    return true;
                }
                @Override public void onPageStarted(WebView w, String url, Bitmap icono) {
                    salir(w, Uri.parse(url));
                }
            });
            ((WebView.WebViewTransport) m.obj).setWebView(temporal);
            m.sendToTarget();
            return true;
        }
        @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
            if (archivos != null) archivos.onReceiveValue(null);
            archivos = cb;
            try {
                startActivityForResult(p.createIntent(), PEDIR_ARCHIVO);
            } catch (ActivityNotFoundException e) {
                archivos = null;
                return false;
            }
            return true;
        }
    }

    @Override
    protected void onActivityResult(int cod, int res, Intent d) {
        super.onActivityResult(cod, res, d);
        if (cod != PEDIR_ARCHIVO || archivos == null) return;
        archivos.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, d));
        archivos = null;
    }

    private static boolean esEditor(Uri u) {
        return "http".equals(u.getScheme()) && "127.0.0.1".equals(u.getHost()) && u.getPort() == PUERTO;
    }

    private void abrirAfuera(Uri u) {
        String e = u.getScheme();
        if (!"http".equals(e) && !"https".equals(e) && !"mailto".equals(e)) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (ActivityNotFoundException x) {
            aviso("No hay una app para abrir ese enlace");
        }
    }

    /** Atrás minimiza en vez de cerrar, para no perder lo que tienes abierto. */
    @Override public void onBackPressed() { moveTaskToBack(true); }

    @Override protected void onDestroy() {
        raiz.removeAllViews();
        web.destroy();
        super.onDestroy();
    }

    // ---------- Piezas de interfaz ----------

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void aviso(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private TextView texto(String t, int tam, int color) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(tam);
        v.setTextColor(color);
        v.setTextIsSelectable(true);
        return v;
    }

    private Button boton(String t, View.OnClickListener l) {
        Button b = new Button(this, null, 0);
        b.setText(t);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setClickable(true);
        pintar(b, true);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(12);
        b.setLayoutParams(p);
        return b;
    }

    private LinearLayout fila() {
        LinearLayout f = new LinearLayout(this);
        f.setPadding(dp(4), dp(2), dp(4), dp(2));
        return f;
    }

    private View deslizable(View v) {
        HorizontalScrollView h = new HorizontalScrollView(this);
        h.setHorizontalScrollBarEnabled(false);
        h.setFocusable(false);
        h.addView(v);
        return h;
    }

    private Button tecla(LinearLayout fila, String t, String descripcion, Runnable r) {
        Button b = new Button(this, null, 0);
        b.setText(t);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(12), 0, dp(12), 0);
        b.setMinWidth(dp(44));
        b.setFocusable(false); // así no se esconde el teclado
        if (descripcion != null) b.setContentDescription(descripcion);
        pintar(b, false);
        b.setOnClickListener(v -> r.run());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
        p.setMargins(dp(2), dp(2), dp(2), dp(2));
        fila.addView(b, p);
        return b;
    }

    private void pintar(Button b, boolean activo) {
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(8));
        g.setColor(activo ? VERDE : TECLA);
        b.setBackground(g);
        b.setTextColor(activo ? FONDO : TEXTO);
    }
}
