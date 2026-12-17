# Android build environment

The repository now includes a GitHub Codespaces development-container definition.

## What it provisions

- OpenJDK 17
- Gradle 8.9
- Android SDK command-line tools
- Android platform 35
- Android build-tools 35.0.0
- Android platform-tools
- A Gradle wrapper generated at first Codespace creation

This matches the project's Android Gradle Plugin 8.7.3 and Android SDK 35 configuration.

## Start it

1. Open the Ustaad repository on GitHub.
2. Select **Code**, then **Codespaces**.
3. Create a Codespace on the `main` branch.
4. Wait for the development container to finish building and its post-create command to finish.
5. In the Codespaces terminal run:

```bash
python -m pip install pillow
python scripts/process_avatar_assets.py
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The asset-processing step generates the feathered avatar PNGs and adaptive launcher foreground consumed by the Android build.

The first command runs the JUnit tests. The second builds a debug APK.

## Important limitations

- Creating these files does not itself provision a Codespace. GitHub must start the cloud container under the repository owner's account.
- The first container build downloads the Android SDK and Gradle distribution, so it needs internet access and may take several minutes.
- A Codespace is a build environment, not an Android emulator. Device/emulator testing is a separate step.
- Do not add signing keys, passwords, API tokens or personal data to this public repository.
- GitHub Actions run the repository's unit tests and debug APK assembly on pushes to `main` and manual dispatch.
