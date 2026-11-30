import assert from 'node:assert/strict';
import test from 'node:test';
import { readFile, writeFile } from 'node:fs/promises';
import { advanceChannel } from '../src/r2-channel-advance.mjs';
import { loadRelease } from '../src/manifest.mjs';
import { canonicalJson, createReleaseFixture } from './fixtures.mjs';

test('Stable rejects a prerelease before making any storage request', async () => {
  const fixture = await createReleaseFixture();
  // Replace every manifest-bound version/path and rename the exact four artifacts.
  const original = JSON.parse(await readFile(`${fixture.root}/manifest.json`, 'utf8'));
  const manifest = JSON.parse(JSON.stringify(original).replaceAll('0.1.0', '0.1.0-rc.1'));
  const { rename } = await import('node:fs/promises');
  for (const name of fixture.files.keys()) {
    if (name !== 'manifest.json') await rename(`${fixture.root}/${name}`, `${fixture.root}/${name.replaceAll('0.1.0', '0.1.0-rc.1')}`);
  }
  await writeFile(`${fixture.root}/manifest.json`, canonicalJson(manifest));
  const release = await loadRelease({ manifestFile: `${fixture.root}/manifest.json`, releaseDirectory: fixture.root });
  let calls = 0;
  try {
    await assert.rejects(() => advanceChannel({
      channel: 'stable', release, bucket: 'packs', endpoint: 'https://example.r2.cloudflarestorage.com',
      accessKey: 'access', secretKey: 'secret', sequence: 7,
      s3Client: { async send() { calls++; throw new Error('Storage must not be contacted'); } },
    }), /prerelease cannot advance Stable/);
    assert.equal(calls, 0);
  } finally { await release.close(); }
});

test('release workflow skips Stable channel promotion for prerelease versions', async () => {
  const workflow = await readFile(new URL('../../.github/workflows/release.yml', import.meta.url), 'utf8');
  const job = workflow.split('\n  stable-channel:\n')[1];
  assert.ok(job.includes("if: ${{ !contains(needs.build.outputs.version, '-') }}"));
});
