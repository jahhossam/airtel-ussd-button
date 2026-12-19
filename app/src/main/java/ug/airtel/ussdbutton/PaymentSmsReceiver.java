package ug.airtel.ussdbutton;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PaymentSmsReceiver extends BroadcastReceiver {
    public static final String PREFS = "airtel_payment_listener";

    private static final Pattern PAYMENT_PATTERN = Pattern.compile(
            "(?i)RECEIVED\\.?\\s*TID([A-Z0-9]+).*?UGX\\s*([0-9,]+)\\s+" +
            "from\\s+(\\d{9})\\s+reference\\s*([A-Z0-9]+)"
    );

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())) {
            return;
        }

        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0) return;

        StringBuilder body = new StringBuilder();
        for (SmsMessage message : messages) {
            if (message == null) return;

            // Accept payment notifications only from the exact approved sender ID.
            // Reject the entire multipart SMS if any part has a different sender.
            String senderId = message.getOriginatingAddress();
            if (!"AirtelMoney".equals(senderId)) return;

            if (message.getMessageBody() == null) return;
            body.append(message.getMessageBody());
        }

        Matcher matcher = PAYMENT_PATTERN.matcher(body.toString());
        if (!matcher.find()) return;

        String tid = matcher.group(1);
        String amount = matcher.group(2).replace(",", "");
        String payer = matcher.group(3);
        String reference = matcher.group(4);
        String receivedAt = new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date());

        // Keep the latest payment visible, and queue every unique transaction for upload.
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit()
                .putString("tid", tid)
                .putString("amount", amount)
                .putString("payer", payer)
                .putString("reference", reference)
                .putString("received_at", receivedAt)
                .putString("sync_status", "QUEUED")
                .apply();

        try {
            org.json.JSONObject transaction = new org.json.JSONObject();
            transaction.put("tid", tid);
            transaction.put("amount", amount);
            transaction.put("payer", payer);
            transaction.put("reference", reference);
            transaction.put("received_at", receivedAt);
            transaction.put("sender_id", "AirtelMoney");
            PaymentSyncWorker.saveAndQueue(context, transaction);
        } catch (Exception ignored) {
            prefs.edit().putString("sync_status", "QUEUE_ERROR").apply();
        }
    }
}