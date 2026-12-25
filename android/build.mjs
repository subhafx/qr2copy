// Builds android/build/qr2copy-<version>.apk with the Android SDK tools directly: no Gradle, no Android Studio.
import { execFileSync } from 'node:child_process';
import { cpSync, existsSync, globSync, mkdirSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

const here = import.meta.dirname;
const out = join(here, 'build');
const version = readFileSync(join(here, 'AndroidManifest.xml'), 'utf8').match(/versionName="([^"]+)"/)[1];
const apk = `qr2copy-${version}${process.argv.includes('--release') ? '' : '-debug'}.apk`;
const web = join(here, '..', 'public');
const sdk = process.env.ANDROID_HOME || join(process.env.LOCALAPPDATA ?? '', 'Android', 'Sdk');
const newest = dir => join(sdk, dir, readdirSync(join(sdk, dir)).sort((a, b) => a.localeCompare(b, 'en', { numeric: true })).at(-1));
const tools = newest('build-tools');
const androidJar = join(newest('platforms'), 'android.jar');
const jdk = name => process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', name) : name;
const run = (cmd, ...args) => execFileSync(cmd, args, { stdio: 'inherit', cwd: out });

rmSync(out, { recursive: true, force: true });
mkdirSync(join(out, 'res', 'drawable-nodpi'), { recursive: true });
cpSync(join(here, 'res'), join(out, 'res'), { recursive: true });
cpSync(join(web, 'icon-maskable-512.png'), join(out, 'res', 'drawable-nodpi', 'icon_art.png'));

run(join(tools, 'aapt2'), 'compile', '--dir', 'res', '-o', 'res.zip');
run(join(tools, 'aapt2'), 'link', '-I', androidJar, '--manifest', join(here, 'AndroidManifest.xml'), '-A', web, '--java', 'gen', '-o', 'raw.apk', 'res.zip');
run(jdk('javac'), '--release', '17', '-cp', androidJar, '-d', 'classes', ...globSync(join(here, 'src/**/*.java')), ...globSync(join(out, 'gen/**/*.java')));
run(jdk('java'), '-cp', join(tools, 'lib', 'd8.jar'), 'com.android.tools.r8.D8', '--release', '--min-api', '27', '--lib', androidJar, '--output', '.', ...globSync(join(out, 'classes/**/*.class')));
run(join(tools, 'aapt'), 'add', 'raw.apk', 'classes.dex');
run(join(tools, 'zipalign'), '-f', '4', 'raw.apk', 'aligned.apk');

// "npm run release" signs with your own key and asks for its password; "npm run apk" uses the shared debug key.
// Updates only install over an APK signed with the same key, so back the release key up.
const release = process.argv.includes('--release');
const key = join(homedir(), '.android', release ? 'qr2copy-release.jks' : 'debug.keystore');
if (!existsSync(key)) {
  if (release) throw new Error(`Release key not found: ${key}`);
  mkdirSync(join(homedir(), '.android'), { recursive: true });
  run(jdk('keytool'), '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android', '-alias', 'androiddebugkey',
    '-dname', 'CN=Android Debug,O=Android,C=US', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10950');
}
run(jdk('java'), '-jar', join(tools, 'lib', 'apksigner.jar'), 'sign', '--ks', key, ...(release ? [] : ['--ks-pass', 'pass:android']), '--out', apk, 'aligned.apk');
console.log(join(out, apk));
