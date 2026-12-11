"""Verify the signed APK and package a source archive without local keys or toolchains."""
from pathlib import Path
import hashlib
import json
import os
import re
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

root = Path(__file__).resolve().parent
workspace = root.parent
version = re.search(r"versionName '([^']+)'", (root / 'app/build.gradle').read_text()).group(1)
apk = root / 'app/build/outputs/apk/release/app-release.apk'
if not apk.is_file():
    raise SystemExit('Release APK is missing')
test_suites = []
for module in ['core', 'app']:
    for report in (root / module / 'build/test-results').rglob('TEST-*.xml'):
        suite = ET.parse(report).getroot()
        entry = {key: suite.get(key) for key in ['name', 'tests', 'failures', 'errors', 'skipped']}
        if int(entry['failures'] or 0) or int(entry['errors'] or 0):
            raise SystemExit('A test suite failed: ' + str(entry['name']))
        test_suites.append(entry)
if sum(int(x['tests']) for x in test_suites) < 49:
    raise SystemExit('Expected core and Android unit test reports are not present')
lint_report = root / 'app/build/reports/lint-results-debug.xml'
if not lint_report.is_file():
    raise SystemExit('Android lint report is missing')
lint = ET.parse(lint_report).getroot()
errors = [issue for issue in lint.findall('issue') if issue.get('severity') in ['Error', 'Fatal']]
if errors:
    raise SystemExit('Android lint errors remain')
if not (root / 'gradle/wrapper/gradle-wrapper.jar').is_file():
    raise SystemExit('Gradle wrapper has not been generated')
jdk = next((root / '.toolchain/jdk').glob('jdk-*'))
tools = root / '.toolchain/sdk/build-tools/35.0.0'
signature = subprocess.run([str(jdk / 'bin/java.exe'), '-jar', str(tools / 'lib/apksigner.jar'),
                            'verify', '--verbose', '--print-certs', str(apk)], check=True, capture_output=True, text=True).stdout
subprocess.run([str(tools / 'zipalign.exe'), '-c', '4', str(apk)], check=True)
badging = subprocess.run([str(tools / 'aapt2.exe'), 'dump', 'badging', str(apk)], check=True, capture_output=True, text=True).stdout
if "minSdkVersion:'26'" not in badging or "targetSdkVersion:'36'" not in badging or 'application-debuggable' in badging:
    raise SystemExit('Unexpected Android SDK levels or debuggable release APK')
if f"versionName='{version}'" not in badging:
    raise SystemExit('APK version does not match the project')
with zipfile.ZipFile(apk) as package:
    if package.read('assets/wlcs-bridge.js') != (root / 'app/src/main/assets/wlcs-bridge.js').read_bytes():
        raise SystemExit('APK JavaScript does not match source')
    dex = b''.join(package.read(name) for name in package.namelist() if name.endswith('.dex'))
    if b'Autore: Giovanni Lillo' not in dex:
        raise SystemExit('Application author attribution missing from the APK')
    if b'Lit/labelbridge/android/PdfLabels;' in dex:
        raise SystemExit('Unexpected PDF-to-Zebra converter in the APK')
    if b'Lit/labelbridge/android/A4PdfAdapter;' not in dex:
        raise SystemExit('Android A4 PDF adapter missing from the APK')
    if b'Lit/labelbridge/android/A4PrintRequest;' not in dex or b'Lit/labelbridge/android/SystemBars;' not in dex:
        raise SystemExit('Operator workflow or A4 routing update missing from the APK')
    if b'Lit/labelbridge/android/NetworkPrinters;' not in dex or b'Llocal/wlcs/PrinterNames;' not in dex:
        raise SystemExit('Network printer discovery missing from the APK')
    if b'Stampa su UTAX' in dex or b'Distinte A4 \xc2\xb7 UTAX' in dex:
        raise SystemExit('Manufacturer-specific A4 actions remain in the APK')
    if b'Llocal/wlcs/LabelFormat;' not in dex:
        raise SystemExit('Editable Zebra label format missing from the APK')
    if b'Llocal/wlcs/ZplFit;' not in dex:
        raise SystemExit('GLS content fitting missing from the APK')
    if b'Lit/labelbridge/android/PrintCapture;' in dex or b'Diagnosi stampa' in dex or b'Esporta acquisizione ZPL' in dex:
        raise SystemExit('Retired print diagnostics are still present in the APK')
    if b'App indipendente: utilizzabile senza Intune.' in dex:
        raise SystemExit('The removed Intune message is still present in the APK')
