import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { test } from 'node:test';
import { artifacts, isLatest, metadata, publish, upload } from './release.mjs';

const context = { ref: 'refs/heads/main', branch: 'main', sha: 'tested' };

function fixture(version = '1.0.1', ref = context.ref, notes = 'Release notes') {
  return metadata(ref, path => path === 'gradle.properties'
    ? `version=${version}\r\nmod_id=satisfyingharvest\r\nmod_name=Satisfying Harvest\r\nminecraft_version=1.21.1`
    : notes);
}

const meta = fixture();
const read = path => Buffer.from(path);
const { files } = artifacts(meta, read);

function repository() {
  const state = { releases: [], tags: { 'refs/tags/v1.0.0': 'old' }, head: 'tested', sent: [] };
  state.api = async (method, path, data) => {
    if (path.startsWith('/commits/')) {
      const ref = decodeURIComponent(path.slice('/commits/'.length));
      return { sha: ref === context.ref ? state.head : state.tags[ref] };
    }
    if (path.startsWith('/releases?')) return state.releases;
    if (path.startsWith('/git/matching-refs/')) {
      return Object.entries(state.tags).map(([ref, sha]) => ({ ref, object: { sha } }));
    }
    if (path === '/git/refs') return state.tags[data.ref] = data.sha;
    if (path.startsWith('/git/refs/')) return state.tags[path.slice(5)] = data.sha;
    if (path === '/releases' && method === 'POST') {
      const release = { ...data, id: 1, assets: [], html_url: 'https://example.test' };
      state.releases.push(release);
      return release;
    }
    const release = state.releases[0];
    if (method === 'PATCH' && path === '/releases/1') return Object.assign(release, data);
    if (method === 'DELETE' && path.startsWith('/releases/assets/')) {
      release.assets = release.assets.filter(a => a.id !== Number(path.split('/').pop()));
      return;
    }
    if (method === 'POST' && path.startsWith('/releases/1/assets?name=')) {
      assert(release.draft);
      const asset = { id: release.assets.length + 1, name: path.split('=')[1],
        digest: 'sha256:' + createHash('sha256').update(data).digest('hex') };
      release.assets.push(asset);
      return asset;
    }
    assert.fail(`Unexpected ${method} ${path}`);
  };
  state.send = async (loader, release, bytes) => {
    assert.equal(state.releases[0].draft, false);
    assert.deepEqual(bytes, read(`build/release/${release.jars[loader]}`));
    return state.sent.push(loader);
  };
  return state;
}

test('rejects invalid versions, mismatched tags and blank notes', () => {
  assert.throws(() => fixture('../invalid'));
  assert.throws(() => fixture('1.0.1', 'refs/tags/v1.0.2'), /Tag must match/);
  assert.throws(() => fixture('1.0.1', context.ref, '  '), /empty/);
});

test('both playable JARs, both sources and the ZIP are required and hashed', () => {
  assert.equal(files.size, 5);
  for (const name of files.keys()) {
    assert.throws(() => artifacts(meta, p => p.endsWith(name) ? Buffer.alloc(0) : read(p)), /Empty/);
    const changed = artifacts(meta, p => p.endsWith(name) ? read('changed') : read(p));
    assert.notEqual(changed.checksum, artifacts(meta, read).checksum);
  }
});

test('latest follows numeric stable versions', () => {
  assert(!isLatest(fixture('1.0.9'), [{ tag_name: 'v1.0.10' }]));
  assert(isLatest(fixture('1.0.10'), [{ tag_name: 'v1.0.9' }, { tag_name: 'v2.0.0', draft: true }]));
  assert(!isLatest(fixture('2.0.0-beta.1'), []));
});

test('refuses stale builds and unrelated branches before release writes', async () => {
  const repo = repository();
  repo.head = 'newer';
  await assert.rejects(publish(meta, files, context, repo.api, repo.send), /Outdated/);
  await assert.rejects(publish(meta, files, { ...context, ref: 'refs/heads/topic' }, repo.api, repo.send), /default branch/);
  assert.deepEqual(repo.releases, []);
});

