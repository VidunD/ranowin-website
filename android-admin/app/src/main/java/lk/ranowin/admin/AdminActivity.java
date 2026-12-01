package lk.ranowin.admin;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.CookieManager;
import org.json.JSONObject;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewFeature;

/** Hosts one Apps Script admin web app in a WebView. */
public class AdminActivity extends Activity {

    private static final int FILE_REQ = 1001;
    private WebView web;
    private ProgressBar progress;
    private ValueCallback<Uri[]> filePathCallback;
    private Dialog popupDialog;
    private WebView popupWeb;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String url = getIntent().getStringExtra("url");
        setTitle(getIntent().getStringExtra("title"));

        FrameLayout root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web, new FrameLayout.LayoutParams(-1, -1));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        root.addView(progress, new FrameLayout.LayoutParams(-1, 8));
        setContentView(root);

        setup(web);
        enableDark(web);
        web.setBackgroundColor(Color.parseColor("#121018"));
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, android.webkit.WebResourceRequest r) {
                return openExternalIfNeeded(r.getUrl());
            }
            @Override public void onPageFinished(WebView v, String u) { progress.setVisibility(View.GONE); applyDarkTheme(v); }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView v, int p) {
                progress.setProgress(p);
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = cb;
                try {
                    startActivityForResult(p.createIntent(), FILE_REQ);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
            @Override public boolean onJsAlert(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(AdminActivity.this).setMessage(m)
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { r.confirm(); }})
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        public void onCancel(DialogInterface d) { r.cancel(); }}).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(AdminActivity.this).setMessage(m)
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { r.confirm(); }})
                    .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { r.cancel(); }})
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        public void onCancel(DialogInterface d) { r.cancel(); }}).show();
                return true;
            }
            // Admin pages open bills / labels with window.open('', '_blank') then document.write + print.
            @Override public boolean onCreateWindow(WebView v, boolean dialog, boolean userGesture, Message msg) {
                showPopup(msg);
                return true;
            }
            @Override public void onCloseWindow(WebView w) { closePopup(); }
        });

        web.loadUrl(url);
    }

    private void setup(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setBuiltInZoomControls(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
    }

    private void enableDark(WebView w) {
        WebSettings s = w.getSettings();
        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, false);
        } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
            WebSettingsCompat.setForceDark(s, WebSettingsCompat.FORCE_DARK_OFF);
        }
    }

    private void applyDarkTheme(WebView w) {
        String css = "html,body{background:#09090b!important;color:#f4f4f5!important}"
            + "body,main,header,section,article,form,fieldset,nav,aside,footer,.card,.panel,.box,.item,.order-card,.product{background-color:#111113!important;color:#f4f4f5!important;border-color:#333338!important}"
            + "h1,h2,h3,h4,p,label,small,strong,legend,td,th,li,span{color:#f4f4f5!important}"
            + "input,textarea,select,option{background:#1c1c20!important;color:#fff!important;border:1px solid #48484f!important;color-scheme:dark}"
            + "button,.button,input[type=button],input[type=submit]{background:#29292f!important;color:#fff!important;border:1px solid #55555f!important}"
            + "a{color:#c4b5fd!important}img{background-color:#18181b!important}"
            + "table{background:#111113!important;color:#f4f4f5!important}dialog{background:#111113!important;color:#fff!important}";
        String script = "(function(){var id='ranowin-native-dark';var old=document.getElementById(id);if(old)old.remove();var s=document.createElement('style');s.id=id;s.textContent=" + JSONObject.quote(css) + ";(document.head||document.documentElement).appendChild(s);})();";
        w.evaluateJavascript(script, null);
    }

    private boolean openExternalIfNeeded(Uri u) {
        String host = u.getHost() == null ? "" : u.getHost();
        boolean google = host.endsWith("google.com") || host.endsWith("googleusercontent.com");
        if (google && "https".equals(u.getScheme())) return false;   // stay in app
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
        return true;
    }

    private void showPopup(Message msg) {
        closePopup();
        popupWeb = new WebView(this);
        setup(popupWeb);
        popupWeb.setBackgroundColor(Color.parseColor("#09090B"));
        popupWeb.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) { applyDarkTheme(v); }
        });
        popupWeb.setWebChromeClient(new WebChromeClient() {
            @Override public void onCloseWindow(WebView w) { closePopup(); }
        });
        WebView.WebViewTransport t = (WebView.WebViewTransport) msg.obj;
        t.setWebView(popupWeb);
        msg.sendToTarget();

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this);
        bar.setBackgroundColor(Color.parseColor("#43246F"));
        Button print = new Button(this); print.setText("Print / Save PDF");
        Button close = new Button(this); close.setText("Close");
        bar.addView(print, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(close, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        box.addView(bar);
        box.addView(popupWeb, new LinearLayout.LayoutParams(-1, 0, 1));

        print.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (popupWeb == null) return;
                PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                pm.print("Ranowin document", popupWeb.createPrintDocumentAdapter("Ranowin document"),
                        new PrintAttributes.Builder().build());
            }
        });
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { closePopup(); }
        });

        popupDialog = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
        popupDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        popupDialog.setContentView(box);
        popupDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (popupWeb != null) { popupWeb.destroy(); popupWeb = null; }
                popupDialog = null;
            }
        });
        popupDialog.show();
    }

    private void closePopup() {
        if (popupDialog != null) popupDialog.dismiss();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == FILE_REQ && filePathCallback != null) {
            Uri[] r = (res == RESULT_OK && data != null)
                    ? WebChromeClient.FileChooserParams.parseResult(res, data) : null;
            filePathCallback.onReceiveValue(r);
            filePathCallback = null;
        } else super.onActivityResult(req, res, data);
    }

    @Override
    public void onBackPressed() {
        if (popupDialog != null && popupDialog.isShowing()) { closePopup(); return; }
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        closePopup();
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
