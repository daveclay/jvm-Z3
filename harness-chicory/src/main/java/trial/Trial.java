package trial;

import com.dylibso.chicory.compiler.MachineFactoryCompiler;
import com.dylibso.chicory.runtime.ByteArrayMemory;
import com.dylibso.chicory.runtime.HostFunction;
import com.dylibso.chicory.runtime.ImportFunction;
import com.dylibso.chicory.runtime.ImportMemory;
import com.dylibso.chicory.runtime.ImportValues;
import com.dylibso.chicory.runtime.Instance;
import com.dylibso.chicory.runtime.Memory;
import com.dylibso.chicory.wasi.WasiOptions;
import com.dylibso.chicory.wasi.WasiPreview1;
import com.dylibso.chicory.wasm.Parser;
import com.dylibso.chicory.wasm.WasmModule;
import com.dylibso.chicory.wasm.types.ExternalType;
import com.dylibso.chicory.wasm.types.FunctionImport;
import com.dylibso.chicory.wasm.types.Import;
import com.dylibso.chicory.wasm.types.MemoryImport;
import com.dylibso.chicory.wasm.types.MemoryLimits;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Loads a Z3 WebAssembly file on the JVM through Chicory and hands it SMT-LIB text. */
public class Trial {

    public static void main(String[] arguments) throws Exception {
        String machineKind = arguments[0];
        Path wasmFile = Path.of(arguments[1]);

        long parseStart = System.nanoTime();
        WasmModule module = Parser.parse(wasmFile);
        report("parsed the file", parseStart);

        long instantiateStart = System.nanoTime();
        Instance instance = instantiate(module, machineKind);
        report("instantiated with the " + machineKind + " machine", instantiateStart);

        if (exportNames(instance).contains("_initialize")) {
            long initializeStart = System.nanoTime();
            instance.export("_initialize").apply();
            report("ran _initialize", initializeStart);
        }

        for (int argumentIndex = 2; argumentIndex < arguments.length; argumentIndex++) {
            Path smtFile = Path.of(arguments[argumentIndex]);
            String commands = Files.readString(smtFile);
            for (int repetition = 1; repetition <= 3; repetition++) {
                long evalStart = System.nanoTime();
                String answer = evaluate(instance, commands);
                report(smtFile.getFileName() + " run " + repetition + " answered [" + answer.strip().replace("\n", " | ") + "]", evalStart);
            }
        }
    }

    private static Instance instantiate(WasmModule module, String machineKind) {
        WasiPreview1 wasi = WasiPreview1.builder().withOptions(WasiOptions.builder().inheritSystem().build()).build();
        List<ImportFunction> functions = new ArrayList<>();
        Set<String> providedNames = new HashSet<>();
        for (HostFunction wasiFunction : wasi.toHostFunctions()) {
            functions.add(wasiFunction);
            providedNames.add(wasiFunction.module() + "." + wasiFunction.name());
        }
        ImportValues.Builder imports = ImportValues.builder();
        int stubbedCount = 0;
        for (int importIndex = 0; importIndex < module.importSection().importCount(); importIndex++) {
            Import declaredImport = module.importSection().getImport(importIndex);
            String qualifiedName = declaredImport.module() + "." + declaredImport.name();
            if (declaredImport.importType() == ExternalType.FUNCTION && !providedNames.contains(qualifiedName)) {
                functions.add(stubThatFails(module, (FunctionImport) declaredImport, qualifiedName));
                stubbedCount++;
            }
            if (declaredImport.importType() == ExternalType.MEMORY) {
                MemoryLimits limits = ((MemoryImport) declaredImport).limits();
                System.out.println("the file imports its memory: " + limits.initialPages() + " pages of 64 KiB at start, "
                        + limits.maximumPages() + " at most, shared between threads: " + limits.shared());
                imports.addMemory(new ImportMemory(declaredImport.module(), declaredImport.name(), new ByteArrayMemory(limits)));
            }
        }
        System.out.println("imports the host does not provide, replaced by a stub that fails when called: " + stubbedCount);
        imports.withFunctions(functions);
        Instance.Builder builder = Instance.builder(module).withImportValues(imports.build());
        if (machineKind.equals("compiled")) {
            builder.withMachineFactory(MachineFactoryCompiler.compile(module));
        }
        return builder.build();
    }

    private static HostFunction stubThatFails(WasmModule module, FunctionImport declaredImport, String qualifiedName) {
        return new HostFunction(declaredImport.module(), declaredImport.name(),
                module.typeSection().getType(declaredImport.typeIndex()),
                (callingInstance, callArguments) -> {
                    if (qualifiedName.equals("env.emscripten_notify_memory_growth")) {
                        return null;
                    }
                    throw new UnsupportedOperationException("the file called " + qualifiedName + ", which this host does not provide");
                });
    }

    private static Set<String> exportNames(Instance instance) {
        Set<String> names = new HashSet<>();
        for (int exportIndex = 0; exportIndex < instance.module().exportSection().exportCount(); exportIndex++) {
            names.add(instance.module().exportSection().getExport(exportIndex).name());
        }
        return names;
    }

    private static String evaluate(Instance instance, String commands) {
        Memory memory = instance.memory();
        byte[] commandBytes = (commands + "\0").getBytes(StandardCharsets.UTF_8);
        int commandAddress = (int) instance.export("z3_alloc").apply(commandBytes.length)[0];
        memory.write(commandAddress, commandBytes);
        int answerAddress = (int) instance.export("z3_eval").apply(commandAddress)[0];
        instance.export("z3_free").apply(commandAddress);
        return memory.readCString(answerAddress);
    }

    private static void report(String what, long startNanos) {
        System.out.printf("%8d ms  %s%n", (System.nanoTime() - startNanos) / 1_000_000, what);
    }
}
