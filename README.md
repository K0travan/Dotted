# Dotted

A tiny, Apple-inspired Android app that shows a single coloured access dot over the screen whenever a sensor is in use.

## Default colours

- **Orange** — Microphone is recording audio
- **Green** — Camera is in use
- **Red** — Screen is being recorded or cast
- **Blue** — Location / GPS is actively in use

Only one dot appears at a time, in priority order: camera → microphone → screen recording → location.

## Features

- **Preview buttons** — four small dot buttons under the legend show each light (mic, camera, screen, location) on the real overlay for 3 seconds, using your current colour, size and position.
- **Custom colours** — tap any dot colour to mix RGB sliders, with a tint slider underneath (lower = pastel, higher = vivid).
- **Position & size** — move the dot along the horizontal and vertical axes and resize it from 4 dp to 18 dp, with a live preview in the legend.
- **Smooth animations** — spring scale/fade in, soft ease-out on exit, cross-fading colours and a gentle breathing pulse.
- **Keep running** — battery optimization exemption prompt, OEM autostart / background settings shortcut (Xiaomi/HyperOS, Oppo/ColorOS, Vivo, Samsung, Motorola), App Info shortcut and per-brand instructions.

## Permissions

- **Accessibility Service** (required): used only to draw the dot above other apps. Dotted does not read screen content, text or passwords.
- **Precise Location** (optional): used only to detect when GPS/GNSS is active for the blue dot.

Dotted has no internet permission. All detection and settings stay on-device.

## Design

- Native Android views, no dependencies
- Inter variable font (SIL Open Font License)
- iOS system palette in light and dark themes
- Custom iOS-style switches and sliders

## Build

GitHub Actions builds and signs `dotted.apk` on every push to `main` and uploads it as the `dotted-apk` artifact. The workflow uses `DOTTED_KEYSTORE_BASE64`, `DOTTED_KEYSTORE_PASSWORD`, `DOTTED_KEY_ALIAS` and `DOTTED_KEY_PASSWORD` secrets when present, and falls back to an ephemeral debug keystore otherwise.
