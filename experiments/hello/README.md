# Hello (Kotlin setup check)

The smallest Kotlin program: it prints one line. It shows the compiler and Java runtime are installed and working.

## What I installed (macOS)
- `brew install kotlin`: Kotlin 2.5.0 (`kotlinc`). Homebrew also installed `openjdk` 27 as a required dependency.
- A JDK was already installed (`java -version` reports Java 26), and it runs the jar.

## How to run
From this folder:

```bash
kotlinc hello.kt -include-runtime -d hello.jar
java -jar hello.jar
```

Expected output:

```text
Hello from Kotlin!
```

`-d hello.jar` writes the compiled output into a jar. `-include-runtime` puts the Kotlin standard library in that jar so `java -jar` can run it on its own.
`hello.jar` is build output and is ignored by `.gitignore`.

Source: https://kotlinlang.org/docs/command-line.html