test('same version refreshes only its GitHub tag and assets, preserving CurseForge IDs', async () => {
  const repo = repository();
  await publish(meta, files, context, repo.api, repo.send);
  repo.head = 'next';
  await publish(meta, files, { ...context, sha: 'next' }, repo.api, repo.send);
  assert.deepEqual(repo.tags, { 'refs/tags/v1.0.0': 'old', 'refs/tags/v1.0.1': 'next' });
  assert.equal(repo.releases.length, 1);
  assert.deepEqual(repo.releases[0].assets.map(a => a.name), [...files.keys()]);
  assert.deepEqual(repo.sent, ['Fabric', 'NeoForge']);
});

test('manual 1.0.0 files are never sent a second time', async () => {
  const repo = repository();
  const first = fixture('1.0.0');
  await publish(first, artifacts(first, read).files, context, repo.api, repo.send);
  assert.deepEqual(repo.sent, []);
});

test('a tag build can publish and resume a partial CurseForge release', async () => {
  const repo = repository();
  const tagged = { ...context, ref: 'refs/tags/v1.0.1' };
  repo.tags[tagged.ref] = tagged.sha;
  await assert.rejects(publish(meta, files, tagged, repo.api, async (...args) => {
    if (args[0] === 'NeoForge') throw new Error('interrupted');
    return repo.send(...args);
  }), /interrupted/);
  await publish(meta, files, tagged, repo.api, repo.send);
  assert.deepEqual(repo.sent, ['Fabric', 'NeoForge']);
});

test('a failed asset digest leaves a draft and no CurseForge uploads', async () => {
  const repo = repository();
  const api = (method, path, data) => Buffer.isBuffer(data) ? { digest: 'wrong' } : repo.api(method, path, data);
  await assert.rejects(publish(meta, files, context, api, repo.send), /fabric/);
  assert(repo.releases[0].draft);
  assert.deepEqual(repo.sent, []);
});

test('CurseForge multipart requests use the right client loader and dependencies', async t => {
  const previous = process.env.CURSEFORGE_TOKEN;
  process.env.CURSEFORGE_TOKEN = 'example';
  t.after(() => {
    if (previous === undefined) delete process.env.CURSEFORGE_TOKEN;
    else process.env.CURSEFORGE_TOKEN = previous;
  });
  for (const loader of ['Fabric', 'NeoForge']) {
    const mock = t.mock.method(globalThis, 'fetch', async (url, options) => {
      assert.equal(options.headers['X-Api-Token'], 'example');
      if (url.endsWith('/game/version-types')) return Response.json([
        { id: 1, slug: 'minecraft-1-21' }, { id: 2, slug: 'modloader' }, { id: 3, slug: 'environment' },
      ]);
      if (url.endsWith('/game/versions')) return Response.json([
        { id: 10, name: '1.21.1', gameVersionTypeID: 1 },
        { id: 20, name: 'Fabric', gameVersionTypeID: 2 },
        { id: 21, name: 'NeoForge', gameVersionTypeID: 2 },
        { id: 30, name: 'Client', gameVersionTypeID: 3 },
        { id: 31, name: 'Server', gameVersionTypeID: 3 },
      ]);
      assert.equal(url, 'https://minecraft.curseforge.com/api/projects/1857979/upload-file');
      assert.equal(options.body.get('file').name, meta.jars[loader]);
      const info = JSON.parse(options.body.get('metadata'));
      assert.deepEqual(info.gameVersions, [10, loader === 'Fabric' ? 20 : 21, 30]);
      assert.deepEqual(info.relations, loader === 'Fabric'
        ? { projects: [{ slug: 'fabric-api', type: 'requiredDependency' }] } : undefined);
      assert.equal(info.changelog, meta.notes);
      return Response.json({ id: 123 });
    });
    assert.equal(await upload(loader, meta, files.get(meta.jars[loader])), 123);
    mock.mock.restore();
  }
  t.mock.method(globalThis, 'fetch', async () => new Response('Bad metadata for example', { status: 400 }));
  await assert.rejects(upload('NeoForge', meta, files.get(meta.jars.NeoForge)), /HTTP 400: Bad metadata for \[redacted\]/);
});
