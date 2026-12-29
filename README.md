# Lock In

A free daily plan for high schoolers: up at 6 a.m., phone locked when it counts, homework done, 8 to 9 hours of sleep.

**Open it:** https://bdoggzz.github.io/lock-in/

**Android download:** [lock-in.apk](https://github.com/BDOGGZZ/lock-in/releases/latest/download/lock-in.apk)

## The day

* **Morning:** alarm at 6, get ready, pray, meditate or journal, healthy breakfast, make the bed and clean the room, 5 minutes of sunshine. Phone locked for the first hour.
* **School:** be intentional about learning everything your teachers teach.
* **After school:** at least 30 minutes outdoors or active, then a homework hour with the phone locked.
* **Before bed:** set the alarm, phone locked for the last hour, read 5 pages, write down one thing that interested you.

The alarm turns itself up if the volume is low and still rings after an overnight restart. You can add your own steps, save a backup, and open Workout Daily or Study Daily from the matching step.

## More in it

* **Log:** a private journal with a new prompt each day, weekly goals, books and pages, and a sleep chart
* **Quiet time:** a timer for prayer, meditation or quiet reading
* **Lock whenever you want:** 15 minutes to 2 hours, for homework, focus or family time
* **Planned locks:** the phone locks by itself at times you pick, like dinner

## How it is made

`docs/` is the whole interface in plain HTML, CSS and JavaScript. `plan.js` holds the plan and saving, `app.js` the main screens and `more.js` the log, quiet time and extra locks. It is the website, and the Android app carries the same files inside it. `android/` adds the alarm (`AlarmService`), the phone lock (`LockService`) and the schedule (`Plan`). The app asks for no internet permission.

`.github/workflows/android.yml` builds, tests on an emulator, signs and publishes the app. The signing key is in this repository's Actions secrets. Fonts: Big Shoulders and Hanken Grotesk, SIL Open Font License.
