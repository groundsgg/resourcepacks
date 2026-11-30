import assert from 'node:assert/strict';
import test from 'node:test';
import { readFile, writeFile, mkdtemp, rm } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { spawnSync } from 'node:child_process';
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
  assert.ok(job.includes("if: ${{ needs.build.outputs.prerelease == 'false' }}"));
});

for (const [version, prerelease] of [['1.7.0', 'false'], ['1.7.0-rc.1', 'true'], ['1.7.0+build-42', 'false'], ['1.7.0-rc.1+build-42', 'true']]) {
  test(`release workflow classifies ${version} as prerelease=${prerelease}`, async t => {
    const workflow = await readFile(new URL('../../.github/workflows/release.yml', import.meta.url), 'utf8');
    const derive = workflow.split('      - id: release\n')[1].split('      - name: Build the exact four artifacts')[0];
    const script = derive.split('        run: |\n')[1].split('\n').filter(line => line.startsWith('          ')).map(line => line.slice(10)).join('\n');
    const cwd = await mkdtemp(join(tmpdir(), 'pack-prerelease-policy-'));
    t.after(() => rm(cwd, { recursive: true, force: true }));
    const output = join(cwd, 'output');
    await writeFile(join(cwd, 'version.txt'), `${version}\n`);
    const result = spawnSync('bash', ['-eu', '-c', script], { cwd, env: { ...process.env, RELEASE_TAG: `v${version}`, RELEASE_COMMIT: 'a'.repeat(40), GITHUB_OUTPUT: output }, encoding: 'utf8' });
    assert.equal(result.status, 0, result.stderr);
    const values = Object.fromEntries((await readFile(output, 'utf8')).trim().split('\n').map(line => line.split('=')));
    assert.equal(values.prerelease, prerelease);
  });
}
