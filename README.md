# RegiSure

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Offline](https://img.shields.io/badge/data-stays%20on%20device-2E7D32)
![License: MIT](https://img.shields.io/badge/license-MIT-blue)
![Conventional Commits](https://img.shields.io/badge/commits-conventional-FE5196?logo=conventionalcommits&logoColor=white)

Helps two-wheeler dealers and showroom staff fill **Form 20** (vehicle registration) without errors.

<p>
  <img src="docs/screenshots/home.jpg" width="200" alt="Saved forms">
  <img src="docs/screenshots/vehicle.jpg" width="200" alt="Vehicle step">
  <img src="docs/screenshots/review.jpg" width="200" alt="Review">
  <img src="docs/screenshots/vahan.jpg" width="200" alt="Vahan copy mode">
</p>

## Features

- **Guided form:** four short steps with validation as you type.
- **Vehicle catalog:** pick maker, model and variant; the specs fill in.
- **Scan, don't type:** read chassis and engine numbers with the camera, on device.
- **Drafts:** every form saves as you go; search and filter by status.
- **Review and share:** catch errors before the RTO, share a Form 20 PDF.
- **Vahan copy mode:** tap to copy each field in the order the portal asks for it.

No account and no internet: forms never leave the phone.

## Tech stack

Kotlin · Jetpack Compose · Material 3 · MVVM · Coroutines/Flow · Hilt · Room · Navigation Compose · CameraX · ML Kit

## Getting started

Requires a recent Android Studio and JDK 17+.

```sh
git clone https://github.com/theloopdotmedia/regassist-android.git
cd regassist-android
./gradlew assembleDebug testDebugUnitTest   # build and test
./gradlew installDebug                      # install on a device or emulator
```

## Project structure

```
app/src/main/java/com/theloop/regassist/
├── core/      # shared data, camera scanning and UI components
└── feature/
    ├── home/  # saved forms list
    └── form/  # Form 20 wizard, validation, PDF and Vahan copy mode
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[MIT](LICENSE)
