# Releasing JVM Lens

## Before creating a tag

1. Set `version` in [gradle.properties](../gradle.properties) and add a matching heading in [CHANGELOG.md](../CHANGELOG.md). Gradle uses that section for plugin change notes.
2. Check the [installation instructions](../README.md#install). Use only demo data for screenshots.
3. From the project root, build and verify the release with JDK 25.

```bash
./gradlew verifyPluginProjectConfiguration buildPlugin verifyPluginStructure verifyPlugin
```

4. Inspect `build/reports/pluginVerifier/`. Install the resulting plugin ZIP into a separate desktop IDE. Run [CollectionsDemo](../examples/CollectionsDemo.java) and [ListsAndSetsDemo](../examples/ListsAndSetsDemo.java). Check all six collection types, change stack frames, resume, stop and restart debugging.
5. Review the Git diff for generated files and private data. Confirm the commit and the destination repository before sending a tag.

## GitHub release

The [build workflow](../.github/workflows/build.yml) runs on pull requests, pushes to `main` or `master`, version tags, and manual runs. Version tags and manual runs also run Plugin Verifier. The workflow has read-only repository permissions and creates build artifacts.

1. Tag the reviewed commit with `v` followed by the Gradle version, for example `v0.1.0`. Push the tag to the intended GitHub repository.
2. Wait for the tag build to pass. Download the `jvm-lens-plugin` artifact and extract the outer archive.
3. Verify the checksum from the extracted directory with `sha256sum -c jvm-lens-0.1.0.zip.sha256`, adjusting the version when needed.
4. Create a draft release for that tag. Copy the matching changelog section and include the tested IDE build. Attach the intact plugin ZIP and its checksum as separate assets. The GitHub source archive cannot be installed as a plugin.
5. Review the draft and publish it when ready. JetBrains Marketplace distribution is separate.
