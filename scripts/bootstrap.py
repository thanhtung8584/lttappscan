from pathlib import Path
import re, shutil
p=Path('android/app/build.gradle.kts');s=p.read_text();s=re.sub(r'minSdk\s*=\s*flutter.minSdkVersion','minSdk = 29',s);s += '\n dependencies { implementation("org.opencv:opencv:4.10.0") }\n';p.write_text(s)
p=Path('android/app/src/main/AndroidManifest.xml');s=p.read_text().replace('<application','<uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.CAMERA" />\n    <application',1).replace('android:label="ltt_scan"','android:label="LTT Scan"');p.write_text(s)
p=Path('android/app/src/main/kotlin/vn/ltt/ltt_scan/MainActivity.kt');p.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile('native/MainActivity.kt',p)
for d in Path('android/app/src/main/res').glob('mipmap-*'):
 if (d/'ic_launcher.png').exists(): shutil.copyfile('assets/logo.png',d/'ic_launcher.png')
# Require an explicitly configured persistent release key; never silently use debug signing.
p=Path('android/app/build.gradle.kts');s=p.read_text();s=s.replace('signingConfig = signingConfigs.getByName("debug")','signingConfig = signingConfigs.getByName("release")');s=s.replace('    buildTypes {','''    signingConfigs {
        create("release") {
            storeFile = file(System.getenv("LTT_KEYSTORE_PATH") ?: "missing.jks")
            storePassword = System.getenv("LTT_STORE_PASSWORD")
            keyAlias = System.getenv("LTT_KEY_ALIAS")
            keyPassword = System.getenv("LTT_KEY_PASSWORD")
        }
    }
    buildTypes {''');p.write_text(s)
