#!/bin/bash
# Builds Z3 from source as one WebAssembly file a JVM WebAssembly runtime can load.
# Run inside the emscripten/emsdk container with this folder mounted at /work:
#   docker run --rm -v "$PWD":/work emscripten/emsdk:latest /work/build.sh
# The library takes about fifteen minutes on eight cores.
set -ex
cd /work
if [ ! -d z3 ]; then git clone --depth 1 --branch z3-5.4.1 https://github.com/Z3Prover/z3.git; fi
mkdir -p z3/build-wasm && cd z3/build-wasm
# Single-threaded, with WebAssembly's own exceptions instead of the JavaScript ones.
emcmake cmake .. -DCMAKE_BUILD_TYPE=Release -DZ3_BUILD_LIBZ3_SHARED=OFF -DZ3_SINGLE_THREADED=ON \
  -DZ3_BUILD_EXECUTABLE=OFF -DZ3_BUILD_TEST_EXECUTABLES=OFF -DZ3_ENABLE_EXAMPLE_TARGETS=OFF \
  -DCMAKE_CXX_FLAGS="-fwasm-exceptions" -DCMAKE_C_FLAGS="-fwasm-exceptions"
emmake make -j8 libz3
cd /work
emcc -O2 -fwasm-exceptions -c wrapper.c -Iz3/src/api -o wrapper.o
# The link must be done by em++, or the C++ runtime is left out.
em++ -O2 -fwasm-exceptions wrapper.o z3/build-wasm/libz3.a \
  -sSTANDALONE_WASM --no-entry -sALLOW_MEMORY_GROWTH -sINITIAL_MEMORY=64MB -sSTACK_SIZE=8MB \
  -o z3-standalone.wasm
# z3-standalone.wasm uses the older form of exceptions (the `try` instruction), which Node reads.
# Chicory and Endive read only the standard form, so Binaryen converts it. Passing -all here
# also switches on an import encoding the JVM runtimes cannot parse, so the features are listed.
/emsdk/upstream/bin/wasm-opt --enable-exception-handling --enable-reference-types --enable-bulk-memory \
  --enable-bulk-memory-opt --enable-nontrapping-float-to-int --enable-sign-ext --enable-mutable-globals \
  --enable-multivalue --enable-call-indirect-overlong --translate-to-exnref \
  z3-standalone.wasm -o z3-exnref.wasm
ls -la z3-standalone.wasm z3-exnref.wasm
