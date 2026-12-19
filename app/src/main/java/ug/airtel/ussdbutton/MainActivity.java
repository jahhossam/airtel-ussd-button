package ug.airtel.ussdbutton;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final int SMS_PERMISSION_REQUEST = 410;
    private LinearLayout root;
    private TextView permissionStatus;
    private TextView latestPayment;
    private TextView gatewayStatus;
    private EditText enrollmentInput;
    private Button connectButton;

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
        refreshStatus();
        PaymentSyncWorker.enqueue(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    private TextView makeText(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(color);
        view.setTextSize(size);
        view.setGravity(Gravity.CENTER);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private void addGap(int height) {
        TextView gap = new TextView(this);
        root.addView(gap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(height)));
    }

    private void buildScreen() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(26), dp(24), dp(26));
        root.setBackgroundColor(Color.rgb(18, 20, 24));

        root.addView(makeText("AIRTEL MERCHANT LISTENER", 18,
                Color.rgb(255, 70, 70), true),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));

        addGap(8);
        root.addView(makeText("SMS PAYMENT DETECTION", 13, Color.LTGRAY, true));
        addGap(12);

        permissionStatus = makeText("Checking SMS permission…", 14, Color.WHITE, false);
        root.addView(permissionStatus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button enable = new Button(this);
        enable.setText("ENABLE PAYMENT SMS LISTENER");
        enable.setAllCaps(false);
        enable.setTextColor(Color.WHITE);
        enable.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.rgb(190, 25, 42)));
        root.addView(enable, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        enable.setOnClickListener(v -> requestSmsPermission());

        addGap(14);
        gatewayStatus = makeText("GATEWAY: NOT CONNECTED", 13,
                Color.rgb(255, 170, 80), true);
        root.addView(gatewayStatus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34)));

        enrollmentInput = new EditText(this);
        enrollmentInput.setSingleLine(true);
        enrollmentInput.setHint("One-time Sharpi connection code");
        enrollmentInput.setTextColor(Color.WHITE);
        enrollmentInput.setHintTextColor(Color.GRAY);
        enrollmentInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        root.addView(enrollmentInput, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        connectButton = new Button(this);
        connectButton.setText("CONNECT LISTENER TO SHARPI");
        connectButton.setAllCaps(false);
        root.addView(connectButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        connectButton.setOnClickListener(v -> enrollDevice());

        addGap(24);
        root.addView(makeText("LATEST DETECTED PAYMENT", 14,
                Color.rgb(255, 190, 50), true));
        addGap(8);

        latestPayment = makeText("No matching Airtel payment SMS detected yet.",
                14, Color.WHITE, false);
        latestPayment.setPadding(dp(12), dp(18), dp(12), dp(18));
        latestPayment.setBackgroundColor(Color.rgb(31, 35, 42));
        root.addView(latestPayment, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        addGap(26);
        Button dial = new Button(this);
        dial.setText("OPEN AIRTEL PAYMENT MENU");
        dial.setAllCaps(false);
        root.addView(dial, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        dial.setOnClickListener(v -> openDialer());

        addGap(14);
        TextView note = makeText(
                "This listener detects approved Airtel payment SMS and securely syncs transactions to the Sharpi payment dashboard. " +
                "Payments stay queued on this phone until the server acknowledges them.",
                12, Color.GRAY, false);
        root.addView(note, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
    }

    private void enrollDevice() {
        String code = enrollmentInput == null ? "" : enrollmentInput.getText().toString().trim();
        if (code.isEmpty()) {
            Toast.makeText(this, "Enter the one-time connection code.", Toast.LENGTH_SHORT).show();
            return;
        }
        connectButton.setEnabled(false);
        connectButton.setText("CONNECTING...");
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(GatewayConfig.ENDPOINT).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("apikey", GatewayConfig.PUBLISHABLE_KEY);
                connection.setRequestProperty("x-enrollment-code", code);
                byte[] body = new JSONObject()
                        .put("action", "enroll")
                        .put("device_name", "Sharpi Predictor Airtel Listener")
                        .toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body);
                }
                int status = connection.getResponseCode();
                InputStream stream = status >= 200 && status < 400
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response = new StringBuilder();
                if (stream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null) response.append(line);
                    }
                }
                if (status < 200 || status >= 300) {
                    throw new Exception("Connection code was rejected. Check it and try again.");
                }
                JSONObject result = new JSONObject(response.toString());
                String token = result.optString("device_token", "");
                if (token.length() < 40) throw new Exception("Server did not return a device credential.");
                getSharedPreferences(PaymentSmsReceiver.PREFS, MODE_PRIVATE)
                        .edit().putString("device_token", token).commit();
                new Handler(Looper.getMainLooper()).post(() -> {
                    if (enrollmentInput != null) enrollmentInput.setText("");
                    refreshStatus();
                    Toast.makeText(this, "Listener connected to Sharpi.", Toast.LENGTH_LONG).show();
                    PaymentSyncWorker.enqueue(this);
                });
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() -> {
                    connectButton.setEnabled(true);
                    connectButton.setText("CONNECT LISTENER TO SHARPI");
                    Toast.makeText(this, e.getMessage() == null ? "Connection failed." : e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void requestSmsPermission() {
        if (checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                == PackageManager.PERMISSION_GRANTED) {
            refreshStatus();
            Toast.makeText(this, "Payment SMS listener permission is already enabled.",
                    Toast.LENGTH_SHORT).show();
        } else {
            requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS},
                    SMS_PERMISSION_REQUEST);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == SMS_PERMISSION_REQUEST) {
            refreshStatus();
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "SMS listener enabled on this phone.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "SMS permission was not granted. Listener is inactive.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void refreshStatus() {
        if (permissionStatus == null || latestPayment == null) return;

        boolean allowed = checkSelfPermission(Manifest.permission.RECEIVE_SMS)
                == PackageManager.PERMISSION_GRANTED;
        permissionStatus.setText(allowed
                ? "LISTENER PERMISSION: ENABLED"
                : "LISTENER PERMISSION: NOT ENABLED");
        permissionStatus.setTextColor(allowed
                ? Color.rgb(90, 220, 130) : Color.rgb(255, 170, 80));

        android.content.SharedPreferences prefs =
                getSharedPreferences(PaymentSmsReceiver.PREFS, MODE_PRIVATE);
        boolean connected = !prefs.getString("device_token", "").isEmpty();
        if (gatewayStatus != null) {
            gatewayStatus.setText(connected ? "GATEWAY: CONNECTED" : "GATEWAY: NOT CONNECTED");
            gatewayStatus.setTextColor(connected ? Color.rgb(90, 220, 130) : Color.rgb(255, 170, 80));
        }
        if (enrollmentInput != null) enrollmentInput.setVisibility(connected ? View.GONE : View.VISIBLE);
        if (connectButton != null) connectButton.setVisibility(connected ? View.GONE : View.VISIBLE);
        String tid = prefs.getString("tid", null);
        if (tid == null) {
            latestPayment.setText("No matching Airtel payment SMS detected yet.");
            return;
        }

        String amount = prefs.getString("amount", "");
        String sender = prefs.getString("payer", "");
        String reference = prefs.getString("reference", "");
        String receivedAt = prefs.getString("received_at", "");

        latestPayment.setText(
                "STATUS: " + prefs.getString("sync_status", "QUEUED") + "\n\n" +
                "Amount: UGX " + amount + "\n" +
                "Customer: 0" + sender + "\n" +
                "Transaction ID: " + tid + "\n" +
                "Reference: " + reference + "\n" +
                "Received: " + receivedAt + "\n" +
                "Upload queue: " + PaymentSyncWorker.pendingCount(this) + " pending");
    }

    private void openDialer() {
        try {
            Uri ussd = Uri.fromParts("tel", "*185*9#", null);
            Intent dial = new Intent(Intent.ACTION_DIAL, ussd);
            startActivity(dial);
        } catch (Exception e) {
            Toast.makeText(this,
                    "This phone could not open the Airtel USSD menu.",
                    Toast.LENGTH_LONG).show();
        }
    }
}