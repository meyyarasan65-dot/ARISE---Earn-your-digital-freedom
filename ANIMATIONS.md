# ARISE — Animation & Motion System

All animations in ARISE live under `com.arise.app.ui.animation`, consume semantic colours from `AriseColors` (`ui/theme/AriseColors.kt`) and timings from `AriseMotion` (`ui/theme/AriseMotion.kt`), and automatically honour reduced-motion (`ANIMATOR_DURATION_SCALE == 0`), Android Battery Saver (`PowerManager.isPowerSaveMode`), and screen lifecycle visibility via `rememberMotionConfig()`.

Every overlay animation accepts `visible: Boolean` and `onFinished: () -> Unit` so callers trigger one-shot events and clear state cleanly once complete.

---

## Global Coordinator (`AnimationController`)

Inject `AnimationController` into any ViewModel/Activity and call a trigger method; `MainActivity` collects `animationController.state` and plays the active overlay automatically:

```kotlin
animationController.triggerXpEarned(amount = 50, progressBefore = 0.35f, progressAfter = 0.68f)
animationController.triggerLevelUp(newLevel = 3, rankTitle = "Disciplined")
animationController.triggerCreditsEarned(minutesEarned = 15, previousBalanceMinutes = 10, newBalanceMinutes = 25)
animationController.triggerAppUnlocked(appName = "YouTube")
animationController.triggerCreditsExhausted(startMinutes = 5, appName = "Instagram")
animationController.triggerWorkoutComplete(title = "Upper Body Push", xpGained = 145, progressAfter = 0.72f)
```

---

## Individual Animations & Usage Examples

### 1. App Launch (`ui/animation/launch/`)
- **`AwakeningAnimation`**: Dark screen -> ARISE emblem with Violet glow -> Lime & Blue orbital arcs -> title & `"EARN YOUR DIGITAL FREEDOM."`
```kotlin
var showAwakening by remember { mutableStateOf(true) }
AwakeningAnimation(
    visible = showAwakening,
    onFinished = { showAwakening = false }
)
```
- **`SystemInitAnimation`**: `"INITIALIZING ARISE SYSTEM..."` -> Canvas gradient bar -> `"SYSTEM READY."`
```kotlin
SystemInitAnimation(
    visible = initializing,
    onFinished = { initializing = false }
)
```

### 2. Workout, XP & Level Up (`ui/animation/workout/`)
- **`WorkoutCompleteAnimation`**: Expanding Lime circle -> self-drawing checkmark -> confirmation -> animated XP counter -> progress fill.
```kotlin
WorkoutCompleteAnimation(
    workoutTitle = reward.workoutTitle,
    xpGained = 145,
    progressAfter = 0.78f,
    visible = showComplete,
    onFinished = { showComplete = false }
)
```
- **`XpEarnedAnimation`** *(Signature)*: Floating `+<amount> XP` rising & fading + Violet particle burst + Canvas XP bar fill.
```kotlin
XpEarnedAnimation(
    amount = 50,
    progressBefore = 0.35f,
    progressAfter = 0.68f,
    visible = showXp,
    onFinished = { showXp = false }
)
```
- **`LevelUpAnimation`** *(Signature)*: Darkened backdrop -> expanding Violet energy ring -> new level reveal -> `"LEVEL UP!"`
```kotlin
LevelUpAnimation(
    newLevel = 4,
    rankTitle = "Advanced",
    visible = showLevelUp,
    onFinished = { showLevelUp = false }
)
```

### 3. Productivity (`ui/animation/productivity/`)
- **`FocusModeAnimation`** & **`FocusCircularTimerRing`**: Blue (`#39B8FF`) circular Canvas timer and activation overlay (`"FOCUS MODE ACTIVATED."`).
```kotlin
FocusModeAnimation(
    durationMinutes = 25,
    isStudyMode = true,
    visible = showFocusActivation,
    onFinished = { showFocusActivation = false }
)
```
- **`TaskCompleteAnimation`**: Animating Blue checkbox, faded completed title, and sliding reward label.
```kotlin
TaskCompleteAnimation(
    taskTitle = "Solve 3 graph problems",
    rewardLabel = "+30 XP",
    completed = true,
    visible = showTaskBanner,
    onFinished = { showTaskBanner = false }
)
```

### 4. Digital Freedom (`ui/animation/freedom/`)
- **`CreditsEarnedAnimation`**: Lime energy particles flowing to wallet + upward rolling counter + `"+<N> MINUTES EARNED."`
```kotlin
CreditsEarnedAnimation(
    minutesEarned = 15,
    previousBalanceMinutes = 10,
    newBalanceMinutes = 25,
    visible = showCredits,
    onFinished = { showCredits = false }
)
```
- **`AppUnlockedAnimation`** *(Signature)*: Canvas digital lock opening + Lime light flare + `"DIGITAL FREEDOM UNLOCKED."`
```kotlin
AppUnlockedAnimation(
    appName = "YouTube",
    visible = showUnlock,
    onFinished = { showUnlock = false }
)
```
- **`CreditsExhaustedAnimation`**: Countdown to `0`, brief `#FF5252` warning pulse, and `"TIME'S UP."` before block screen.
```kotlin
CreditsExhaustedAnimation(
    startMinutes = 1,
    appName = "Instagram",
    visible = showTimeUp,
    onFinished = { showTimeUp = false }
)
```

### 5. Gamification (`ui/animation/gamification/`)
- **`AchievementBadgeAnimation`** *(Violet)*: Badge reveal with ambient glow.
- **`StreakFlameAnimation`** *(Lime)*: Flame ignition with streak day counter.
- **`MissionCardFlip`** *(Blue)*: 3D Y-axis card flip to completed state.
- **`RankEmblemAnimation`** *(Violet)*: Hexagonal rank shield reveal.
- **`ProgressRing`** *(Lime)*: Parameterized Canvas milestone completion ring.
- **`DailyGoalCelebration`** *(Lime + Violet)*: Dual-colour celebration particle burst.

```kotlin
ProgressRing(progress = 1f, label = "DAILY GOAL")
DailyGoalCelebration(
    goalTitle = "100 / 100 Daily Score",
    visible = showCelebration,
    onFinished = { showCelebration = false }
)
```

---

## Debug Animation Gallery
In debug builds (`BuildConfig.DEBUG`), open **More -> Developer Motion Tools -> Animation Gallery** (`AnimationGalleryScreen.kt`) to preview and trigger every animation individually.
