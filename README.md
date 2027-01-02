<img src="docs/icon.png" width="96" alt="Vacuum icon">

# Vacuum, a remote for robot vacuums with Valetudo

An Android app for robot vacuums running [Valetudo](https://valetudo.cloud), made for my Roborock S5 Max. It talks to the vacuum directly on your home network. No cloud, no account, no ads.

**[Download the newest version](../../releases/latest)** · [What's new](CHANGELOG.md)

| Home | Rooms | Zones |
|---|---|---|
| ![Home screen with the clean button, room list and suction](docs/home.png) | ![Map with two rooms selected](docs/map-rooms.png) | ![Map with two cleaning zones](docs/map-zones.png) |

| Robot | Manual control | Maintenance |
|---|---|---|
| ![Robot menu](docs/robot.png) | ![Joystick and speed](docs/manual-control.png) | ![Wear of brushes, filter and sensors](docs/maintenance.png) |

**On a tablet** held sideways:

<img src="docs/tablet.png" width="560" alt="Home and Map on a wide screen, with the menu on the left">

**Home screen widgets**, in light and dark:

![Four widgets: open the app, Stop/Dock/Find, rooms, and statistics](docs/widgets.png)

*Screenshots show sample data and a made-up home.*

## Why I made it

I put Valetudo on my vacuum and I like having it without the cloud, but I did not enjoy using it on my phone. I missed the options of the stock Roborock app, and most of all how easy it was to use. I had used that app for many years, so my brain had learned it and everything felt natural. So I made an app that feels that simple again, but works without the cloud.

## What it does

- **Cleaning:** clean everywhere or only the rooms you pick, in your order, with 1 to 3 passes. Pause, stop, dock, suction, and mop water when the tank is attached
- **Live map:** rooms, walls, the vacuum and its path, no-go areas and virtual walls. Pinch to zoom, and turn the map to fit a tall screen
- **Schedules:** clean everywhere or chosen rooms on set days and times, with passes and suction. The vacuum runs them itself, also when the phone is off
- **Zones:** draw up to 5 cleaning zones, then move and resize them with a finger
- **Go to:** drop a pin to send the vacuum there, or clean a 1.5 × 1.5 m spot around it
- **Manual control:** drive with a joystick or buttons, at three speeds
- **Notifications:** when the vacuum is back on its dock, has stopped, or needs help. While it cleans, the notification has Pause and Dock buttons
- **Maintenance and statistics:** wear of the brushes, filter and sensors, and the area and time cleaned
- **Vacuum settings:** name, carpet mode, volume, do not disturb, and finding the vacuum by sound
- **Home screen widgets:** open the app and see the battery, Stop/Dock/Find, tap a room to clean it, and statistics
- **Map backup:** save the map as a file or a picture, and put room names, restricted areas and virtual walls back from a file
- **Tablets:** turn the tablet sideways and choose how the map looks: full screen, with a control panel beside it, or classic
- **Your vacuum on the screen:** a small drawing that fits your model, or your own photo, which stays on your device
- **Theme:** light, dark, or the same as the phone
- **For vacuums that have them (not tested, see below):** emptying the dustbin, washing and drying the mop, vacuum and mop modes, and simple manual control for older models
- **Updates:** the app finds its own new versions here on GitHub and installs them when you agree. It can also check whether there is a newer Valetudo

## What you need

- A robot vacuum with Valetudo already installed. Only the Roborock S5 Max is tested, see [Other vacuums](#other-vacuums). This app does not root the vacuum or install Valetudo. See the [Valetudo guide](https://valetudo.cloud/pages/general/getting-started.html)
- A phone or tablet with Android 6 or newer, on the same home network as the vacuum. On old devices, [Android System WebView](https://play.google.com/store/apps/details?id=com.google.android.webview) must be version 95 or newer

### Other vacuums

The app is made and tested with an **S5 Max on Valetudo 2026.10.0**. Valetudo uses the same commands for every vacuum it supports, and the app only shows what yours says it can do, so other models may work too. **No other model has been tested yet.**

> [!WARNING]
> I don't have a vacuum with these features, so they are **not tested on a real one**. I made them from Valetudo's source code and tried them only on a simulated vacuum:
>
> - **Dock:** empty the dustbin, wash and dry the mop, and see the water tanks, dust bag and detergent
> - **Modes:** vacuum, mop, vacuum and mop, or vacuum then mop, on Home and in schedules
> - **Simple manual control** for older models (some Viomi and Dreame) that have only four directions. Try it first on an open floor, away from stairs, and stay close to the vacuum

If you try the app with another vacuum, please tell me in an [issue](../../issues) which model it is and what works or doesn't.

## Install

1. Download `Vacuum.apk` from [Releases](../../releases/latest) and open it. Allow your browser or file app to install apps if Android asks. On Android 6 and 7, turn on **Unknown sources** in the security settings.
2. Open the app and type the vacuum's address, for example `192.168.1.50`. Fill in the username and password only if you set them in Valetudo.
3. Tap **Save and connect**.

Give the vacuum a fixed address in your router (a static DHCP lease), so the app always finds it.

## Good to know

- **Away from home:** use a VPN into your home network. Do not open the vacuum to the internet with port forwarding.
- **Notifications:** the app watches cleans that you start in it, or that are running when you open it. The phone must stay on home Wi-Fi. If they stop coming, set the app's battery use to **Unrestricted** in Android's settings.
- **Manual control:** the vacuum is told to stop when you let go, leave the page or close the app. If the connection drops, that message may not arrive, so keep the vacuum in sight and away from stairs.
- **Schedules and summer time:** Valetudo keeps schedules in UTC. The app moves them when the clocks change, the next time you open it at home.
- **Old name:** the app and this page used to be called S5 Vacuum (S5Vacuum). Old links to this page still work. If you have v0.21 or older and its update fails, download `Vacuum.apk` once and install it over the old app. Your settings stay, and later updates work by themselves.
- **Room names:** rename rooms in Valetudo's own web page. The app picks the names up.

## Privacy

The app has no ads, no accounts and no tracking. The vacuum's address and login stay on your device. Only these ever leave your home network:

| What | When | What is sent |
|---|---|---|
| **Update check** | By itself, unless you turn it off in **Settings → App update** | A download of a small file from GitHub, nothing about you |
| **More apps** | Only when you open **Settings → About** | The same, for my other apps |
| **Usage stats** | Only if you tap **Yes, count me**. The app asks once | One line after installing and after each update: the versions of the app, Android and Valetudo, and the models of your device and vacuum |
| **Report** | Only when you tap **Send** in **Settings → About** | Your message, the same versions and models, what your vacuum supports, whether your device is on the same network, its screen size, how fast the map is drawn, and the app's latest log lines. You see all of it first |

Your map, room names, the vacuum's address and name, your login and your photo are never added, and the app takes them out of the log. What you write in the message yourself is sent as it is. Stats and reports go into a Google Form that only I can read, without an account. Change your answer about the stats any time in **Settings → About**.

## Build it yourself

You need JDK 17, the Android SDK and Gradle 8.11:

```bash
git clone https://github.com/AfroUSApl/Vacuum.git
cd Vacuum
gradle assembleDebug
```

The APK is then in `app/build/outputs/apk/debug`. The key that signs the releases is not in this repository, so your own build can't update the official app: uninstall one before you install the other.

The screens are one file, [index.html](app/src/main/assets/index.html). The [Java code](app/src/main/java/com/afrousapl/s5vacuum) handles the network, notifications and updates.

## My other apps

- [ChargeLog](https://github.com/AfroUSApl/ChargeLog): charging and battery monitor
- [Watch9](https://github.com/AfroUSApl/Watch9): companion app for the "Watch 9" smartwatch
- [Polperro 30L](https://github.com/AfroUSApl/Polperro30L): remote for the Polperro L30 dehumidifier

## Thanks

To [Hypfer](https://github.com/Hypfer) and everyone behind [Valetudo](https://github.com/Hypfer/Valetudo), who make it possible to use these vacuums without the cloud.

This is an independent project. It is not affiliated with or endorsed by Valetudo or Roborock.

**Please don't ask the Valetudo developer for help with this app.** If something doesn't work, tell me in an [issue](../../issues), or send a report from **Settings → About** in the app.

## Licence

[MIT](LICENSE)
