#!/usr/bin/env node

import { spawnSync } from "node:child_process";

const gradle = spawnSync(
  "./gradlew",
  [
    "test",
    ":app:assembleDebug",
    ":app:lintDebug",
    ":app:assembleRelease",
    ":app:lintRelease",
    "--no-configuration-cache",
  ],
  { cwd: process.cwd(), encoding: "utf8" },
);
if (gradle.stdout) process.stdout.write(gradle.stdout);
if (gradle.stderr) process.stderr.write(gradle.stderr);

const boundary = (gradle.status ?? 1) === 0
  ? spawnSync(process.execPath, ["--test", "tests/architecture/standalone-boundary.test.mjs"], {
      cwd: process.cwd(),
      encoding: "utf8",
    })
  : null;
if (boundary?.stdout) process.stdout.write(boundary.stdout);
if (boundary?.stderr) process.stderr.write(boundary.stderr);

const exitCode = (gradle.status ?? 1) || (boundary?.status ?? 0);
process.stdout.write(`${JSON.stringify({
  command: "./gradlew test :app:assembleDebug :app:lintDebug :app:assembleRelease :app:lintRelease --no-configuration-cache && node --test tests/architecture/standalone-boundary.test.mjs",
  gradleExitCode: gradle.status ?? 1,
  boundaryExitCode: boundary?.status ?? null,
  exitCode,
})}\n`);
process.exit(exitCode);
