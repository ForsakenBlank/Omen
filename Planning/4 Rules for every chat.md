# Rules for every chat

## Start

1. The prompt names the branch holding the previous phase. Fetch it and merge it into your own branch before anything else. New chats start from `main`, which may not have the newest work.
2. Read `1 Features.md` (the features of your phase in full), `2 Architecture.md`, your phase in `3 Roadmap.md`, `6 API notes.md` and `7 Progress.md`. Look at the existing code before writing.
3. The folder `Homebase Features` has videos and pictures that gave ideas. Only open it when your prompt says so.
4. The `Archive` folder is for looking things up. When you change something from 1.0.0, search `Archive/1.0.0/7 Progress.md` for it first, because the decisions and known limits are in there. Phase numbers in code comments and in the older parts of `6 API notes.md` mean the phases of 1.0.0.
5. If a finished phase is missing from the code, stop and say so.

## While coding

- Build every feature listed for the phase, completely, with all the shared extras. No stubs and no "coming later" text, except where the roadmap says a part belongs to a later phase.
- Build only this phase. Do not add features that are not in `1 Features.md`.
- `1 Features.md` wins over the other files. If something in it cannot be done as written, build the closest version that works, write down why in `7 Progress.md`, and tell the user.
- Use the framework. If it is missing something, extend it there and not inside one feature.
- Check class and method names against the real 1.21.11 code. Do not guess from older versions. `6 API notes.md` explains how.
- Vanilla sounds only. No new blocks, items, entities or synced registries.
- A world, a `client.json` and a preset from an older version must always load. Raise `Handshake.PROTOCOL` when a payload changes.
- There are other mods and plugins with ideas from the Unstable SMP. Do not copy their code. Most of them do not allow it.
- Do not weaken a server side check to make something easier.
- A chest or double chest screen with items as buttons is always built on the one class for it (UI-18, see "Chest menus" in `2 Architecture.md`). A left or right click only opens, changes or does something, and no click, key or drag may ever give the player the item. Never put a button item in a normal container.
- No em dashes in code, comments, UI text, docs or commits.

## Checking

- Do not write tests, start the game or run a server. The user does all testing.
- Do make sure it compiles, because the user needs a jar. Push to your branch and use the GitHub Actions build as the real check. Every push builds. Find the run with `gh api repos/ForsakenBlank/Omen/actions/runs`, read its log with `gh api repos/ForsakenBlank/Omen/actions/jobs/<job id>/logs`, and fix any errors. Local builds in the cloud are optional and can fail for network reasons (see `6 API notes.md`). If no build can be read, say plainly that it is not confirmed.
- Read your finished code once against each feature's description before finishing.

## Finish

1. Update `7 Progress.md`: tick the phase, list anything that differs from the plan, and list anything the user should know.
2. Add useful discoveries to `6 API notes.md`.
3. Commit and push to your branch. Do not open a pull request unless asked.
4. In chat, keep it short:
   - What was built and whether it compiles.
   - Where to get the jar, and the "Try in game" list for the phase from `3 Roadmap.md`.
   - The next prompt from `5 Prompts.md` in one code block, ready to copy, with its model and effort lines. Replace `PREVIOUS_BRANCH` with the name of the branch you pushed. Copy the rest exactly, including the part at the bottom that tells the next chat to do the same.
5. If the user then reports bugs, fix them in the same chat, push, and paste the next prompt again.
