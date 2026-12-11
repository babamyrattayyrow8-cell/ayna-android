[app]

title = Aýna
package.name = ayna
package.domain = tm.babamyrattayyrow8
source.dir = .
source.include_exts = py,png,jpg,kv,atlas
version = 1.1.0
requirements = python3,kivy,pyjnius,plyer
orientation = portrait
fullscreen = 0

# No INTERNET permission: voice recognition is explicitly on-device and
# assistant commands are handled locally.
android.permissions = RECORD_AUDIO,READ_CONTACTS
android.api = 35
android.minapi = 26
android.archs = arm64-v8a
android.accept_sdk_license = True
android.allow_backup = False
android.ant_path = /root/.buildozer/android/platform/apache-ant-1.9.4
android.sdk_path = /usr/lib/android-sdk

[buildozer]
log_level = 2
warn_on_root = 1
