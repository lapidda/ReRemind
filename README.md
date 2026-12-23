# ReRemind

An Android TODO app that makes you pick a deadline, then roasts you until the TODO is done. The app speaks German.

<table>
  <tr>
    <td><img src="docs/screenshots/add.png" width="155" alt="New TODO screen with four suggested deadlines"></td>
    <td><img src="docs/screenshots/notification.png" width="155" alt="Notification with a roast and three overdue TODOs, each with a done button"></td>
    <td><img src="docs/screenshots/list.png" width="155" alt="TODO list with overdue, open and done sections"></td>
    <td><img src="docs/screenshots/settings.png" width="155" alt="Settings for awake time, work time and work days"></td>
    <td><img src="docs/screenshots/alert.png" width="155" alt="Settings for vibration, sound, repeating and a button to try them out"></td>
  </tr>
  <tr>
    <td align="center">Pick a deadline</td>
    <td align="center">Get roasted</td>
    <td align="center">See what is overdue</td>
    <td align="center">Set your quiet times</td>
    <td align="center">Choose your torture</td>
  </tr>
</table>

## What it does

- **You have to pick a deadline.** Each new TODO offers 3 to 5 deadlines based on its title and your free time.
- **Miss it and it gets on your nerves.** All overdue TODOs share one notification, and the roasts get harsher every day.
- **It leaves you alone when it should.** You set when you are awake and when you work. Nothing arrives while you sleep or work.
- **You choose how it annoys you.** Vibration, any ringtone on your phone, or a voice that reads the roast out loud. On request it repeats until you react, for up to a minute.
- **Every notification wants an answer.** "Hab ich gemacht" checks the TODO. "Noch nicht" brings the next notification later the same day.

| Days overdue | Notifications |
| --- | --- |
| 0 | 1, right after the deadline |
| 1 | 2 or 3 |
| 2 | 5 |
| 3 | 7 |
| 4 | 9 |
| 5 and more | 10 |

The most overdue TODO sets the number, and it never goes above 10 a day in total. "Noch nicht" can add to the smaller numbers.

Sounds follow your phone: silent mode, Do Not Disturb and the notification volume all apply. Reading out loud needs a German voice, which most phones have. Without one, ReRemind uses the ringtone.

All data stays on the phone. The app has no internet permission.

## Install

ReRemind is not in the Play Store. You install it from an APK file, which takes about a minute. You need Android 8 or newer.

1. On your phone, open the [latest release](https://github.com/lapidda/ReRemind/releases/latest).
2. Under **Assets**, tap the file that ends in `.apk` and download it. If the browser warns about the file type, choose to keep it.
3. Open the downloaded file from the notification or from your Files app.
4. The first time, Android blocks installs from your browser or Files app. Tap **Settings**, turn on **Allow from this source** and go back.
5. Tap **Install**. If Play Protect asks because it doesn't know the app, you can let it scan the app first.
6. Open ReRemind, set your awake and work times, and allow notifications. Without them, it can't annoy you.

The exact wording differs a little between phones. Once ReRemind is installed, you can turn **Allow from this source** off again.

### Update

Download the APK of the new release and open it. It installs over the old version and keeps your TODOs. Don't uninstall the old version first, because that deletes them.

### Notifications arrive late or not at all?

Some phones stop background apps to save battery. Open the Android settings, go to **Apps > ReRemind > Battery** and choose **Unrestricted**. Also check that notifications are allowed for ReRemind.

## Development

You need JDK 17 or newer and the Android SDK.

```sh
./gradlew testDebugUnitTest lintDebug   # tests and lint
./gradlew installDebug                  # install on a connected phone
```

The rules live in `core/` as plain Kotlin without Android: `FreeTime`, `NagPlanner`, `DeadlineSuggester` and `Roasts`. `nag/Nagger` connects them to alarms and notifications.

### Issues and tickets

New issues get the label `triage`. Once reviewed, they become a `ticket` with acceptance criteria and a milestone, or they are closed with a reason.

### Release

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Push a matching tag, for example `v1.0.1`.

GitHub Actions then tests, builds and signs the APK and publishes the release. This needs the repository secrets `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
