# VynPhone Public v2.0 — updated Android client prototype

## Changes in this source update
- Added the supplied VynPhone logo as the launcher icon.
- Reworked the Compose UI with Login and Create Account screens.
- Added a Public dashboard with a five-device account limit display and target Android 15 / 6 GB RAM / 64 GB storage.
- Added an Owner Panel screen for future user and CloudPhone management.
- Added explicit notices where server functionality is not yet connected.

## Important status
This is an updated Android client prototype, NOT a functioning CloudPhone service.
- Login/register UI is present, but no account API/authentication backend is included.
- Owner Panel is a UI shell; admin permissions must be verified by a secure backend.
- Start, Reconnect, Remote Screen, and user management are placeholders.
- Android 15, 6 GB RAM, 64 GB storage and 24/7 persistence require a compatible remote host and backend. They are not provisioned by this APK/source.

## Build
Use the included GitHub Actions workflow:
1. Upload the contents of this ZIP to the root of a GitHub repository.
2. Open Actions and run **Build VynPhone APK**.
3. Download the `VynPhone-debug-apk` artifact from the completed workflow.

Do not expose unauthenticated Android control ports to the public internet.
