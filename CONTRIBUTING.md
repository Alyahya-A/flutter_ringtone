# Contributing

Thanks for helping improve `flutter_ringtone`. Planned work is in [ROADMAP.md](ROADMAP.md), and bugs and ideas go to the [issue tracker](https://github.com/alyahya-a/flutter_ringtone/issues).

## Branches

`main` is protected: every change goes through a pull request. Name your branch like this:

```
<type>/<issue-number>-<short-description>
<type>/<short-description>          (when there is no issue)
```

- **type:** `feature`, `fix`, `docs` or `chore`
- **issue number:** optional, the GitHub issue the branch solves
- **short description:** lowercase words joined by hyphens

| Good | Not accepted |
| --- | --- |
| `feature/7-picker-widget` | `my-branch` (no type) |
| `fix/12-default-sound-copy` | `Fix/12-Copy` (uppercase) |
| `docs/roadmap` | `feature/my_branch` (underscore) |
| `chore/kotlin-builtin` | `feature/12` (no description) |

A check on every pull request rejects branch names that do not follow this pattern.

## Pull requests

1. Branch from `main` using the naming above.
2. Keep the commit subject to one short line, e.g. `fix: copy default sound on Android 16`. A commit body or PR description, if needed, is 1 to 4 short lines.
3. Make sure these pass locally:
   ```bash
   flutter analyze
   flutter test
   ```
4. Open the pull request against `main`. Resolve all review conversations before merging.
5. Pull requests are merged with **squash**, so each one becomes a single commit on `main`.

## AI-assisted contributions

Using AI tools is fine, but please say so:

- Fill the **AI assistance** line in the pull request template: `none`, or `used: <tool>, for <what>`. A check fails until it is filled in.
- Add an `Assisted-by: <tool name>` trailer to commits written with AI help.
- Issue forms ask the same question.

You stay responsible for the change: read and test everything an AI wrote before opening the pull request.

## Labels

Every issue and pull request gets one **type** and one **release impact** label:

| Type | Use for |
| --- | --- |
| `type: feature` | A new capability |
| `type: enhancement` | Improving something that already exists |
| `type: bug` | Something that does not work as documented |
| `type: docs` | Documentation only |
| `type: maintenance` | Build, CI, release, dependencies |

| Release impact | Meaning |
| --- | --- |
| `semver: major` | Breaking change: needs a major release |
| `semver: minor` | New, backwards-compatible behavior: needs a minor release |
| `semver: patch` | Backwards-compatible fix: needs a patch release |
| `semver: none` | Does not change the published package |

`platform: android` and `platform: ios` mark platform-specific work.

## Releases

Releases are published to pub.dev by pushing a version tag (`v1.2.3`) that matches `version:` in `pubspec.yaml`. Only the maintainer creates release tags.
