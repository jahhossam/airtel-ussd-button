package ug.airtel.ussdbutton;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int SMS_PERMISSION_REQUEST = 410;
    private LinearLayout root;
    private TextView permissionStatus;
    private TextView latestPayment;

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