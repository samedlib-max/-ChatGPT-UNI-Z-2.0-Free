# UNI-Z AI Free (2.0)

Standalone Android voice-assistant starter for the Changan UNI-Z multimedia system.

## Current first-stage features
- Azerbaijani speech recognition request (device speech-service support required).
- Spoken responses using Android TextToSpeech (Azerbaijani voice if installed; Turkish fallback).
- Device-local time.
- Last-known GPS location with age disclosure.
- Current weather from Open-Meteo.
- Nearby mapped fuel stations, parking locations, restaurants and cafes from OpenStreetMap Overpass.
- Waze handoff and YouTube search handoff.

## Important limitations
- This is an early prototype, not a full ChatGPT conversational AI. No paid API key is required or embedded.
- Speech recognition depends on the speech service installed on the device; Azerbaijani recognition may not be available on every head unit.
- TTS depends on installed voices; Turkish is used as a fallback.
- GPS reports the last known location and labels older fixes. A fresh GPS fix flow is a follow-up task.
- OpenStreetMap results are mapped places only. They do not show live parking vacancies, live fuel availability or guaranteed prices.
- YouTube opens a search result. It does not promise automatic playback, ad-free playback or background playback.
- Waze is opened through an external link. Navigation behavior depends on Waze being installed.

## Build
Open this repository in Android Studio (Hedgehog or newer), allow Gradle sync, then run the app on an Android 9+ device.

A GitHub Actions workflow builds a debug APK on pushes and manual runs. Download the generated UNI-Z-AI-debug-apk artifact from the workflow run's Artifacts section.

## Permissions
The app requests microphone and location permissions at runtime. Internet access is used for weather and map searches.

## Package
- Application ID: az.uniz.assistant
- Minimum Android: 9 (API 28)
- Target SDK: 35
- Version: 2.0.0-free

The original ChatGPT-UNI-Z repository is separate and is not modified by this project.

## Display layout
The interface uses a vertically scrollable screen with wider spacing and larger touch targets for in-car displays.
