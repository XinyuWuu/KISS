# KISS for the Kixel build

This branch preserves the upstream KISS license, authors, and standalone project. Its supported integration here is the Soong module **KissSearchLib** for [Kixel](https://github.com/XinyuWuu/Kixel) in the [annibale PixelOS 17 tree](https://github.com/XinyuWuu/local_manifests). This fork is not a separate APK release. The standalone Gradle build is not part of the ROM test matrix.

The upstream base is [Neamar/KISS at 88dcfaf](https://github.com/Neamar/KISS/tree/88dcfafe358aa3fcd5ad05e99ec63e69dd1a54e1). Use the exact fork revision in the target ROM's pinned manifest. The embedded manifest does not register a launcher or replace Android's Home role. Contacts and notification access are subject to Android's normal user permissions.

Build from the ROM tree with `m KissSearchLib Kixel`. See Kixel's README for installation and functional checks. KISS is GPL-3.0-or-later; see the upstream [LICENSE](../LICENSE) and contributor history.
