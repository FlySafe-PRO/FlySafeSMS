# FlySafeSMS

FlySafeSMS lets trusted contacts request a paragliding pilot’s location by SMS if the pilot is injured or unable to use their phone. After setup, the pilot’s phone verifies the request and replies automatically with a GPS fix or a last known location. This can work without mobile data when SMS service and a location fix are available.

## Download APK
<p>
  <a href="https://github.com/FlySafe-PRO/FlySafeSMS/releases/latest">
    <img alt="Download FlySafeSMS APK" src="https://img.shields.io/badge/Download-APK-brightgreen?style=for-the-badge" />
  </a>
</p>

## Two ways to request a location

- **FlySafe friends** — both people install FlySafe SMS and sign in. Search the FlySafe directory by name, allow sharing, then have the requester tap your name to generate the SMS.
- **Private code** — only the person sharing their location needs the app. Generate a code and share the exact request line or invite a number through your SMS app. The recipient sends just `#FlySafeSMS <code> GPS` back by carrier SMS. Anyone with a copy can request repeated replies from any number. Revoke the code or log out to invalidate all copies. Disabling automatic replies pauses both methods.

## Features
- Readiness check on the main screen: a large yellow warning for any condition that stops replies (replies off, missing SMS or location permission, location not set to “Allow all the time”, location turned off, roaming replies off), with a button that opens the right setting
- In-app explanations of FlySafe vs FlySafe SMS, how to add friends, and fresh GPS vs last known requests
- Add/remove friends and manage per-friend location sharing
- Auto-reply to verified SMS requests (GPS or last-known)
- Automation rules: choose the SMS trigger (friends and private code, or a random code the app creates for a chosen number), the conditions (minimum battery level, roaming) and the actions (GPS reply, battery level in the reply, siren, flashing light). The siren and light are off by default, last one minute and stop when the phone is unlocked
- Emergency SMS request shortcuts
- Edge-to-edge UI with dark mode support

## How It Works
On a new sign-in, turn on automatic emergency SMS replies at the top of the main screen. Tap a rule to set its conditions, including replies while roaming, and its actions. The app explains SMS, location and background location separately before each Android prompt. Declining a step pauses setup. Use the permission warning on the main screen to try again. Upgrades keep the existing signed-in pilot’s reply settings.

Approve a friend or generate a private code above the friends list. Test the rule before flying. A request can still be sent through the regular SMS app when automatic replies are off.

FlySafeSMS verifies incoming friend requests against the cached list of contacts you have allowed to request your location. If authorized, it sends the reply to the number Android reported as the SMS sender. The pilot can leave the app in the background with the screen locked.

### Critical Behavior Details
- **Incoming request formats**: `#FlySafe <uid> <lockey> <type>` and the legacy wrapped form with an embedded reply phone and suffix
- **Types supported**: `GPS`, `LastKnownLocation`, `ALL`
- **Verification**: friend requests are only honored if the sender’s UID + lockey match the cached friends list **and** location sharing for that friend is enabled.
- **Caching dependency**: friend verification uses the locally cached friends list. Ensure you have refreshed friends after login.
- **Roaming guard**: if “Also reply while roaming abroad” is off in a rule, that rule ignores requests while roaming.
- **GPS timeout**: GPS requests start a location foreground service for up to **2 minutes**. If a fresh fix is unavailable, the app attempts to use the last known location.
- **LastKnownLocation**: Uses the most recent cached fix Android makes available from an enabled location provider.

## Permissions
- SMS: `RECEIVE_SMS`, `SEND_SMS`
- Location: `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`
- Background location (Android 10+): `ACCESS_BACKGROUND_LOCATION`
- A location foreground service keeps the app running while it obtains a fresh fix for an authorized reply.

On Android 10+, background location is a separate permission. The app will prompt you to allow “**Allow all the time**” so it can respond when running in the background.

## Privacy
- Uses local storage for session and preferences
- Does not include any hardcoded secrets
- The active private code is account-bound in Android no-backup storage. FlySafe SMS never uploads it. Shared copies may remain in messaging apps.

## Debugging
Logcat tag is `FlySafeSMS`. The app logs rejected requests, missing location fixes, and Android's SMS send result without including phone numbers, SMS bodies, or reply coordinates in these diagnostic events.

## Build
Open in Android Studio and run `assembleDebug` or `assembleRelease`.

## Automatic Releases (GitHub)
Publish a GitHub release from the versioned commit to attach the signed APK and release the AAB to Google Play production, where it goes through Google review. If Play refuses the production release, the workflow releases the same bundle to internal testing instead, ready to promote in Play Console. Bump `versionCode` and `versionName` together (1.3.0 is 10300). A push to master alone does not publish. A manual Play workflow run builds and saves the signed bundle without submitting it to Play.

The APK workflow:
- Runs on `release.published`
- Checks out the repo and sets up JDK 21
- Decodes secrets for `google-services.json` and the signing keystore
- Builds a signed release APK with `:app:assembleRelease`
- Uploads the generated APK(s) to the GitHub Release assets

## Contributing
Issues and pull requests are welcome.

## License
MIT License. See `LICENSE`.
