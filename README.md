# Trail • Genshin Explorer

Private-by-default local data in a public source repository. Experimental route editor and supervised Android playback. This is a rebuilt companion based on the Trail 0.5 route format, not a complete migration of the older ZIP. No account login or AI key. Game automation may lead to penalties. Manual review is the lowest-risk option. There is no anti-cheat bypass or guarantee of complete exploration.

## Android 15+ • v1.0 preview

**Distribution paused.** Play Protect blocked a preview installation. Leave it enabled. See [review notes and blocked APK identification](PLAY_REVIEW.md). CI now produces an unsigned Android App Bundle for review only. It cannot be installed directly. No current build is Google-approved.

This build targets ARM64 Android 15+. It uses the internet for explicitly requested YouTube imports via [youtubedl-android](https://github.com/yausername/youtubedl-android) 0.18.1. The importer receives a canonical YouTube video ID, without your YouTube account or cookies. Trail processes the frames locally. The app has no server collecting your screen, game credentials, ledger or checkpoints. No computer, root or paid API is required. Neither the importer nor playback has been verified on a physical phone.

### Waypoint navigation

This experimental mode uses local computer vision. It does not need a model download, AI subscription or API key. Select **Build waypoint route** on an ordinary walking frame. Reuse your calibrated phone layout or select a screenshot and mark the minimap and joystick. Confirm the guide circle. A scan analyzes the next 30 seconds and offers separate paths. Choose one, inspect the starting point, then **Add path** and **Use route**. Importing a different route replaces the playback checkpoint and pickup queue. The ledger is independent.

With the 99-chest guide, try scanning from 94 seconds and select a path near 102 seconds if available. Exact boundaries vary. Position yourself near its start in Genshin. Use a north-up minimap and a steady camera. Select **Navigate · first 3 waypoints**. Choose the compass direction of forward joystick travel, share the entire screen and return to the game. This direction depends on your current view, so check it before starting.

The planner saves small grayscale map references. The controller searches nearby landmarks at five scales and checks three observations before moving. It measures remaining distance after each joystick pulse, up to six pulses per destination. It advances only on a stable destination match. Repeated stalls, divergence and timeouts pause navigation. Resume from the saved target with **Navigate remaining waypoints**. Video timing and central camera frames do not control waypoint playback. An older minimap route only has start references. **Locate route start** approaches the current start without advancing or replaying that gesture.

This mode does not find distant starting areas, plan around arbitrary obstacles, handle fights or puzzles, confirm rewards or guarantee faster travel. A similar-looking map can produce a false match. Supervise navigation and stop sharing to interrupt. Interactions, missing sections and changes of map level require review. Existing gesture playback is still available for older routes.

### Share a guide

1. In YouTube, share an individual video to Trail. Alternatively, paste its URL into **Paste YouTube link or name a run**. A channel or playlist by itself cannot identify the route. Shared timestamps like `?t=1m15s` override the saved start position.
2. Choose **Import and scan** for a video you have permission to download, or **Ledger only** to keep a bookmark. The importer requests a temporary silent MP4 (AVC preferred) up to 480p, 384 MiB and four hours. Keep Trail open during the import. Normal exit deletes the temporary file. If the process is killed, clear the Android app cache to remove leftovers. Do not clear app storage unless you mean to erase progress. Sources requiring login or unavailable in this format may fail. A permitted local file also works.
3. Use normal-speed landscape footage with the same visible mobile controls and screen proportions as your phone. The runner accepts a 2% aspect ratio difference. On first use choose a neutral frame and drag from the thumb pad center to the joystick rim. The profile is reused for subsequent videos of similar aspect. Use **Calibrate stick** if the layout changes.
4. The scanner samples four frames per second, rejects weak or competing highlights and groups consistent directions into drag-and-hold gestures. It looks ahead up to ten minutes at a time. Expect it to stop at sharp cuts, missing controls and possible interaction stops. If the intro hides the joystick, seek forward and select **Scan movement from here**. Desktop footage, speed edits and hidden controls need manual intervention.
5. To include pickup attempts, pause over a distinct chest prompt, choose **Learn pickup icon from this frame** and tap the icon. Seek back and scan the section again before accepting it. Training is per clip. The detector requires a repeated match and a distinct outcome after the icon disappears. During playback, both the view and local prompt must match. A visual transition alone cannot establish that a reward was earned.
6. Check the proposed section before adding it. Tap **Undo** for the last step or add missing gestures on paused frames. For manual Prompt, Combat or Puzzle steps seek to the visible outcome and tap **Set result**. Choose **Use route** to replace the active plan. Backing out discards unsaved work. Replacing the plan also replaces its checkpoint and pickup queue. The separate chest ledger persists.
7. Check suspected pickups in game before logging them. Use sequential chest numbers and leave unknown payouts blank. Previously opened chests do not count as newly earned rewards.

### 99-chest guide navigation

Open the matching 1 h 39 min 51 s video via the existing YouTube import or Android file picker. Confirm the optional index only for the guide beginning with Challenge #1. Duration is a hint and cannot establish identity. The index has approximate markers from sampled labels. Some numbers may be absent. It stores the last viewed frame separately from the route checkpoint. No marker implies a collected chest or updates the ledger.

The initial view starts at 23.5 seconds. The first run heads east, followed by dialogue, a timed challenge, gliding and a vehicle. Map drafts exclude 27–91 seconds and the launch and climbing sequence at 107–131 seconds in the indexed guide. Use **Markers** to jump to any listed section. **Previous** and **Next** move between cues. The original video and the Drive link are not bundled.

### Minimap route for guides without a visible joystick

This experimental mode estimates direction from terrain translation, using a short fixed-camera section. It requires a clear map, matching zoom and the same orientation on both devices. It cannot recover camera turns, jumps, combat or interactions. The source video and phone may have different proportions, but the scene check still has to match.

1. In the editor, seek to ordinary-speed travel. Discard any automatic draft and start with an empty route. Choose **Minimap route • hidden stick**.
2. Check the detected guide circle or mark the center and rim manually. Indicate the direction of forward travel. Use the east preset only if your camera matches the opening run.
3. Choose your own landscape game screenshot. Mark the phone minimap center and rim, then drag from the phone joystick center to its travel limit. The phone geometry is saved on device for reuse. Choose Recalibrate when the HUD changes.
4. The scanner decodes consecutive frames with MediaCodec and samples by presentation time for up to 30 seconds, retrying isolated weak matches over a longer interval. Open **Runs and gaps** to inspect the current scan. Select a single run to review, or tap a gap to seek there. The next window requires another scan. Runs are never chained across uncertain footage. Reopening the video restores the indexed position, not unsaved drafts or scan reports.
5. During playback both the central scene and minimap reference must match. Lack of movement after two moves pauses playback. This can result in conservative stops. Completion does not prove arrival or a reward.

### Small adjustments before a minimap move

Alignment defaults to off in the screen-sharing dialog. **Camera only** allows a short camera swipe when a nearby minimap and a matching shifted view are found. **Camera + position** also allows short joystick nudges. Choose the compass direction that forward travel points on a north-up map. New minimap drafts store the direction marked during calibration. On older drafts, choosing saved direction without that metadata gives camera assistance only.

The trial limit counts route steps. Alignment can add up to three corrections per minimap step, including in a trial. Each requires three consistent observations. Corrections leave the checkpoint on the current step. Trail checks the result before attempting the prepared movement, pauses on a stalled correction or timeout, and never retries a pickup automatically. It compares both the original and centered 16:9 views on wide phones. This is for small offsets at the starting location. Different zoom, major turns, obstacles or scene changes can prevent a match.

The heat indicator is informational. Trail no longer pauses scans, changes analysis speed or stops playback based on thermal status. Android and device thermal limits still apply. Stop manually if the device overheats.

### Optional supervised playback

Only use your own reviewed routes. Three-step trial is recommended first. Trail asks for Android Accessibility to inspect the active package and dispatch the prepared gestures, and for screen sharing to compare game frames in memory. These are powerful permissions. Only enable them if you understand and accept the risks. Other apps and notifications can be visible during sharing. Disable accessibility when finished.

Start with Genshin already at the first reference location. Start a trial in Trail, select the entire display, and switch to the global Android game within 60 seconds. The runner requires a matching full-screen landscape view. It pauses on lost focus after playback starts, uncertain scenes or sharing interruption. Stop sharing through Android or leave the game to pause. If a gesture was interrupted, inspect its outcome before choosing advance or retry. Completion means that route inputs finished, not that every reward was received.

The Android runtime waits for matching reference frames. It can trim idle time between distinct ordinary movement scenes after four matches. Gestures keep their recorded duration. Moves without an outcome are counted when Android finishes input. Pickup, combat and puzzle gestures require matching result frames and are single attempts. The desktop board solver is not ported. The app does not independently solve arbitrary puzzles, learn game mechanics from a shared URL, or perform guaranteed unattended exploration.

For developers, run Gradle 8.9 with JDK 17 in android/ using `gradle testDebugUnitTest bundleRelease`. The Android workflow checks the unsigned bundle archive and packages a SHA-256 checksum. Desktop instructions below apply to the separate web editor and Node runner.

## Start with the editor

Open index.html in a modern browser. For YouTube imports, use Python 3.11+, install a current Deno runtime for yt-dlp and run from this directory:

~~~sh
python -m pip install -r requirements.txt
python guide.py
~~~

Open the private loopback URL printed in your terminal. Paste a single YouTube video URL. Only import content you have permission to download. The helper requests a silent MP4 up to 480p, 384 MiB and four hours and removes its temporary copy. Availability depends on YouTube and the importer. This is a local helper, not an Android APK. Do not expose it publicly.

- Load a local guide, or open a previous Trail route. To pair a route with the video, load the same video first and then its exported JSON. Keep the same route ID. Save the route before switching videos. Imported video does not infer arbitrary touch controls.
- For speed edits, mark the guide multiplier at the beginning of each edit and 1× on return to normal. Record gestures in real time. A swipe does not reproduce a sustained joystick hold. Matching controls, camera and landscape aspect ratios are required.
- Record a tap or drag while paused. For Prompt, Combat or Puzzle, seek to a visually distinct expected outcome, then press Set result beside the action. Leave enough time before the next action. Do not use an unrelated scene as evidence. Save route. If the UI misreads a gesture, remove it and record it again.
- BetterGI and VideoPathTool JSON with positions opens as a separate map preview. Gold points indicate explicit teleports and coral points indicate actions. The viewer does not execute third-party scripts or convert world coordinates into phone gestures.
- Set chest and Primogem totals for the guide. Previously collected chests reduce the remaining count but do not count toward this run. A blank reward remains unknown, and zero is an explicit value. Earned + indicates missing values. Remaining is budget minus cleared chest estimates, falling back to actual values. Keep non-chest rewards separate. Save progress exports the ledger. Reload that file through Progress JSON with the same route open.

## Check and run

Use Node 22+, Python on PATH (or set TRAIL_PYTHON), adb from Android SDK Platform Tools and one authorized USB-debugging phone. Only the global Android package is supported. The editor and preview do not send device input. Only use trusted routes. Run these checks from the checkout.

~~~sh
node trail.cjs --test
node test_runner.cjs
python -m unittest test_play
node trail.cjs route.json
~~~

Preview displays route gaps, scene changes, declared transfers and candidate pickups. An unexplained change is not a teleport. Mark a known transfer using "transfer": "teleport" on the destination gesture. No automatic map teleport is inferred.

For optional supervised device playback, start at the first matching scene, then run:

~~~sh
node trail.cjs route.json --run --trial
~~~

The trial runs at most three upcoming Move or Prompt gestures, each up to two seconds. It rejects combat, puzzle and declared transfer steps. It pauses if more actions remain. Verify the location and rewards in game. Repeating the command continues with the next trial. Omit --trial only when you intend to run the remaining route. No input is sent without --run.

- Strict pickup checks and adaptive pacing are on by default. Strict requires a distinct result reference for each Prompt and waits for two matching observations. Missing or uncertain outcomes stop the run. Brightness matching can misidentify scenes and does not verify the account balance.
- Adaptive can shorten eligible idle gaps of 1.5 seconds or more after two early scene matches. Normal preflight still checks again. Pickup, combat, puzzle, transfer, large scene changes and long gaps are protected. It never speeds up gesture durations. Extra captures have a cost. Compare elapsed time and the reviewed chest ledger on your device before relying on it. The trimmedMs counter measures removed idle time only.
- Use --baseline to preserve idle gaps. Strict pickup checks remain on. The earlier --adaptive and --strict flags are accepted for compatibility. The app checks each start scene twice. Transient mismatches get one extra observation window, or two at boundaries. Two consecutive movement intervals with almost unchanged views trigger a stop. Unknown actions are never blindly retried.
- Combat taps can repeat up to six times if the original view still matches. Without a board configuration, puzzle gestures are single attempts with checked outcomes. See below for calibrated switch puzzles.

## Persistence and review

Create an empty file named pause in route.json.trail to request a pause. Remove it and rerun the same command after restoring the location. Ctrl+C may leave a running lock. Only remove it after ensuring that the old process and its children have stopped. Do not run multiple controllers on the same device. Keep the exact same route file. Edited routes need a new filename.

The runner writes progress.json before each input and after completion. An uncertain action requires inspection. Append --resolve=done only after verifying success or --resolve=retry to repeat it. These decisions can skip or duplicate an action if used incorrectly. Automatic result recognition is optional for explicitly configured distinctive outcomes.

Open progress.json through Progress JSON to reconcile pickup attempts with the ledger. A sent tap is not a chest. review.json lists unresolved prompts and segment warnings. Export CSV and run:

~~~sh
python missed.py route.json trail-progress.csv
~~~

Read route.json.trail/missed.csv. Manually check local video ledger identity. A prompt without a linked timestamp can duplicate an existing chest. Do not add unreviewed prompts to the chest total. Never commit screenshots, tokens, route JSON, run logs or reward ledgers. The .gitignore uses an allowlist.

## Puzzle setup

Use a fresh route copy and merge the following top-level fields before its first run. Gesture numbers start at 1 and exclude checkpoints. Gesture 3 must be a puzzle step with a result reference. Replace the example coordinates, levels and goal. With `learn` enabled, each move missing a `delta` is tested once on the live board unless the goal has already been reached. Only enable learning for reversible, repeatable controls with state-independent effects. For other configured moves specify the known delta, for example `[1, 0]` for toggling only the first switch.

```json
{
  "recognizeCompleted": [
    3
  ],
  "boards": {
    "3": {
      "base": 2,
      "learn": true,
      "cells": [
        {
          "xy": [
            0.35,
            0.42
          ],
          "levels": [
            35,
            190
          ]
        },
        {
          "xy": [
            0.65,
            0.42
          ],
          "levels": [
            40,
            205
          ]
        }
      ],
      "goal": [
        1,
        1
      ],
      "moves": [
        {
          "tap": [
            0.35,
            0.42
          ]
        },
        {
          "tap": [
            0.65,
            0.42
          ]
        }
      ]
    }
  }
}
```

Coordinates are fractions of screen width and height. Set the expected median grayscale brightness for each state of a 7×7 patch, with levels more than 30 apart. Use base 2, 3 or 4. A move adds its delta to the cells with wraparound. The solver checks the predicted state after each move. Keep the camera and board visible throughout. This model cannot aim a character at objects or infer arbitrary world mechanics. `recognizeCompleted` is optional. List only actions with distinctive result frames. If two checks match the result and exclude the starting scene, the runner advances without another tap. A similar view can produce a false match. No reward is credited.

## Live GitHub research and design references

- [VideoPathTool route processing](https://github.com/Cnewbeee/VideoPathTool/blob/HEAD/VideoPathTool/PathPostProcessor.cs) distinguishes teleports from discontinuities. Trail labels scene changes separately. Its [output model](https://github.com/Cnewbeee/VideoPathTool/blob/HEAD/VideoPathTool/OutputModel.cs) and [BetterGI routes](https://github.com/babalae/bettergi-scripts-list/tree/HEAD/repo/pathing) informed the positions preview.
- [BetterGI PathExecutor](https://github.com/babalae/better-genshin-impact/blob/HEAD/BetterGenshinImpact/GameTask/AutoPathing/PathExecutor.cs) uses bounded recovery. Trail applies bounded observation retries and a movement stall check. It does not replay an entire uncertain segment.
- [Genshin Impact Assistant](https://github.com/infstellar/genshin_impact_assistant) documents mission-based collection. [Minimap](https://github.com/tignioj/minimap) separates paths and maps and is marked unmaintained. They are design references only.

No third-party game maps, binaries or source files are bundled. No verified end-to-end arbitrary Android exploration from a YouTube link was found. The JavaScript logic was tested with synthetic inputs. Native Python, browser, live imports and real phone behavior still require verification.
