from pathlib import Path
import re
p=Path('android/app/build.gradle.kts');s=p.read_text();s=re.sub(r'minSdk\s*=\s*flutter.minSdkVersion','minSdk = 23',s);s=re.sub(r'compileSdk\s*=\s*flutter.compileSdkVersion','compileSdk = 36',s);s=re.sub(r'targetSdk\s*=\s*flutter.targetSdkVersion','targetSdk = 36',s);p.write_text(s)
p=Path('android/app/src/main/AndroidManifest.xml');s=p.read_text().replace('<application','<uses-permission android:name="android.permission.INTERNET" />\n    <application',1).replace('android:label="ltt_scan"','android:label="LTT Scan"');p.write_text(s)

p=Path("android/app/src/main/AndroidManifest.xml");p.write_text(p.read_text().replace("<application",'<uses-permission android:name="android.permission.CAMERA" />\n    <application',1))
import shutil
for d in Path("android/app/src/main/res").glob("mipmap-*"):
 if (d/"ic_launcher.png").exists(): shutil.copyfile("assets/logo.png",d/"ic_launcher.png")
