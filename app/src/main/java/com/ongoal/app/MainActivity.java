package com.ongoal.app;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/**
 * OnGoal - native shell. The whole UI lives in assets/index.html.
 * This class only exposes sensors (step counter, GPS), vibration and sharing to JS.
 */
public class MainActivity extends Activity implements SensorEventListener, LocationListener {

    private WebView web;
    private SensorManager sm;
    private Sensor stepSensor;
    private LocationManager lm;
    private volatile float stepTotal = -1f;
    private volatile String lastLoc = "";
    private boolean gpsRunning = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.parseColor("#0B1020"));
        getWindow().setNavigationBarColor(Color.parseColor("#0B1020"));

        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        stepSensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0B1020"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");

        askPerms();
    }

    private boolean hasAct() {
        return Build.VERSION.SDK_INT < 29
                || checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasLoc() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void askPerms() {
        ArrayList<String> need = new ArrayList<>();
        if (!hasAct()) need.add(Manifest.permission.ACTIVITY_RECOGNITION);
        if (!hasLoc()) need.add(Manifest.permission.ACCESS_FINE_LOCATION);
        if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), 7);
    }

    private void regSteps() {
        if (stepSensor != null && hasAct()) {
            sm.registerListener(this, stepSensor, SensorManager.SENSOR_DELAY_UI);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        regSteps();
        web.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        sm.unregisterListener(this);
        web.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        regSteps();
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.values != null && e.values.length > 0) stepTotal = e.values[0];
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) { }

    // ---- GPS ----
    private void gpsStart() {
        if (!hasLoc()) { askPerms(); return; }
        try {
            if (!gpsRunning) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, this);
                gpsRunning = true;
            }
        } catch (SecurityException | IllegalArgumentException ex) {
            Toast.makeText(this, "GPS unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    private void gpsStop() {
        try { lm.removeUpdates(this); } catch (Exception ignored) { }
        gpsRunning = false;
        lastLoc = "";
    }

    @Override
    public void onLocationChanged(Location l) {
        lastLoc = String.format(Locale.US, "{\"lat\":%.6f,\"lon\":%.6f,\"acc\":%.1f,\"t\":%d}",
                l.getLatitude(), l.getLongitude(), l.getAccuracy(), l.getTime());
    }

    @Override public void onProviderEnabled(String p) { }
    @Override public void onProviderDisabled(String p) { }
    @Override public void onStatusChanged(String p, int s, Bundle b) { }

    // ---- Back button -> let JS handle it first ----
    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.onBack?window.onBack():false", v -> {
            if (!"true".equals(v)) finish();
        });
    }

    @Override
    protected void onDestroy() {
        gpsStop();
        super.onDestroy();
    }

    // ---- JS bridge: window.Android ----
    private class Bridge {
        @JavascriptInterface public boolean hasSteps() { return stepSensor != null; }
        @JavascriptInterface public double steps() { return stepTotal; }
        @JavascriptInterface public boolean permOk() { return hasAct(); }
        @JavascriptInterface public boolean gpsPermOk() { return hasLoc(); }

        @JavascriptInterface public void requestPerms() { runOnUiThread(() -> askPerms()); }
        @JavascriptInterface public void startGps() { runOnUiThread(() -> gpsStart()); }
        @JavascriptInterface public void stopGps() { runOnUiThread(() -> gpsStop()); }
        @JavascriptInterface public String location() { return lastLoc; }

        @JavascriptInterface
        public void awake(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            try {
                Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                if (v != null) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void share(String text) {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, "Share"));
            });
        }

        @JavascriptInterface
        public void bars(String color, boolean light) {
            runOnUiThread(() -> {
                try {
                    int c = Color.parseColor(color);
                    getWindow().setStatusBarColor(c);
                    getWindow().setNavigationBarColor(c);
                    web.setBackgroundColor(c);
                    int f = light ? (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR) : 0;
                    getWindow().getDecorView().setSystemUiVisibility(f);
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void toast(String t) {
            runOnUiThread(() -> Toast.makeText(MainActivity.this, t, Toast.LENGTH_SHORT).show());
        }
    }
}
