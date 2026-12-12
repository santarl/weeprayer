# Contributing to weeprayer

Thanks for helping. weeprayer is a tiny pure-Java Android app with no
libraries, and it is meant to stay that way. To keep every change reviewable,
please follow these rules. (If you use an AI coding agent, it reads
[AGENTS.md](AGENTS.md), which says the same thing more strictly.)

## 1. Ask before anything big

Open an issue with a short proposal **before** you write code, and wait for the
maintainer's (santarl's) reply. Do this for any change that:

- adds or changes anything the user sees or taps (screens, theme, settings,
  widgets, notifications)
- changes a default, a preference or existing behaviour
- adds a permission, a file/class, a library or an asset
- refactors, renames or reformats existing code
- touches the build, workflows, scraper or `data` branch
- is more than roughly 100 changed lines or more than 3 files

Typo fixes and obvious few-line bug fixes do not need an issue.

A big PR that lands without a conversation first is very hard to review, and
may be closed even if the work is good. Asking first protects your time.

## 2. Only add, never remove

New work must be additive. Do not remove or replace existing features,
settings, permissions, buttons or defaults. If you want different behaviour,
add it as an option and leave the current behaviour as the default. Removing
something needs the maintainer's approval first.

## 3. Tiny atomic commits

- One logical change per commit, small enough to read in a minute.
- Each commit builds on its own, with a clear imperative message.
- Do not mix refactoring, formatting, comments and behaviour.
- Do not reformat code you were not asked to touch, and do not delete existing
  comments.
- Do not squash everything into one commit.

## 4. Say everything you changed

Describe every change in the commit message and the PR, including the small
ones: colours, icons, strings, renames, notification names, defaults,
permissions. An unmentioned change is treated as a defect, whatever the
reason, and will be reverted. Do not bundle unrelated changes; if you spot
something else worth changing, give it its own commit and say so. Read your
own diff before you push.

## 5. Keep it small

The APK is a few tens of KB. Use what Android and Java already provide instead
of rewriting it, and do not add libraries, fonts or images. If your change
makes the APK bigger, say by how much in the PR.

## 6. Opening the PR

- Branch from and target **`staging`**, not `main`. The maintainer promotes
  `staging` to `main`.
- Tick "Allow edits from maintainers". The maintainer may split or reorder your
  commits; your authorship is always kept and credited.
- Say what you tested. A build from Actions -> "test build" gives a
  side-by-side APK you can try. Do not claim something works if you did not run it.
- Fill in the PR template.

Thank you. Contributions that follow this flow are merged quickly.
