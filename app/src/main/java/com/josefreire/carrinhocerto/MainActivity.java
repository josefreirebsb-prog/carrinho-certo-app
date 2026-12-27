package com.josefreire.carrinhocerto;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.core.content.FileProvider;

import com.google.android.gms.tasks.Task;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;

import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;

/**
 * Carrinho Certo — Activity única com WebView local (assets/index.html).
 *
 * Ponte JS (window.AndroidBridge):
 *  - scanBarcode()        -> window.onBarcode(codigo) / window.onBridgeError(msg)
 *  - ocrImage(finalidade) -> window.onOcrText(finalidade, texto) / onBridgeError
 *  - shareText(texto)     -> menu de compartilhamento do Android (WhatsApp, e-mail...)
 *  - openUrl(url)         -> abre no navegador
 *  - appVersion()         -> "0.7.6"
 *
 * Nenhuma chave de API: código de barras e OCR rodam no aparelho (ML Kit /
 * Play Services). Cancelamento e erro sempre voltam para o JS, nunca travam.
 */
public class MainActivity extends Activity {

    private static final int REQ_FOTO = 1001;
    private static final int REQ_GALERIA = 1002;
    private static final int REQ_DOC = 1003;

    private WebView webView;
    private String ocrPurpose = "";
    private File photoFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage dos dados do app
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        setContentView(webView);

