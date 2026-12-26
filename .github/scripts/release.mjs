import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { appendFileSync, readFileSync, mkdirSync, writeFileSync } from 'node:fs';

const loaders = ['Fabric', 'NeoForge'];
const versionPattern = /^\d+\.\d+\.\d+(?:-[a-zA-Z0-9]+(?:[.-][a-zA-Z0-9]+)*)?$/;
const curseProject = 1857979;
const curseFiles = 'https://www.curseforge.com/minecraft/mc-mods/satisfying-harvest/files';

const digest = bytes => createHash('sha256').update(bytes).digest('hex');
const readText = path => readFileSync(path, 'utf8');

export function metadata(ref, read = readText) {
  const props = Object.fromEntries([...read('gradle.properties').matchAll(/^(\w+)=(.*)$/gm)]
    .map(([, key, value]) => [key, value.trim()]));
  const { version, mod_id: id } = props;
  assert.match(version, versionPattern);
  assert.match(id, /^[a-z][a-z0-9_]+$/);
  const tag = `v${version}`;
  if (ref) assert.equal(ref, `refs/tags/${tag}`, 'Tag must match gradle.properties');
  const notes = read(`changelogs/${version}.md`).trim();
  assert(notes, 'Missing changelog');
  const targets = Object.keys(JSON.parse(read('gradle/targets.json')));
  assert(targets.length > 0);
  const builds = targets.map(minecraft => {
    assert.match(minecraft, /^\d+(?:\.\d+)+$/);
    const jars = Object.fromEntries(loaders.map(loader =>
      [loader, `${id}-${loader.toLowerCase()}-${minecraft}-${version}.jar`]));
    return { minecraft, jars, zip: `${id}-${minecraft}-${version}.zip` };
  });
  return { version, tag, notes, builds, title: props.release_title || `${props.mod_name} ${version}`,
    manifest: `releases/${version}.json`, prerelease: version.includes('-') };
}

export function artifacts(meta, read = readFileSync) {
  const files = new Map(), verified = {};
  for (const { minecraft, jars, zip } of meta.builds) {
    for (const jar of Object.values(jars)) {
      for (const name of [jar, jar.replace(/\.jar$/, '-sources.jar')]) {
        files.set(name, read(`build/release/${minecraft}/${name}`));
      }
      verified[jar] = digest(files.get(jar));
    }
    files.set(zip, read(`build/distributions/${zip}`));
  }
  for (const [name, bytes] of files) assert(bytes.length, `Empty file: ${name}`);
  return { files, verified };
}

export function verify(meta, manifest, read) {
  const { verified, files } = artifacts(meta, read);
  assert.deepEqual(verified, manifest.verified, 'Missing, changed or untested JARs');
  return files;
}

export function isLatest(meta, releases) {
  return !meta.prerelease && !releases.some(release => {
    if (release.draft || release.prerelease) return false;
    const other = release.tag_name.replace(/^v/, '');
    assert.match(other, versionPattern, 'Unexpected stable release tag');
    return other.localeCompare(meta.version, 'en', { numeric: true }) > 0;
  });
}

async function github(method, path, data) {
  const binary = Buffer.isBuffer(data);
  const host = binary ? 'uploads.github.com' : 'api.github.com';
  const response = await fetch(`https://${host}/repos/${process.env.GITHUB_REPOSITORY}${path}`, {
    method, redirect: 'error', signal: AbortSignal.timeout(90_000),
    headers: {
      Authorization: `Bearer ${process.env.GH_TOKEN}`,
      'Content-Type': binary ? 'application/octet-stream' : 'application/json',
    },
    body: binary ? data : JSON.stringify(data),
  });
  assert(response.ok, `GitHub ${method} ${path} returned HTTP ${response.status}`);
  if (response.status !== 204) return response.json();
}

async function curseRequest(endpoint, body) {
  const token = process.env.CURSEFORGE_TOKEN;
  assert(token, 'Missing repository secret CURSEFORGE_TOKEN');
  const response = await fetch(`https://minecraft.curseforge.com/api/${endpoint}`, {
    method: body ? 'POST' : 'GET', headers: { 'X-Api-Token': token }, body,
    redirect: 'error', signal: AbortSignal.timeout(120_000),
  });
  if (!response.ok) {
    const detail = (await response.text()).replaceAll(token, '[redacted]').replace(/\s+/g, ' ').slice(0, 400);
    throw new Error(`CurseForge ${endpoint} returned HTTP ${response.status}: ${detail}`);
  }
  return response.json();
}


