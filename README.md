# Dotted

A tiny, Apple-inspired Android app that shows a single coloured access dot at the top of the screen whenever a sensor is in use.

## Colours

- **Orange** — Microphone is recording audio
- **Green** — Camera is in use
- **Red** — Screen is being recorded or cast
- **Blue** — Location / GPS is actively in use

Only one dot appears at a time, in priority order: camera → microphone → screen recording → location.

## Permissions

- **Accessibility Service** (required): used only to draw the dot above other apps. Dotted does not read screen content, text or passwords.
- **Precise Location** (optional): used only to detect when GPS/GNSS is active for the blue dot.

Dotted has no internet permission. All detection happens on-device.

## Design

- Native Android views, no dependencies
- Inter variable font (SIL Open Font License)
- iOS system palette in light and dark themes
- Spring-animated dot appear/disappear and colour cross-fades

## Build

GitHub Actions builds and signs `dotted.apk` on every push to `main` and uploads it as the `dotted-apk` artifact. The workflow uses `DOTTED_KEYSTORE_BASE64`, `DOTTED_KEYSTORE_PASSWORD`, `DOTTED_KEY_ALIAS` and `DOTTED_KEY_PASSWORD` secrets when present, and falls back to an ephemeral debug keystore otherwise.
