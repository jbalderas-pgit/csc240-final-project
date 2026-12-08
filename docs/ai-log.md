# AI log

One entry each time you use an AI tool (including Claude Code) for this project. If you did not use AI, delete everything below and write only "I did not use AI." Two or three lines per entry is enough.

| Date | Tool | What I asked | What I checked it against (doc page, ran code) | What I kept / changed / rejected |
|---|---|---|---|---|
| Dec 1 | Claude Code (`/setup-repo`) | Set up Git and publish the repo to GitHub | Checked the repo exists and is public on github.com | Kept. Claude set a GitHub no-reply email for this repo so my Gmail isn't public |
| Dec 1 | Claude Code (`/grill-me`) | Help me choose a scenario and three candidate languages | Reread the Ticket Sales rules in `docs/reference/scenarios.md` | I chose Scenario 3 and Go, C# and Kotlin myself. Claude asked questions and pointed out rules I'd missed (all-or-nothing, end-of-rush checks, 100 repeat runs) |
| Dec 8 | Claude Code (`/learning-map`, Kotlin) | Coach me through the Kotlin learning map, step by step | Kotlin docs on kotlinlang.org (basic syntax, null safety, equality, inheritance, shared mutable state), JetBrains blog and FAQ for history; ran Hello World in the Kotlin Playground | I wrote all answers. Claude asked questions and flagged problems: quotes and claims I hadn't checked yet, `?:` (Elvis) as a false friend, and that one clean run of a race test proves nothing. Still unverified: `"5" + 1` output, `kotlinc` commands, Mutex non-reentrant, actors section |
| Dec 8 | Claude Code (`/learning-map`, Go) | Coach me through the Go learning map, step by step | Go Tour, Go FAQ, Getting Started, `cmd/go` and `sync` docs, race detector article, Pike's 2012 "Go at Google" talk, Oracle Java switch tutorial | I wrote all answers. Claude flagged claims I hadn't checked yet (method-signature breakage, O(1) maps, GC/latency, Java JIT path), case studies as weak performance evidence, struct copying as a false friend (a copied `sync.Mutex`), and `-race` slowing benchmarks. Still unverified: `go run .`, `needInt(Big)` error, the value-receiver program and its `go vet` output |

## One thing the AI got wrong (or that I confirmed it got right)
Claude said three reference files (`scenarios.md`, `project-rubric.md` and `using-ai-on-this-project.md`) were missing. It then found them when it made the first commit, and admitted its earlier folder listing had been cut off. They were there the whole time.
