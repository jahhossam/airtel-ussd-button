package ug.airtel.ussdbutton;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class PaymentSyncWorker extends Worker {
    private static final Object QUEUE_LOCK = new Object();
    private static final String QUEUE_KEY = "pending_transactions";

    public PaymentSyncWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    public static void enqueue(@NonNull Context context) {
        androidx.work.Constraints constraints = new androidx.work.Constraints.Builder()
                .setRequiredNetworkType(androidx.work.NetworkType.CONNECTED)
                .build();
        androidx.work.OneTimeWorkRequest request =
                new androidx.work.OneTimeWorkRequest.Builder(PaymentSyncWorker.class)
                        .setConstraints(constraints)
                        .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL,
                                30, java.util.concurrent.TimeUnit.SECONDS)
                        .build();
        androidx.work.WorkManager.getInstance(context).enqueueUniqueWork(
                "airtel-payment-sync",
                androidx.work.ExistingWorkPolicy.APPEND_OR_REPLACE,
                request);
    }

    public static void saveAndQueue(Context context, JSONObject transaction) {
        SharedPreferences prefs = context.getSharedPreferences(
                PaymentSmsReceiver.PREFS, Context.MODE_PRIVATE);
        synchronized (QUEUE_LOCK) {
            try {
                JSONArray queue = new JSONArray(prefs.getString(QUEUE_KEY, "[]"));
                String tid = transaction.optString("tid", "");
                for (int i = 0; i < queue.length(); i++) {
                    if (tid.equals(queue.optJSONObject(i).optString("tid"))) {
                        enqueue(context);
                        return;
                    }
                }
                queue.put(transaction);
                // Commit before scheduling so a process death cannot lose the SMS.
                prefs.edit().putString(QUEUE_KEY, queue.toString()).commit();
            } catch (Exception ignored) {}
        }
        enqueue(context);
    }

    private JSONArray readQueue() {
        SharedPreferences prefs = getApplicationContext().getSharedPreferences(
                PaymentSmsReceiver.PREFS, Context.MODE_PRIVATE);
        synchronized (QUEUE_LOCK) {
            try {
                return new JSONArray(prefs.getString(QUEUE_KEY, "[]"));
            } catch (Exception e) {
                return new JSONArray();
            }
        }
    }

    private void removeFromQueue(String tid) {
        SharedPreferences prefs = getApplicationContext().getSharedPreferences(
                PaymentSmsReceiver.PREFS, Context.MODE_PRIVATE);
        synchronized (QUEUE_LOCK) {
            JSONArray current = readQueue();
            JSONArray kept = new JSONArray();
            for (int i = 0; i < current.length(); i++) {
                JSONObject row = current.optJSONObject(i);
                if (row != null && !tid.equals(row.optString("tid"))) kept.put(row);
            }
            prefs.edit().putString(QUEUE_KEY, kept.toString()).commit();
            if (tid.equals(prefs.getString("tid", ""))) {
                prefs.edit().putString("sync_status", "SYNCED").apply();
            }
        }
    }

    @NonNull
    @Override
    public Result doWork() {
        JSONArray queue = readQueue();
        if (queue.length() == 0) return Result.success();

        for (int i = 0; i < queue.length(); i++) {
            JSONObject transaction = queue.optJSONObject(i);
            if (transaction == null) continue;
            String tid = transaction.optString("tid", "");
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(GatewayConfig.ENDPOINT).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("apikey", GatewayConfig.PUBLISHABLE_KEY);
                String deviceToken = getApplicationContext()
                        .getSharedPreferences(PaymentSmsReceiver.PREFS, Context.MODE_PRIVATE)
                        .getString("device_token", "");
                if (deviceToken.isEmpty()) return Result.failure();
                connection.setRequestProperty("x-device-token", deviceToken);
                byte[] body = transaction.toString().getBytes(StandardCharsets.UTF_8);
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
                if (status >= 200 && status < 300) {
                    JSONObject result = new JSONObject(response.toString());
                    if (result.optBoolean("ok", false)) {
                        removeFromQueue(tid);
                    } else {
                        return Result.retry();
                    }
                } else if (status == 400 || status == 401 || status == 403) {
                    // Invalid payload/device credentials need operator attention, not endless retries.
                    return Result.failure();
                } else {
                    return Result.retry();
                }
            } catch (Exception e) {
                return Result.retry();
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        return readQueue().length() == 0 ? Result.success() : Result.retry();
    }

    public static int pendingCount(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(
                PaymentSmsReceiver.PREFS, Context.MODE_PRIVATE);
        try {
            return new JSONArray(prefs.getString(QUEUE_KEY, "[]")).length();
        } catch (Exception e) {
            return 0;
        }
    }
}