export async function versionResolver(request = curseRequest) {
  const [versions, types] = await Promise.all([request('game/versions'), request('game/version-types')]);
  function resolve(category, name) {
    const typeIds = types.filter(t => t.slug.toLowerCase().startsWith(category)).map(t => t.id);
    const matches = versions.filter(v => v.name === name && typeIds.includes(v.gameVersionTypeID));
    assert.equal(matches.length, 1, `Cannot uniquely resolve CurseForge ${category} ${name}`);
    return matches[0].id;
  }
  return (minecraft, loader) => [resolve('minecraft', minecraft), resolve('modloader', loader), resolve('environment', 'Client')];
}

export async function upload({ loader, minecraft, name, versions }, meta, bytes) {
  const form = new FormData();
  form.set('metadata', JSON.stringify({
    displayName: `${meta.title} (Minecraft ${minecraft}) – ${loader}`,
    changelog: meta.notes,
    changelogType: 'markdown',
    gameVersions: versions,
    releaseType: meta.prerelease ? (/-(alpha|dev)/i.test(meta.version) ? 'alpha' : 'beta') : 'release',
    relations: loader === 'Fabric' ? { projects: [{ slug: 'fabric-api', type: 'requiredDependency' }] } : undefined,
  }));
  form.set('file', new Blob([bytes], { type: 'application/java-archive' }), name);
  const { id } = await curseRequest(`projects/${curseProject}/upload-file`, form);
  assert(Number.isSafeInteger(id) && id > 0, 'Missing CurseForge file ID');
  return id;
}

function report(message) {
  if (!import.meta.main) return;
  console.log(message);
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, message + '\n\n');
}

const marker = '<!-- curseforge-uploads ';
const pause = () => import.meta.main && new Promise(resolve => setTimeout(resolve, 900));

export async function publish(meta, files, sha, resolve, api = github, send = upload) {
  // Resolve every game, loader and environment before the first write.
  const queue = meta.builds.flatMap(({ minecraft, jars }) => loaders.map(loader =>
    ({ minecraft, loader, name: jars[loader], versions: resolve(minecraft, loader) })));
  async function checkTag() {
    const tag = await api('GET', `/git/ref/tags/${meta.tag}`);
    assert.equal(tag.object.sha, sha, 'Unexpected tag commit');
  }
  await checkTag();
  const releases = [];
  for (let page = 1; ; page++) {
    const batch = await api('GET', `/releases?per_page=100&page=${page}`);
    releases.push(...batch);
    if (batch.length < 100) break;
  }
  // GitHub may expose a draft under a temporary untagged-* ref.
  const candidates = releases.filter(r => r.tag_name === meta.tag ||
    (r.draft && r.tag_name?.startsWith('untagged-') && r.name === meta.title && r.target_commitish === sha));
  assert(candidates.length <= 1, 'Multiple releases match this version');
  const [existing] = candidates;
  const receipts = {};
  if (existing) {
    const line = existing.body?.split(/\r?\n/).find(line => line.startsWith(marker));
    assert(line?.endsWith(' -->'), 'Existing release has no upload record. Check CurseForge manually.');
    Object.assign(receipts, JSON.parse(line.slice(marker.length, -4)));
    for (const [name, id] of Object.entries(receipts)) {
      assert(queue.some(q => q.name === name) && Number.isSafeInteger(id) && id > 0);
    }
    assert.equal(new Set(Object.values(receipts)).size, Object.keys(receipts).length);
  }

  const body = () => {
    const table = meta.builds.map(({ minecraft, jars }) => {
      const links = loaders.map(loader => {
        const id = receipts[jars[loader]];
        return id ? `[${loader} #${id}](${curseFiles}/${id})` : 'Pending';
      });
      return `| ${minecraft} | ${links.join(' | ')} |`;
    });
    return [meta.notes, '', '## CurseForge', '', '| Minecraft | Fabric | NeoForge |', '| --- | --- | --- |',
      ...table, '', `${marker}${JSON.stringify(receipts)} -->`].join('\n');
  };
  const draft = { tag_name: meta.tag, target_commitish: sha, name: meta.title,
    body: body(), draft: true, prerelease: meta.prerelease };
  const release = existing ?? await api('POST', '/releases', draft);
  const path = `/releases/${release.id}`;
  const assets = new Map();
  for (let page = 1; ; page++) {
    const batch = await api('GET', `${path}/assets?per_page=100&page=${page}`);
    for (const asset of batch) assets.set(asset.name, asset);
    if (batch.length < 100) break;
  }
  for (const [name, bytes] of files) {
    let asset = assets.get(name);
    if (!asset) {
      assert(release.draft, 'Cannot change published assets');
      asset = await api('POST', `${path}/assets?name=${encodeURIComponent(name)}`, bytes);
      await pause();
    }
    assert.equal(asset.digest, `sha256:${digest(bytes)}`, name);
  }
  await checkTag();
  if (!release.draft) {
    assert(queue.every(q => receipts[q.name]), 'Incomplete published record');
    return;
  }
  for (const item of queue) {
    if (receipts[item.name]) continue;
    const id = await send(item, meta, files.get(item.name));
    report(`CurseForge accepted [${item.name}](${curseFiles}/${id})`);
    assert(!Object.values(receipts).includes(id), 'Duplicate CurseForge ID');
    receipts[item.name] = id;
    await api('PATCH', path, { tag_name: meta.tag, body: body() });
    await pause();
  }
  await checkTag();
  const published = await api('PATCH', path, {
    tag_name: meta.tag, target_commitish: sha, draft: false, make_latest: String(isLatest(meta, releases)),
  });
  assert.equal(published.tag_name, meta.tag, 'GitHub published an unexpected tag');
  assert.equal(published.draft, false);
  report(`[${meta.title} on GitHub](${published.html_url})`);
}

