# AI log

One entry each time you use an AI tool (including Claude Code) for this project. If you did not use AI, delete everything below and write only "I did not use AI." Two or three lines per entry is enough.

| Date | Tool | What I asked | What I checked it against (doc page, ran code) | What I kept / changed / rejected |
|---|---|---|---|---|
| Dec 1 | Claude Code (`/setup-repo`) | Set up Git and publish the repo to GitHub | Checked the repo exists and is public on github.com | Kept. Claude set a GitHub no-reply email for this repo so my Gmail isn't public |
| Dec 1 | Claude Code (`/grill-me`) | Help me choose a scenario and three candidate languages | Reread the Ticket Sales rules in `docs/reference/scenarios.md` | I chose Scenario 3 and Go, C# and Kotlin myself. Claude asked questions and pointed out rules I'd missed (all-or-nothing, end-of-rush checks, 100 repeat runs) |

## One thing the AI got wrong (or that I confirmed it got right)
Claude said three reference files (`scenarios.md`, `project-rubric.md` and `using-ai-on-this-project.md`) were missing. It then found them when it made the first commit, and admitted its earlier folder listing had been cut off. They were there the whole time.
