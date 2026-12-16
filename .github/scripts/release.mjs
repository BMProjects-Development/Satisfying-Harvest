import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { appendFileSync, readFileSync } from 'node:fs';

const loaders = ['Fabric', 'NeoForge'];
const versionPattern = /^\d+\.\d+\.\d+(?:-[a-zA-Z0-9]+(?:[.-][a-zA-Z0-9]+)*)?$/;
const curseProject = 1857979;
const curseFiles = 'https://www.curseforge.com/minecraft/mc-mods/satisfying-harvest/files';
// The first version was published manually before this workflow was introduced.
const manualFiles = { '1.21.1/1.0.0': { Fabric: 10324833, NeoForge: 10324828 } };

export function metadata(ref, read = path => readFileSync(path, 'utf8')) {
  const props = Object.fromEntries([...read('gradle.properties').matchAll(/^(\w+)=(.*)$/gm)]
    .map(([, key, value]) => [key, value.trim()]));
  const { version, minecraft_version: minecraft, mod_id: id } = props;
  assert.match(version, versionPattern);
  assert.match(minecraft, /^\d+(?:\.\d+)+$/);
  assert.match(id, /^[a-z][a-z0-9_]+$/);
  const tag = `v${version}`;
  if (ref?.startsWith('refs/tags/')) {
    assert.equal(ref, `refs/tags/${tag}`, 'Tag must match version in gradle.properties');
  }
  const notes = read(`changelogs/${version}.md`).trim();
  assert(notes, 'Release notes cannot be empty');
  const jars = Object.fromEntries(loaders.map(loader =>
    [loader, `${id}-${loader.toLowerCase()}-${minecraft}-${version}.jar`]));
  return { version, minecraft, tag, notes, jars, zip: `${id}-${minecraft}-${version}.zip`,
    title: `${props.mod_name} ${version} (Minecraft ${minecraft})`, prerelease: version.includes('-') };
}

export function artifacts(meta, read = readFileSync) {
  const files = new Map();
  for (const jar of Object.values(meta.jars)) {
    for (const name of [jar, jar.replace(/\.jar$/, '-sources.jar')]) {
      files.set(name, read(`build/release/${name}`));
    }
  }
  files.set(meta.zip, read(`build/distributions/${meta.zip}`));
  const hash = createHash('sha256');
  for (const [name, bytes] of files) {
    assert(bytes.length > 0, `Empty release file: ${name}`);
    hash.update(name).update(createHash('sha256').update(bytes).digest());
  }
  return { files, checksum: hash.digest('hex') };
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

async function gameVersions(minecraft, loader) {
  const [versions, types] = await Promise.all([curseRequest('game/versions'), curseRequest('game/version-types')]);
  function resolve(category, name) {
    const typeIds = types.filter(t => t.slug.toLowerCase().startsWith(category)).map(t => t.id);
    const matches = versions.filter(v => v.name === name && typeIds.includes(v.gameVersionTypeID));
    assert.equal(matches.length, 1, `Cannot uniquely resolve CurseForge ${category} ${name}`);
    return matches[0].id;
  }
  return [resolve('minecraft', minecraft), resolve('modloader', loader), resolve('environment', 'Client')];
}

export async function upload(loader, meta, bytes) {
  const form = new FormData();
  form.set('metadata', JSON.stringify({
    displayName: `${meta.title} – ${loader}`,
    changelog: meta.notes,
    changelogType: 'markdown',
    gameVersions: await gameVersions(meta.minecraft, loader),
    releaseType: meta.prerelease ? (/-(alpha|dev)/i.test(meta.version) ? 'alpha' : 'beta') : 'release',
    relations: loader === 'Fabric' ? { projects: [{ slug: 'fabric-api', type: 'requiredDependency' }] } : undefined,
  }));
  form.set('file', new Blob([bytes], { type: 'application/java-archive' }), meta.jars[loader]);
  const { id } = await curseRequest(`projects/${curseProject}/upload-file`, form);
  assert(Number.isSafeInteger(id) && id > 0, 'Missing CurseForge file ID');
  return id;
}

function report(message) {
  if (!import.meta.main) return;
  console.log(message);
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, message + '\n\n');
}