        webView.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        // Deixa o JS fechar folha/aba primeiro; se ele não tratar, sai do app.
        webView.evaluateJavascript(
                "(window.onAndroidBack && window.onAndroidBack()) ? '1' : '0'",
                value -> {
                    if (!"\"1\"".equals(value)) {
                        finish();
                    }
                });
    }

    private void js(String script) {
        runOnUiThread(() -> webView.evaluateJavascript(script, null));
    }

    private void jsCall(String fn, String... args) {
        StringBuilder sb = new StringBuilder("window.").append(fn).append(" && window.").append(fn).append("(");
        for (int i = 0; i < args.length; i++) {
            if (i > 0) sb.append(",");
            sb.append(JSONObject.quote(args[i] == null ? "" : args[i]));
        }
        sb.append(")");
        js(sb.toString());
    }

    private void bridgeError(String msg) {
        jsCall("onBridgeError", msg);
    }

    // ---------- Código de barras (ML Kit Code Scanner, sem permissão de câmera) ----------

    private void startBarcodeScan() {
        try {
            Task<Barcode> task = GmsBarcodeScanning.getClient(this).startScan();
            task.addOnSuccessListener(barcode -> {
                String code = barcode.getRawValue();
                if (code == null || code.isEmpty()) {
                    bridgeError("Não consegui ler o código. Tente de novo ou digite o produto.");
                } else {
                    jsCall("onBarcode", code);
                }
            });
            task.addOnCanceledListener(() -> bridgeError("Leitura cancelada."));
            task.addOnFailureListener(e ->
                    bridgeError("Não consegui abrir o leitor de código de barras. " +
                            "Confira se o Google Play Services está atualizado, ou digite o produto."));
        } catch (Exception e) {
            bridgeError("Leitor de código de barras indisponível neste aparelho. Digite o produto.");
        }
    }

    // ---------- Foto / galeria + OCR no aparelho ----------

    private void startOcr(String purpose) {
        ocrPurpose = purpose == null ? "" : purpose;
        try {
            GmsDocumentScannerOptions options = new GmsDocumentScannerOptions.Builder()
                    .setGalleryImportAllowed(true)
                    .setPageLimit(1)
                    .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                    .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                    .build();
            GmsDocumentScanner scanner = GmsDocumentScanning.getClient(options);
            scanner.getStartScanIntent(this)
                    .addOnSuccessListener(intentSender -> {
                        try {
                            startIntentSenderForResult(intentSender, REQ_DOC, null, 0, 0, 0);
                        } catch (Exception e) {
                            startCameraIntent();
                        }
                    })
                    .addOnFailureListener(e -> startCameraIntent());
        } catch (Exception e) {
            startCameraIntent();
        }
    }

    private void startCameraIntent() {
        try {
            File dir = new File(getExternalCacheDir(), "fotos");
            if (!dir.exists()) dir.mkdirs();
            photoFile = new File(dir, "foto_" + System.currentTimeMillis() + ".jpg");
            Uri photoUri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", photoFile);
            Intent camera = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            camera.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            camera.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            camera.setClipData(android.content.ClipData.newRawUri("", photoUri));
            for (android.content.pm.ResolveInfo info : getPackageManager()
                    .queryIntentActivities(camera, android.content.pm.PackageManager.MATCH_ALL)) {
                grantUriPermission(info.activityInfo.packageName, photoUri,
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            startActivityForResult(camera, REQ_FOTO);
        } catch (Exception e) {
            bridgeError("Não consegui abrir a câmera neste aparelho. Digite o valor.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_DOC) {
            if (resultCode != RESULT_OK || data == null) {
                bridgeError("Foto cancelada.");
                return;
            }
            try {
                GmsDocumentScanningResult result =
                        GmsDocumentScanningResult.fromActivityResultIntent(data);
                if (result == null || result.getPages() == null || result.getPages().isEmpty()) {
                    bridgeError("Não consegui ler a foto. Tente de novo, com boa luz.");
                    return;
                }
                Bitmap bitmap = decodeScaled(result.getPages().get(0).getImageUri());
                if (bitmap == null) {
                    bridgeError("Não consegui abrir a imagem. Tente de novo.");
                    return;
                }
                runOcr(bitmap);
            } catch (Exception e) {
                bridgeError("Não consegui ler a imagem. Tente outra foto, com boa luz.");
            }
            return;
        }
        if (requestCode != REQ_FOTO && requestCode != REQ_GALERIA) return;
        if (resultCode != RESULT_OK
                && !(photoFile != null && photoFile.exists() && photoFile.length() > 0)) {
            bridgeError("Foto cancelada.");
            return;
        }
        try {
            Bitmap bitmap = null;
            if (data != null && data.getData() != null) {
                // Veio da galeria
                bitmap = decodeScaled(data.getData());
            } else if (photoFile != null && photoFile.exists() && photoFile.length() > 0) {
                // Veio da câmera
                bitmap = decodeScaled(Uri.fromFile(photoFile));
            }
            if (bitmap == null) {
                bridgeError("Não consegui abrir a imagem. Tente de novo.");
                return;
            }
            runOcr(bitmap);
        } catch (Exception e) {
            bridgeError("Não consegui ler a imagem. Tente outra foto, com boa luz.");
        }
    }

    /** Decodifica reduzindo para no máximo ~1800px no maior lado (OCR rápido e leve). */
    private Bitmap decodeScaled(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        int sample = 1;
        int max = Math.max(bounds.outWidth, bounds.outHeight);
        while (max / sample > 1800) sample *= 2;
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, opts);
        }
    }

    private void runOcr(Bitmap bitmap) {
        try {
            InputImage image = InputImage.fromBitmap(bitmap, 0);
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    .process(image)
                    .addOnSuccessListener((Text text) -> {
                        String result = text.getText();
                        if (result == null || result.trim().isEmpty()) {
                            bridgeError("Não li nenhum texto na foto. Aproxime, com boa luz, e tente de novo.");
                        } else {
                            jsCall("onOcrText", ocrPurpose, result);
                        }
                    })
                    .addOnFailureListener(e ->
                            bridgeError("A leitura da foto falhou neste aparelho. Digite o valor."));
        } catch (Exception e) {
            bridgeError("A leitura da foto falhou neste aparelho. Digite o valor.");
        }
    }

    // ---------- Ponte JS ----------

    public class Bridge {

        @JavascriptInterface
        public void scanBarcode() {
            runOnUiThread(MainActivity.this::startBarcodeScan);
        }

        @JavascriptInterface
        public void ocrImage(String purpose) {
            runOnUiThread(() -> startOcr(purpose));
        }

        @JavascriptInterface
        public void shareText(String text) {
            runOnUiThread(() -> {
                try {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType("text/plain");
                    send.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
                    startActivity(Intent.createChooser(send, "Compartilhar"));
                } catch (Exception e) {
                    bridgeError("Não consegui abrir o compartilhamento.");
                }
            });
        }

        @JavascriptInterface
        public void shareFile(String fileName, String content, String mimeType) {
            runOnUiThread(() -> {
                try {
                    File dir = new File(getCacheDir(), "exportar");
                    if (!dir.exists()) dir.mkdirs();
                    File file = new File(dir, fileName);
                    try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
                        out.write((content == null ? "" : content)
                                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    Uri uri = FileProvider.getUriForFile(
                            MainActivity.this, getPackageName() + ".fileprovider", file);
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType(mimeType == null ? "application/octet-stream" : mimeType);
                    send.putExtra(Intent.EXTRA_STREAM, uri);
                    send.putExtra(Intent.EXTRA_SUBJECT, fileName);
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    send.setClipData(android.content.ClipData.newRawUri("", uri));
                    startActivity(Intent.createChooser(send, "Salvar/compartilhar " + fileName));
                } catch (Exception e) {
                    bridgeError("Não consegui gerar o arquivo para compartilhar.");
                }
            });
        }

        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    bridgeError("Não consegui abrir o link.");
                }
            });
        }

        @JavascriptInterface
        public String appVersion() {
            return "0.7.6";
        }
    }
}
