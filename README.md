# Trail • Genshin Explorer

Private-by-default local data in a public source repository. Experimental route editor and supervised Android playback. This is a rebuilt companion based on the Trail 0.5 route format, not a complete migration of the older ZIP. No account login or AI key. Game automation may lead to penalties. Manual review is the lowest-risk option. There is no anti-cheat bypass or guarantee of complete exploration.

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
