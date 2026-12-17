import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { test } from 'node:test';
import { artifacts, isLatest, metadata, publish, upload, verify, versionResolver } from './release.mjs';

function fixture(version = '1.0.2', ref, notes = 'Release notes') {
  return metadata(ref, path => {
    if (path === 'gradle.properties') return `version=${version}\r\nmod_id=satisfyingharvest\r\nmod_name=Satisfying Harvest`;
    if (path === 'gradle/targets.json') return '{"1.21.1":{},"26.4":{}}';
    return notes;
  });
}
const meta = fixture();
const read = path => Buffer.from(path);
const { files, verified } = artifacts(meta, read);
const resolve = (mc, loader) => [mc === '26.4' ? 11 : 10, loader === 'Fabric' ? 20 : 21, 30];

function repository() {
  const state = { releases: [], assets: [], sent: [], head: 'tested' };
  state.api = async (method, path, data) => {
    if (method === 'GET') {
      if (path.startsWith('/git/ref/tags/')) return { object: { sha: state.head } };
      if (path.startsWith('/releases?')) return state.releases;
      if (path.startsWith('/releases/1/assets?')) return state.assets;
    }
    if (method === 'POST' && path === '/releases') {
      assert.equal(state.releases.length, 0);
      const release = { id: 1, ...data };
      state.releases.push(release);
      return release;
    }
    if (method === 'POST' && path.startsWith('/releases/1/assets?')) {
      const digest = 'sha256:' + createHash('sha256').update(data).digest('hex');
      const asset = { name: path.split('=')[1], digest };
      state.assets.push(asset);
      return asset;
    }
    if (method === 'PATCH' && path === '/releases/1') {
      const release = Object.assign(state.releases[0], data);
      if (release.draft) release.tag_name = 'untagged-example';
      return release;
    }
    assert.fail(method + ' ' + path);
  };
  state.send = async (item, target, bytes) => {
    assert.equal(target, meta);
    assert.equal(files.get(item.name), bytes);
    assert.deepEqual(item.versions, resolve(item.minecraft, item.loader));
    state.sent.push(item.name);
    return 100 + state.sent.length;
  };
  return state;
}

test('invalid versions, tags, branches and blank notes cannot publish', () => {
  assert.throws(() => fixture('1.0.2/../'));
  assert.throws(() => fixture('1.0.2', 'refs/tags/v1.0.3'));
  assert.throws(() => fixture('1.0.2', 'refs/heads/main'));
  assert.throws(() => fixture('1.0.2', undefined, ' '));
  assert.equal(fixture('1.0.2', 'refs/tags/v1.0.2').tag, 'v1.0.2');
});

test('all player hashes must match and every archive must be present', () => {
  assert.equal(verify(meta, { verified }, read).size, 10);
  assert.equal(Object.keys(verified).length, 4);
  assert.throws(() => verify(meta, { verified: {} }, read));
  assert.throws(() => verify(meta, { verified }, p => Buffer.from(p + 'x')));
  assert.throws(() => artifacts(meta, p => p.endsWith('-sources.jar') ? Buffer.alloc(0) : read(p)));
  assert.throws(() => artifacts(meta, p => p.endsWith('.zip') ? Buffer.alloc(0) : read(p)));
});

test('latest follows numeric stable versions', () => {
  assert(isLatest(meta, [{ tag_name: 'v1.0.1' }]));
  assert(!isLatest(meta, [{ tag_name: 'v1.0.10' }]));
  assert(!isLatest(fixture('1.1.0-beta.1'), []));
});

test('stale tag or missing game version stops before any writes', async () => {
  const repo = repository();
  repo.head = 'other';
  await assert.rejects(publish(meta, files, 'tested', resolve, repo.api, repo.send), /tag commit/);
  const missing = await versionResolver(async () => []);
  await assert.rejects(publish(meta, files, 'tested', missing, repo.api, repo.send), /resolve/);
  assert.equal(repo.releases.length, 0);
});

test('retry resumes the draft, never replaces assets or reuploads accepted files', async () => {
  const repo = repository();
  const run = (send = repo.send) => publish(meta, files, 'tested', resolve, repo.api, send);
  await assert.rejects(run((item, ...args) => {
    if (item.minecraft === '26.4') throw Error('interrupted');
    return repo.send(item, ...args);
  }), /interrupted/);
  assert(repo.releases[0].draft);
  assert.equal(repo.releases[0].tag_name, 'untagged-example');
  assert.equal(repo.sent.length, 2);
  await run();
  await run();
  assert.equal(repo.releases[0].draft, false);
  assert.equal(repo.releases[0].tag_name, meta.tag);
  assert.equal(repo.assets.length, 10);
  assert.deepEqual(repo.sent, Object.keys(verified));
  assert.match(repo.releases[0].body, /files\/104/);
  repo.releases[0].body = 'No receipts';
  await assert.rejects(run(), /upload record/);
});

test('a failed asset digest leaves a draft and no CurseForge uploads', async () => {
  const repo = repository();
  const api = (method, path, data) => Buffer.isBuffer(data) ? { digest: 'wrong' } : repo.api(method, path, data);
  await assert.rejects(publish(meta, files, 'tested', resolve, api, repo.send), /fabric/);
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
      assert.equal(options.body.get('file').name, meta.builds[0].jars[loader]);
      const info = JSON.parse(options.body.get('metadata'));
      assert.deepEqual(info.gameVersions, [10, loader === 'Fabric' ? 20 : 21, 30]);
      assert.deepEqual(info.relations, loader === 'Fabric'
        ? { projects: [{ slug: 'fabric-api', type: 'requiredDependency' }] } : undefined);
      assert.equal(info.changelog, meta.notes);
      assert.equal(info.releaseType, 'release');
      return Response.json({ id: 123 });
    });
    assert.equal(await upload({ loader, minecraft: '1.21.1', name: meta.builds[0].jars[loader], versions: (await versionResolver())('1.21.1', loader) }, meta, files.get(meta.builds[0].jars[loader])), 123);
    mock.mock.restore();
  }
  t.mock.method(globalThis, 'fetch', async () => new Response('Bad metadata for example', { status: 400 }));
  await assert.rejects(versionResolver(), /HTTP 400: Bad metadata for \[redacted\]/);
});
