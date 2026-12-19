# Airtel USSD Button

A minimal Android proof of concept for testing whether a button can open the Android phone dialer with Airtel Uganda's USSD menu code pre-filled.

## What it does

- Displays Airtel Money and UGX 20,000.
- The button opens the phone dialer with `*185*9#` pre-filled using Android `ACTION_DIAL`.
- The user must review the code and tap Call manually.

## Important limitations

- This app does not place calls automatically, enter a PIN, initiate a payment, or verify a payment.
- Android dialers and device/carrier configurations may reject or alter USSD strings passed through a dial intent. Test on the intended Samsung phone and Airtel SIM.
- A successful dialer launch is not evidence that a payment was completed.

## Build

GitHub Actions builds a debug APK on every push to `main`. Open the repository's **Actions** tab, select the latest **Build Android APK** run, and download the `airtel-ussd-button-debug-apk` artifact after the run succeeds.

This is a debug APK for testing, not a Play Store release.
