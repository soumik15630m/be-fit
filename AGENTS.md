## Git and commits

- Use `STK/` for new branches. Do not pull, switch branches, merge or rebase
  solely because a remote differs. Report divergence that affects the work.
- Make an atomic local commit for each completed, validated change. Keep
  related tests and documentation together. Stage explicit paths or hunks.
  Never stage unrelated edits, secrets, local environment files, logs,
  downloaded models, build outputs or generated caches.
- Review the exact staged diff with `git diff --cached` and run
  `git diff --cached --check`. Verify both Git identities before committing.
  Use `soumik15630m <soumik15630m@gmail.com>` for author and committer.
  Apply identity settings per command and leave global settings alone.
- Write a short, concrete, one-line ASCII commit message. Omit attribution
  trailers, assistant signatures and generated commentary.
- Verify the committed diff, author, committer and working tree afterward.
  Report commit IDs, remaining changes and validation limits. Never bypass
  hooks or failed checks. Push, merge, release or deploy only when requested.

## Owner approval gates

Obtain explicit authorization before the following actions unless an existing
owner instruction already covers the same action and scope.

- Discarding changes, destructive cleanup, rewriting history, amending,
  rebasing, force-pushing or deleting branches or worktrees.
- Writing outside the authorized project scope, changing a settled architecture
  decision or revising numerical acceptance requirements.
- Adding dependencies outside the approved pins or establishing new pins.
- Registering accounts, apps, services or self-hosted runners. Respect the
  approved runner lifetime and restrict local execution to trusted code.
- Starting paid jobs, renting infrastructure, scheduling live external polling
  or sending third-party communications.
- Persisting private inputs or outputs, starting long training runs or
  advancing beyond an approved training milestone.

Explain the concrete action, its effect and the decision needed. Avoid asking
again for authorization already granted. If the owner pauses work, leave it
paused until they resume it.

## Approved project versions

Gradle 8.11.1, Android Gradle Plugin 8.8.2, Kotlin and Compose compiler 2.1.10,
Activity Compose 1.10.1, Compose Foundation 1.7.8, Core KTX 1.16.0, Gson 2.11.0,
JUnit 4.13.2 and test JSON 20240303.
Google ML Kit barcode-scanning 17.3.0 and text-recognition 16.0.1.
Google Play services Wearable 20.0.1 for the phone and Wear OS companion.
Google ML Kit Translate 17.0.3 for optional on-device language packs.