function validateRun(run, commit) {
  assert(Number.isSafeInteger(run) && run > 0);
  assert.match(commit, /^[a-f0-9]{40}$/);
}

if (import.meta.main) {
  const env = process.env;
  const [action, number, commit] = process.argv.slice(2);
  if (action === 'record') {
    const meta = metadata();
    const run = Number(number);
    validateRun(run, commit);
    const { verified } = artifacts(meta);
    mkdirSync('releases', { recursive: true });
    writeFileSync(meta.manifest, JSON.stringify({ run, commit, verified }, null, 2) + '\n', { flag: 'wx' });
    console.log(`Review ${Object.keys(verified).length} tested hashes in ${meta.manifest}`);
  } else if (action === 'verify') {
    const meta = metadata();
    verify(meta, JSON.parse(readText(meta.manifest)));
  } else {
    assert.equal(env.GITHUB_EVENT_NAME, 'push');
    assert(env.GITHUB_REF?.startsWith('refs/tags/'));
    const meta = metadata(env.GITHUB_REF);
    const manifest = JSON.parse(readText(meta.manifest));
    validateRun(manifest.run, manifest.commit);
    const git = (...args) => execFileSync('git', args, { encoding: 'utf8' }).trim();
    git('merge-base', '--is-ancestor', manifest.commit, 'HEAD');
    git('diff', '--exit-code', manifest.commit, 'HEAD', '--', 'common', 'fabric', 'neoforge',
      'gradle', 'gradle.properties', 'build.gradle', 'settings.gradle', 'gradlew', 'gradlew.bat', 'changelogs');
    const sha = git('rev-parse', 'HEAD');
    assert.equal(sha, env.GITHUB_SHA);
    const run = await github('GET', `/actions/runs/${manifest.run}`);
    assert.equal(run.head_sha, manifest.commit);
    assert.equal(run.path, '.github/workflows/build.yml');
    assert.equal(run.conclusion, 'success');
    assert(['push', 'workflow_dispatch'].includes(run.event));
    if (action === 'plan') {
      appendFileSync(env.GITHUB_OUTPUT, `run=${manifest.run}\n`);
    } else {
      assert.equal(action, 'publish');
      const files = verify(meta, manifest);
      await publish(meta, files, sha, await versionResolver());
    }
  }
}
