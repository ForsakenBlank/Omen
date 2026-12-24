# Omen planning

Omen is a server management, ability and event tool mod for Minecraft 1.21.11 on Fabric. One jar, used on the server, on players' games and in singleplayer.

## Files

| File | What it is |
| --- | --- |
| `ServerManagement MC mod.md` | The original notes. Never edit it. |
| `1 Features.md` | Every feature in the mod, each with an ID, full behaviour and its phase. This is the source of truth. |
| `2 Architecture.md` | How the code is built: packages, permissions, settings, saving, networking, UI. |
| `3 Roadmap.md` | The 16 phases, what each one delivers, and what to try in game afterwards. |
| `4 Rules for every chat.md` | Rules every coding chat follows, including how to finish and hand over. |
| `5 Prompts.md` | One ready to paste prompt per phase, with model and effort level. |
| `6 API notes.md` | Things learned about the 1.21.11 code. Every chat adds to it. |
| `7 Progress.md` | What is finished, and what was changed from the plan. |
| `8 Next update checklist.md` | New ideas for the update after 1.0.0. Tick whenever you like. |

## How to work through it

1. Open a new chat on this repo, pick the model and effort level written at the top of the prompt, and paste the prompt.
2. The chat codes that phase, pushes it, and pastes the next prompt at the end.
3. Download the jar from the Actions tab on GitHub (open the newest run, then Artifacts) and test it yourself.
4. If something is broken, tell that same chat before moving on.
5. After phase 16, tick what you want in `8 Next update checklist.md` and paste the last prompt in `5 Prompts.md`. It plans the next update the same way.

## Decisions already made

| Topic | Decision |
| --- | --- |
| Number of mods | One jar for server, client and singleplayer. |
| Who needs it | A server setting picks "Everyone needs Omen" or "Optional". In Optional, players without it can join, and anything that needs the client part is refused with a clear message. |
| New blocks, items, entities | None. This is what lets players without the mod join. |
| Owner | Hardcoded by account UUID, not username. The singleplayer host and the server console also count as owner. |
| Void chest | 54 slots a page, 20 pages by default, 30 at most. |
| Ender Chest | Up to a double chest (54 slots). |
| Sounds | Vanilla Minecraft sounds only. |
| Bots | Carpet, bundled inside the Omen jar so it is still one file. |
| Testing | You test. Chats only make sure the code compiles. |
