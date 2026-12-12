---
name: droidlab-agent-handoff
description: Use when starting a DroidLab session in a worktree, switching between Codex, Antigravity, and OpenCode, or updating docs/PROGRESS.md and docs/HANDOFF.md.
---

# DroidLab Agent Handoff

## Overview

DroidLab coordinates work across **Codex** (primary implementation), **Antigravity** (independent verification, tooling, UI refinement, targeted fixes), and **OpenCode** (auxiliary work). Strict worktree and documentation discipline prevents clobbering uncommitted progress.

**REQUIRED SUB-SKILL:** Use `using-git-worktrees` when verifying worktree isolation, and `finishing-a-development-branch` / `verification-before-completion` before handoff.

## Session Start Protocol

1. Check `git status` and `git worktree list` before editing anything.
2. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, `docs/HANDOFF.md`, and recent entries in `docs/PROGRESS.md`.
3. Confirm you are in your assigned isolated worktree and branch. **Never modify, reset, or clean another agent's active working tree.**

## Branch & Ownership Rules

- `main`: verified release checkpoints only.
- `develop`: verified integration checkpoint; branch feature/tooling work from `develop`.
- Never commit or push without explicit owner approval.
- Keep `.local/`, APKs, databases, signing keys, credentials, and device serials out of Git.

## Required Handoff Updates

Before ending a session, update `docs/PROGRESS.md` (date, scope, exact commands, observed results, blockers, next steps) and `docs/HANDOFF.md` when branch, release, or issue state changes. Report exact file paths, symbol names, command outputs, and unverified gaps honestly.
