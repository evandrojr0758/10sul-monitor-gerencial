package br.com.dezsul.monitoroffline;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.webkit.WebViewAssetLoader;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MonitorSyncWorker extends Worker {
    private final Handler main = new Handler(Looper.getMainLooper());
    private WebView syncView;

    public MonitorSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull @Override public Result doWork() {
        final String password;
        try { password = SyncPasswordStore.read(getApplicationContext()); }
        catch (Exception e) { return Result.retry(); }
        if (password == null || password.isEmpty()) return Result.failure();

        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean success = new AtomicBoolean(false);
        main.post(() -> createSyncView(password, done, success));
        try {
            if (!done.await(8, TimeUnit.MINUTES)) {
                main.post(this::destroySyncView);
                return Result.retry();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            main.post(this::destroySyncView);
            return Result.retry();
        }
        return success.get() ? Result.success() : Result.retry();
    }

    private void createSyncView(String password, CountDownLatch done, AtomicBoolean success) {
        syncView = new WebView(getApplicationContext());
        syncView.getSettings().setJavaScriptEnabled(true);
        syncView.getSettings().setDomStorageEnabled(true);
        syncView.getSettings().setAllowFileAccess(false);
        syncView.getSettings().setAllowContentAccess(false);
        syncView.addJavascriptInterface(new Object() {
            @JavascriptInterface public String getPassword() { return password; }
            @JavascriptInterface public void finished(boolean ok) {
                success.set(ok);
                done.countDown();
                main.post(MonitorSyncWorker.this::destroySyncView);
            }
        }, "AndroidSync");
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(getApplicationContext()))
                .build();
        syncView.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return loader.shouldInterceptRequest(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !"appassets.androidplatform.net".equals(request.getUrl().getHost());
            }
            @Override public void onPageFinished(WebView view, String url) {
                view.evaluateJavascript("window.runBackgroundSync && window.runBackgroundSync()", null);
            }
        });
        syncView.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    }

    private void destroySyncView() {
        if (syncView != null) {
            syncView.stopLoading();
            syncView.destroy();
            syncView = null;
        }
    }
}
