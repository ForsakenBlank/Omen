# Omen planning

Omen is a server management, ability and event tool mod for Minecraft 1.21.11 on Fabric. One jar, used on the server, on players' games and in singleplayer.

Version 1.0.0 is finished. Update 1.1.0 is planned in 17 phases: super weapons, the Null army, new abilities, shops, sessions, an event builder, a skill tree with its own creator, and more.

## Files

| File | What it is |
| --- | --- |
| `ServerManagement MC mod.md` | The original notes. Never edit it. |
| `1 Features.md` | Every feature in the mod, each with an ID and full behaviour. New ones are at the bottom with their phase. This is the source of truth. |
| `2 Architecture.md` | How the code is built: packages, permissions, settings, saving, networking, UI. |
| `3 Roadmap.md` | The 17 phases of 1.1.0 (phase 8 has five parts), what each one delivers, and what to try in game afterwards. |
| `4 Rules for every chat.md` | Rules every coding chat follows, including how to finish and hand over. |
| `5 Prompts.md` | One ready to paste prompt per phase or part, with model and effort level. |
| `6 API notes.md` | Things learned about the 1.21.11 code. Every chat adds to it. |
| `7 Progress.md` | What is finished, and what was changed from the plan. |
| `8 Next update checklist.md` | New ideas for the update after 1.1.0. Tick whenever you like. |
| `9 Super weapon checklist.md` | More super weapons and Null ideas for this update. Phase 8 builds what is ticked. |
| `10 Homebase checklist.md` | Ideas from the Homebase videos and pictures, for this update. Phase 8 part 5 builds what is ticked. |
| `Homebase Features/` | The two video texts and three pictures those ideas come from. Only for looking things up. |
| `Archive/1.0.0/` | Roadmap, prompts, progress and the ticked checklist from 1.0.0. |

## How to work through it

1. Open a new chat on this repo, pick the model and effort level written at the top of the prompt, and paste the prompt.
2. The chat codes that phase, pushes it, and pastes the next prompt at the end.
3. Download the jar from the Actions tab on GitHub (open the newest run, then Artifacts) and test it yourself.
4. If something is broken, tell that same chat before moving on.
5. Phase 8 has five parts, made from what is ticked in `9 Super weapon checklist.md` and `10 Homebase checklist.md`. More can still be ticked there before a part starts.
6. After phase 17, tick what you want in `8 Next update checklist.md` and paste the last prompt in `5 Prompts.md`. It plans the next update the same way.

**Ticking on GitHub:** always do it on the branch that is named in the next prompt, after the last chat is done and before you send that prompt. Ticks on any other branch are not seen.

## Decisions already made

| Topic | Decision |
| --- | --- |
| Number of mods | One jar for server, client and singleplayer. |
| Who needs it | A server setting picks "Everyone needs Omen" or "Optional". In Optional, players without it can join, and anything that needs the client part is refused with a clear message. |
| New blocks, items, entities | None. This is what lets players without the mod join. Super weapons and ability items are vanilla items with hidden data. |
| Owner | Hardcoded by account UUID, not username. The singleplayer host and the server console also count as owner. |
| Void chest | 54 slots a page, 20 pages by default, 30 at most. |
| Ender Chest | Up to a double chest (54 slots). |
| Chest screens | When a screen is a chest with items as buttons, a click only does what the button is for. Nobody can take an item out of it, in any way (UI-18). |
| Sounds | Vanilla Minecraft sounds only. |
| Bots | Carpet, bundled inside the Omen jar so it is still one file. Null members are bots too. |
| Black skin of null members | Built into Omen. Players without Omen need the name of a real account with a black skin in the settings. |
| Testing | You test. Chats only make sure the code compiles. |
