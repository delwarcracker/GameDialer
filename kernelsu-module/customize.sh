SKIPUNZIP=0

ui_print "- Installing GameDialer v2.7 Privileged System App (Root Only)..."
ui_print "- Granting CAPTURE_AUDIO_OUTPUT via privapp-permissions"
set_perm_recursive "$MODPATH/system" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
ui_print "- Done! Reboot your device to activate v2.7."
