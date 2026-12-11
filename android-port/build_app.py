"""Run the locally provisioned Gradle/JDK without modifying system installation paths."""
from pathlib import Path
import os
import subprocess
import sys

root = Path(__file__).resolve().parent
jdk = next((root / '.toolchain/jdk').glob('jdk-*'), None)
gradle = root / '.toolchain/gradle-8.13'
if jdk is None or not gradle.exists():
    raise SystemExit('Set up JDK 17, Gradle 8.13 and the Android SDK first; see README.md.')
android_user = root / '.toolchain/android-user'
android_user.mkdir(parents=True, exist_ok=True)
env = dict(os.environ, JAVA_HOME=str(jdk), GRADLE_USER_HOME=str(root / '.toolchain/gradle-home'),
           ANDROID_USER_HOME=str(android_user))
arguments = sys.argv[1:] or [':core:test', ':app:testDebugUnitTest', ':app:assembleRelease']
result = subprocess.run([str(jdk / 'bin/java.exe'), '-Xmx64m', '-Xms64m',
                '-javaagent:' + str(gradle / 'lib/agents/gradle-instrumentation-agent-8.13.jar'),
                '-Dorg.gradle.appname=gradle', '-classpath', str(gradle / 'lib/gradle-gradle-cli-main-8.13.jar'),
                'org.gradle.launcher.GradleMain', '--no-daemon', '--console=plain', *arguments], cwd=root, env=env)
raise SystemExit(result.returncode)
