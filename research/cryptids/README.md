# Cryptid research

One file per creature, named for its id in the game (`dover-demon.md` for `"dover-demon"`). Each starts with front matter:

```markdown
---
id: dover-demon
name: Dover Demon
states: [MA]
status: added      # candidate | added | rejected
fit: strong        # candidates only: strong | possible
aliases: [Big Bird] # optional: other names it goes by in the game
---
```

- **candidate**: an idea worth adding. `fit` says how good a pick it is.
- **added**: in the game. Its traits, cases, rig and lure live in the code, and `just preview <id>` shows them, so they aren't copied here.
- **rejected**: left out on purpose. Say why, so it isn't proposed again.

The body has `## Reports` (what witnesses described), `## Sources` (originals where we have them, and say when a source is only secondary), and `## Notes for the game` or `## Why not`. For a creature that's been added, Reports holds its field-guide entry and lore as they stood when the file was made. Check the original sources before writing case text.

A candidate can also have a `## Website` section, before the notes: a short public write-up that becomes its page in the website's Cryptipedia. Without one it gets no page. Keep game notes, unverified claims and the names of living witnesses out of it, and run `just cryptipedia` after changing one. Once a creature is in the game its page uses the field guide and lore instead.

`just cryptid-ideas` lists them by status. `just cryptid-ideas candidate` lists only the candidates. It also checks that every `added` id is a suspect in the game, that no candidate or rejected one already is, and that every cryptid in the game has a file. The ordinary animals behind false reports don't need one.
