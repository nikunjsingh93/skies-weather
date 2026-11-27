# Skies Weather

An Android weather app with a clean, card-based layout inspired by the One UI weather experience, built with Jetpack Compose and the free [Open-Meteo](https://open-meteo.com) APIs (no API key needed).

## Features
- Current conditions with an animated sky scene (rain, snow, stars, golden hour) that changes with weather and time of day
- Daily summary sentence, hourly forecast with temperature line, rain chance and sunrise/sunset markers
- Precipitation chart, 10-day forecast (with yesterday for comparison)
- Insight cards (rain coming, severe storms, warmer/cooler, high UV)
- Activity suitability: running, cycling, hiking, stargazing
- AQI, UV index, humidity, wind, dew point, pressure, visibility, sunrise/sunset arc
- Multiple locations (current location + search), swipe between them
- Settings: °C/°F, wind (km/h, mph, m/s, knots), pressure (hPa, inHg, mmHg), precipitation (mm/in), visibility (km/mi)

## Home screen widgets
- 2x1, 4x1 pill widgets
- 2x2 and 4x2 (with 4-day forecast)
- Weather + clock (weather on top, live time and date below)

Widgets show the first location in your list and refresh about every 30 minutes in the background.

## Build
Requires JDK 17 and the Android SDK (compileSdk 35).

```
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Prebuilt APKs are attached to GitHub Releases.

## Data
Weather, air quality and geocoding by [Open-Meteo.com](https://open-meteo.com) (CC BY 4.0). All artwork and icons in this repo are original.
