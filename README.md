# `androidx.compose.remote:1.0.0-alpha09` — slot push not propagating to TextMerge

Minimal Android app reproducing a render-side bug in
`androidx.compose.remote:1.0.0-alpha09`.

## Symptom

`RemoteComposePlayer.setUserLocalString(name, value)` updates the named
slot, but text composed of `literal + slot` (a `TextMerge` concat) never
re-renders with the new value. Direct slot reads `RemoteText(slot)`
also render empty. Only `RemoteText` with a pure literal ever appears
on screen.

## What this app does

1. Captures one `@RemoteComposable` screen with a single named slot
   `userName` (default `""`) rendered three ways:
   - `RemoteText("Hi, ".rs + userName)` — concat (TextMerge)
   - `RemoteText(userName)`             — direct slot read
   - `RemoteText("Always visible")`     — plain literal (control)
2. Renders the captured `.rc` document via `RemoteDocumentPlayer`.
3. A button toggles the value pushed via
   `player.setUserLocalString("userName", value)` from the
   `update` lambda.

## Expected vs actual

After tapping **Push "Stefan"**:

| | Expected | Actual on alpha09 |
|---|---|---|
| `"Hi, ".rs + userName` | `Hi, Stefan` | `Hi,` &nbsp; *(literal prefix only — slot value missing from the concat result)* |
| `userName`             | `Stefan`     | *(nothing — empty row)* |
| `"Always visible"`     | `Always visible` | ✅ `Always visible` |

Toggling the button (push `"Stefan"` ↔ clear) does **not** change the
rendered output at all. The slot value never appears.

The slot is registered in the bytes (verified by hex-dumping the captured
document — `USER:userName` named-string op + `TextData` default + `TextMerge`
node referencing it). `setLocalString → setNamedStringOverride → overrideText`
also traces cleanly through alpha09 source. So the override reaches the slot
but doesn't propagate to either form of text node that consumes it.

## Run

```sh
./gradlew :app:installDebug
adb shell am start -n com.example.repro/.MainActivity
```

Tap **Push "Stefan"**. The "Always visible" line stays put; the other two
lines stay empty.

## Versions

- `androidx.compose.remote:1.0.0-alpha09`
- Kotlin 2.3.21, AGP 9.2.0, Gradle 9.4.1, JDK 21
- minSdk 29, compileSdk 36

## Captured bytes

For reference — the `.rc` produced for the screen above contains, in
order, the relevant ops:

```
TextData      id=0x2a "Hi, "
NamedString   id=0x2b "USER:userName"
TextData      id=0x2b ""             (default for the slot)
TextMerge     id=0x2c [0x2a, 0x2b]   (concat result the RemoteText points at)
```

Confirmed byte-identical between Robolectric capture
(`captureSingleRemoteDocument` under Robolectric Native Graphics) and
on-emulator capture (same API, instrumented test) — only float fields
holding `dp → px` conversions differ. Capture host is not the cause.
