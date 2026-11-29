# Z3 on a plain JVM

A trial run on 2026-11-29: can the Z3 solver run on the JVM with no native library, by compiling
Z3's own C++ source to WebAssembly and loading that file with a WebAssembly runtime written in Java?

It can. This folder holds everything needed to repeat it. Nothing here is finished work.

## What was found

- **Z3's published WebAssembly build does not load on the JVM.** The file in the `z3-solver` package
  on npm (5.4.1) is made for a browser or Node.js. It imports a fixed memory of 32,768 pages (2 GiB)
  shared between threads, which is one byte more than a Java array can hold, and Chicory fails on it
  (`results/chicory-published-build.log`). It also imports about ninety functions from JavaScript,
  including all of its exception handling. `scripts/wasminfo.py` lists a file's imports.
- **Z3 built from source does load.** `build/build.sh` builds Z3 5.4.1 single-threaded, with growable
  memory and WebAssembly's own exceptions, behind `build/wrapper.c`, which exports four functions:
  `z3_eval` takes SMT-LIB text and returns Z3's printed answer, `z3_reset` drops the context, and
  `z3_alloc` and `z3_free` manage the text's memory. The result imports eight WASI functions and one
  notification, and nothing else.
- **Two files come out of the build.** `z3-standalone.wasm` (17.8 MB) uses the older form of
  exceptions, which Node.js reads. `z3-exnref.wasm` (18.7 MB, 5.7 MB compressed) uses the standard
  form, which the JVM runtimes read. Each runtime refuses the other file.
- **Chicory 1.7.5 runs it interpreted and cannot compile it.** Its compiler to JVM bytecode fails
  inside ASM on one function (`results/chicory-compiler-crash.log`).
- **Endive 1.3.0, Chicory's successor, compiles it.** Four functions fall back to the interpreter.
- **Every answer matched the native Z3.**

## Timings

Measured on an Apple M-series laptop with 12 cores, Java 22. The native Z3 is Homebrew's 4.16.0 and
the build here is 5.4.1, so the native column is a rough guide, not a like-for-like comparison.

| | Native Z3 | `z3-standalone.wasm` on Node.js 24 | `z3-exnref.wasm` on Endive 1.3.0, compiled | on Chicory 1.7.5, interpreted |
|---|---|---|---|---|
| Load before the first answer | about 35 ms | 39 ms | about 35 s | about 4 s |
| Four small formulas, each, once warm | under 5 ms | 0 to 1 ms | 1 to 9 ms | 5 to 26 ms |
| 24 queens (`smt/5-queens.smt2`) | 1.25 s | 0.14 to 0.96 s | 11 to 19 s | not run |
| 10 pigeons in 9 holes (`smt/6-pigeonhole.smt2`) | 7.8 s | 6 s | 53 to 100 s | not run |

The logs are in `results/`. On the JVM the load time is spent parsing the file (about 4 s) and
turning it into bytecode (about 31 s).

## What was not tried

- Turning the file into JVM bytecode once, at build time, so that nothing is compiled at load. Both
  runtimes offer this, and it is how `sqlite4j` ships SQLite.
- Any Z3 feature beyond the six formulas in `smt/`: no text reasoning, no optimization, no timeouts
  or resource limits, no use of the C API beyond evaluating SMT-LIB text.
- More than one solver instance, or memory use over a long run.
- Why the compiled code is about ten times slower than native on heavy problems.

## How to repeat it

Build the two files (about fifteen minutes, needs Docker):

```
cd build
docker run --rm -v "$PWD":/work emscripten/emsdk:latest /work/build.sh
```

Run on the JVM. The harnesses are plain Gradle projects with no wrapper of their own, so use any
Gradle 8 or later. The first argument is `compiled` or `interpreted`, then the file, then the formulas:

```
cd harness-endive
gradle run --args="compiled ../build/z3-exnref.wasm ../smt/1-exclusive-comparisons.smt2"
```

Run on Node.js:

```
node --no-warnings --stack-size=60000 scripts/node-run.mjs build/z3-standalone.wasm smt/*.smt2
```

## What is in this folder

- `build/`: the build script and the C wrapper.
- `wasm/`: the two files built on 2026-11-29. Listed in `.gitignore`, since they are 36 MB and the
  build script makes them again.
- `harness-endive/`, `harness-chicory/`: the same Java program against each runtime.
- `smt/`: six formulas. The first four are the size a spec validator would ask. The last two are
  heavy on purpose, for timing.
- `scripts/`: the import lister and the Node.js runner.
- `results/`: the logs the table above is read from.
