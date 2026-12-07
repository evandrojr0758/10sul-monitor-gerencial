package br.com.dezsul.monitoroffline;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.webkit.WebViewAssetLoader;

public final class MainActivity extends Activity {
    private WebView webView;
    private WebView reportView;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.getSettings().setAllowFileAccess(false);
        webView.getSettings().setAllowContentAccess(false);
        webView.addJavascriptInterface(new ReportBridge(), "AndroidReport");
        webView.addJavascriptInterface(new SyncSettingsBridge(), "AndroidSync");
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .build();
        webView.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"appassets.androidplatform.net".equals(request.getUrl().getHost());
            }
        });
        setContentView(webView);
        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    private final class ReportBridge {
        @JavascriptInterface public void printReport(String html) {
            runOnUiThread(() -> {
                reportView = new WebView(MainActivity.this);
                reportView.getSettings().setJavaScriptEnabled(false);
                reportView.setWebViewClient(new WebViewClient() {
                    @Override public void onPageFinished(WebView view, String url) {
                        PrintManager manager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                        if (manager == null) {
                            Toast.makeText(MainActivity.this, "Impressão em PDF indisponível.", Toast.LENGTH_LONG).show();
                            restoreMonitor();
                            return;
                        }
                        PrintDocumentAdapter adapter = new PrintDocumentAdapter() {
                            private final PrintDocumentAdapter delegate = reportView.createPrintDocumentAdapter("Relatorio_Carretas_Acima_SLA");
                            @Override public void onStart() { delegate.onStart(); }
                            @Override public void onLayout(android.print.PrintAttributes oldAttributes, android.print.PrintAttributes newAttributes, android.os.CancellationSignal cancellationSignal, LayoutResultCallback callback, Bundle extras) { delegate.onLayout(oldAttributes, newAttributes, cancellationSignal, callback, extras); }
                            @Override public void onWrite(android.print.PageRange[] pages, android.os.ParcelFileDescriptor destination, android.os.CancellationSignal cancellationSignal, WriteResultCallback callback) { delegate.onWrite(pages, destination, cancellationSignal, callback); }
                            @Override public void onFinish() { delegate.onFinish(); runOnUiThread(MainActivity.this::restoreMonitor); }
                        };
                        manager.print("Relatorio SLA", adapter, new PrintAttributes.Builder()
                                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                                .setResolution(new PrintAttributes.Resolution("pdf", "PDF", 300, 300))
                                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                                .build());
                    }
                });
                setContentView(reportView);
                reportView.loadDataWithBaseURL("https://appassets.androidplatform.net/", html, "text/html", "UTF-8", null);
            });
        }
    }

    private final class SyncSettingsBridge {
        @JavascriptInterface public void savePassword(String password) {
            try {
                SyncPasswordStore.save(MainActivity.this, password);
                MonitorSyncScheduler.enable(MainActivity.this);
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Não foi possível ativar a sincronização automática.", Toast.LENGTH_LONG).show());
            }
        }
        @JavascriptInterface public boolean hasSavedPassword() {
            try { return SyncPasswordStore.read(MainActivity.this) != null; }
            catch (Exception e) { return false; }
        }
    }

    private void restoreMonitor() {
        if (reportView != null) {
            setContentView(webView);
            reportView.destroy();
            reportView = null;
        }
    }

    @Override public void onBackPressed() {
        if (reportView != null) { restoreMonitor(); return; }
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }
}