dist = workspace / 'dist'
dist.mkdir(exist_ok=True)
target = dist / f'LabelBridge-{version}.apk'
shutil.copy2(apk, target)
shutil.copy2(root / 'ISTRUZIONI.md', dist / 'ISTRUZIONI.md')
source_archive = dist / f'LabelBridge-{version}-sorgenti.zip'
excluded = {'.toolchain', '.gradle', '.local', 'build', '__pycache__', 'dist', '.git'}
with zipfile.ZipFile(source_archive, 'w', zipfile.ZIP_DEFLATED) as archive:
    for directory, folders, names in os.walk(root):
        folders[:] = sorted(name for name in folders if name not in excluded)
        for name in sorted(names):
            path = Path(directory) / name
            relative = path.relative_to(root)
            if relative.as_posix() in ['core/verify.py', 'core/test-logback.xml', 'core/src/test/java/local/wlcs/LanPrinterTest.java']:
                continue
            if path.name == 'local.properties' or path.suffix in ['.jks', '.keystore', '.p12']:
                continue
            archive.write(path, Path('LabelBridge') / relative)
summary = {
    'application': 'LabelBridge', 'author': 'Giovanni Lillo', 'version': version, 'min_android': '8.0 (API 26)',
    'apk_sha256': hashlib.sha256(target.read_bytes()).hexdigest(),
    'source_sha256': hashlib.sha256(source_archive.read_bytes()).hexdigest(),
    'unit_test_suites': test_suites,
    'android_lint_errors': len(errors),
    'physical_printer_tested': False,
    'physical_a4_printer_tested': False,
    'authenticated_gls_workflow_tested': False,
    'printing': 'ZPL/EPL over LAN to Zebra; original PDF via Android print services, any available A4 printer',
    'portal_a4_destination': 'Real DNS-SD advertised names plus generic Scegli stampante A4 action; final device chosen in Android',
    'printer_discovery': {'protocols': ['_ipp._tcp.', '_ipps._tcp.', '_printer._tcp.'], 'scan_seconds': 8,
                          'all_android_service_printers_enumerated': False, 'a4_capability_verified': False,
                          'physical_device_preselected': False, 'physical_discovery_tested': False},
    'operator_workflow': 'GLS actions first, saved settings collapsed, direct browser exit, dark system navigation protection',
    'default_zebra_label': {'width_mm': 100, 'height_mm': 150, 'dpi': 203, 'width_dots': 800, 'height_dots': 1200,
                            'editable': True, 'auto_fit': True, 'margin_mm': 2},
    'print_capture': False,
    'automatic_fit': 'Observed GLS native commands and ASCII/Z64 image labels; 2 mm default margin; fail on unknown syntax',
    'data_matrix_modules': 'Nearest whole dots; original 4-dot module retained for captured GLS labels at 100x150 mm / 203 dpi',
    'gls_privacy': 'Recognized GLS field resized on its original line and origin; no relocation, wrapping or data changes',
    'user_reported_prior_version_physical_printing': True,
    'intune_required': False,
}
(dist / 'VERIFICHE.json').write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding='utf-8')
(dist / 'FIRMA.txt').write_text(signature, encoding='utf-8')
(dist / 'MANIFEST.txt').write_text(badging, encoding='utf-8')
(dist / 'SHA256SUMS.txt').write_text(summary['apk_sha256'] + '  ' + target.name + '\n'
                                   + summary['source_sha256'] + '  ' + source_archive.name + '\n', encoding='ascii')
print(json.dumps(summary, indent=2, ensure_ascii=False))
print('Artifacts:', target, source_archive, sep='\n')
