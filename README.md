# PrivChat Messenger — desktop and shared interface

The desktop app (Windows, Linux, macOS) of **PrivChat Messenger** (<https://privchat.wiki>): end-to-end encrypted,
peer-to-peer messaging over Tor, with no accounts.

The interface is written once and is also the interface of the iPhone app.

| path | what it is |
|---|---|
| `escritorio/src/commonMain/` | app services: storage, Tor, audio, video |
| `escritorio/src/jvmMain/`, `escritorio/src/iosMain/` | their implementations for the desktop and for the iPhone |
| `escritorio-app/src/commonMain/` | the interface (Compose Multiplatform) |
| `escritorio-app/src/jvmMain/`, `escritorio-app/src/iosMain/` | the desktop-only and iPhone-only parts of the interface |
| `escritorio*/src/*Test/` | the tests, including the ones that draw the screens |
| `escritorio-app/{deb,appimage,snap,msix,macos}/` | packaging for each system |
| [`CHANGELOG.md`](CHANGELOG.md) | what changed in each version |

It is built on top of `privchat-core`.

This snapshot corresponds to **Android 2.36.1 (build 109), desktop 1.28.0, iPhone 1.6.1 (55) and PrivChat Live 1.28.0**.

## Build it

The build lives in `privchat-core`:

```bash
git clone https://codeberg.org/privchat-messenger/privchat-core PrivChat
cd PrivChat
./get-sources.sh all
```

`get-sources.sh` lays the other repositories over it, each in its own place in
the source tree. [`BUILDING.md`](https://codeberg.org/privchat-messenger/privchat-core/src/branch/main/BUILDING.md)
has the steps for each platform, the native libraries and the tests.

## The other repositories

- `privchat-core` — the shared core for every platform (cryptography, protocol, storage, transports) and the build itself
- `privchat-android` — the Android app
- `privchat-ios` — the iPhone app shell (Swift entry point, screen-sharing extension, resources, Xcode project)
- `privchat-bot` — the bot daemon
- `privchat-native` — the native libraries (Tor, cryptography, camera, voice, wallet)
- `privchat-live` — PrivChat Live, the bootable USB system

Every repository gets one snapshot per release. Comments and names in the code
are in Spanish.

## Documentation

- [Architecture](https://codeberg.org/privchat-messenger/privchat-core/src/branch/main/docs/ARCHITECTURE.md)
- [Protocol](https://codeberg.org/privchat-messenger/privchat-core/src/branch/main/docs/PROTOCOL.md)
- [How to contribute](CONTRIBUTING.md)
- [Security policy](SECURITY.md)

## Licence

Copyright © SecureAudit. Developed by David Fdez Segoviano.

This program is free software: you can redistribute it and/or modify it under
the terms of the GNU General Public License as published by the Free Software
Foundation, either version 3 of the License, or (at your option) any later
version. See [`LICENSE`](LICENSE).

Third-party components keep their own licences; the full notice is shipped
inside each app.

The name "PrivChat Messenger" and the logo are not covered by that licence. If
you distribute a modified version, give it another name and icon.
