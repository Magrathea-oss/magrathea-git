#!/usr/bin/env node
import { createHash } from 'node:crypto';
import { spawnSync } from 'node:child_process';
import { readFile } from 'node:fs/promises';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('.', import.meta.url)));
const manifestPath = resolve(root, 'manifest.json');
const generatedOutputs = Object.freeze([
  'local-deployment-manifest.json',
  'validator-self-test.json',
  'report-validation.json',
  'source-policy-validation.json',
  'evidence-sanitization-self-test.json',
  'evidence-sanitization-validation.json',
]);
const validatorSequence = Object.freeze([
  ['verify-deployment-input.mjs'],
  ['validate-report.mjs'],
  ['validate-source-policy.mjs'],
  ['validate-evidence-sanitization.mjs'],
  ['validate-evidence-sanitization.mjs', '--verify'],
]);

function sha256(bytes) {
  return createHash('sha256').update(bytes).digest('hex');
}

function run(script, ...args) {
  const result = spawnSync(process.execPath, [resolve(root, script), ...args], {
    cwd: root,
    encoding: 'utf8',
  });
  if (result.error != null) throw result.error;
  if (result.status !== 0) {
    throw new Error(`${script} ${args.join(' ')} failed with exit ${result.status}\n${result.stdout}${result.stderr}`);
  }
  return result.stdout.trim();
}

function runValidatorSequence(runNumber) {
  for (const [script, ...args] of validatorSequence) {
    const output = run(script, ...args);
    console.log(`REPEATABILITY_RUN_${runNumber} ${script}${args.length === 0 ? '' : ` ${args.join(' ')}`} PASS`);
    if (output.length > 0) console.log(output);
  }
}

async function snapshot() {
  return new Map(await Promise.all(generatedOutputs.map(async (path) => {
    const bytes = await readFile(resolve(root, path));
    return [path, { bytes, sha256: sha256(bytes) }];
  })));
}

const manifestBefore = await readFile(manifestPath);
runValidatorSequence(1);
const first = await snapshot();
runValidatorSequence(2);
const second = await snapshot();

for (const path of generatedOutputs) {
  const firstOutput = first.get(path);
  const secondOutput = second.get(path);
  if (!firstOutput.bytes.equals(secondOutput.bytes) || firstOutput.sha256 !== secondOutput.sha256) {
    throw new Error(`VALIDATOR_REPEATABILITY_FAILED ${path} first=${firstOutput.sha256} second=${secondOutput.sha256}`);
  }
  console.log(`VALIDATOR_OUTPUT_REPEATABLE file=${path} bytes=${firstOutput.bytes.length} sha256=${firstOutput.sha256}`);
}

const manifestAfterValidators = await readFile(manifestPath);
if (!manifestBefore.equals(manifestAfterValidators)) {
  throw new Error(`VALIDATOR_REPEATABILITY_FAILED manifest changed before=${sha256(manifestBefore)} after=${sha256(manifestAfterValidators)}`);
}
const manifestGeneration = run('generate-manifest.mjs');
if (manifestGeneration.length > 0) console.log(manifestGeneration);
const manifestAfterGeneration = await readFile(manifestPath);
if (!manifestBefore.equals(manifestAfterGeneration)) {
  throw new Error(`MANIFEST_REPEATABILITY_FAILED before=${sha256(manifestBefore)} after=${sha256(manifestAfterGeneration)}`);
}
const manifestVerification = run('generate-manifest.mjs', '--verify');
if (manifestVerification.length > 0) console.log(manifestVerification);
console.log(`VALIDATOR_REPEATABILITY_PASS runs=2 outputs=${generatedOutputs.length} manifestSha256=${sha256(manifestAfterGeneration)}`);
