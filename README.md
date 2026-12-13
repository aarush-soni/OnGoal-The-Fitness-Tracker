# OnGoal: The Fitness Tracker

All-in-one fitness tracker for Android. Installed app name: **OnGoal**.

**Features:** live step counter, GPS run/walk/cycle/hike tracker with route map, workout logger with sets/reps/weight, rest timer and PR detection, 7 ready routines, 60+ exercises, cardio & sports log, calorie + macro tracker (Indian & global foods), water tracker, sleep log, weight/BMI/body-fat, measurements, vitals (HR/BP/SpO2), intermittent fasting, interval timer, breathing, 1RM, HR zones, calculators, insights, XP/levels/streaks/18 badges, dark/light themes, backup & restore.

## Structure
- `app/src/main/assets/index.html` — the whole app UI + logic (edit this in Acode)
- `app/src/main/java/.../MainActivity.java` — native shell (step sensor, GPS, share)
- `.github/workflows/build.yml` — builds the APK and publishes a Release on every `v*` tag

## Release a new version
```
git add . && git commit -m "update" && git tag v1.0.1 && git push origin main v1.0.1
```

## Permanent signing key (so updates install over old versions)
One-time, in Termux, **after the repo exists**:
```
bash setup-signing.sh yourname/OnGoal-The-Fitness-Tracker
```
This creates one master key (`~/my-android-key.jks`), saves it as GitHub secrets for this repo and backs it up to your Download folder. **Move the backup to Google Drive.**

### For every future app
1. Run `bash setup-signing.sh yourname/new-repo` (re-uses the same key).
2. Copy the `signingConfigs`/`versionCode` parts of `app/build.gradle` and the "Load permanent signing key" + "Build signed release APK" steps of `.github/workflows/build.yml`.
