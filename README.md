# Home Alone

A kiosk dashboard for an Amazon Fire tablet on Fire OS 7: a clock, the weather, and two big buttons that start a Google Meet video call.

## Install

1. On the tablet, install Google Play, then Google Meet from it. Fire tablets don't ship with either.
2. Sign in to Meet with a Google account that is only for the tablet. Add only the allowed people to that account's contacts.
3. In Meet, open Settings > General and turn on "Only contacts can call me". This is what stops everyone else from calling the tablet.
4. Copy `HomeAlone.apk` to the tablet and open it, or run `adb install -r HomeAlone.apk`.
5. Open Home Alone and tap the clock 7 times. Fill in the two people, the city and a PIN, then save.
6. On the same screen, allow access to contacts, and turn on the kiosk lock last.

To get out later: tap the clock 7 times and enter the PIN.

## How the kiosk lock works, and its limits

Fire OS doesn't let an app become device owner or replace the home screen, so real Android kiosk mode isn't available. The lock is an accessibility service that sees which app is in front and brings the dashboard back when it isn't this app or Meet. The Fire home screen can show for a few seconds after someone presses Home. The power button still works.

## How calls start

Google documents no way for another app to start a Meet call. The app tries the "Meet video call" entry on the contact, then the call intent that Meet inherited from Duo (phone numbers only), and otherwise opens Meet so the person can be picked there.

## Build

`./build.sh` needs a JDK (17 or later) and, on Ubuntu, `apt install aapt apksigner zipalign dalvik-exchange`. It doesn't need the Android SDK. Updates install over the old version only when signed with the same `home-alone.keystore`, which is kept out of git.

Weather data: [Open-Meteo](https://open-meteo.com/).
