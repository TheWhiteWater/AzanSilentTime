import assert from "node:assert/strict";
import { existsSync, lstatSync, readFileSync, readdirSync } from "node:fs";
import path from "node:path";
import test from "node:test";

const root = path.resolve(import.meta.dirname, "../..");
const expectedArtifacts = [
  "modekit-core",
  "modekit-runtime-android",
  "modekit-trigger-schedule",
  "modekit-action-dnd",
];

function read(relativePath) {
  return readFileSync(path.join(root, relativePath), "utf8");
}

function walk(relativePath) {
  const start = path.join(root, relativePath);
  if (!existsSync(start)) return [];
  const files = [];
  const visit = (absolute) => {
    const stat = lstatSync(absolute);
    files.push({ absolute, stat });
    if (stat.isDirectory() && !stat.isSymbolicLink()) {
      for (const entry of readdirSync(absolute)) visit(path.join(absolute, entry));
    }
  };
  visit(start);
  return files;
}

test("Gradle project is standalone and includes only app-owned modules", () => {
  const settings = read("settings.gradle.kts");
  assert.match(settings, /rootProject\.name\s*=\s*"AzanSilentTime"/);
  assert.match(settings, /include\(":prayer-domain"\)/);
  assert.match(settings, /include\(":app"\)/);
  assert.doesNotMatch(settings, /includeBuild|ModeKit|modekit-core|modekit-runtime|modekit-trigger|modekit-action/);
  assert.doesNotMatch(settings, /maven\s*\{[^}]*url\s*=\s*uri\([^)]*ModeKit/is);
});

test("build pins all ModeKit libraries as Maven artifacts without source or file coupling", () => {
  const appBuild = read("app/build.gradle.kts");
  const domainBuild = read("prayer-domain/build.gradle.kts");
  const builds = `${appBuild}\n${domainBuild}`;

  for (const artifact of expectedArtifacts) {
    assert.match(builds, new RegExp(`dev\\.modekit:${artifact}:0\\.1\\.0-alpha01`));
  }
  assert.doesNotMatch(builds, /project\(\s*["']:modekit|includeBuild|srcDir\([^)]*\.\.|flatDir|fileTree|implementation\(files\(/i);
  assert.doesNotMatch(builds, /dev\.modekit:[^"']+:[+]|0\.1\.[+]|SNAPSHOT/);
  assert.match(appBuild, /applicationId\s*=\s*"nz\.co\.redice\.azansilenttime"/);
  assert.match(appBuild, /compileSdk\s*=\s*36/);
  assert.match(appBuild, /minSdk\s*=\s*26/);
});

test("production source is local Kotlin and contains no copied toolkit or legacy implementation", () => {
  const productionRoots = ["app/src/main", "prayer-domain/src/main"];
  const entries = productionRoots.flatMap(walk);
  assert(entries.length > 0);
  assert.equal(entries.some(({ stat }) => stat.isSymbolicLink()), false);

  const sourceFiles = entries.filter(({ absolute, stat }) => stat.isFile() && /\.(?:kt|java)$/.test(absolute));
  assert.equal(sourceFiles.some(({ absolute }) => absolute.endsWith(".java")), false);
  const source = sourceFiles.map(({ absolute }) => readFileSync(absolute, "utf8")).join("\n");
  assert.doesNotMatch(source, /package\s+dev\.modekit\.(?:runtime|schedule|dnd)/);
  assert.doesNotMatch(source, /io\.reactivex|retrofit2|setRingerMode|startForeground\(/);
});
