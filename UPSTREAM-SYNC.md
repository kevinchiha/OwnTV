# Keeping KevBox Live in step with upstream OwnTV

KevBox Live is a fork of [ahXN00/OwnTV](https://github.com/ahXN00/OwnTV). The fork lives on the
`kevbox-live` branch of `kevinchiha/OwnTV` and changes as few upstream files as it can: new code
sits under `app/src/main/java/tv/own/owntv/kevbox/`, the rebrand overrides Core's strings and art
by resource name, and every edit to an upstream file carries a `KevBox:` comment. This file says
how to take a new upstream release, check that nothing KevBox did got lost, and publish.

## One-time setup

1. Add upstream as a remote and fetch its tags:

   ```sh
   git remote add upstream https://github.com/ahXN00/OwnTV.git
   git fetch upstream --tags
   ```

2. Sign `gh` in with an account that can create releases on `kevinchiha/OwnTV`:
   `gh auth login`, then `gh auth status` to confirm.

3. Create `~/secrets/kevbox-keys/kevbox-live.env` with exactly these two lines, filled from the
   KevBox Supabase dashboard (Project settings, API), then `chmod 600` it:

   ```sh
   KEVBOX_SUPABASE_URL=https://<project-ref>.supabase.co
   KEVBOX_SUPABASE_ANON_KEY=<the anon public key>
   ```

   The anon key ships inside the APK, but it stays out of the repo. Only `release.sh` reads this
   file, and it never prints it.

4. The release keystore needs nothing new. `~/secrets/kevbox-keys/release.env` already holds the
   `NUVIO_RELEASE_*` values for `kevboxtv.jks`, the KevBox TV key, and `release.sh` maps them to
   the `KEYSTORE_*` variables `app/build.gradle.kts` reads.

5. `apksigner` and `aapt2` come from the newest `$ANDROID_HOME/build-tools/*` (default
   `/home/kevin/Android/Sdk`).

## Where the fork starts

`kevbox-live` is not built on an upstream release tag. It branched from upstream `main` at
`fd74926d` ("Merge pull request #256 from ahXN00/bump/core-1.0.67"), which `git describe` calls
`v5.1.0-25-gfd74926d`: 25 commits past `v5.1.0`, with Core pinned at `1.0.67` where `v5.1.0` pins
`1.0.64`. The version rule below counts only release tags, so the first KevBox Live release is
still labelled `5.1.0.1`, and it carries those 25 upstream commits and the newer Core.

Every step below works out the starting point with `git merge-base` rather than a tag name.

### Upstream releases merged

| Upstream tag | Core | Merged | First KevBox release |
| --- | --- | --- | --- |
| `v5.2.1` (includes `v5.2.0`) | `1.0.69` | 2026-10-26, merge `05643f20` | `5.2.1.1` |
| `v5.2.2` | `1.0.71` | 2026-11-18, merge `306261b8` | `5.2.2.1` |
| `v5.2.3` | `1.0.73` | 2027-01-01, merge `505954bf` | `5.2.3.1` |

What the `v5.2.3` merge changed for KevBox Live:

- Core's live tuner now keeps its own "app is hidden" flag. `PlaybackEngines.onAppBackgrounded()` sets it,
  and until `onAppForegrounded()` or `PlaybackEngines.discardBackgroundRestore()` clears it, no channel
  is tuned for full screen: the tune is only remembered. The box still previews, so OK looks fine, but
  CH+/CH− stay on the old channel (seen on the emulator). `MainActivity` skips the foreground call when the gate is
  not Open or the line changed, and drops the stream for good after a line switch, so both places now
  call `engines.discardBackgroundRestore()`. Calling the per-engine `discardBackgroundRestore()` instead
  leaves it that way. Check both after any change to `onVisibility` or to these three Core calls.
- Core also brings a full-screen mpv channel back after Home or standby itself, so the shell's visibility
  listener (and KevBox's gate check in it) is gone; the gate check in `onVisibility` covers it.
- CH+/CH− step through the list a channel was opened from (Favorites, a category), as upstream now does.
  `EpgViewModel.zapListNow()` is that list, for OK and a held Back alike; search results pass none and step
  through the channel's own category. Back after CH+/CH− stays in the open list when it holds the channel
  (`LiveViewModel.revealInOpenList`).
- Hidden: the Files section (`LiveOnly.sectionToOpen` sends it to Live TV), its online lyrics, online covers
  and "Back keeps playing" rows, TheIntroDB, Free frame timing, "Check certificates on mpv", the profile
  rows Save watch history and Allow downloads, and the Record / Download remote action. Files' "Add
  playlist" opened the add-source form: cut in `SettingsScreen.kt`.
- Kept in: the Archive page (a channel's past days, from the player and the guide), Favorite as a remote
  action, hidden channel numbers everywhere.
- Catch-up now opens on the hardware decoder's direct path in mpv. The emulator cannot show it (its hardware
  decoder is off and Core skips its own fallback there: "This TV's video decoder is busy"), so check catch-up on a TV.
- Kept out: upstream leaves focus on the menu when Search is opened from it. KevBox's Search still takes the
  cursor to its field (`focusOnOpen` is not read in `SearchScreen.kt`).
- `ChannelDao`'s name queries take a key from `nameKeyOf` (lower case), not the typed text. They still take
  a `String`, so passing raw text compiles and misses names with capital accented letters.
- "Starting soon" keeps KevBox's own list: upstream's `startingSoon()` shows tomorrow only once today has
  nothing left in any sport, which would empty a sport that only plays tomorrow.
- Core 1.0.73 moves the app database to version 58, so a box on 5.2.3 cannot go back to 5.2.2 without
  clearing the app's data. The upgrade fills a name key for every channel; `DatabaseMigrationScreen` shows
  while it takes over a second.

What the `v5.2.2` merge changed for KevBox Live:

- Upstream split big files: EPG sources code moved to `EpgSourceRow.kt` and `EpgSourceForm.kt`, Settings
  search and startup dialogs to `SettingsSearchEntry.kt` and `StartupSettingsDialogs.kt`, and Search got
  `SearchFieldRow.kt`. KevBox's changes moved with the code; the table below has their new proofs.
- Kevin's picks for the new rows (2026-11-18): picture-in-picture off and hidden; auto frame rate (films
  and the new Live TV switch) off and hidden; guide Move up / Move down and its priority line hidden;
  Player buttons hidden. Start on boot or wake, the Settings PIN lock and menu labels stay visible on
  their defaults (off, off, never). `kevbox/settings/HiddenSettingsOff.kt` keeps Live auto frame rate and
  picture-in-picture off, because Core's Live switch copies the old single auto frame rate switch until
  it migrates.
- Upstream's Settings search entries need `key = LiveOnlySettings.X` too, or a hidden row still turns
  up in search (the two auto frame rate entries did). Search for the hidden rows' words after a merge.
- Kept out: Core's local auto-sync listener (members cannot pair devices), upstream's "focus the playing
  channel" in Live TV, and the two last-channel startup choices.
- Core 1.0.71 dropped `SourceRepository.updateSource` (KevBox now calls the DAO update itself in
  `CoreLocalSources.kt`), changed `snapshotChannels` and removed Sports' `returnToMatch`.
- Core 1.0.71 moves the app database to version 53. A 5.2.1.x build crashes on that database, so a box
  on 5.2.2 cannot go back to 5.2.1 without clearing the app's data.

What the `v5.2.1` merge changed for KevBox Live:

- 21 files conflicted. Upstream's own UI cleanup deleted `ContentPane.kt` (its empty state held
  KevBox's "no add source" cut); nothing replaced its add-source button, so the row went from the
  table.
- Kept out: Sports (see "Live TV only"; back in full since 2026-10-28), Search's new filter buttons (Live TV, TV Shows, Movies,
  Series), hidden with `if (false)` like the old tabs, and upstream's "OK previews, OK again
  watches" guide change (upstream PR #300), which runs only in the TV Guide section KevBox hides.
  Live TV keeps its own box flow.
- Kept in, by Kevin's choice: the five new player settings (software decoding above 1080p, FFmpeg
  audio, audio delay per output, Prefer SDR in place of the HDR switch, the Automatic catch-up time
  zone). A setting's value no longer turns the accent colour when it differs from the default:
  upstream's `SettingValue` rows have no such flag.
- Core 1.0.69 broke KevBox code in four places: `ProviderName` and `ProviderTags` moved to
  `tv.own.owntv.core.live`; `SourceDao.unlink` is gone, so `kevbox/playlist/CoreLocalSources.kt`
  deletes the `profile_source` rows itself (see "Why Core is not forked"); `SetupViewModel.createProfile`
  takes a `picture`; `StageGlyphs.kt` now reads Core's `StageGlyph` list, with KevBox's cog added on
  top, and upstream's `StageGlyphsTest` leaves the cog out.
- More's Settings cards are hidden by group (`setOf(SettingsGroup.PROFILE, SettingsGroup.CONTENT)`)
  instead of by position, so a reorder upstream can no longer hide the wrong cards.

## Merge steps for each upstream release

Merge upstream's release tag, never `upstream/main`. Upstream's `main` moves ahead of its last
release every time Core publishes and the pin bump merges itself. Only merge a tag that comes
after the fork's starting point: `git merge-base --is-ancestor fd74926d vX.Y.Z` must exit 0. A
tag that fails it (a hotfix such as `v5.1.1` cut from `v5.1.0`) misses some of the 25 commits the
fork already has; read its changes before deciding to take it.

1. Fetch and update, then branch, so `kevbox-live` stays releasable while the merge is under way:

   ```sh
   git fetch upstream --tags
   git switch kevbox-live
   git pull --ff-only
   git switch -c sync/upstream-vX.Y.Z
   ```

2. Run the hidden-features sweep below on the new tag before you merge, so you know what to look
   for.

3. Merge the tag: `git merge --no-commit vX.Y.Z`.

4. Resolve conflicts by keeping upstream's change and every `KevBox:` block. The proof commands in
   the table below show which KevBox change each file must still hold. Generated files
   (`kevbox_brand_strings.xml`, the art overrides) are never merged by hand: take either side and
   regenerate them in the next step. When upstream deleted a file KevBox changed, check what replaced
   it, accept the deletion (`git rm`) and drop its row from the table. Splitting the conflicted files
   between helpers by area (settings, shell and player, guide/Live TV/search) worked for `v5.2.1`;
   none of them may build or touch git while the others work.

5. If `owntvCore` in `gradle/libs.versions.toml` moved, rerun both rebrand scripts and commit what
   they write (see "Regenerating the rebrand"). Then build: a Core change shows up as compile errors
   in fork-only code under `kevbox/`, which no merge conflict flags. Run `CoreContractTest` (see
   "Error reporting") once it compiles.

