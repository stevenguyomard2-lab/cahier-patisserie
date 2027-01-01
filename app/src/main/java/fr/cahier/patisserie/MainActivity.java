package fr.cahier.patisserie;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/** Affiche le cahier (assets/index.html) et lui donne l'enregistrement, les minuteurs et les sauvegardes. */
public class MainActivity extends Activity {
    private static final String PAGE = "file:///android_asset/index.html";
    private static final int EXPORTER = 1;
    private static final int IMPORTER = 2;
    private WebView web;
    private String aExporter;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !r.getUrl().toString().startsWith(PAGE);
            }
        });
        web.addJavascriptInterface(new Pont(), "Natif");
        setContentView(web);
        if (etat == null || web.restoreState(etat) == null) web.loadUrl(PAGE);
    }

    @Override
    protected void onSaveInstanceState(Bundle etat) {
        super.onSaveInstanceState(etat);
        web.saveState(etat);
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int demande, int resultat, Intent i) {
        super.onActivityResult(demande, resultat, i);
        if (resultat != RESULT_OK || i == null || i.getData() == null) return;
        Uri u = i.getData();
        try {
            if (demande == EXPORTER && aExporter != null) {
                try (OutputStream o = getContentResolver().openOutputStream(u)) {
                    if (o == null) throw new IOException();
                    o.write(aExporter.getBytes(StandardCharsets.UTF_8));
                }
                aExporter = null;
                dire("Sauvegarde enregistrée");
            } else if (demande == IMPORTER) {
                String texte;
                try (InputStream in = getContentResolver().openInputStream(u)) {
                    if (in == null) throw new IOException();
                    texte = lire(in);
                }
                web.evaluateJavascript("restaurer(" + JSONObject.quote(texte) + ")", null);
            }
        } catch (IOException | SecurityException e) {
            dire("Le fichier n'a pas pu être lu ou écrit");
        }
    }

    private void dire(String t) {
        Toast.makeText(this, t, Toast.LENGTH_LONG).show();
    }

    private static String lire(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] t = new byte[8192];
        for (int n; (n = in.read(t)) > 0; ) b.write(t, 0, n);
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Fonctions appelées par la page. */
    private class Pont {
        private final AtomicFile fichier = new AtomicFile(new File(getFilesDir(), "cahier.json"));

        /** Contenu enregistré, "" s'il n'y a encore rien, null si la lecture échoue. */
        @JavascriptInterface
        public synchronized String charger() {
            if (!fichier.getBaseFile().exists()) return "";
            try (InputStream in = fichier.openRead()) {
                return lire(in);
            } catch (IOException e) {
                return null;
            }
        }

        @JavascriptInterface
        public synchronized boolean enregistrer(String json) {
            FileOutputStream o = null;
            try {
                o = fichier.startWrite();
                o.write(json.getBytes(StandardCharsets.UTF_8));
                fichier.finishWrite(o);
                return true;
            } catch (IOException e) {
                if (o != null) fichier.failWrite(o);
                return false;
            }
        }

        @JavascriptInterface
        public void minuteurs(String json) {
            TimerReceiver.synchroniser(MainActivity.this, json);
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && !"[]".equals(json)
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 3);
                }
            });
        }

        @JavascriptInterface
        public boolean sonne() {
            return TimerReceiver.autorise(MainActivity.this);
        }

        @JavascriptInterface
        public void ecranAllume(boolean oui) {
            runOnUiThread(() -> {
                if (oui) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void exporter(String nom, String json) {
            runOnUiThread(() -> {
                aExporter = json;
                ouvrir(new Intent(Intent.ACTION_CREATE_DOCUMENT).putExtra(Intent.EXTRA_TITLE, nom), "application/json", EXPORTER);
            });
        }

        @JavascriptInterface
        public void importer() {
            runOnUiThread(() -> ouvrir(new Intent(Intent.ACTION_OPEN_DOCUMENT), "*/*", IMPORTER));
        }

        private void ouvrir(Intent i, String type, int demande) {
            try {
                startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE).setType(type), demande);
            } catch (android.content.ActivityNotFoundException e) {
                dire("Aucune application de fichiers sur ce téléphone");
            }
        }
    }
}
