# Hindi Trailers for Android TV

An Android TV / Google TV app that shows only **new official movie and web series trailers**, in two tabs: Hindi and English. It is made for the TV remote, and needs no account and no API key.

![Hindi tab](docs/hindi.png)

## Why

Finding new Hindi trailers on a TV means digging through songs, clips, reaction videos and versions in other languages. This app collects the trailers from official studio and streaming channels and leaves out the rest.

## Features

- **Hindi** and **English** tabs, each with New this week, Upcoming, Teasers and More trailers
- Release dates such as "Releases 8 Jan 2027", read from the video's title and description
- The same film posted by several channels is shown once
- Trailers you have opened are marked "Watched"
- Checks for new trailers when opened, and about every 3 hours in the background
- Shows the saved list when the TV is offline

| English | Teasers |
|---|---|
| ![English tab](docs/english.png) | ![Teasers](docs/teasers.png) |

## How it works

1. `Store` reads the public YouTube RSS feeds of the channels in `app/assets/channels.txt`.
2. `Filter` decides if each video is a trailer, its language, whether it is a series, and its release date.
3. `MainActivity` shows the list. Pictures load only near the visible rows, to stay light on small TV devices.
4. `SyncJob` repeats the check in the background.

Plain Java with no third-party libraries. The APK is about 120 KB.

## Install

You need Android TV or Google TV with Android 8 or newer, and a YouTube app on the TV. Trailers open in that app; this one does not play or download videos itself.

Get the APK from **Releases** if there is one, or build it. Then turn on Developer options and USB or wireless debugging on the TV, connect `adb` to it, and run:

```bash
adb push HindiTrailers.apk /data/local/tmp/
adb shell pm install -r /data/local/tmp/HindiTrailers.apk
```

(`adb install` can hang on some Android 14 TVs, so this copies the file first.)

## Build

With JDK 17 and an Android SDK that has build-tools 34.0.0 and platform android-34:

```bash
export ANDROID_HOME=/path/to/android-sdk
bash build.sh
bash test.sh
```

## Known limits

- Language and dates come from the video's text, so a trailer is sometimes missed or put in the wrong place.
- Each feed lists only a channel's latest 15 videos. If the TV is off for days, trailers from busy channels can be missed.
- Tested on one device: Chromecast with Google TV (HD), Android 14.
- The list returns by itself at the end of a trailer only in SmartTube.

## How it was made

I came up with the idea, chose what it should do, and tested it on my own TV. The code was written with [Claude Code](https://claude.com/claude-code).

## Credits and notice

- Code: [MIT License](LICENSE)
- Font: Outfit, [SIL Open Font License](app/assets/fonts/OFL.txt)

This project is not connected to YouTube, Google or any studio, channel or streaming service. Trailers, pictures and names belong to their owners. The screenshots show them only to explain the app.
