"""Generate a local application signing identity once, without printing its passwords."""
from pathlib import Path
import os
import secrets
import subprocess

root = Path(__file__).resolve().parent
properties = root / '.local/signing.properties'
keystore = root / '.local/signing/labelbridge.p12'
if properties.exists() and keystore.exists():
    print('Existing signing identity retained.')
    raise SystemExit(0)
if properties.exists() or keystore.exists():
    raise SystemExit('Incomplete signing identity: restore the original files before continuing.')
jdk = next((root / '.toolchain/jdk').glob('jdk-*'))
keystore.parent.mkdir(parents=True, exist_ok=True)
password = secrets.token_hex(32)
environment = dict(os.environ, LABELBRIDGE_SIGNING_PASSWORD=password)
subprocess.run([str(jdk / 'bin/keytool.exe'), '-genkeypair', '-alias', 'labelbridge',
                '-keystore', str(keystore), '-storetype', 'PKCS12',
                '-storepass:env', 'LABELBRIDGE_SIGNING_PASSWORD',
                '-keypass:env', 'LABELBRIDGE_SIGNING_PASSWORD',
                '-keyalg', 'RSA', '-keysize', '3072', '-validity', '10000',
                '-dname', 'CN=LabelBridge', '-noprompt'], env=environment, check=True)
properties.write_text('storeFile=signing/labelbridge.p12\nstorePassword=' + password
                      + '\nkeyAlias=labelbridge\nkeyPassword=' + password + '\n', encoding='ascii')
print('Application signing identity saved under .local; retain both files for future updates.')
