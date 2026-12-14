#!/bin/sh
cd "$(dirname "$0")"
cat part-* > ../UnifiedLauncher-v6.6.3.apk
sha256sum ../UnifiedLauncher-v6.6.3.apk