6. Check the result:

   ```sh
   bash tools/kevbox/check-divergence.sh
   python3 tools/kevbox/rebrand-strings.py --check
   python3 tools/kevbox/rebrand-art.py --check
   ./gradlew assembleStandardRelease
   bash tools/kevbox/check-brand.sh app/build/outputs/apk/standard/release/app-standard-release-unsigned.apk
   ./gradlew testStandardDebugUnitTest lintStandardDebug
   ```

   Then run every proof command in the table. `check-divergence.sh` fails on any changed upstream
   file that has a diff hunk without a `KevBox:` comment or is missing from the table, so a file
   that upstream's merge rewrote shows up there.

   The build's `verifyI18nLiterals` task fails on new literals (a new hidden key, raw SQL) and on
   entries for literals the merge removed. Classify each new one with
   `python3 tools/i18n/check_hardcoded_strings.py classify-safe --path <file> --text '<text>' --category <category>`,
   then clear the stale ones with `python3 tools/i18n/check_hardcoded_strings.py prune-safe`.
   KevBox tests that count things (`LiveOnlySettingsTest`'s hidden keys) and upstream tests that a
   KevBox change touches need updating too.

7. Run the hidden-features sweep's after-merge commands, and compare their hits with the ones the
   same commands give on `kevbox-live`: any new hit is a new route.

8. Try it on the Android TV emulator, both a debug build and the signed x86_64 release build
   (a release build has crashed on start where the debug one ran). Then put a signed arm release
   build on Kevin's TV with `VERSION_NAME=A.B.C.0` and its version code (`A*1000000 + B*10000 +
   C*100`): one below `A.B.C.1`, so the real release still installs over it through the updater.

9. Merge the branch into `kevbox-live` (`git merge --no-ff sync/upstream-vX.Y.Z`), push
   (`git push origin kevbox-live`), then release `A.B.C.1`. Add a row to "Upstream releases merged".

## Changed upstream files

Every upstream file this fork changes, and a command that proves the KevBox change survived a
merge. Each `grep` must print at least one line. `check-divergence.sh` reads the first column, so
keep one file per row, with its full path.

| File | Proof the change survived |
| --- | --- |
| `app/build.gradle.kts` | `grep -n 'tv.kevbox.live' app/build.gradle.kts && grep -n 'id("io.sentry.android.gradle") version "6.23.0"' app/build.gradle.kts && grep -n 'io.sentry:sentry-android-ndk:8.60.0' app/build.gradle.kts && grep -n 'kevbox.sentryDsnDebug' app/build.gradle.kts && grep -n 'ignoredBuildTypes.set(setOf("debug"))' app/build.gradle.kts && grep -n 'kevbox.updateFeed' app/build.gradle.kts && grep -n '"KEVBOX_UPDATE_FEED", javaString("")' app/build.gradle.kts && grep -n 'useLegacyPackaging = true' app/build.gradle.kts && grep -n 'extras/openvpn/ics-openvpn-v0.7.64-skeleton-ovpn2.aar' app/build.gradle.kts` (the KevBox package name; Sentry plugin, SDK, `SENTRY_DSN` and the `sentry { }` block, 0.3; the silent updater's `KEVBOX_UPDATE_FEED`, blank in release; the OpenVPN engine AAR and extracted native libraries, 0.6) |
| `app/src/main/AndroidManifest.xml` | `grep -n 'io.sentry.auto-init' app/src/main/AndroidManifest.xml && grep -n 'SentryTestReceiver' app/src/main/AndroidManifest.xml && grep -n 'android:permission="android.permission.DUMP"' app/src/main/AndroidManifest.xml && grep -n 'UPDATE_PACKAGES_WITHOUT_USER_ACTION' app/src/main/AndroidManifest.xml && grep -n 'SilentUpdateReceiver' app/src/main/AndroidManifest.xml && grep -n 'android:name=".kevbox.home.HomeRowsBootReceiver"' app/src/main/AndroidManifest.xml && grep -n 'android:name=".kevbox.home.HomeLogoArtProvider"' app/src/main/AndroidManifest.xml && grep -n 'android:name="de.blinkt.openvpn.core.OpenVPNService"' app/src/main/AndroidManifest.xml && grep -n 'android:name="de.blinkt.openvpn.core.keepVPNAlive" tools:node="remove"' app/src/main/AndroidManifest.xml && grep -n 'QUERY_ALL_PACKAGES' app/src/main/AndroidManifest.xml && grep -n 'android:name=".kevbox.vpn.VpnConsentActivity"' app/src/main/AndroidManifest.xml` (the OpenVPN engine's VPN service, every other engine component removed, and the engine's `QUERY_ALL_PACKAGES` dropped, 0.6; the translucent, non-exported `VpnConsentActivity` for Android's one-time VPN prompt, after the logo card provider, 0.6; Sentry starts by hand after CrashRecorder; the shell-only Sentry test receiver, 0.3; the silent self-update permission and its result receiver; the home screen rows' receiver for boot and `INITIALIZE_PROGRAMS`, declared after `SilentUpdateReceiver`, and the rows' read-only logo card provider right after it) |
| `app/proguard-rules.pro` | `grep -n -- '-keep class de.blinkt.openvpn.\*\* { \*; }' app/proguard-rules.pro` (R8 keeps the OpenVPN engine whole: JNI, AIDL binders, its serialised profile, 0.6) |
| `app/src/main/java/tv/own/owntv/MainActivity.kt` | `grep -n 'kevbox.onForeground()' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -n 'kevbox.ui.QuietAccessibility.install(this)' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -c 'KevBoxAutoSetup(' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -n 'LaunchedEffect(profile) { gateSession.authenticateProfile(profile) }' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -n 'get<tv.own.owntv.kevbox.usage.LastPress>().press()' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -n 'get<tv.own.owntv.kevbox.session.LoginFileSignIn>().check()' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -A8 'override fun onNewIntent' app/src/main/java/tv/own/owntv/MainActivity.kt | grep 'LoginFileSignIn>().check()' && grep -n 'else engines.discardBackgroundRestore()' app/src/main/java/tv/own/owntv/MainActivity.kt && grep -A1 -n '^        engines.onAppBackgrounded()' app/src/main/java/tv/own/owntv/MainActivity.kt | grep 'engines.discardBackgroundRestore()'` (the count must be 2. 0.5: `dispatchKeyEvent`, added after `onStart`, stamps every key down as the watching diary's last press; `onUserInteraction` is not used because Android calls it on Home too. Login file: `onResume`, which upstream does not override, and upstream's `onNewIntent` check KevBox Setup's login file; see below) |
| `app/src/main/java/tv/own/owntv/OwnTVApp.kt` | `grep -n 'releaseRepo = "kevinchiha/OwnTV"' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'epg.GuideFeeds>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'release.UpdateProfileAttacher>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'network.DnsDefault>().applyOnce()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'refresh.PlaylistRefreshSetting>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'KevBoxSentry.start(this, BuildConfig.SENTRY_DSN)' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'usage.LiveCheckin>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'errors.ErrorWatchers>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'KevBoxSentry.bind(GlobalContext.get().get(), GlobalContext.get().get(), appScope)' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'usage.PlayWatcher>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'usage.DiaryWatcher>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'sports.SportsDefaults>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'release.SilentUpdateScheduler>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'home.HomeRowsSync>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'KevBox: no auto-sync listener' app/src/main/java/tv/own/owntv/OwnTVApp.kt && grep -n 'settings.HiddenSettingsOff>().start()' app/src/main/java/tv/own/owntv/OwnTVApp.kt` (0.3: Sentry starts on the line after `CrashRecorder.install(this)`; the usage check-in; the error watchers, which start the reporter; Sentry's user and breadcrumbs, bound on the line before the watchers start so the reporter's first entries become breadcrumbs too. 0.4: the play watcher, on the line before the error watchers start, so the reporter's first failure already reaches the play notes. 0.5: the watching diary, on the line after the play watcher starts. Sports: SportsDefaults starts every profile on Any commentary language unless it picked its own, 2026-10-28. Home screen rows: HomeRowsSync starts on the line after SilentUpdateScheduler, 2026-10-29. v5.2.2: Core's local auto-sync listener does not start, since members cannot pair devices) |
| `app/src/main/java/tv/own/owntv/features/shell/ShellViewModel.kt` | `grep -n 'LiveOnly.sectionToOpen(section)' app/src/main/java/tv/own/owntv/features/shell/ShellViewModel.kt && grep -n 'LiveOnly.menuSections(it)' app/src/main/java/tv/own/owntv/features/shell/ShellViewModel.kt && grep -n 'flowOf(tv.own.owntv.kevbox.settings.LiveOnlySettings.ACCENT_HEX)' app/src/main/java/tv/own/owntv/features/shell/ShellViewModel.kt && grep -n 'flowOf(tv.own.owntv.kevbox.settings.LiveOnlySettings.FOCUS_HIGHLIGHT_HEX)' app/src/main/java/tv/own/owntv/features/shell/ShellViewModel.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt` | `grep -n 'onOpenMenu = focusRail' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'KevBox: Live TV is always the grid' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'kevbox.live.LiveVideoLayer(' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'liveVideoSite(liveVideoStage' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'if (playerChromeReady) PlayerHud(' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'kevbox.live.isBackToGrid(' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'kevbox.live.holdBackOpensBox(' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'guidePlayChannel(boxed, epgVm.zapListNow()' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'liveVm.revealInOpenList(playingChannel)' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'MainSection.LIVE_TV -> previewChannelState.value?.let' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'epgVm.state.value.channels.none' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'exitPlayerWith(false)' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'liveVm.keepInBox(playingChannel)' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'kevbox.ui.KeptHidden' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'if (playerMode != PlayerMode.NONE) previewChannelState.value else null' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'RemoteShortcutAction.OPEN_PROFILE_SWITCHER -> Unit' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'liveGuideExpanded && (!railHasFocus' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'menuInUse = railFocused' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'selectedSection == MainSection.LIVE_TV -> 0.dp' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'val multiviewEnabled = false' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'val recordWatchingEnabled = false' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'takeIf { tv.own.owntv.kevbox.live.LiveShortcuts.continueChannel(it) != null }' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'R.string.kevbox_settings_startup_channel_unavailable' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'when (tv.own.owntv.kevbox.live.LiveShortcuts.resolve(action))' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'if (false && isFull && playerChromeReady' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'koinInject<tv.own.owntv.kevbox.errors.PlaybackScene>()' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'kevboxScene.update(channel, category, inBox' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -n 'backLongFired -> Unit' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'LiveOnly.SHOW_CONTINUE_PILL' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'onLongSelect = { ch -> liveVm.removeFromHistory(ch.id)' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF '(selectedSection == MainSection.SPORTS && liveVideoStage.boxSection == MainSection.SPORTS)' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'if (selectedSection == MainSection.SPORTS) sportsPlayback.pendingMatch.value = m to null' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'android.os.Build.VERSION.SDK_INT < 31 || kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt && grep -nF 'silentUpdatePrefs.fallbackNeeded(tv.own.owntv.BuildConfig.VERSION_NAME, System.currentTimeMillis())' app/src/main/java/tv/own/owntv/features/shell/OwnTVShell.kt` (the error reporter's scene hook after `liveVideoStage`, 0.3; Sports stays composed behind full screen while its match page owns the box, and the goal toast's switch sets the match page Back lands on, 2026-10-28; the last two: the startup update card runs only below Android 12, or once the silent updater gave a release up, found it without a silent block, or left it uninstalled 72 h after the block's `after`, 2026-10-29) |
| `app/src/main/java/tv/own/owntv/ui/stage/StageComponents.kt` | `grep -nF 'if (count.isNotEmpty()) Text(count' app/src/main/java/tv/own/owntv/ui/stage/StageComponents.kt && grep -nF 'spacedBy(2.mpx), // KevBox: 8 upstream' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt` |
| `app/src/main/java/tv/own/owntv/ui/stage/StageDraw.kt` | `grep -c 'this.bakedBackground(listOf(' app/src/main/java/tv/own/owntv/ui/stage/StageDraw.kt` (the count must be 2) |
| `app/src/main/java/tv/own/owntv/features/shell/components/StageRail.kt` | `grep -n 'KevBox: no profile at the bottom of the menu' app/src/main/java/tv/own/owntv/features/shell/components/StageRail.kt && grep -n 'state == RailState.HIDDEN && edgeGlow' app/src/main/java/tv/own/owntv/features/shell/components/StageRail.kt` |
| `app/src/main/java/tv/own/owntv/features/epg/ProgrammeDayPage.kt` | `grep -n 'val buttons = tv.own.owntv.kevbox.live.programmePageActions(time)' app/src/main/java/tv/own/owntv/features/epg/ProgrammeDayPage.kt && grep -n 'val checked = tv.own.owntv.kevbox.live.programmePageActions(time)' app/src/main/java/tv/own/owntv/features/epg/ProgrammeDayPage.kt` (no Record buttons on the Program details / Archive page, 2027-01-01; they had been there since v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/epg/GuideStage.kt` | `grep -n 'liveVideoSite(videoStage' app/src/main/java/tv/own/owntv/features/epg/GuideStage.kt && grep -n 'private const val GUIDE_MENU_RECORD_GROUP = false' app/src/main/java/tv/own/owntv/features/epg/GuideStage.kt && grep -n 'if (GUIDE_MENU_RECORD_GROUP)' app/src/main/java/tv/own/owntv/features/epg/GuideStage.kt` |
| `app/src/main/java/tv/own/owntv/player/MpvVideoSurface.kt` | `grep -n 'if (subOn && subtitles)' app/src/main/java/tv/own/owntv/player/MpvVideoSurface.kt && grep -n 'fun ExoSubtitleLayer' app/src/main/java/tv/own/owntv/player/MpvVideoSurface.kt` |
| `app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt` | `grep -n 'if (!liveMode) Row(' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'rememberPlaylistFirstSync' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'liveVm.reveal.collectAsStateWithLifecycle' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'class SidebarExit(val row: Int, val oldState' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'if (liveMode) { enterColumn(); return@invoke true }' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'GuideSidebar.expanded(expanded, focusAt, entryUnderWay)' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'to < 0 -> liveMode' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'focusFollowsSelection = false' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'GuideSidebar.rightOrOk(key, liveSelected' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'videoStage?.boxSlide = ' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'okOnRow = liveMode' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'LocalLiveVideoStage.current' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'val previewChannelState = liveVm.previewChannel' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -nF 'val focus by remember(index) { derivedStateOf { guideRowFocusArgs(' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'import tv.own.owntv.ui.components.chNavPaging' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'enabled = gridChNavEnabled, upSkip = gridChNavUpSkip, downSkip = gridChNavDownSkip' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'selectedIndex = GuideSidebar.markedRow(openIndex, columnCursor, columnHasFocus)' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'headingAt\[index\]?.let { GuideGroupHeading(it, first = index == 0) }' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'matchText = matchText, // KevBox: matching shows get an accent outline' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'private fun GuideGroupHeading(' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -n 'if (videoStage.swallowsBack()) return@BackHandler' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -nF 'groupPaging = gridChNavEnabled' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -nF 'GuideHeading.Kind.BEYOND -> R.string.kevbox_shows_later' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt && grep -nF 'if (liveMode) vm.zapListNow() else channelsNow' app/src/main/java/tv/own/owntv/features/epg/EpgScreen.kt` (the guide search's group headings sit inside their first row's item, so rows still count channels only; matching shows are outlined) |
| `app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt` | `grep -n 'fun onFullscreenExited(keepStream: Boolean' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'fun keepInBox(channel: ChannelEntity)' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'MutableStateFlow(tv.own.owntv.kevbox.settings.LiveOnlySettings.PREVIEW_SOUND)' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'LiveOnlySettings.REMEMBER_CATEGORY_LIVE) return@launch' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'LiveOnlySettings.REMEMBER_CHANNEL_LIVE) return@launch' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'private fun kevBoxLiveHost(' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'vodEngineOverride = tv.own.owntv.kevbox.settings.LiveOnlySettings.CATCHUP_ENGINE' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'kevbox.errors.LadderEvents.record(reason)' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -nF 'fun removeFromHistory(channelId: Long, onDone: () -> Unit = {})' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt && grep -n 'fun revealInOpenList(channel: ChannelEntity)' app/src/main/java/tv/own/owntv/features/live/LiveViewModel.kt` |
| `app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt` | `grep -n 'KevBox: every channel shows' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'KevBox: reload when a playlist finishes a sync' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'channelDao.channelsAfterCategory(filter.id' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'MAX_CHANNELS = 40_000' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'val headings: List<tv.own.owntv.kevbox.live.GuideHeading>' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'private val showSearch: tv.own.owntv.kevbox.live.ShowSearch by lazy' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'fun inCategory(ch: ChannelEntity): Boolean' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'private suspend fun guideSearchGroups(' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'val guideOrder = when (sortGuideMode)' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -nF 'found.beyond.map(::matched)' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -nF 'nameKeyOf(tv.own.owntv.kevbox.live.longestWord(q))' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt && grep -n 'fun zapListNow()' app/src/main/java/tv/own/owntv/features/epg/EpgViewModel.kt` (the guide's search also finds channels by a show they carry, grouped Channels / On now / Next 24 hours, On now in the grid's own order) |
| `app/src/main/java/tv/own/owntv/features/live/LiveStage.kt` | `grep -n 'LiveOnly.categoryName' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -n 'stepper.stepTo(tv.own.owntv.kevbox.live.CategorySteps.itemIndex' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -n 'val entries = remember(railItems, railCounts, recentLabel' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -n 'if (!focusFollowsSelection' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -n 'liveVideoSite(videoStage, tv.own.owntv.kevbox.live.VideoSite.BOX' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -n 'if (holdStage.swallowsBack()) return@BackHandler' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt && grep -nF '.categoryGroupPaging(' app/src/main/java/tv/own/owntv/features/live/LiveStage.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/components/CategoryBrowserOverlay.kt` | `grep -n 'jumpToBlocks = true, // KevBox' app/src/main/java/tv/own/owntv/features/shell/components/CategoryBrowserOverlay.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/components/ChannelListOverlay.kt` | `grep -nF 'onLongSelect: ((ChannelEntity) -> Unit)? = null' app/src/main/java/tv/own/owntv/features/shell/components/ChannelListOverlay.kt && grep -nF 'swallowHeldOk(heldOk)' app/src/main/java/tv/own/owntv/features/shell/components/ChannelListOverlay.kt` (Hold OK takes a channel off Recently watched in the player's history panel, 2026-10-16) |
| `app/src/main/java/tv/own/owntv/ui/components/StageGlyphs.kt` | `grep -n 'OwnTVIcon.GEAR to "M12.22 2h' app/src/main/java/tv/own/owntv/ui/components/StageGlyphs.kt` (KevBox's cog; upstream's GEAR drawing read as a sun) |
| `app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt` | `grep -n 'LiveOnly.categoryName' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'copy(movies = emptyList(), series = emptyList())' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'filter { it == SearchIntent.CHANNELS }' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'kevbox_search_field_hint' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'onLongClick = { openInGuide(e) }' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'tv.own.owntv.kevbox.live.pickShowTab(chosenShowTab' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'R.string.kevbox_search_tab_guide' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'results.copy(programmes = emptyList())' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -n 'if (videoStage.swallowsBack()) return@BackHandler' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -nF 'showDayPrefix(p.startMs, sep)' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -nF '"h-beyond"' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt && grep -nF 'searchPageTarget(entries.map' app/src/main/java/tv/own/owntv/features/search/SearchScreen.kt` (the Channels and TV guide tabs, which list KevBox's own shows instead of core's "On TV") |
| `app/src/main/java/tv/own/owntv/features/search/SearchViewModel.kt` | `grep -n 'val shows: StateFlow<Pair<String, tv.own.owntv.kevbox.live.ShowMatches>>' app/src/main/java/tv/own/owntv/features/search/SearchViewModel.kt && grep -n 'val searched: StateFlow<Pair<String, SearchResults>>' app/src/main/java/tv/own/owntv/features/search/SearchViewModel.kt && grep -n 'private val showSearch: tv.own.owntv.kevbox.live.ShowSearch' app/src/main/java/tv/own/owntv/features/search/SearchViewModel.kt && grep -n '_showTab.value = null' app/src/main/java/tv/own/owntv/features/search/SearchViewModel.kt` (the TV guide tab's shows, the query each list was found for, and the tab a new query forgets) |
| `app/src/main/java/tv/own/owntv/features/search/SearchFieldRow.kt` | `grep -n 'placeholder: String? = null, // KevBox' app/src/main/java/tv/own/owntv/features/search/SearchFieldRow.kt` (Search keeps its own field hint; new upstream file in v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/epg/GuideCore.kt` | `grep -n 'const val ChannelColShare = 424f / 1920f' app/src/main/java/tv/own/owntv/features/epg/GuideCore.kt && grep -n 'matchText: String? = null' app/src/main/java/tv/own/owntv/features/epg/GuideCore.kt && grep -n 'val isMatch = i in matching' app/src/main/java/tv/own/owntv/features/epg/GuideCore.kt && grep -n 'val matchOrange = Color(0xFFFF9A3C)' app/src/main/java/tv/own/owntv/features/epg/GuideCore.kt` (upstream's share is `296f / 1920f`; `ProgrammeStripCanvas` outlines programmes matching the guide search) |
| `app/src/main/java/tv/own/owntv/features/settings/SettingsStage.kt` | `grep -n 'passwordShownAtStart' app/src/main/java/tv/own/owntv/features/settings/SettingsStage.kt` |
| `app/src/main/java/tv/own/owntv/player/PlayerHud.kt` | `grep -n 'kevbox.onChannelFailed()' app/src/main/java/tv/own/owntv/player/PlayerHud.kt && grep -n 'KevBox: a channel opens on the picture alone' app/src/main/java/tv/own/owntv/player/PlayerHud.kt && grep -n 'KevBox: CH+ / CH- change the channel and show nothing' app/src/main/java/tv/own/owntv/player/PlayerHud.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt` | `grep -n 'KevBoxChoosePlaylistSettingsScreen' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'KevBox: no Proxy row' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'KevBox: no Profiles entry' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n '.let(::kevboxShownRootItems)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n '.let(::kevboxMoveRows)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'LiveOnlySettings.shows(e.key)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'if (onGroupCounts != null) { ReportGroupCounts(' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'kevboxAndroidTvHomeRows(settingsVm)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'private const val KEVBOX_RECORDING = false' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'internal fun rememberSettingsGroupCounts()' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n '*kevboxPlaylistRefreshRows(stageSettings' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'StageSettingsDialog.PLAYLIST_REFRESH -> KevBoxPlaylistRefreshDialog(close)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'kevboxRowEntry(rootItems, KEVBOX_PLAYLIST_UPDATE_NOW' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'kevbox.sports.SportsCard.opens(start)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'KevBox: no Sports row in App' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'LiveOnlySettings.VP_AFR) { toggleAutoFrameRate' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'LiveOnlySettings.VP_AFR_LIVE) { toggleAutoFrameRate' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'if (openSourceAdd) onSourceAddConsumed()' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'private const val KEVBOX_PROFILE_ROWS = false' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'key = tabRowKey(SettingsTab.THEINTRODB)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt && grep -n 'key = tv.own.owntv.kevbox.settings.LiveOnlySettings.VERIFY_MPV_CERTIFICATES' app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt` (v5.2.2: the two auto frame rate search entries carry their hidden keys; 2026-10-28: Sports opens from its own More card (SportsCard), Back returns to More, and App has no Sports row) |
| `app/src/main/java/tv/own/owntv/features/shell/components/SettingsSearchEntry.kt` | `grep -n 'val key: String? = null' app/src/main/java/tv/own/owntv/features/shell/components/SettingsSearchEntry.kt` (the key that lets LiveOnlySettings hide a search result; moved out of SettingsScreen.kt in v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/shell/components/StartupSettingsDialogs.kt` | `grep -n 'StartupMode.HOME -> R.string.kevbox_settings_startup_live_tv' app/src/main/java/tv/own/owntv/features/shell/components/StartupSettingsDialogs.kt && grep -n 'it != tv.own.owntv.core.settings.StartupMode.LAST_CHANNEL_GUIDE' app/src/main/java/tv/own/owntv/features/shell/components/StartupSettingsDialogs.kt` (the Home startup choice reads "Live TV"; v5.2.2's two last-channel startup choices are filtered out; moved out of SettingsScreen.kt in v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt` | `grep -n 'MoreItem.ACCOUNT' app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt && grep -n 'KevBox: no profile row' app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt && grep -n 'history.live.toString()' app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt && grep -n 'onOpenSettings(SettingsGroup.APP.ordinal, false)' app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt && grep -n 'MoreItem.RESTART -> tv.own.owntv.kevbox.ui.KevBoxRestartMorePage' app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt` |
| `app/src/main/java/tv/own/owntv/features/more/MorePages.kt` | `grep -n 'KevBox: the GitHub contributions line' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'setOf(SettingsGroup.PROFILE, SettingsGroup.CONTENT)' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'R.string.kevbox_settings_card_watching' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'rememberSettingsGroupCounts()' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'private const val KEVBOX_VOD_SHOWN = false' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'R.string.kevbox_more_fav_empty_body' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'ClearLiveHistoryDialog(' app/src/main/java/tv/own/owntv/features/more/MorePages.kt && grep -n 'R.string.kevbox_settings_card_sports' app/src/main/java/tv/own/owntv/features/more/MorePages.kt` (2026-10-28: a Sports card after App opens the Sports settings page) |
| `app/src/main/java/tv/own/owntv/features/setup/SetupWizard.kt` | `grep -n 'KEVBOX_OPEN_STEPS' app/src/main/java/tv/own/owntv/features/setup/SetupWizard.kt` |
| `app/src/main/java/tv/own/owntv/features/settings/EpgSourcesScreen.kt` | `grep -n 'canDelete = automaticIds?.contains(source.id) == false' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesScreen.kt && grep -nF 'EpgRefresh(EpgAutoRefresh.HOURS_24)' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesScreen.kt && grep -nF 'managed = editing?.let' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesScreen.kt && grep -n 'KevBox: no guide priority line and no Move up / Move down' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesScreen.kt` (v5.2.2 moved the row and the add/edit form into `EpgSourceRow.kt` and `EpgSourceForm.kt`) |
| `app/src/main/java/tv/own/owntv/features/settings/EpgSourceForm.kt` | `grep -n 'HttpClient.redactUrl' app/src/main/java/tv/own/owntv/features/settings/EpgSourceForm.kt && grep -n 'private const val SHOW_FILL_FROM_PLAYLIST = false' app/src/main/java/tv/own/owntv/features/settings/EpgSourceForm.kt && grep -n 'if (SHOW_FILL_FROM_PLAYLIST && showPlaylistPicker)' app/src/main/java/tv/own/owntv/features/settings/EpgSourceForm.kt && grep -n 'val savedUrl = url.ifBlank' app/src/main/java/tv/own/owntv/features/settings/EpgSourceForm.kt` (masked guide URL, no Fill from playlist, the automatic guide's edit page shows only refresh and logos; new upstream file in v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/settings/EpgSourceRow.kt` | `grep -n 'R.string.kevbox_epg_automatic' app/src/main/java/tv/own/owntv/features/settings/EpgSourceRow.kt && grep -nF 'takeIf { canDelete }' app/src/main/java/tv/own/owntv/features/settings/EpgSourceRow.kt` (the "Set up for you" tag, no Delete on the automatic guide; new upstream file in v5.2.2) |
| `app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt` | `grep -n 'LiveOnlySettings.shows(quickKey)) return' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -n 'private fun kevboxRowDrawn(' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -n 'R.string.kevbox_settings_vp_cat_controls_catchup' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -n 'R.string.kevbox_settings_catchup_buffer_description' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -n 'externalPlayerChip(live, movies = false, series = false)' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -n 'ExternalPlayerSection.LIVE_TV } // KevBox' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt && grep -nF 'if (sections.sumOf { counts[it] } > 0) StageSettingsHeading(' app/src/main/java/tv/own/owntv/features/settings/VideoPlayerSettingsScreen.kt` (a heading whose rows are all hidden, Frame rate since v5.2.2, is left out) |
| `app/src/main/java/tv/own/owntv/features/settings/SettingsHelpTable.kt` | `grep -n '"vp_autoplay" to R.string.kevbox_settings_line_catchup_next' app/src/main/java/tv/own/owntv/features/settings/SettingsHelpTable.kt && grep -n '"app_startup" to R.string.kevbox_settings_help_startup' app/src/main/java/tv/own/owntv/features/settings/SettingsHelpTable.kt && grep -n '"vp_live_preview" to R.string.kevbox_settings_help_live_preview' app/src/main/java/tv/own/owntv/features/settings/SettingsHelpTable.kt` |
| `app/src/main/java/tv/own/owntv/features/settings/SettingsViewModel.kt` | `grep -n 'livePreviewPanelActive: StateFlow<Boolean> = MutableStateFlow(true)' app/src/main/java/tv/own/owntv/features/settings/SettingsViewModel.kt && grep -n 'if (enabled) clearLivePanelWidthOverride()' app/src/main/java/tv/own/owntv/features/settings/SettingsViewModel.kt && grep -n 'LiveOnlySettings::quickPins' app/src/main/java/tv/own/owntv/features/settings/SettingsViewModel.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/components/SettingsGroup.kt` | `grep -n 'WATCHING(R.string.kevbox_settings_group_watching, VideoGroup.WATCHING)' app/src/main/java/tv/own/owntv/features/shell/components/SettingsGroup.kt` |
| `app/src/main/java/tv/own/owntv/features/settings/NavigationSettingsPopup.kt` | `grep -n 'if (LiveOnly.browseSections.size > 1)' app/src/main/java/tv/own/owntv/features/settings/NavigationSettingsPopup.kt` |
| `app/src/main/java/tv/own/owntv/features/customize/CustomizeScreen.kt` | `grep -n 'val liveOnly = LiveOnly.browseSections.size == 1' app/src/main/java/tv/own/owntv/features/customize/CustomizeScreen.kt && grep -n 'parents = listOf(stringResource(R.string.settings_live_tv))' app/src/main/java/tv/own/owntv/features/customize/CustomizeScreen.kt && grep -n 'if (liveOnly) Modifier.focusRequester(firstFocus)' app/src/main/java/tv/own/owntv/features/customize/CustomizeScreen.kt` |
| `app/src/main/java/tv/own/owntv/features/settings/ChNavSettingsScreen.kt` | `grep -n 'LiveShortcuts.offered(RemoteShortcutAction.entries)' app/src/main/java/tv/own/owntv/features/settings/ChNavSettingsScreen.kt && grep -n 'RemoteShortcutBinding(keyCode, press, RemoteShortcutAction.OPEN_LIVE_TV)' app/src/main/java/tv/own/owntv/features/settings/ChNavSettingsScreen.kt && grep -n 'selected = LiveShortcuts.resolve(binding.action).name' app/src/main/java/tv/own/owntv/features/settings/ChNavSettingsScreen.kt && grep -n '// PlayerButtonsSettingsRows(scrollState)' app/src/main/java/tv/own/owntv/features/settings/ChNavSettingsScreen.kt` (v5.2.2's Player buttons rows are hidden, Kevin 2026-11-18) |
| `app/src/main/java/tv/own/owntv/features/settings/EpgSourcesViewModel.kt` | `grep -n 'val automaticIds: StateFlow<Set<Long>?>' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesViewModel.kt && grep -n 'private fun activePlaylistEpgs()' app/src/main/java/tv/own/owntv/features/settings/EpgSourcesViewModel.kt` |
| `app/src/main/java/tv/own/owntv/features/settings/LanguageSettingsScreen.kt` | `grep -n 'KevBox: no Help translate panel' app/src/main/java/tv/own/owntv/features/settings/LanguageSettingsScreen.kt && test "$(grep -c 'extra = translate)' app/src/main/java/tv/own/owntv/features/settings/LanguageSettingsScreen.kt)" = 0 && echo 'no row passes extra = translate'` (upstream's rows end `extra = translate)`; the KevBox comments do not, so the last line prints only while no row draws the panel) |
| `app/src/main/java/tv/own/owntv/features/settings/SettingsLivePreview.kt` | `grep -n 'tv.own.owntv.kevbox.ui.KevBoxMiniGuidePreview()' app/src/main/java/tv/own/owntv/features/settings/SettingsLivePreview.kt` |
| `app/src/main/java/tv/own/owntv/features/shell/components/GlassEffectPage.kt` | `grep -n 'val miniGuide = tv.own.owntv.kevbox.ui.rememberMiniGuideData()' app/src/main/java/tv/own/owntv/features/shell/components/GlassEffectPage.kt && grep -n 'KevBoxMiniGuidePreview(data = miniGuide)' app/src/main/java/tv/own/owntv/features/shell/components/GlassEffectPage.kt` |
| `app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt` | `grep -n 'private val listedChannels: tv.own.owntv.kevbox.sports.ListedChannels' app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt && grep -n 'ListedChannels.merge(listed, found)' app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt && grep -n 'launch { listed.complete(listedChannels.options(m)) }' app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt && grep -n 'ListedChannels.listedFirst(it.shown, filter::accepts)' app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt && grep -n 'ListedChannels.pageOptions(s, listed)' app/src/main/java/tv/own/owntv/features/sports/SportsViewModel.kt` (Find channels shows Core's answer at once and puts LiveOnSat's listed channels first when the listings read, run alongside the search, brings any; they stay first after WatchList's sort among the channels the filter passes and among the ones it rejects, so a rejected listed channel stays below every passing one; with no listing the emissions are upstream's, 2026-10-28; listed channels also show before Find channels can run or is pressed, re-read every 5 minutes, while Core's guide search keeps its 30-minute window) |
| `app/src/main/java/tv/own/owntv/features/sports/SportsPlayback.kt` | `grep -n 'private val listedChannels: tv.own.owntv.kevbox.sports.ListedChannels' app/src/main/java/tv/own/owntv/features/sports/SportsPlayback.kt && grep -n 'ListedChannels.merge(listedChannels.options(match), core)' app/src/main/java/tv/own/owntv/features/sports/SportsPlayback.kt && grep -n 'ListedChannels.listedFirst(WatchList.of(options, filter).shown, filter::accepts)' app/src/main/java/tv/own/owntv/features/sports/SportsPlayback.kt && grep -n 'KevBox: returnToMatch is gone' app/src/main/java/tv/own/owntv/features/sports/SportsPlayback.kt` (returnToMatch is removed: the match page stays composed behind full screen, so nothing needs it, 2026-10-28; channelsFor feeds the goal toast's "switch to that match" in OwnTVShell, which plays the first channel and starts the session with the list, so LiveOnSat's listed channels go first and stay first after WatchList's sort among the channels the profile's filter passes; a listed one the filter rejects stays below those; the other-channels panel otherwise gets the merged list through the session options the match page starts, 2026-10-28) |
| `app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt` | `grep -n 'ListedChannels.isListed(o) -> Triple(TierGuide, OwnTVIcon.EPG, stringResource(R.string.kevbox_sports_listed_by_liveonsat))' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -n 'nowTitle = video?.takeUnless { tv.own.owntv.kevbox.sports.ListedChannels.isListed(it) }?.guideTitle' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'is ChannelSearch.Closed -> ClosedNote(s.window)' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF '.focusProperties { onExit = leaveBlock }' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF '.focusProperties { right = blockFocus; if (o.channel.id == firstId) up = tabFocus }' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'tv.own.owntv.kevbox.sports.sportsBlockLeftRowId(focused?.channel?.id, rowIds)' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -n 'MatchTab.CHANNELS -> channelsTab(' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -n 'private enum class MatchTab { CHANNELS, TIMELINE' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'when (tv.own.owntv.kevbox.live.searchOk(ch.id, box?.id, previewAvailable))' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF '.focusRequester(rowFocus.of(o.channel.id))' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'tv.own.owntv.kevbox.sports.sportsReturnChannelId(liveVm.previewChannel.value?.id' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'DisposableEffect(videoStage) { onDispose { if (!activeNow) tv.own.owntv.kevbox.sports.clearSportsBox(videoStage) } }' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt && grep -nF 'val withVideo = box != null || (state.hasPlaylist && shown.isNotEmpty())' app/src/main/java/tv/own/owntv/features/sports/SportsMatchScreen.kt` (leaving the match page with the mini player or audio playing empties a Sports box, while the rail leaves it to the shell's section rule, which stops the stream too, the box keeps its video when the list empties, per-match focus and scroll state are keyed on the match, 2026-10-28; on the Channels tab the Watch live block, from the playlist note to the filter chips, sits in the right column under the video, ▶ from a row enters it and ◀ returns to the row that last had focus, 2026-10-28; OK puts a channel in the shared video box and previews it, OK on the boxed one plays it full screen, Back from there lands on the playing channel's row, focus previews nothing, 2026-10-28; a channel LiveOnSat lists reads "Listed by LiveOnSat" and gets no preview caption; before a search runs, the listed channels show under the too-early note or the Find channels button, 2026-10-28; the Watch live list is a Channels tab, first and open by default, and the right column keeps only the preview) |
| `app/src/main/java/tv/own/owntv/features/sports/SportsScreen.kt` | `grep -nF 'playback.pendingMatch.collect { pending ->' app/src/main/java/tv/own/owntv/features/sports/SportsScreen.kt && grep -nF 'onPlayChannel = onPlayChannel, // KevBox: no returnToMatch' app/src/main/java/tv/own/owntv/features/sports/SportsScreen.kt && grep -nF 'restoreFocus = restoreFocus,' app/src/main/java/tv/own/owntv/features/sports/SportsScreen.kt && grep -nF 'if (restoreFocus && onScreen && !matchShown) onRestored()' app/src/main/java/tv/own/owntv/features/sports/SportsScreen.kt` (the hub and league page spend restoreFocus themselves; the match page opened from the goal toast or Home is collected, not read once, because the section stays composed behind full screen; returnToMatch is gone; the shell's restoreFocus reaches the match page, 2026-10-28) |
| `app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt` | `grep -nF 'tv.own.owntv.kevbox.sports.soonBySport(soon, followedSports)' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'R.string.kevbox_sports_starting_soon_sport' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'state = soonRows.of(sport),' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'state = hubList, // KevBox' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'soonRows.onFilter(chips to leagues)' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'requestFocus(androidx.compose.ui.focus.FocusDirection.Enter)' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'if (attempt < 9) soonRows.reveal(key, hubList)' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'if (keyDuringRestore) break' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'androidx.compose.runtime.SideEffect { soonRows.groups = soonGroups }' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'item(key = tv.own.owntv.kevbox.sports.soonRowKey(sport))' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'Column(Modifier.wholeAboveHints(whole, scope, hintRoom))' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF 'if (tv.own.owntv.kevbox.sports.SHOW_ON_CHANNELS_NOW && onNow.isNotEmpty())' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt && grep -nF '(onNow.isEmpty() || !tv.own.owntv.kevbox.sports.SHOW_ON_CHANNELS_NOW)' app/src/main/java/tv/own/owntv/features/sports/SportsHubScreen.kt` (Starting soon is one row per sport, in chip order, 12 matches each, titled "Starting soon · ⚽ Football" (kevbox/sports/SoonBySport.kt); each row's scroll state lives in SoonRows and goes back to the first card when the chips or leagues change; Back from a match retries focus until it lands and first scrolls the column and the row to a Starting soon card that is not drawn yet; Sport on your channels now is hidden behind SHOW_ON_CHANNELS_NOW and no longer keeps the empty-hub note away; a focused soon row scrolls the column until it shows whole above the key hints (WholeRow); a key pressed during the restore stops it, and the reveal checks the row's item key before it scrolls again, 2026-10-28) |
| `app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt` | `grep -n '"ManageSourcesScreen.kt"' app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt && grep -n '"NetworkSettingsScreen.kt"' app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt && grep -n '"LOCAL_SYNC", "NETWORK"' app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt && grep -n 'in LiveOnlySettings.HIDDEN_KEYS' app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt && grep -n 'private fun rootRowKey(' app/src/test/java/tv/own/owntv/features/shell/SettingsSearchCoverageTest.kt` |
| `app/src/test/java/tv/own/owntv/ui/components/StageGlyphsTest.kt` | `grep -n 'StageGlyphPaths.keys.map { it.name } - "GEAR"' app/src/test/java/tv/own/owntv/ui/components/StageGlyphsTest.kt` (KevBox's cog is the one icon core's glyph list does not have) |
| `.github/workflows/release-notes.yml` | `grep -n "github.repository == 'ahXN00/OwnTV'" .github/workflows/release-notes.yml` |
| `.github/workflows/automerge-core-bump.yml` | `grep -n "github.repository == 'ahXN00/OwnTV'" .github/workflows/automerge-core-bump.yml` |
| `.github/workflows/android.yml` | `grep -n "github.repository == 'ahXN00/OwnTV'" .github/workflows/android.yml` |
| `.gitignore` | `grep -n 'tools/kevbox/__pycache__/' .gitignore` |
| `gradle/libs.versions.toml` | Unchanged on purpose (Core is not forked): `git diff --exit-code upstream/main...HEAD -- gradle/libs.versions.toml` prints nothing and exits 0 |

The three dots in the last command compare against the last upstream commit merged into the
branch. Two dots would compare against `upstream/main`'s tip, which moves ahead after every Core
pin bump.

`MainActivity.onResume` exists only for KevBox Setup's login file (`kevbox-setup` repo,
`docs/login-file.md`). Setup pushes `kevbox-login.json` into the app's external files folder and
starts the app; `onResume` runs at every start and every return to the foreground, so the file is
found whether the app was closed or already open. `LoginFileSignIn` does the work off the main
thread. If upstream adds its own `onResume`, keep the `check()` call in it. `MainActivity` is
`singleTop`, so when the app is already in front Setup's launch can arrive as `onNewIntent` with no
`onResume`. The upstream `onNewIntent` override calls `check()` as well; keep that call when
upstream changes `onNewIntent`.

## Divergence exemptions

`tools/kevbox/divergence-exempt.txt` lists the upstream files that may change without a
`KevBox:` comment and without a row in the table above, because their format cannot hold a
comment:

- `tools/i18n/safe_literals.txt`: `check_hardcoded_strings.py classify-safe` writes it and owns
  its format, which keeps no free comments. KevBox's technical literals (JSON keys, URL paths,
  preference keys) are classified there.

Binary files would go there too, each by path with its reason. The fork changes none today: the
rebrand adds new override files and leaves the app's own upstream images alone.

## Hidden-features sweep

KevBox Live keeps members away from these screens (AC-33): Add source, Manage sources, source
edit, add from phone (QR and PIN companion), Local sync, and Backup and restore, local and remote.
A new upstream release can add a new way in. Before each merge, list what upstream added between
the upstream commit `kevbox-live` holds now and the new tag. `old` is the newest upstream commit
the branch shares with that tag: `fd74926d` before the first merge, the last merged tag after it.

```sh
old="$(git merge-base kevbox-live vX.Y.Z)"

# New calls into the locked screens, companion modes or deep links
git diff "$old" vX.Y.Z -- app/src/main/java app/src/main/AndroidManifest.xml \
  | grep -nE '^\+.*\b(ManageSourcesScreen|AddSourceScreen|AddSourceChooserScreen|RemoteSetupScreen|LocalSyncScreen|SetupLocalSyncScreen|BackupScreen|RemoteBackupRestoreScreen|CompanionController|CompanionMode|LauncherDeepLink|android:scheme|android:host)\b'

# New Settings tabs, More items and setup wizard steps
git diff "$old" vX.Y.Z -- \
  app/src/main/java/tv/own/owntv/features/shell/components/SettingsScreen.kt \
  app/src/main/java/tv/own/owntv/features/more/MoreScreen.kt \
  app/src/main/java/tv/own/owntv/features/setup/SetupWizard.kt \
  | grep -nE '^[-+].*enum class (SettingsTab|MoreItem|Step)\b'

# New sections, and new work that starts at launch or while a channel plays
git diff "$old" vX.Y.Z -- app/src/main/java \
  | grep -nE '^\+.*(MainSection\.[A-Z_]+|appScope\.launch|LaunchedEffect\(isTunedLive)'
```

After the merge, the same names across the whole app:

```sh
grep -rnwE 'ManageSourcesScreen|AddSourceScreen|AddSourceChooserScreen|RemoteSetupScreen|LocalSyncScreen|SetupLocalSyncScreen|BackupScreen|RemoteBackupRestoreScreen' \
  app/src/main/java --include='*.kt' | grep -v 'KevBox:'
grep -rnE 'CompanionController|CompanionMode|LauncherDeepLink' app/src/main/java --include='*.kt'
```

Today the first command finds only the screens' own files, calls between those screens (none of
which a member can open), comments, and the `SetupWizard.kt` branches for steps that
`KEVBOX_OPEN_STEPS` blocks. Any other hit is a new route: cut it with a `// KevBox:` comment where
the code was, and add a row to the table if the file is new to it. A new `SettingsTab`,
`MoreItem` or `Step` entry needs a look too: hide it the same way if it leads to a locked screen.
A new `MainSection` is cut by `selectSection` already, but its Settings page and any background work
it starts are not: `v5.2.0`'s Sports came with a Settings page, a board rebuild 15 s after every
launch and a goal watch during playback, all three reachable until hidden (see "Live TV only").
Leave the locked screens' files in place. Deleting upstream files turns every later merge into a
conflict.

Two known gaps, checked at every merge:

- **Home-screen cards can open a chooser.** Core puts KevBox Live's Android TV home-screen cards
  (channels, movies, episodes) on the launcher as implicit `owntv://` links, built in Core's
  `LauncherDeepLink`. When stock OwnTV is installed on the same TV, both apps answer `owntv://`,
  so picking a card can show a "which app?" chooser. Core is not forked, so this is accepted. If a
  new Core starts sending these links to a named app, check that KevBox Live still gets them.
  Since 2026-10-29 KevBox Live publishes its own rows, whose links name the app's package, and
  switches Core's row off (see "Home screen rows"). Only Core's cards could open a chooser, and
  Core publishes none while its switch stays off.
- **The Pixel app icon must stay unreachable.** With the Pixel icon applied, the in-app mark is
  the OwnTV dot-matrix TV drawn in code (`PixelMark` in `BrandLockup.kt`), which no resource
  override can rebrand. Today no member can apply it: every caller of `setAppIcon` (the setup
  wizard's icon step, the Settings icon picker) and backup restore, which could bring the setting
  back, are hidden. Keep it so. Check with
  `grep -rn 'setAppIcon' app/src/main/java --include='*.kt'`, and treat any caller a member can
  reach as a new route to cut.

### Live TV only

Since 2026-10-14 KevBox Live is a live TV app with no onboarding:

- The left menu shows Search, Live TV and More. `ShellViewModel.visibleSections` returns
  `LiveOnly.browseSections` instead of Core's `NavVisibility`, and `selectSection` turns any other
  browse section (Home, Movies, Series, Downloads, TV Guide) into Live TV. The playlist is added
  with `syncMovies = false, syncSeries = false`, so no movie or series catalogue downloads. The
  movie and series screens stay in the tree, unreachable, like the locked source screens. A new
  upstream route into them that does not go through `selectSection` (a new `MainSection`, a deep
  link, a More page) is a route to cut.
- Live TV is always the guide grid (`OwnTVShell` ignores the stored List/Guide choice). The grid
  has no control line. Live TV's category list is a column (`LiveCategories`' flat column, with its
  search), always composed right of the main menu: the content area starts at the screen edge on
  Live TV and `EpgScreen` gets the menu's room (`menuRoom`). The guide keeps its full-screen layout
  and slides on one layer translation: right by the menu's room plus the 420 mpx column while they
  show, back to 0 once the user moves into the grid, in 320 ms with the menu's own slide
  (`kevbox/live/GuideSidebar.kt` holds the rules). ▶ from the main menu moves to the column, never
  the grid, with nothing moving (the screen's rail entry hook); the column asks for focus over a
  few frames, since from the menu the shell content's `focusRestorer` turns the first request into
  the grid row last focused. The cursor resting 300 ms on a category shows it in the guide behind
  (`LiveCategories`' `focusFollowsSelection = false` keeps a load from pulling the cursor back). ▶
  or OK on a category selects it if the guide does not show it yet and moves to the grid through
  `SidebarExit`, which waits for a new guide state after a category change (upstream's direct
  `focusGrid()` let focus fall to the main menu); an empty category keeps the cursor in the column.
  The layout follows focus (`GuideSidebar.expanded`): a channel row with focus expands the guide,
  the column or the user on the main menu (the shell's `railFocused`, not the visits focus makes
  there by itself) collapses it, anything else leaves it. A move the screen has started outranks
  where focus passes on its way: ▶ from the menu and ◀ / Back on a row hold it collapsed until the
  column has focus, and every move into the grid (▶ / OK, Back from full screen, a reveal) goes
  through `SidebarExit` and holds it expanded until the row has focus. Back from full screen parks
  focus on the menu (`focusRail()` in `exitPlayerWith`); the guide spends `restoreFocus` only once
  its row has focus, and the shell keeps the menu hidden meanwhile. The shell hides the menu
  (`railState` HIDDEN, no edge glow) while the guide is expanded and the menu does not hold focus.
  ▲ on the first row stays there. ◀ or Back on a channel row goes back to the column, ◀ or Back in
  the column moves to the main menu. The TV Guide section keeps upstream's glass category sheet. OK on a
  channel that is not in the top video box previews it there (`boxChannel`, held on the video
  stage below); only OK on the channel already in the box opens it full screen, on its row
  (`GuideRow`'s `okOnRow`) and inside its programmes alike, and ▶ steps into the programmes. If upstream
  reworks `EpgScreen`'s control line, its layout, `LiveCategories` or `GuideRow`'s ◀ handling, check all of these keys
  again on a TV.
- Sports (upstream 5.2.0) runs as upstream wrote it since 2026-10-28 (Kevin asked for it in full, with
  every setting). It was hidden from 5.2.1.1 until then. The menu shows Sports after Live TV through
  `LiveOnly.menuSections`, which reads Core's `navMenuHidden`, the set Settings › Sports › Show in menu
  writes; it counts in both menu modes because KevBox Live has no Menu items picker. Sports shows by
  default. `LiveOnly.browseSections` stays Live TV alone, since Customize and Navigation's Menu items
  ask it whether Live TV is the only section. `selectSection` goes through `LiveOnly.sectionToOpen`,
  which opens Sports even when it is hidden from the menu (a goal alert opens its match page).
  Upstream's Home "Live sports" row has no page to live on. A goal alert with no known channel stops
  the stream (`exitPlayerWith(false)`) before it opens the match page, rather than shrinking it into
  the Live TV box.
- The playlist's own guide feed is added and downloaded by `kevbox/epg/GuideFeeds.kt`, which
  stands in for the onboarding's "sync the guide?" question. If Core starts adding the Xtream
  feed by itself (its `ImportFinalizer` only does so for Stalker portals today), drop GuideFeeds.
- Provider category names show verbatim (`LiveOnly.categoryName`), channel names still go through
  `ProviderTags`.
- ▲ ▼ in every `LiveCategories` list (Live TV's category column among them) step by row number through
  `VodStepper`, as the channel grid does (`kevbox/live/CategorySteps.kt` maps a row to its list item
  past the search field and the "GROUPS" heading). Upstream leaves them to focus search, which a held
  key outran on a long provider list: the list stopped until its scroll caught up. If upstream adds
  its own stepping to `LiveCategories`, drop this.
- Seamless Live video (`kevbox/live/LiveVideoStage.kt`). Live TV on ExoPlayer has one video
  window, a single `ExoPreviewSurface` in `LiveVideoLayer`, composed first in the shell's root
  `Box` so the whole UI draws above it. It moves, without being handed to a new surface, between the
  grid's top box (`GuideVideo`), full screen and the mini-player (the shell's player box), over
  320 ms or at once with Animations Off. The window is laid out once at the root box's full size and
  placed by a graphics layer (translation and scale from the top-left corner, corner clip divided by
  the scale): a SurfaceView resized by layout lags the frame and trailed a black strip. The UI shows
  the video through a see-through patch (a `BlendMode.Clear` draw): a site the window has settled on
  cuts its own, so its overlays draw on top; while the window moves, `LiveVideoPatch` cuts one at
  the window's current rectangle. The box slides with Live TV's guide on a layer translation: the
  stage keeps the box's rectangle without the slide and adds it where the window and the patch are
  drawn (`boxSlide`, read in the same frame as the guide's layer), since a report from
  `onGloballyPositioned` lands a frame after the layer moved. When the last site leaves, the
  window goes at once, so nothing shows through a see-through background. The one exception is an
  armed bridge (`armBridge`, which only takes while the player is on screen): after Back to the
  grid the window stays at the player's rectangle for up to 600 ms (`GRACE_MS`) until the box
  reports. Back to the grid (`isBackToGrid`) is only the user's own exit from full screen (Back,
  the HUD's back) on a Live TV channel opened in the grid, live on ExoPlayer at the live edge. It
  keeps the stream, sound on (`onFullscreenExited(keepStream = true)`), puts the playing channel in
  the box, records it as core's previewed channel (`keepInBox`, which also drops a CH+/CH− tune
  still waiting) so the next OK opens full screen at once, and after CH+/CH− moves the grid's
  cursor to it (`revealChannel`). Every other exit stops the stream and empties the box as before:
  catch-up, a rewind (archive or saved copy), mpv, Audio Mode, the mini-player's Close, Multiview's
  exit and the sleep timer (`exitPlayerWith(false)`). The TV Guide section's `GuideVideo` also uses
  the stage; KevBox hides that section. If upstream changes `ExoPreviewSurface`, the shell's player
  box, `GuideVideo` or `exitPlayer`, check the grow and the shrink on a TV.
- Hold Back opens the box full screen (2026-10-15). The shell's long-press Back detector
  (`backHoldJob`, upstream's for the mini-player) also arms when `kevbox/live/HoldBack.kt`
  `holdBackOpensBox` holds: Live TV or Search on show with its own channel in the box, no player, no
  shell dialog. After 600 ms it calls `guidePlayChannel`, the path OK takes, which the shell now
  declares above the detector. Live TV first records the channel as the guide's tuned one
  (`noteChannelTuned`), and `exitPlayerWith` reveals the channel when the grid no longer lists it,
  so Back lands on its row. The release of a hold that fired is still consumed, so Back runs once.
  If upstream reworks the long-press Back detector or `exitPlayer`, keep both.
- Live TV speed (2026-10-14, measured on Kevin's TCL). The shell keeps the browse UI composed behind
  full screen while Live TV is open, unplaced through `kevbox/ui/KeptHidden.kt` (not drawn, out of
  focus search): upstream drops it, and Back rebuilt the whole grid before the video could shrink
  (1.5-1.8 s on the TV, now about 0.2 s). A video move's clock starts at its first frame, not at the
  request, because the frame after OK or Back comes late on a slow TV and the move was over before it
  was drawn. `EpgViewModel` reads one provider category's channels alone
  (`channelsAfterCategory`) instead of the whole playlist filtered in memory, and `MAX_CHANNELS` is
  40,000 (was 20,000, which left later categories of Kevin's 20,000+ channel playlist empty).
- More Live TV speed (2026-10-14, 5.1.0.5). `stageBackground` (StageDraw.kt) paints the Stage wash and
  its lights as one baked quarter-size picture (`kevbox/ui/BakedBackground.kt`): the overdraw view on
  the TCL showed the page background painted five times before any row. `QuietAccessibility` empties
  Compose's cached list of accessibility services while no screen reader is on, through a field kept
  by name in `app/src/main/keepRules/kevbox.keep`; after a Compose update, check that
  `AndroidComposeViewAccessibilityDelegateCompat._enabledServices` still exists, or it silently does
  nothing. The shell reads the focused channel only while a player is up, grid rows read only
  whether they are the selected row, and `liveCategoryEntries` is remembered per input.
- In-app updates start compiled (5.1.0.5): `release.sh` publishes each APK's `.dm` profile next to it
  and `kevbox/release/UpdateProfileAttacher.kt` writes it into Core's install session under Core's
  entry name `owntv-update` + `.dm`. If Core renames `UpdateManager.SESSION_ENTRY`, change
  `SESSION_PROFILE_ENTRY` to match, or updates install uncompiled again (they still install).
- Proxy and DNS (5.1.0.5): kevbox.dev sets each customer's HTTP proxy beside the playlist (kevbox
  migration 0014) and `kevbox/network/ManagedProxy.kt` applies it to Core's global proxy at each
  playlist check; the Proxy row is hidden. `SupabaseApi` always connects direct. `DnsDefault` turns on
  Cloudflare DNS-over-HTTPS once per install unless a DNS of the member's own is on.
- Live-only Settings (0.2). `LiveOnlySettings` (`kevbox/settings/LiveOnlySettings.kt`) is the hide
  list: the keys of every Settings row, Video player row and search entry KevBox Live does not show,
  and the fixed values those rows used to set. At each upstream merge, check every new Settings root
  row, Video player row and More card against it, and add its key when it leads somewhere KevBox Live
  removed. Four hooks in upstream files read the list; keep all four through a merge: the `Row2`
  hook in `VideoPlayerSettingsScreen.kt` (a hidden Video player row draws nothing, on every page),
  the root filter in `SettingsScreen.kt` (`kevboxShownRootItems`), the search `key` filter there
  (`LiveOnlySettings.shows(e.key)`), and the counts-only mode of `SettingsScreen` (`onGroupCounts`,
  which More's Settings cards read through `rememberSettingsGroupCounts`). Lose one and a hidden row
  comes back, or a card's count stops matching its page. `SettingsLivePreview.kt` and
  `GlassEffectPage.kt` delete upstream's Home preview drawing (95 and 81 lines) and draw the mini
  guide instead, so an upstream edit to that drawing will conflict there: drop the upstream side.
- Refresh playlist, Update now and Restart app (2026-10-14). Settings › Playlists › Refresh
  playlist (`kevbox/refresh/RefreshChoice.kt`, stored by `PlaylistRefreshSetting`) sets Core's
  per-playlist auto-refresh timer on every playlist on the TV: every app start, 6 h, 12 h, 24 h,
  4 days (the default, also for TVs updating from 5.1.0.8, which had no channel timer) or never. It
  covers the channel list only; the guide keeps its own 24-hour timer from `GuideFeeds`. Core's
  `AutoRefresh` does the refreshing, so if upstream changes `PlaylistAutoRefresh` or `AutoRefresh`,
  check the mapping. Update now (`PlaylistUpdater` + `CoreSyncSteps`) checks kevbox.dev, resyncs the
  channels (or waits for a download already making progress; offline it only queues one), waits for
  that to end, then resyncs the playlist's own guide feeds. In the category column the open-category
  mark follows the cursor (`GuideSidebar.markedRow`); the guide still waits `REST_SELECT_MS`. More › Restart
  app (`kevbox/ui/RestartPage.kt`) calls Core's `AppIconSwitcher.restartWith` with the icon already
  in use, which goes through Core's `AppRestartActivity` (own `:restart` process): if Core renames
  or drops either, the button stops working.

## Error reporting (0.3)

KevBox Live reports two kinds of trouble. Crashes, freezes (ANRs) and native crashes go to KevBox
Live's own Sentry project, and only when the release build carries a key
(`docs/kevbox/sentry-setup.md`). Every playback, playlist and guide failure goes to kevbox.dev's
`live_error` table, with a usage check-in to `live_device`. The code is fork-only, under
`app/src/main/java/tv/own/owntv/kevbox/errors/` and `kevbox/usage/`. Four upstream files carry the
hooks, each with a row in the table above:

- `OwnTVApp.kt` starts Sentry on the line right after `CrashRecorder.install(this)`, so Sentry's
  crash handler is the outer one: it sees each crash first and hands it on to Core's, which still
  writes `files/diagnostics/last_crash.txt`. Keep that order through a merge. After Koin it starts
  the usage check-in (`LiveCheckin`), the error watchers (`ErrorWatchers`, which start the
  reporter) and `KevBoxSentry.bind` (the member's id as Sentry's user, never the email).
- `OwnTVShell.kt` has one effect right after `val liveVideoStage = remember { ... }`. It tells
  `PlaybackScene` which channel and category Live TV shows, whether the video sits in the grid's
  small box or full screen, and whether catch-up plays. It draws nothing.
- `app/build.gradle.kts` has the Sentry Gradle plugin and SDK, with versions written inline
  because `gradle/libs.versions.toml` stays unchanged, plus `BuildConfig.SENTRY_DSN` and the
  `sentry { }` block. Debug builds have a blank DSN unless the command line passes
  `-Pkevbox.sentryDsnDebug`, which only the emulator run uses, against a fake receiver.
- `AndroidManifest.xml` turns Sentry's auto-start off (`io.sentry.auto-init` false) and declares
  `SentryTestReceiver`, the adb-only trigger for the three test events, behind the DUMP
  permission.

`MainActivity.onStart` already calls `KevBoxCoordinator.onForeground()` (0.1), which now also runs
the usage check-in's foreground check, so that needs no new upstream line.

Core is read, never patched. The watchers collect Core's public failure feeds and change none of
them: `LivePreviewEngine.errorInfo` and `OwnTVPlayer.errorInfo` (both players),
`CatalogSyncScheduler.observeSync` with `SourceRepository.getLastSyncStats` (channel-list syncs),
`EpgSourceStore.sources` and each feed's `lastError` (guide feeds), and
`XtreamClient.fetchAccountStatus` for the account check. No Core class is subclassed, wrapped or
copied, and Core's own on-screen messages and on-TV error log stay as they are.

After every Core bump (an `owntvCore` change in `gradle/libs.versions.toml`), run the Core
contract test before anything else:

```sh
./gradlew :app:testStandardDebugUnitTest --tests 'tv.own.owntv.kevbox.errors.CoreContractTest'
```

It holds a typed reference to each Core member above, so it stops compiling when Core renames one
or changes its type, and it checks that `PlayerErrors.httpStatusIn` still finds the status in
Core's error texts. A failure there means the reporter would have gone quiet on the TV: fix the
watcher before releasing. The test cannot see a change in when Core sets `errorInfo` (today only
after its own retries give up). If Core's release notes mention retries or error handling in the
players, play a dead channel on the emulator and check that one `live_error` row arrives
(`docs/superpowers/2026-10-14-0.3-error-reporting-e2e.md` shows how).

The error codes live in `tools/kevbox/live-error-codes.json`, and kevbox keeps a byte-identical
copy for its labels (`kevbox:src/lib/live-error-codes.json`). `release.sh` refuses to release when
the two differ, so a new code goes into kevbox first.

## Watch status (0.4)

When a live channel has played for 30 seconds with no error, stop or channel change, the TV sends a
play note to kevbox.dev (`record_live_play`): its device id, app version, the TV clock time and the
proxy flag. kevbox.dev compares notes with `live_error` rows to tell when a customer can't watch and
when they are watching again. The code is fork-only: `kevbox/usage/PlayWatcher.kt` notices the
30 seconds, `kevbox/usage/PlayNotes.kt` holds and sends the note, and `kevbox/network/ProxyInUse.kt`
reads the proxy flag. One upstream line carries the hook: `OwnTVApp.kt` starts the play watcher on
the line before the error watchers start, so the reporter's first failure already reaches the play
notes (its row in the table above greps that line). Keep that order through a merge.
`MainActivity.onStart` already calls `KevBoxCoordinator.onForeground()`, which now also hands a
pending note its retry, so no other upstream line changes.

Core is read, never patched. The play watcher reads five things and changes none of them:
`LivePreviewEngine.state` (and its `State.PLAYING` value) for the Live TV box, `OwnTVPlayer.isPlaying`,
`OwnTVPlayer.buffering` and `OwnTVPlayer.isLiveContent` for full screen, plus the two `errorInfo`
flows 0.3 already reads. Full screen counts only while `isPlaying` is true and `buffering` is false:
Core sets `isPlaying` when an mpv load starts and keeps it through its silent retries and offline
waits, so `isPlaying` alone would count 30 s of a stream that never shows a frame. The box needs no
such check: Core moves `state` to `PLAYING` only on Exo's ready state, and back to `LOADING` when it
buffers.
`ProxyInUse` reads Core's stored proxy setting (`SettingsRepository.proxyConfig`) and its
`ProxyConfig.usable`, the same check Core's `ProxyConfigHolder` routes every request and mpv load
by. No Core class is subclassed, wrapped or copied.

After every Core bump, the Core contract test from 0.3 covers these too: `CoreContractTest` has a
typed pin for `LivePreviewEngine::state`, `LivePreviewEngine.State.PLAYING`, `OwnTVPlayer::isPlaying`,
`OwnTVPlayer::buffering` and `OwnTVPlayer::isLiveContent`, so it stops compiling when Core renames one or changes its type.
Run it as the 0.3 section above says. A failure there means the TV would stop sending play notes,
and every customer would look stuck on their last failure on kevbox.dev: fix the watcher before
releasing. The test cannot see a change in when Core moves `state` to `PLAYING` or sets
`buffering` or `isLiveContent`. If Core's release notes touch either player's states, play a channel on the
emulator for 30 seconds and check that `live_device.last_play_at` moves
(`docs/superpowers/2026-10-15-0.4-watch-status-e2e.md` shows how).

The proxy flag rule (fixed in 0.4): when the TV merges repeats of one failure into one entry, every
field stays the first repeat's except `proxy`, which is the latest repeat's
(`ErrorQueue.add`), unless the latest repeat could not read the flag (null): then the known flag
stays. Before the fix, a failure seen just before the playlist check switched the
proxy on kept saying `false` for every later repeat through the proxy (client 237, 2026-10-15). The
server merge in kevbox's `record_live_errors_as` (migration 0016) follows the same rule, null
included: `coalesce(v_proxy, proxy)`. If an
upstream merge or a Core bump changes how the proxy is switched on, keep both reading through
`ProxyInUse`, and keep the latest repeat's flag on a merge (`ErrorQueueTest`, "a merged entry
reports the proxy flag of its latest repeat" and "a latest repeat with no proxy reading keeps the
known flag").

## Watching diary (0.5)

The TV keeps a diary of live viewing. It cuts live play into stretches (one channel, one surface,
one guide programme), queues the finished ones on the TV and sends them to kevbox.dev
(`record_live_stretches`) every 15 minutes and when the app goes to the background. kevbox.dev
rolls them up into hours per day. The code is fork-only, under `kevbox/usage/`: `DiaryWatcher.kt`
watches, `StretchCutter.kt` decides where a stretch starts and ends, `GuideNow.kt` reads the
programme, `LastPress.kt` holds the last remote press, and `DiaryQueue.kt` and `DiarySender.kt`
store and send. Two upstream files carry one hook each, both with a row in the table above:

- `OwnTVApp.kt` starts the diary watcher on the line after the play watcher starts.
- `MainActivity.kt` overrides `dispatchKeyEvent`, right after `onStart`: every key down that
  reaches the main window stamps `LastPress`, then the event goes on to `super` unchanged. Every
  `MainActivity*` launcher alias in `MainActivityColours.kt` subclasses `MainActivity`, so they
  all get it. It is not `onUserInteraction`, because Android calls that on Home too, and every
  stretch closed by Home would then carry the Home moment as its last press. The hook has one
  known limit: a pop-up that opens its own window (`OwnTVPopup`, a Compose `Dialog`) gets its key
  presses directly, so they never reach `MainActivity`. The next press in the main window counts.
  If upstream adds its own `dispatchKeyEvent` to `MainActivity`, keep one override with the
  `LastPress` line first, still returning `super`'s answer. The `@SuppressLint("RestrictedApi")`
  above it is needed because androidx's `ComponentActivity` marks its override library-only.

The background hook needs no upstream line. `DiaryWatcher` registers its own
`Application.ActivityLifecycleCallbacks`: `onActivityStarted` for a `MainActivity` counts the app
start as a press, and `onActivityStopped` for a `MainActivity` that is not changing configuration
closes the open stretch and sends the queue. It listens to `MainActivity` only. If upstream ever
plays live TV in a second activity, the diary would not see that activity leave the screen.

Core is read, never patched. The diary reads the same engine states and error feeds as 0.4's play
watcher (through `engineLooksOf` in `PlayWatcher.kt`), and the stored guide the way
`LiveViewModel.nowPlayingFor` reads it: `LiveEpgReader.nowProgrammesFor` for the channel on screen
(the `ChannelEntity` that `PlaybackScene` now keeps), with the active profile's Live
customizations (`activeProfileSources(...).profileId`, then `CustomizationStore.observe(profile,
MediaType.LIVE)`) and the guide offset (`SettingsRepository.epgOffsetMinutes`). From the answer it
takes `XtEpgEntry.title` and `XtEpgEntry.stopMs`. It never calls `nowNext`, which can ask the
provider. No Core class is subclassed, wrapped or copied.

After every Core bump, run `CoreContractTest` as the 0.3 section above says. 0.5 added typed pins
for `LiveEpgReader::nowProgrammesFor`, `XtEpgEntry::title`, `XtEpgEntry::stopMs`,
`CustomizationStore::observe`, `SettingsRepository::epgOffsetMinutes`, `::activeProfileSources`,
`ActiveProfileSources::profileId` and `ChannelEntity::id`, so the test stops compiling when Core
renames one or changes its type. A failure there means stretches would go out with a blank
programme, or the diary would stop: fix `GuideNow` before releasing. The test cannot see a change in
how Core matches guide entries to channels. Core skips a channel with no guide key, for one. If
Core's release notes touch the guide or `nowProgrammesFor`, run the fake panel with
`--guide-title`, watch that channel full screen for a minute on the emulator, press Home, and check
the `live_watch_stretch` row's `programme`
(`docs/superpowers/2026-10-16-0.5-live-usage-e2e.md` shows how).

## Silent self-update

On Android 12 and later the TV installs a newer release by itself, with no prompt, and only while
nobody watches, when the release carries `kevbox-silent.json` (release.sh writes it unless
`--no-silent`). Boxes signed in as one of its early users (Supabase user ids, `SILENT_EARLY_USERS`
in release.env) get it at once, every other box from its `after`, 24 hours after release.sh ran.
Boxes on v5.2.1.4 or older ignore the file and install any newer release by their old rule (24
hours after publishing, early users by email), so `--no-silent` holds only on boxes already running
a build that reads it: the first release with this code must be a normal one.
Core's updater cannot do this: its install session
never asks Android to skip the prompt, and Core is a prebuilt library. The code is fork-only, under
`kevbox/release/SilentUpdate*.kt`: the rules, the updater (download, checks, one install session),
the result receiver, the prefs, and the scheduler with its WorkManager job (every 6 hours with a
network, and once 15 minutes after `MainActivity` stops, each stop starting the 15 minutes again;
neither is scheduled below Android 12). With no screen open the box counts as idle only 15 minutes
after the last stop, timed on the monotonic clock and kept in the prefs, as on KevBox TV. A
download that a run's 10-minute limit cuts short resumes from where it stopped on the next run.
The install permission is checked before the rollout, as on KevBox TV, and a failed fetch of
`kevbox-silent.json` changes nothing: the run logs `silent-fetch-failed` and the next one tries again.
Four upstream files carry the hooks, each with a row in the table above:

- `AndroidManifest.xml` declares `UPDATE_PACKAGES_WITHOUT_USER_ACTION` and the non-exported
  `SilentUpdateReceiver`, which gets each install's result.
- `OwnTVApp.kt` starts `SilentUpdateScheduler` on the line after `UpdateProfileAttacher` starts. It
  registers its own activity callbacks (to know whether a `MainActivity` is on screen) and the
  periodic job.
- `OwnTVShell.kt` runs Core's startup "update available" card only below Android 12, or when
  `SilentUpdatePrefs.fallbackNeeded` says the silent path is stuck: it gave up on a release newer
  than the installed one (Android wanted a prompt, the release failed 3 times, its APK has another
  signing key, or "install unknown apps" is off), or the newest release a check read is newer than
  the installed one and has no `kevbox-silent.json` (release.sh's `--no-silent`, or a file that does
  not parse), or it is still not installed 72 hours after the file's `after` (on the box's own clock,
  so a wrong box date does not matter). These are KevBox TV's rules too. Every case turns off by
  itself once the installed version catches up. Without this, every customer would get the prompt
  the moment a release appears and the 24-hour wait would mean nothing. The prefs are read off the main thread. The manual check in More › About is
  untouched.
- `app/build.gradle.kts` adds `BuildConfig.KEVBOX_UPDATE_FEED`: blank (GitHub's latest release of
  `CoreBuildInfo.releaseRepo`) in release, and in debug unless the command line passes
  `-Pkevbox.updateFeed=<url>`, which only the emulator check does.

The job runs through OwnTVApp's WorkManager configuration, whose worker factory is Core's
`KoinWorkerFactory`. That factory returns null for a class it does not know, so WorkManager's
default factory builds `SilentUpdateWorker`. If a Core bump makes it throw or return something else
for unknown classes, the silent update stops running: check the `KevBoxSilentUpdate` log line after
Home on the emulator. `UpdateProfileAttacher` skips any session labelled `KevBox silent update`, so
the two never touch one install.

## Home screen rows

KevBox Live puts two rows on the TV's home screen, "Recent channels" and "Favorites". Each is a
`TYPE_PREVIEW` channel in the system TV provider, and "Recent channels" is made first, so it gets
the lower `_id`. The channel ids live in the `kevbox_home_rows` prefs, and a sync finds a channel
again by its internal provider id (`kevbox-live:recent`, `kevbox-live:favorites`). A channel
deleted outside the app is made again on the next sync. Every other channel of the package is
deleted on each sync: Core's "Recent live" and any duplicate of ours. A TV without the leanback
feature gets nothing.

Each row holds up to 15 cards. A card's title is the channel name as the guide shows it: the
member's rename if any, else the provider's name, then Core's `ProviderTags.parse(name).name`
("FR| FRANCE 3 4K" shows as "FRANCE 3 4K"). The rename is parsed too, because the guide copies it
into the channel's name before parsing. The Favorites A-Z order still sorts on the unparsed name,
as the guide does, and the card's link keeps the provider's original name. The second line is the
programme on now, read from the stored guide with one `LiveEpgReader.nowProgrammesFor` call for
both rows, never `nowNext`.

The art is KevBox's own logo card, not Core's. Core's `LiveLogoPosterArt` writes a transparent
16:9 PNG, so a dark-ink logo (France 2's black "2") vanished on the launcher's dark card.
`HomeLogoArt` downloads the logo with Core's `OkHttpClient` (8 s, 5 MB at most, Core's limits) and
draws an opaque 1280x720 PNG: the dark plate (`0xFF161C24`) behind the logo, or the light plate
(`0xFFEDF1F5`) when the logo's ink would be unreadable on the dark one. The rule is the app's
`ChannelLogoTile` rule, copied into `HomeLogoPlate.kt` because `ChannelLogoTile.kt` is an upstream
file: the alpha-weighted mean ink colour, a light plate under 3:1 contrast with the dark plate,
opaque logos left on the dark plate. The logo sits whole inside 72% of the width and 60% of the
height, never cropped. Files live in `cache/kevbox-home-art/`, named by a SHA-256 of a style
version and the logo URL, kept 7 days and 200 at most, written to a temporary file and renamed into
place. The fork's exported, read-only `HomeLogoArtProvider` (authority
`<applicationId>.kevbox-home-art`) serves them to the launcher; like Core's `LiveLogoArtProvider`
it opens only a single hash-named `.png` path segment from that directory, read mode only, and
refuses everything else. Until a card's file exists it carries the raw logo URL; a sync that finds
missing files has them written off the main thread and syncs again once one is written. If you
change how the card is drawn, bump `STYLE` in `HomeLogoArt.kt` so the launcher sees new URIs.

The card's link is Core's `LauncherDeepLink.Live` (`owntv://play/live?...`) in an `ACTION_VIEW`
intent with the app's own package set, so no chooser shows. The shell's existing deep-link handler
resolves it against the active profile and plays the channel full screen.

"Recent channels" is the active profile's watch history (`ChannelDao.recentlyWatched`), newest
first, the same list as the app's Recently watched. "Favorites" is the profile's favourite live
channels (`FavoriteDao.observeFavoriteIds`), in the guide's Order setting
(`SettingsRepository.sortGuide`), as the app's Favorites category shows them. Both rows drop
channels the profile hides in its Live customizations and channels outside its live sources.
"Recent channels" also drops channels in a hidden category, and in an adult category on a Kids
profile (`AdultCategoryClassifier.hiddenCategoryIds`), as the in-player history list does.
"Favorites" keeps them, as the guide's Favorites category does. A sync writes only cards whose
values changed and deletes only cards no longer wanted.

The code is fork-only, under `kevbox/home/`: `HomeRows.kt` decides what the rows hold,
`HomeChannels.kt` reads and writes the provider, `HomeLogoArt.kt`, `HomeLogoPlate.kt` and
`HomeLogoArtProvider.kt` make and serve the logo cards, `HomeRowsSync.kt` keeps the rows current,
and `HomeRowsWorker.kt` and `HomeRowsBootReceiver.kt` run it with the app closed. `HomeRowsSync` syncs
1 s after the last change to the KevBox session, the active profile, its watch history, its
favourites, its Live customizations or the guide's Order setting, and at once when `MainActivity`
stops. `HomeRowsBootReceiver` asks for one `HomeRowsWorker` run at boot and on
`android.media.tv.action.INITIALIZE_PROGRAMS`, which the launcher sends when it wants this app's
channels. `HomeRowsWorker` also runs every 30 minutes, so the on-now lines stay current. Like
`SilentUpdateWorker`, WorkManager's default factory builds it, because Core's `KoinWorkerFactory`
returns null for a class it does not know. Signing out empties both rows; the channels stay, and
signing in fills them again. Two upstream files carry the hooks, each with a row in the table above:

- `OwnTVApp.kt` starts `HomeRowsSync` on the line after `SilentUpdateScheduler` starts. It
  schedules the 30-minute job and registers its own activity callbacks for the `MainActivity` stop.
- `AndroidManifest.xml` declares the exported `HomeRowsBootReceiver`, after `SilentUpdateReceiver`,
  and the exported `HomeLogoArtProvider` right after it. Both are exported because the launcher
  runs outside the app.

Core's own home row is off for good. Each sync checks Core's `androidTvHomeEnabled`; when it is
on, the sync sets it false and clears Core's rows for every profile
(`LauncherIntegrationRepository.clearProfile`), and Core then publishes nothing. Core's channel is
deleted with the other strays. Core's row had no refresh at boot or sign-out, one channel per
profile, no on-now line, and an implicit `owntv://` link that could open a chooser. Core is a
prebuilt library, so none of that can be fixed in place. Settings › App no longer shows "Android
TV home" or "Refresh now" (`ANDROID_TV_HOME`, `ANDROID_TV_HOME_REFRESH` in `LiveOnlySettings`), in
the list or in settings search. There is no on/off switch for the rows.

The app never calls `requestChannelBrowsable`. Google TV never marks a third-party channel
browsable, and its "add channel" screen cannot show from the background.

After every Core bump, run `CoreContractTest` as the 0.3 section says. It pins every Core member
the rows read, under "Home screen rows" in the test: the DAO reads, the settings, the deep links,
`LauncherIntegrationRepository::clearProfile`, `AppIconSwitcher.applied(...).banner` for the
channel logo, `ProviderTags.parse` for the titles, and the `GuideSort` values. The logo cards use
no Core code, so nothing is pinned for them. The test cannot see three changes. If Core changes
`TvHomeRepository`, or starts publishing without checking `androidTvHomeEnabled`, run the app on
the emulator and check that the provider holds exactly two KevBox Live channels. If Core changes
how the guide shows a channel name (no longer `ProviderTags.parse(name).name`), change
`HomeRows.title` to match. If Core changes `LauncherDeepLink`'s format, or the shell stops
handling it, the cards stop opening their channel. If upstream changes `ChannelLogoTile`'s plate
rule or colours, copy the change into `HomeLogoPlate.kt`.

## Premiumize VPN (0.6)

KevBox Live opens a Premiumize VPN for members whose provider blocks their country. kevbox.dev
switches it on per playlist row (`member_playlist.vpn_*`, migration 0023 in kevbox); the TV hears
the change through Supabase Realtime, asks Android's VPN permission once, and sends only its own
traffic through the tunnel. Everything on the TV lives in fork-only code under `kevbox/vpn/` and
`kevbox/realtime/`; the upstream files it touches are `app/build.gradle.kts`,
`app/proguard-rules.pro` and `AndroidManifest.xml`, each with a row in the table above.

### Where the engine comes from, and how to rebuild it

- The engine is ics-openvpn ("OpenVPN for Android": OpenVPN 2.x core, skeleton + ovpn2 flavours,
  no OpenVPN 3). The artifact is `extras/openvpn/ics-openvpn-v0.7.64-skeleton-ovpn2.aar`, a local
  file dependency in `app/build.gradle.kts`. Gradle never builds the engine, so NDK and CMake stay
  out of every app build. Rebuild it only with the script below, and never take a prebuilt engine
  from Maven Central or JitPack.
- `bash tools/kevbox/openvpn/build-engine.sh [work-folder]` rebuilds it: it clones
  `github.com/schwabe/ics-openvpn` at the pinned tag `v0.7.64` (commit `73ce3c99`, OpenVPN core
  2.7_rc6+1, OpenSSL 3.6.1) into `~/.cache/kevbox-openvpn` by default, fetches only the openvpn,
  openssl, lz4 and fmt submodules, applies the patches, builds `:main:assembleSkeletonOvpn2Release`
  and copies the AAR and the licence into `extras/openvpn/`. It needs JDK 17+, NDK 29.0.14206865
  and CMake 3.22.1. No ics-openvpn tag after 2022 ships a 2.6.x core; v0.7.64 is the newest before
  the 2.8 development core.
- The library patch, `tools/kevbox/openvpn/0001-engine-as-library.patch`, turns the engine's app
  module into an Android library: library plugin, no application id, version or signing, no
  Application class, no `android:process` on any component, only arm64-v8a, armeabi-v7a and
  x86_64, the skeleton flavour passed to CMake (`-DOVPN_SKELETON=ON`) and to `NativeUtils`, no
  OpenVPN 3 SWIG step, and version-catalog names written inline.
  `0002-no-tv-toast-no-keepalive-job.patch` removes the engine's status toasts on a TV (AC-34) and
  its keep-alive job. Bumping the engine means a new tag in the script and patches that still
  apply.
- GPL source note: the engine is GPLv2 with additional terms and the app is GPLv3; Kevin accepted
  that mismatch (0.6 spec, Decisions). `extras/openvpn/SOURCE.txt` (upstream URL, tag, commit,
  submodule commits, patches, the exact build command and the AAR's sha256) and
  `LICENSE-ics-openvpn.txt` (copied unchanged from the tag) are the source offer. Any rebuilt AAR
  is committed together with an updated `SOURCE.txt`.

### Manifest entries

- The engine's `OpenVPNService` is declared with
  `android:permission="android.permission.BIND_VPN_SERVICE"`, the `android.net.VpnService` intent
  filter and `foregroundServiceType="specialUse"`, as the engine's own manifest has it.
- It stays in the app's main process. The plan asked for `tools:remove="android:process"` on each
  merged engine component; the library patch already drops every `android:process` from the
  engine's manifest, so the app's manifest needs no `tools:remove`. Check after any engine bump that
  the merged release manifest (`app/build/intermediates/merged_manifests/standardRelease/`) still
  has no `android:process` except Core's restart activity. One process means one VPN controller,
  one event queue and one fall-back store, and a killed app takes its tunnel with it. It is also
  why `OwnTVApp.kt` needs no process guard: in a process of its own, `OwnTVApp.onCreate` would run
  again and start a second coordinator against the same engine.
- Every other engine component is removed with `tools:node="remove"`: its activities and aliases,
  its boot receiver, its external-control API service, its cross-process status service, its
  keep-alive job service and its `APP_RESTRICTIONS` meta-data. The engine's `QUERY_ALL_PACKAGES`
  permission is removed too.
- `VpnConsentActivity` (translucent, not exported, out of recents) hosts Android's one-time VPN
  prompt, so the channel keeps playing behind it (AC-26).

### R8 and the fork-only engine code

- `app/proguard-rules.pro` keeps `de.blinkt.openvpn.**` whole (JNI, AIDL binders, its serialised
  profile).
- Fork-only code: `kevbox/vpn/VpnEngine.kt` (the seam), `IcsVpnEngine.kt` (the real engine) and
  `OvpnConfig.kt` (`prepareOvpn`, Premiumize's file adapted to the app's retry rules).

### Native libraries

`packaging.jniLibs.useLegacyPackaging = true` in `app/build.gradle.kts`. The OpenVPN 2.x engine
runs `libovpnexec.so` as a program from the app's native library folder, which only exists when
libraries are extracted at install. Without it every connect fails. Side effect: native libraries
are now compressed in the APK, so the APK shrank (standard release 61,759,871 to about 45.8 MB)
and the installed app grew. AC-22's limit (76,776,028 bytes) is measured on the APK after the
switch. After an upstream merge, check the merged manifest has no `extractNativeLibs="false"`.

### Core members the channel restart reads

`kevbox/vpn/ChannelRestarter.kt` re-tunes the playing channel after a VPN or proxy change (AC-40)
through three public Core members, pinned with typed references in
`kevbox/errors/CoreContractTest.kt`:
`LivePreviewEngine::onAppBackgrounded` and `LivePreviewEngine::onAppForegrounded` (Core's own pair
that re-tunes the Live engine's channel at the live edge) and `OwnTVPlayer::retry` (the full-screen
player reloads its stream). A Core bump that renames or retypes one stops that test compiling. The
test cannot see a change in what the pair does: if Core's notes touch background restore, play a
channel on the emulator, change the proxy in kevbox.dev (or on a local stack) and check the channel
comes back by itself within 3 seconds.

### What stays upstream's

`gradle/libs.versions.toml` is untouched (see its row above): the engine is a local AAR named
inline in `app/build.gradle.kts`, and its runtime needs (androidx.annotation, androidx.core) already
come with the app. `OwnTVApp.kt` gained nothing for the VPN: the controller and the Realtime socket
start from `KevBoxCoordinator.start()` through defaulted constructor hooks.

### Testing after a merge

`docs/superpowers/2026-11-10-0.6-premiumize-vpn-e2e.md` shows how to run the chain on the
`kevbox_tv` emulator against a local Supabase with 0023, using unroutable TEST-NET servers, with no
Premiumize login.

## Encrypted proxy (0.7)

A KevBox Live TV whose VPS proxy is on reaches persovps's Squid over TLS (`northcache.uk`, port 443
on `45.146.255.87`) instead of plain HTTP on 38129. The players only speak plain HTTP proxies, so a
small relay on the TV listens on `127.0.0.1` and wraps each connection in TLS. 0.7 changes no
upstream file apart from the exempt `tools/i18n/safe_literals.txt` (18 added lines, the new
classified literals): everything else is fork-only code under `kevbox/`, and the table above has no
new row.

### Where it lives

- `kevbox/network/LocalRelay.kt`: the relay. It listens on `127.0.0.1` only, tries port 61129
  first (`RELAY_PORT`), takes a free port when 61129 is busy, and keeps its port for the life of the
  process. Per connection it opens TLS to the playlist's `proxy_tls_addr` (no DNS lookup) or to
  `proxy_tls_host` through DNS, sends `proxy_tls_host` as the server name, checks the chain and the
  host name (OkHttp's `OkHostnameVerifier`), then copies bytes both ways unchanged. Any failure
  closes the player's connection; it never falls back to the plain port.
- `kevbox/network/RelayTrust.kt`: the roots the relay trusts.
- `kevbox/network/KeptRelay.kt`: the last encrypted address, in the `kevbox_relay` prefs, so the
  relay starts again at process start before any playlist fetch.
- `kevbox/network/ManagedProxy.kt`: when the playlist carries an encrypted address, Core's proxy
  setting becomes `127.0.0.1:<relay port>` with the playlist's `kb<n>` login; the plain host is
  never saved there.
- `kevbox/release/DirectClient.kt`: the silent self-update goes straight to the internet, so a relay
  that fails closed never blocks the update that fixes it.
- Wiring in `kevbox/KevBoxCoordinator.kt` and `kevbox/di/KevBoxModule.kt`; the three columns are
  read in `kevbox/supabase/` (migration 0024 in kevbox).

### What it reads from Core

Pinned with typed references in `kevbox/errors/CoreContractTest.kt`, so a Core bump that renames or
retypes one stops that test compiling:

- `tv.own.owntv.core.network.ExtraTrustAnchors(InputStream)` and its `trustManager`, built from
  `tv.own.owntv.core.R.raw.isrg_extra_roots` (Core's bundled Let's Encrypt roots): the relay trusts
  Android's roots plus these, the same set Core's own requests trust.
- `tv.own.owntv.core.network.DnsConfigHolder.dns`: a lookup (when `proxy_tls_addr` is null) follows
  the member's DNS setting.

### What it relies on in Core

The relay works only because Core has one proxy setting that every player follows:
`ProxyConfigHolder` gives OkHttp (ExoPlayer, the guide, the logos) its `proxySelector` and
`proxyAuthenticator`, and gives mpv its `http-proxy` value through `mpvProxyUrl()`, which
`OwnTVPlayer` sets before each load. Neither is pinned by a test, because the relay does not call
them. After a Core upgrade, check:

- the proxy setting still drives both players (`ProxyConfigHolder`, `OwnTVPlayer`'s `http-proxy`);
- `ProxyConfigHolder`'s loopback rule still applies only to requests whose destination is
  `127.0.0.1` (the timeshift server). A rule that skipped a proxy whose own host is `127.0.0.1`
  would send every request around the relay;
- `ExtraTrustAnchors` and `isrg_extra_roots` still exist (`CoreContractTest` compiles);
- whether Core's mpv now answers a proxy's 407 with the login. Up to Core 1.0.69 it does not, on
  the plain proxy or through the relay, so mpv cannot play through the VPS proxy at all (0.7 e2e
  report, notes 1 and 2). If a Core release fixes that, play a channel on mpv through a local TLS
  Squid as the report does.

### The debug-only test root

A debug build reads one extra root from `kevbox-relay-test-ca.pem` (`RELAY_TEST_CA_FILE`) in the
app's external files folder (`/sdcard/Android/data/tv.kevbox.live/files/`), so the emulator can test
against a local Squid with a throwaway certificate. A release build never reads the file; the e2e
report's check (i) shows a release build refusing the test certificate with the file in place.
`tools/kevbox/relay/make-test-certs.sh` regenerates the unit tests' certificates under
`app/src/test/resources/relay/`.

### Testing after a merge

`docs/superpowers/2026-11-10-0.7-encrypted-proxy-e2e.md` shows how to run the chain on the
`kevbox_tv` emulator against a local Supabase with 0024 and kevbox's
`deploy/squid-tls/test-in-container.sh --keep`, with no persovps and no real certificate.

## Regenerating the rebrand

Both scripts read Core's resources at the pinned version (`owntvCore`), downloaded once into
`build/kevbox/`. Run them after any Core pin change, then commit what they write:

```sh
python3 tools/kevbox/rebrand-strings.py    # app/src/main/res/values*/kevbox_brand_strings.xml
python3 tools/kevbox/rebrand-art.py        # the icon, banner, splash, mark and wordmark overrides
python3 tools/kevbox/rebrand-strings.py --check
python3 tools/kevbox/rebrand-art.py --check
```

`rebrand-art.py --masters` rebuilds the masters in `tools/kevbox/art/` from the KevBox logo first.
It is only needed when the logo changes. Never edit a generated file by hand.

The brand check (AC-3) then runs on a release build:

```sh
./gradlew assembleStandardRelease
bash tools/kevbox/check-brand.sh app/build/outputs/apk/standard/release/app-standard-release-unsigned.apk
```

### Allowed "OwnTV" text

`tools/kevbox/brand-allowlist.txt` names the only strings that may still say "OwnTV" in the APK.
They credit the upstream project, as its GPLv3 licence asks:

- `settings_about_license`: "© 2026 OwnTV · GPLv3 License".

Add a name only for licence or attribution text, with its reason.

## Releasing

A KevBox Live version is `A.B.C.K` (AC-5). `A.B.C` is the upstream release the branch is built on,
and `K` is KevBox's own number, 1 to 99, which starts again at 1 on each new upstream base. The
first release is `5.1.0.1` on upstream `5.1.0`; the next on that base is `5.1.0.2`; the first
after merging upstream `v5.2.0` is `5.2.0.1`. The version code is
`A*1000000 + B*10000 + C*100 + K` (`tools/kevbox/version.sh code <version>` prints it).

`./release.sh` is Kevin's to run, after `kevbox-live` is pushed:

```sh
./release.sh 5.1.0.1 "First KevBox Live release"
```

Before it builds anything, it refuses (exit 1, nothing created) when the tree has uncommitted or
untracked files, the version breaks the rule above, `A.B.C` is not the newest upstream `vX.Y.Z`
tag reachable from `HEAD`, `HEAD` is not on `origin/kevbox-live`, the version code is not above
the latest release on `kevinchiha/OwnTV`, a secret file is missing or incomplete, or `apksigner`
or `aapt2` is missing. Then it deletes any release APK an earlier build left behind, builds the
arm and x86_64 release APKs, checks that both carry versionName `<version>` and the KevBox TV
key's signature
(SHA-256 `9A:E0:71:8C:CC:F9:F6:83:90:93:49:31:D3:FE:0E:52:F4:57:EF:B5:81:D5:AC:C1:14:16:F1:51:2D:BB:1D:6F`),
runs `check-brand.sh` on the arm APK, and creates release `v<version>` with the assets `KevBoxLive.apk` and `KevBoxLive-x86_64.apk`.
Those names never change: the short link below and Core's updater both rely on them.

`bash tools/kevbox/test-release-checks.sh` tests the refusals against a throwaway repo, and
checks that `check-divergence.sh` fails when its `git diff` fails.

The fork's GitHub workflows publish nothing. `release-notes.yml` and `automerge-core-bump.yml` run
only on `ahXN00/OwnTV`, and so does the build job of `android.yml`, which on upstream turns a
`v*` tag into an OwnTV-named release (AC-9).

## The tv.kevbox.dev/live short link

`tools/kevbox/nginx/tv-kevbox-dev-live.conf` makes `https://tv.kevbox.dev/live` answer 302 to
`https://github.com/kevinchiha/OwnTV/releases/latest/download/KevBoxLive.apk`. Installing it is a
gated step for Kevin on persovps:

1. Copy the snippet to persovps and add an `include` of it inside the `tv.kevbox.dev`
   `server { listen 443 ... }` block.
2. `sudo nginx -t`, then `sudo systemctl reload nginx`.
3. Check from anywhere: `curl -sI https://tv.kevbox.dev/live` shows `302` and the `location` above.

## Why Core is not forked

The app pulls `tv.own.owntv:core` and `tv.own.owntv:player-core` as built libraries from upstream's
Maven repository, at the version `owntvCore` pins in `gradle/libs.versions.toml` (AC-41). A Core
fork would mean building and hosting our own Core, and merging Core as well as the app at every
upstream release. Nothing KevBox Live does needs it: the app sets
`CoreBuildInfo.releaseRepo` so the updater reads this fork's releases, overrides Core's strings and
art by resource name, and calls Core's public classes (`HttpClient.redactUrl`, the source and
playback APIs) from fork-only code. The proof is the last row of the table: the pin file has no
KevBox change.

One place reads below Core's public API: since Core `1.0.69` dropped `SourceDao.unlink`,
`kevbox/playlist/CoreLocalSources.kt` (`unlinkEverywhere`, which hides a playlist the admin removed or
paused) runs `DELETE FROM profile_source WHERE sourceId = ?` on Core's database itself and then
refreshes Room's observers. If a Core update renames the `profile_source` table or its `sourceId`
column, that delete fails at run time, not at build time: after a Core bump, hide a playlist from
kevbox.dev with the emulator signed in and check that its channels leave the guide.
