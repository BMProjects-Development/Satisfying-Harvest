# Building and releasing all targets

## Porting

The shared Java sources and tests live under `common/src`. Both loader
projects compile the same code. Loader entry points, metadata and build
plugins live in `fabric` and `neoforge`. There is no separate runtime library.

1. Add each released Minecraft version and its Java, Fabric API and NeoForge
   builds to [targets.json](../gradle/targets.json). Check Mojang's release
   manifest and both loaders before adding a row. Check the Fabric Loader
   minimum in `gradle.properties`.
2. Keep mechanical name changes in `gradle/sources.mjs`. For changed APIs,
   use small `//#if 1.21.9`, `//#elif`, `//#else`, `//#endif` blocks at the call
   site. Version conditions mean “since”. Prefix alternate Java with `//|`.
   The generator also supports loader flags. Inspect the result under
   `<loader>/build/<mc>/generated/main`. Edit the originals only.
3. Review the renderer, client event hooks, input, resource loading, mixin list
   in `build.gradle` and Java toolchains for new Minecraft lines. Test with
   `bash ./gradlew -Pmc=26.4 releaseBundle` (substitute the target).
   The Fabric project runs the shared JUnit tests. Both builds inspect
   metadata, client mixins, icon bytes and archive contents.

## Releasing

1. Set `version` in `gradle.properties`, write `changelogs/<version>.md`
   in English for both platforms and update the index. Use a new version
   for changed binaries. Run `node --test .github/scripts/release.test.mjs`.
2. Push a branch or use **Run workflow** in **Build and release**.
   Each matrix job builds both loaders for one Minecraft version.
   Wait for all jobs. Download the artifacts from that run, merging their
   contents under `build/`. With GitHub CLI this is
   `gh run download RUN_ID --pattern 'satisfyingharvest-*' --dir build`
   with **one subdirectory per artifact**. Move each artifact's
   `release/<mc>` and `distributions` contents into the corresponding
   directories under `build/` before verification.
3. Launch the exact player JARs on clean matching clients with required
   dependencies. Record each result, game version, loader and SHA-256.
   See the [in-game checklist](testing.md). Keep untested builds out of
   the release. Once all targets pass, generate the approval file with
   `node .github/scripts/release.mjs record RUN_ID FULL_BUILD_COMMIT`.
   Confirm each digest in `releases/<version>.json` against your test log.
   The command hashes local files. It cannot certify in-game results.
4. Commit that file, integrate the tested revision on the default branch
   and push a matching lightweight tag, e.g. `git tag v1.0.2` and
   `git push origin v1.0.2`. The tag job checks the run, source revision,
   file list and hashes, then downloads and publishes the original artifacts.
   Do this while the workflow artifacts are still retained.
5. Check the Actions summary and GitHub release links against CurseForge.
   Only player JARs go to project [1857979](https://www.curseforge.com/minecraft/mc-mods/satisfying-harvest).
   Fabric requires Fabric API. Both loaders carry the Client environment.
   The author token belongs in the repository Actions secret
   `CURSEFORGE_TOKEN`. GitHub uses the workflow token.

The workflow stores accepted CurseForge file IDs in the GitHub release body.
Keep its hidden comment. A rerun verifies existing GitHub assets and skips
recorded uploads. If the connection dropped after sending a file, check the
project and reconcile its ID before retrying. An upload ID confirms receipt.
Public downloads can follow later after moderation. Never move a published tag.
