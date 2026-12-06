# Follow Me — Native Android App (Kotlin + Jetpack Compose)

Native Android version of **Follow Me** built with an Android **Foreground Location Service** (`FusedLocationProviderClient` + `FOREGROUND_SERVICE_LOCATION`) so GPS continues recording every 2 seconds even after you press the power button and put your Pixel 9 in your pocket.

## Included Features
- **True Screen-Off GPS Recording**: Foreground Location Service keeps capturing coordinates every 2 seconds with the screen locked, showing live distance and elapsed time in a quiet notification (with a quick **Stop** action).
- **3-Point Straight-Line Compression**: Overwrites the middle point when three sequential coordinates lie in a generally straight line; otherwise adds the new point and restarts compression at the prior point.
- **Metric Internal Storage**: Always stores distances in meters and speeds in m/s; converts live to **Miles (`mi / mph`)** or **Kilometers (`km / km/h`)** via **Settings**.
- **Configurable Rolling Storage (1–99 walks)**: Persists your latest walk datasets locally (latest to oldest), overwriting the oldest walk once your limit is reached.
- **Google Maps Export**: Exports the chosen walk via the Android Share Sheet as **KML** (for Google My Maps), **CSV**, **GPX**, copyable `lat, lng` pairs, or opens the route in Google Maps.

## Option 1: Install Directly Using Android Studio
1. Open the `android-app` folder in **Android Studio** (Ladybug / Meerkat or newer).
2. On your Pixel 9, enable **Developer options → USB debugging** and connect via USB.
3. Click **Run ▶** in Android Studio — Follow Me will install directly onto your phone.

## Option 2: Build an APK in the Cloud (No Android Studio Needed)
1. Upload the contents of the `android-app/` folder to a new GitHub repository.
2. Open the **Actions** tab in GitHub and run **Build Follow Me Android APK** (it also runs automatically on push).
3. Download the **FollowMe-debug-apk** artifact on your Pixel 9, unzip `app-debug.apk`, and tap it to install (allow installing from your browser/Files app when prompted).

## First Walk Setup on Pixel 9
1. Open **Follow Me** and tap **Start** — grant **Precise Location** and **Notifications** permissions when prompted.
2. Once you see the **Follow Me · Recording Walk** notification, press the power button and put your phone in your pocket.
3. For best results on long hikes, set **Settings → Apps → Follow Me → App battery usage → Unrestricted** on your Pixel 9.
