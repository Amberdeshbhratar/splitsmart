import assert from 'node:assert/strict';
import { test } from 'node:test';
import { previewSplit } from './split.js';

const amounts = (...args) => previewSplit(...args).amounts;

test('equal splits give the leftover paisa to the first person', () => {
  assert.deepEqual(amounts('EQUAL', 100, ['', '', '']), [33.34, 33.33, 33.33]);
  assert.deepEqual(amounts('EQUAL', '0.01', ['', '']), [0.01, 0]);
});
test('shares can be fractions', () => {
  assert.deepEqual(amounts('SHARES', 3000, [1, 2]), [1000, 2000]);
  assert.deepEqual(amounts('SHARES', 100, ['1', '2', '0.5']), [28.58, 57.14, 14.28]);
});
test('adjustments are added to an even split of the rest', () => {
  assert.deepEqual(amounts('ADJUSTMENT', 100, [0, '12.25', '-5']), [30.93, 43.16, 25.91]);
  assert.ok(previewSplit('ADJUSTMENT', 100, [150, 0]).problem);
});
test('exact amounts must add up', () => {
  assert.deepEqual(amounts('EXACT', 100, [10, '20.5', '69.5']), [10, 20.5, 69.5]);
  assert.deepEqual(previewSplit('EXACT', 100, [10, 20]), { problem: 'left to assign', off: 70 });
  assert.deepEqual(previewSplit('EXACT', 100, [80, '20.10']), { problem: 'too much assigned', off: 0.1 });
});
test('unfinished or invalid input explains itself instead of showing numbers', () => {
  for (const args of [['EQUAL', '', ['']], ['EQUAL', 0, ['']], ['EQUAL', 10, []], ['SHARES', 10, [1, '']], ['EXACT', 10, ['1.234']]]) {
    assert.ok(previewSplit(...args).problem, JSON.stringify(args));
  }
});
test('very large amounts stay exact', () => {
  assert.deepEqual(amounts('SHARES', '99999999999.99', [1, 1]), [50000000000, 49999999999.99]);
});
