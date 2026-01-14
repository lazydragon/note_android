# NotionNotes

A minimalist Android note-taking app that saves notes directly to your Notion database.

## Features

- **Quick Note Capture** - Simple text input for capturing thoughts without distraction
- **Notion Integration** - Save notes directly to any Notion database via OAuth
- **Template Support** - Apply Notion database templates to new notes
- **Secure Storage** - OAuth tokens stored securely using Android Keystore
- **Offline Detection** - Clear feedback when network is unavailable
- **No Play Store Required** - Distributed as APK for direct installation

## Prerequisites

- Android device running Android 7.0 (API 24) or higher
- A Notion account
- A Notion integration (create at https://www.notion.so/my-integrations)

## Setup Notion Integration

1. Go to https://www.notion.so/my-integrations
2. Click "New integration"
3. Name it (e.g., "NotionNotes")
4. Select your workspace
5. Under Capabilities, enable "Read content" and "Insert content"
6. Copy the **Client ID** and **Client Secret**
7. Add redirect URI: `notionnotes://oauth/callback`

## Build Instructions

### Requirements

- JDK 17+
- Android SDK (API 34)

### Build APK

1. Clone the repository:
   ```bash
   git clone <repository-url>
   cd NotionNotes
   ```

2. Configure `local.properties`:
   ```properties
   sdk.dir=/path/to/android/sdk
   notion.client.id=your_client_id
   notion.client.secret=your_client_secret
   ```

3. Run the build script:
   ```bash
   chmod +x build_apk.sh
   ./build_apk.sh
   ```

   The script will:
   - Prompt to generate a signing keystore (optional)
   - Build the release APK
   - Output to `output/NotionNotes_v1.0_<timestamp>.apk`

### Manual Build (Alternative)

```bash
./gradlew assembleRelease
```

APK will be at `app/build/outputs/apk/release/app-release.apk`

## Installation

1. Transfer the APK to your Android device
2. Enable "Install from unknown sources" in Settings > Security
3. Open the APK file to install
4. Launch the app and connect your Notion account

## Usage

1. Open the app
2. Tap the settings icon to configure Notion connection
3. Authorize with your Notion account
4. Select a database to save notes to
5. (Optional) Choose a template for new notes
6. Return to main screen, write your note, and tap Save
