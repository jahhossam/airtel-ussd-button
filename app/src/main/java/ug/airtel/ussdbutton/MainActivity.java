package ug.airtel.ussdbutton;

import android.app.Activity;
import android.content.Intent;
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
    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(32), dp(28), dp(32));
        root.setBackgroundColor(Color.rgb(18, 20, 24));

        TextView brand = new TextView(this);
        brand.setText("AIRTEL MONEY");
        brand.setTextColor(Color.rgb(255, 70, 70));
        brand.setTextSize(18);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));

        TextView amount = new TextView(this);
        amount.setText("UGX 20,000");
        amount.setTextColor(Color.WHITE);
        amount.setTextSize(34);
        amount.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        amount.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(90));
        amountParams.topMargin = dp(12);
        root.addView(amount, amountParams);

        TextView description = new TextView(this);
        description.setText("Tap below to open your phone dialer with the Airtel Money menu code pre-filled.");
        description.setTextColor(Color.LTGRAY);
        description.setTextSize(15);
        description.setGravity(Gravity.CENTER);
        description.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        descriptionParams.topMargin = dp(8);
        root.addView(description, descriptionParams);

        Button pay = new Button(this);
        pay.setText("PAY UGX 20,000");
        pay.setTextSize(16);
        pay.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        pay.setTextColor(Color.WHITE);
        pay.setAllCaps(false);
        pay.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                Color.rgb(220, 25, 45)));
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        buttonParams.topMargin = dp(36);
        root.addView(pay, buttonParams);

        TextView note = new TextView(this);
        note.setText("You must review the dialer and tap Call yourself. No payment is made or verified by this demo.");
        note.setTextColor(Color.GRAY);
        note.setTextSize(12);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        noteParams.topMargin = dp(22);
        root.addView(note, noteParams);

        pay.setOnClickListener(v -> openDialer());
        setContentView(root);
    }

    private void openDialer() {
        try {
            Uri ussd = Uri.fromParts("tel", "*185*9#", null);
            Intent dial = new Intent(Intent.ACTION_DIAL, ussd);
            startActivity(dial);
        } catch (Exception e) {
            Toast.makeText(this,
                    "This phone could not open the dialer with the USSD code.",
                    Toast.LENGTH_LONG).show();
        }
    }
}