export async function publish(meta, files, { ref, branch, sha }, api = github, send = upload) {
  const tagRef = `refs/tags/${meta.tag}`;
  assert(ref === `refs/heads/${branch}` || ref === tagRef, 'Only the default branch and matching tags can publish');
  async function checkHead(target) {
    const head = await api('GET', `/commits/${encodeURIComponent(target)}`);
    assert.equal(head.sha, sha, `Outdated build for ${target}`);
  }
  await checkHead(ref);
  const releases = [];
  for (let page = 1; ; page++) {
    const batch = await api('GET', `/releases?per_page=100&page=${page}`);
    releases.push(...batch);
    if (batch.length < 100) break;
  }
  const existing = releases.find(r => r.tag_name === meta.tag);
  assert(!existing?.immutable, 'This GitHub release is immutable. Bump version before publishing.');
  const latest = isLatest(meta, releases);

  // Save each accepted file ID immediately so a retry can resume after either upload.
  const key = `${meta.minecraft}/${meta.version}`;
  const receipts = { ...manualFiles[key] };
  const marker = `<!-- curseforge ${key} `;
  const previous = existing?.body?.split(/\r?\n/).find(line => line.startsWith(marker));
  if (previous) Object.assign(receipts, JSON.parse(previous.slice(marker.length, -4)));
  for (const id of Object.values(receipts)) assert(Number.isSafeInteger(id) && id > 0);
  const body = () => `${meta.notes}\n\n${marker}${JSON.stringify(receipts)} -->`;
  const draft = { tag_name: meta.tag, target_commitish: sha, name: meta.title,
    body: body(), draft: true, prerelease: meta.prerelease };
  const release = existing
    ? await api('PATCH', `/releases/${existing.id}`, draft)
    : await api('POST', '/releases', draft);
  const path = `/releases/${release.id}`;
  for (const asset of release.assets) {
    await api('DELETE', `/releases/assets/${asset.id}`);
  }
  for (const [name, bytes] of files) {
    const asset = await api('POST', `${path}/assets?name=${encodeURIComponent(name)}`, bytes);
    assert.equal(asset.digest, `sha256:${createHash('sha256').update(bytes).digest('hex')}`, name);
  }

  await checkHead(ref);
  if (ref !== tagRef) {
    const tags = await api('GET', `/git/matching-refs/tags/${meta.tag}`);
    const tag = tags.find(t => t.ref === tagRef);
    if (!tag) await api('POST', '/git/refs', { ref: tagRef, sha });
    else if (tag.object.sha !== sha) await api('PATCH', `/git/refs/tags/${meta.tag}`, { sha, force: true });
  }
  await checkHead(tagRef);
  const published = await api('PATCH', path, { draft: false, make_latest: String(latest) });
  report(`[${meta.title} on GitHub](${published.html_url})`);
  for (const loader of loaders) {
    if (!receipts[loader]) {
      await checkHead(ref);
      if (ref !== tagRef) await checkHead(tagRef);
      receipts[loader] = await send(loader, meta, files.get(meta.jars[loader]));
      report(`CurseForge accepted ${loader} for review: ${curseFiles}/${receipts[loader]}`);
      await api('PATCH', path, { body: body(), make_latest: String(latest) });
    } else {
      report(`Already on CurseForge: [${loader}](${curseFiles}/${receipts[loader]})`);
    }
  }
}

if (import.meta.main) {
  const env = process.env;
  const meta = metadata(env.GITHUB_REF);
  switch (process.argv[2]) {
    case 'check':
      console.log(`Validated ${meta.tag} and release notes`);
      break;
    case 'verify': {
      const { checksum } = artifacts(meta);
      if (env.GITHUB_OUTPUT) appendFileSync(env.GITHUB_OUTPUT, `checksum=${checksum}\n`);
      console.log(`Verified ${meta.tag}: ${checksum}`);
      break;
    }
    case 'publish': {
      assert.equal(env.GITHUB_EVENT_NAME, 'push');
      const { files, checksum } = artifacts(meta);
      assert.equal(checksum, env.EXPECTED_CHECKSUM, 'Release artifacts changed after build');
      const sha = execFileSync('git', ['rev-parse', 'HEAD'], { encoding: 'utf8' }).trim();
      await publish(meta, files, { ref: env.GITHUB_REF, branch: env.DEFAULT_BRANCH, sha });
      break;
    }
    default: throw new Error('Use check, verify or publish');
  }
}
