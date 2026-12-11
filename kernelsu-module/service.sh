#!/system/bin/sh

MODDIR="${0%/*}"
SRC_APK="$MODDIR/system/priv-app/GameDialer/GameDialer.apk"
TMP_APK="/data/local/tmp/GameDialer_update.apk"
TARGET_VER="14"

# Wait for Android boot and PackageManager to finish booting
while [ "$(getprop sys.boot_completed)" != "1" ]; do
    sleep 2
done
sleep 4

[ -f "$SRC_APK" ] || exit 0

# KernelSU unmounts module overlays in non-root app namespaces by default,
# which hides /system/priv-app APKs from the Launcher and app runtime.
# Installing the same signed APK as a /data/app update keeps PRIV-APP permissions
# from /system/priv-app while making the icon and APK readable everywhere.
CUR_PATH="$(pm path com.gamedialer.app 2>/dev/null)"
CUR_VER="$(dumpsys package com.gamedialer.app 2>/dev/null | sed -n 's/.*versionCode=\([0-9]*\).*/\1/p' | head -n 1)"
case "$CUR_PATH" in
    */data/app/*)
        if [ "$CUR_VER" = "$TARGET_VER" ]; then
            exit 0
        fi
        ;;
esac

cp -f "$SRC_APK" "$TMP_APK"
chmod 644 "$TMP_APK"
pm install -r -d "$TMP_APK" >/dev/null 2>&1 || pm install -r "$TMP_APK" >/dev/null 2>&1
rm -f "$TMP_APK"
