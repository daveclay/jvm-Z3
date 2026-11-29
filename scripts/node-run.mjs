import { readFileSync } from 'node:fs';
import { WASI } from 'node:wasi';
const [wasmPath, ...smtPaths] = process.argv.slice(2);
const wasi = new WASI({ version: 'preview1' });
const startCompile = performance.now();
const module = await WebAssembly.compile(readFileSync(wasmPath));
const instance = await WebAssembly.instantiate(module, { wasi_snapshot_preview1: wasi.wasiImport, env: { emscripten_notify_memory_growth() {} } });
wasi.initialize(instance);
console.log(Math.round(performance.now() - startCompile), 'ms  compiled and initialized');
const { z3_alloc, z3_eval, z3_free, memory } = instance.exports;
for (const smtPath of smtPaths) {
  const commandBytes = Buffer.from(readFileSync(smtPath, 'utf8') + '\0');
  for (let repetition = 1; repetition <= 3; repetition++) {
    const start = performance.now();
    const address = z3_alloc(commandBytes.length);
    new Uint8Array(memory.buffer).set(commandBytes, address);
    const answerAddress = z3_eval(address);
    z3_free(address);
    const bytes = new Uint8Array(memory.buffer);
    let end = answerAddress; while (bytes[end] !== 0) end++;
    const answer = Buffer.from(bytes.subarray(answerAddress, end)).toString().trim().split('\n')[0];
    console.log(Math.round(performance.now() - start), 'ms ', smtPath.split('/').pop(), 'run', repetition, answer);
  }
}
