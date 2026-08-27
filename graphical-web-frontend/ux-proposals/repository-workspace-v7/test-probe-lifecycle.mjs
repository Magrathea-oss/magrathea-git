#!/usr/bin/env node
/** Focused process and profile cleanup self-tests for the Repository Workspace V7 browser probe. */

import assert from 'node:assert/strict';
import test from 'node:test';

import {
  combineFailures,
  removeChromeProfile,
  stopChrome,
} from './probe-layout.mjs';

function lifecycleChild({ exitCode = null, signalCode = null } = {}) {
  return {
    exitCode,
    signalCode,
    signals: [],
    kill(signal) {
      this.signals.push(signal);
      return true;
    },
  };
}

function removalError(code, message) {
  return Object.assign(new Error(message), { code });
}

test('transient ENOTEMPTY removal is retried with bounded linear backoff', async () => {
  const attempts = [];
  const delays = [];
  await removeChromeProfile('transient-profile', {
    remove: () => {
      attempts.push('remove');
      if (attempts.length < 3) throw removalError('ENOTEMPTY', `transient ${attempts.length}`);
    },
    wait: async (milliseconds) => delays.push(milliseconds),
  });

  assert.equal(attempts.length, 3);
  assert.deepEqual(delays, [100, 200]);
});

test('persistent ENOTEMPTY removal stops after maxRetries and preserves the final failure', async () => {
  const failures = Array.from(
    { length: 6 },
    (_value, index) => removalError('ENOTEMPTY', `busy ${index + 1}`),
  );
  const delays = [];
  let attempts = 0;

  await assert.rejects(
    removeChromeProfile('persistent-profile', {
      remove: () => {
        const failure = failures[attempts];
        attempts += 1;
        throw failure;
      },
      wait: async (milliseconds) => delays.push(milliseconds),
    }),
    (error) => error === failures[5],
  );

  assert.equal(attempts, 6);
  assert.deepEqual(delays, [100, 200, 300, 400, 500]);
});

test('non-retryable profile removal failure is reported immediately', async () => {
  const failure = removalError('EACCES', 'permission denied');
  let attempts = 0;
  let waits = 0;

  await assert.rejects(
    removeChromeProfile('denied-profile', {
      maxRetries: 4,
      remove: () => {
        attempts += 1;
        throw failure;
      },
      wait: async () => {
        waits += 1;
      },
    }),
    (error) => error === failure,
  );

  assert.equal(attempts, 1);
  assert.equal(waits, 0);
});

test('Chrome profile removal follows confirmed SIGTERM exit', async () => {
  const child = lifecycleChild();
  const events = [];

  await stopChrome(child, 'graceful-profile', {
    termTimeoutMilliseconds: 11,
    waitForExit: async (_child, timeout) => {
      events.push(`wait:${timeout}`);
      return true;
    },
    removeProfile: async (profile) => events.push(`remove:${profile}`),
  });

  assert.deepEqual(child.signals, ['SIGTERM']);
  assert.deepEqual(events, ['wait:11', 'remove:graceful-profile']);
});

test('Chrome shutdown waits for SIGKILL exit before profile removal', async () => {
  const child = lifecycleChild();
  const events = [];
  const exits = [false, true];

  await stopChrome(child, 'forced-profile', {
    termTimeoutMilliseconds: 13,
    killTimeoutMilliseconds: 17,
    waitForExit: async (_child, timeout) => {
      events.push(`wait:${timeout}`);
      return exits.shift();
    },
    removeProfile: async (profile) => events.push(`remove:${profile}`),
  });

  assert.deepEqual(child.signals, ['SIGTERM', 'SIGKILL']);
  assert.deepEqual(events, ['wait:13', 'wait:17', 'remove:forced-profile']);
});

test('profile removal is withheld when Chrome exit cannot be confirmed', async () => {
  const child = lifecycleChild();
  let removals = 0;

  await assert.rejects(
    stopChrome(child, 'running-profile', {
      waitForExit: async () => false,
      removeProfile: async () => {
        removals += 1;
      },
    }),
    /did not exit after SIGKILL/,
  );

  assert.deepEqual(child.signals, ['SIGTERM', 'SIGKILL']);
  assert.equal(removals, 0);
});

test('an already stopped Chrome process is not signalled before profile removal', async () => {
  const child = lifecycleChild({ signalCode: 'SIGTERM' });
  const removed = [];

  await stopChrome(child, 'stopped-profile', {
    waitForExit: async () => assert.fail('waitForExit must not run for an exited process'),
    removeProfile: async (profile) => removed.push(profile),
  });

  assert.deepEqual(child.signals, []);
  assert.deepEqual(removed, ['stopped-profile']);
});

test('cleanup failure is retained without replacing an earlier probe failure', () => {
  const probeFailure = new Error('browser assertion failed');
  const cleanupFailure = removalError('ENOTEMPTY', 'profile remained busy');
  const combined = combineFailures(probeFailure, cleanupFailure, 'Chrome cleanup failed');

  assert.ok(combined instanceof AggregateError);
  assert.deepEqual(combined.errors, [probeFailure, cleanupFailure]);
  assert.match(combined.message, /^browser assertion failed;/);
  assert.match(combined.message, /profile remained busy/);
});
