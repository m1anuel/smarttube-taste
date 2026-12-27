# Remote Key Launcher

Helper for TV sticks that opens a chosen app when the remote's grid button is pressed, even when
the system consumes that key before accessibility services can see it. The app has no network
permission.

## Behavior

The button emits a fixed key event. The system handles it before accessibility services receive
it, so this helper reads the matching system log entry and launches the configured target app.

## Setup

1. Install the app package from the repository's build output.
2. Grant the log-reading permission through the platform debugging bridge.
3. Enable the helper's accessibility service in system settings.

The log-reading permission can only be granted through the debugging bridge.

## Build

A build wrapper is included. Use a compatible Java toolchain and platform SDK, then run the
wrapper's debug assemble task.
