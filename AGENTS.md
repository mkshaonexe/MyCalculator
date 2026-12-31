# Project Rules — MyCalculator

## Mandatory Auto-Commit & Auto-Push on Any Change

This rule applies to **every** task that creates, edits, renames, or deletes any file in this project (`MyCalculator-main`). A task with file changes is **not done** until its changes are committed and pushed to Git.

> Read-only tasks (questions, analysis, reviews with no file changes) do not require a commit or push.

### Required Workflow (After Making Any File Changes)

1. **Verify repository and remote state**
   - Run `git status -sb`, `git branch --show-current`, and `git remote -v`.
   - If this folder is **not** a Git repository yet or has **no** remote configured, stop before marking the task done, clearly inform the user what is missing, and do **not** invent a remote URL.

2. **Check diff and avoid unsafe files**
   - Review `git status` and `git diff` (and `git diff --cached` if needed).
   - Respect `.gitignore` and never commit secrets, API keys, credentials, `.env` files, `local.properties`, keystores (`*.jks`, `*.keystore`), or build/cache outputs (`.gradle/`, `build/`, `.kotlin/`, `.DS_Store`).
   - Stage only files belonging to the task (`git add <paths>`, or `git add -A` only after confirming no unwanted/untracked sensitive files exist).

3. **Commit with a clear message**
   - Never bypass hooks (`--no-verify`).
   - Use a concise Conventional Commit message describing the change, e.g.:
     - `feat: add scientific mode toggle`
     - `fix: handle division by zero display`
     - `docs: update project rules`
     - `chore: update gradle configuration`
   - Run `git commit -m "<type>: <concise summary>"`.

4. **Push to the remote repository**
   - Push the current branch (`git push`, or `git push -u origin <branch>` if the branch has no upstream yet).
   - **Never** force-push (`--force` or `--force-with-lease`).
   - If the push fails (authentication error, network issue, non-fast-forward conflict, protected branch, etc.), report the exact error clearly and leave the task **incomplete** until resolved.

5. **Confirm and report before marking done**
   - Confirm with `git status -sb` and `git log -1 --oneline` that the commit is created and pushed cleanly.
   - Include the **branch**, **commit hash**, **commit message**, and **push result** in the final response.
