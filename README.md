<div align="center">

<img src="./.github/assets/wordmark.png" alt="Manhwa Chan" width="520"/>

### Manga is better with friends
A manga, manhwa and webtoon reader for Android with an account, friends and a yearly recap.<br/>
Built on [Mihon](https://github.com/mihonapp/mihon), and open source like it.

[![License: Apache-2.0](https://img.shields.io/badge/license-Apache--2.0-0877d2?labelColor=27303D)](./LICENSE)
[![Based on Mihon v0.21.3](https://img.shields.io/badge/based%20on-Mihon%20v0.21.3-5B2EFF?labelColor=27303D)](https://github.com/mihonapp/mihon/releases/tag/v0.21.3)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-1db98a?labelColor=27303D)

[Download](../../releases/latest) · [Changelog](./CHANGELOG.md) · [Set up your own server](./ACCOUNTS.md) · [Privacy](./PRIVACY.md)

<img src="./.github/assets/characters.png" alt="The twelve characters to choose from for a profile" width="800"/>

</div>

## What Manhwa Chan adds

**Your library follows you**
- Sign in with Google or an email address, or don't: reading and downloading work without an account.
- Your library, history and reading progress are saved to your account and come back on any device.
- Downloads are saved as a list, and a new device asks whether to fetch them again.
- Combine a backup from Mihon, another phone or a friend with your library, without losing what's in it.
- Restore points: dated copies on your device, to go back to after deleting something by mistake.

**On your home screen**

<img src="./.github/assets/widgets.png" alt="The widgets: Continue reading, Read next and Reading streak, wide and small" width="560"/>

- Continue reading, a different manga from your library to read every day, and your reading streak.

**Reading Recap**
- Your past month, 3 months or year as a story of up to 16 cards: your first series, your biggest day, a quiz, trading
  cards, your reading status, a time machine, your reading as a book, a receipt and more.
- A card to share when you finish a manga that has ended.

**Together**
- Read together: two people on the same page, and when one scrolls, both do.
- Profiles with your own photo or a character to customize, a banner, a status, your most read manga and a map of your reading days. They're private by default,
  and you choose what they show.
- Share your manga and extensions as a file. A friend opens it, and it's added to theirs. Your history stays with you.
- Friends, with what they're reading if they share it, and messages with pictures and GIFs.
- Reading twin: finds the reader whose taste is closest to yours, says who it is, and lets you say hi. Only for those
  who join.
- Block and report on every person.

**Private mode**
- A button at the top and a PIN open a dark side of the app, with its own library, history and updates.
- 18+ manga move there by themselves. Sources that have both are sorted manga by manga. You can move any manga, or a
  whole category, in or out.
- Nothing in it shows in your library, widgets, notifications, recap or profile.

**Extensions**
- Paste the address of an extension store, and everything in your languages is installed inside of the app.
- Share your sources with another phone as a QR code or a link.

**Easy to start with**
- A short tour on the real screens, and one for each layout the first time you use it. How it works, in the side menu,
  has it all in words.

**Looks**
- Mihon's own layout by default, a Mangazone style, a Webtoon style, or one you put together yourself.
- Bright by default, in the colors of the logo, light or dark. More color themes, and one made from any color you pick.
- The logo in the app takes on your colors, unless you'd rather it didn't.

Everything Mihon does is still here: extensions, trackers, the configurable reader, categories, scheduled updates and
backups.

## Download

Get the APK from [Releases](../../releases/latest). It installs next to Mihon and doesn't touch it.
New versions download themselves on Wi-Fi, and a notification tells you when one is ready to install. To bring your library
over, create a backup in Mihon and choose **Add from another backup** in the side menu.

## Build it yourself

You need JDK 21 and the Android SDK.

```
./gradlew :app:assembleDebug
```

The app builds and works as it is. Accounts and everything social need a free Firebase project of your own:
[ACCOUNTS.md](./ACCOUNTS.md) has the steps. The rules that protect everyone's data are in
[`firestore.rules`](./firestore.rules) and [`database.rules.json`](./database.rules.json).

## Thank you

Manhwa Chan exists because other people gave their work away.

- **[Mihon](https://github.com/mihonapp/mihon)** and [everyone who contributed to it](https://github.com/mihonapp/mihon/graphs/contributors).
  Nearly all of this app is their code, and the idea of what a good reader is comes from them.
- **[Tachiyomi](https://github.com/tachiyomiorg)**, started by Javier Tomás in 2015, which Mihon continues.

If you like the reader, support Mihon on [Patreon](https://patreon.com/mihon/membership) or [OpenCollective](https://opencollective.com/mihon/contribute). Please don't bring problems with Manhwa Chan to them: this is a
separate project they have nothing to do with. Open an [issue here](../../issues) instead.

The recap is inspired by Spotify Wrapped, and two of the layouts by the Mangazone and Webtoon apps. Manhwa Chan isn't
connected to any of them.

## Disclaimer

The developers of this application have no affiliation with the content providers available, and this application hosts
zero content.

## License

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2026 Manhwa Chan contributors

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
</pre>
