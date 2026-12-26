package io.github.subhafx.qr2copy;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;

/** Shows the bundled web app (public/) and connects it to the camera and image picker. */
public class MainActivity extends Activity {
    // Reserved by Google for in-app assets. HTTPS, so the page may use the camera and clipboard.
    private static final String HOST = "appassets.androidplatform.net";
    private static final int PICK_IMAGE = 1;
    private static final int ASK_CAMERA = 2;

    private WebView web;
    private ValueCallback<Uri[]> pendingFile;
    private PermissionRequest pendingCamera;
    private boolean sharing; // opened from the share menu and nothing shown yet
    private Uri sharedImage;
    private ProgressBar spinner;
    private int normalBars;
    private boolean cameraOpen;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setBackgroundColor(Color.TRANSPARENT);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setDomStorageEnabled(true); // remembers which camera has the flash
        web.addJavascriptInterface(new Bridge(), "androidApp"); // safe: only bundled pages ever load here
        web.setWebViewClient(new Pages());
        web.setWebChromeClient(new Prompts());

        FrameLayout root = new FrameLayout(this);
        // Keep clear of the system bars, except that the camera picture runs to the top edge
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), cameraOpen ? 0 : insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        root.addView(web);
        setContentView(root);
        normalBars = getWindow().getDecorView().getSystemUiVisibility();

        sharing = Intent.ACTION_SEND.equals(getIntent().getAction());
        if (sharing) {
            sharedImage = getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            web.setAlpha(0); // stays invisible unless there is text or an error to show
            web.setOnTouchListener((view, event) -> sharing);
            spinner = new ProgressBar(this);
            spinner.setIndeterminateTintList(ColorStateList.valueOf(Color.WHITE)); // sits on a dimmed background
            root.addView(spinner, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        }
        web.loadUrl("https://" + HOST + (sharing ? "/?shared" : "/"));
    }

    private class Bridge {
        @JavascriptInterface
        public void copy(String text) {
            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("qr2copy", text));
        }

        @JavascriptInterface
        public void toast(String message) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show());
        }

        /** Full screen while the camera is open: status bar hidden, black behind the navigation bar. */
        @JavascriptInterface
        public void camera(boolean open) {
            runOnUiThread(() -> {
                getWindow().getDecorView().setSystemUiVisibility(open ? View.SYSTEM_UI_FLAG_FULLSCREEN : normalBars);
                View root = (View) web.getParent();
                if (!sharing) root.setBackgroundColor(open ? Color.BLACK : getColor(R.color.bg));
                cameraOpen = open;
                root.requestApplyInsets();
            });
        }

        /** The shared image was read. handled: it was a UPI code, so the app's own screen is not needed. */
        @JavascriptInterface
        public void sharedDone(boolean handled) {
            runOnUiThread(() -> finishSharing(handled));
        }

        /** Lets the user choose a UPI app to paste the copied UPI ID into. */
        @JavascriptInterface
        public void pay(String id) {
            runOnUiThread(() -> choosePayApp(id));
        }
    }

    private void finishSharing(boolean handled) {
        if (!sharing) return;
        spinner.setVisibility(View.GONE);
        if (handled) {
            finish(); // the app drawer stays open, over the app the image came from
            return;
        }
        sharing = false;
        ((View) web.getParent()).setBackgroundColor(getColor(R.color.bg));
        web.setAlpha(1);
    }

    // Android's own app drawer. It opens the UPI app normally, not with a upi://pay link:
    // UPI apps must refuse payments to a person that start from a link (NPCI circular OC 76A).
    private void choosePayApp(String id) {
        if (isFinishing()) return;
        PackageManager packages = getPackageManager();
        Intent link = new Intent(Intent.ACTION_VIEW, Uri.parse("upi://pay")); // only used to find UPI apps
        Intent[] apps = packages.queryIntentActivities(link, PackageManager.MATCH_DEFAULT_ONLY).stream()
                .map(app -> app.activityInfo.packageName).distinct()
                .map(packages::getLaunchIntentForPackage).filter(Objects::nonNull)
                .toArray(Intent[]::new);
        if (apps.length == 0) {
            Toast.makeText(this, "No UPI app found on this phone", Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(Intent.createChooser(apps[0], "Pay " + id)
                .putExtra(Intent.EXTRA_ALTERNATE_INTENTS, Arrays.copyOfRange(apps, 1, apps.length)));
    }

    private class Pages extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri url = request.getUrl();
            if (HOST.equals(url.getHost())) {
                if ("/shared".equals(url.getPath())) return sharedImage();
                String path = "/".equals(url.getPath()) ? "index.html" : url.getPath().substring(1);
                try {
                    return new WebResourceResponse(mimeType(path), "utf-8", getAssets().open(path));
                } catch (IOException missing) {
                    // fall through to 404
                }
            }
            return notFound();
        }

        private WebResourceResponse sharedImage() {
            // Only content links: a file path from another app could point at this app's private files
            if (sharedImage == null || !"content".equals(sharedImage.getScheme())) return notFound();
            try {
                return new WebResourceResponse("application/octet-stream", null,
                        getContentResolver().openInputStream(sharedImage));
            } catch (IOException | RuntimeException unreadable) {
                return notFound();
            }
        }

        private WebResourceResponse notFound() {
            return new WebResourceResponse("text/plain", "utf-8", 404, "Not Found",
                    Map.of(), new ByteArrayInputStream(new byte[0]));
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (HOST.equals(request.getUrl().getHost())) return false;
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
            } catch (ActivityNotFoundException noBrowser) {
                // nothing can open the link
            }
            return true;
        }
    }

    private static String mimeType(String path) {
        if (path.endsWith(".html")) return "text/html";
        if (path.endsWith(".js")) return "text/javascript";
        if (path.endsWith(".woff2")) return "font/woff2";
        return "text/plain";
    }

    private class Prompts extends WebChromeClient {
        @Override
        public Bitmap getDefaultVideoPoster() {
            // Otherwise WebView shows a large play icon while the camera starts
            return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            if (!HOST.equals(request.getOrigin().getHost())
                    || !Arrays.asList(request.getResources()).contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) {
                request.deny();
                return;
            }
            pendingCamera = request;
            if (hasCamera()) answerCamera();
            else requestPermissions(new String[] {Manifest.permission.CAMERA}, ASK_CAMERA);
        }

        @Override
        public void onPermissionRequestCanceled(PermissionRequest request) {
            pendingCamera = null;
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
            answerFile(null);
            pendingFile = callback;
            try {
                startActivityForResult(params.createIntent(), PICK_IMAGE);
            } catch (ActivityNotFoundException noPicker) {
                answerFile(null);
            }
            return true;
        }
    }

    private boolean hasCamera() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void answerCamera() {
        if (pendingCamera == null) return;
        if (hasCamera()) pendingCamera.grant(new String[] {PermissionRequest.RESOURCE_VIDEO_CAPTURE});
        else pendingCamera.deny();
        pendingCamera = null;
    }

    private void answerFile(Uri[] files) {
        if (pendingFile != null) pendingFile.onReceiveValue(files);
        pendingFile = null;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == ASK_CAMERA) answerCamera();
    }

    @Override
    protected void onActivityResult(int code, int result, Intent data) {
        if (code == PICK_IMAGE) answerFile(WebChromeClient.FileChooserParams.parseResult(result, data));
    }

    // Marks the page hidden, which makes it release the camera. Not onPause: the permission prompt triggers that.
    @Override
    protected void onStop() {
        web.onPause();
        super.onStop();
    }

    @Override
    protected void onStart() {
        super.onStart();
        web.onResume();
    }

    @Override
    public void onBackPressed() {
        // The page closes the camera or the result first; on its home screen, Back leaves the app
        web.evaluateJavascript("window.goBack?.()", wentBack -> {
            if (!"true".equals(wentBack)) finish();
        });
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
