from pathlib import Path
import re, shutil
p=Path('android/app/build.gradle.kts');s=p.read_text();s=re.sub(r'minSdk\s*=\s*flutter.minSdkVersion','minSdk = 29',s);s += '\n dependencies { implementation("org.opencv:opencv:4.10.0"); implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0"); implementation("com.tom-roush:pdfbox-android:2.0.27.0") }\n';p.write_text(s)
p=Path('android/app/src/main/AndroidManifest.xml');s=p.read_text().replace('<application','<uses-permission android:name="android.permission.INTERNET" />\n    <uses-permission android:name="android.permission.CAMERA" />\n    <application',1).replace('android:label="ltt_scan"','android:label="LTT Scan"');p.write_text(s)
p=Path('android/app/src/main/kotlin/vn/ltt/ltt_scan/MainActivity.kt');p.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile('native/MainActivity.kt',p)
for d in Path('android/app/src/main/res').glob('mipmap-*'):
 if (d/'ic_launcher.png').exists(): shutil.copyfile('assets/logo.png',d/'ic_launcher.png')

# JP2Android is optional in PDFBox; this RC does not decode/encode JPX via PDFBox.
# Keep R8 enabled and suppress only these two optional references.
p = Path('android/app/proguard-ltt-jpx.pro')
p.write_text('-dontwarn com.gemalto.jp2.JP2Decoder\n-dontwarn com.gemalto.jp2.JP2Encoder\n')
p = Path('android/app/build.gradle.kts')
s = p.read_text()
s += '\nandroid { buildTypes { getByName("release") { proguardFiles("proguard-ltt-jpx.pro") } } }\n'
p.write_text(s)
