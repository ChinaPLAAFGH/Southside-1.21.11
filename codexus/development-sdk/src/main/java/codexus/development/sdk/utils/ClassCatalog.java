package codexus.development.sdk.utils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;

/** Class discovery uses an index whose names are rewritten during release obfuscation. */
public final class ClassCatalog {
    private static final String INDEX = "META-INF/codexus/classes";
    private ClassCatalog() { }

    public static List<Class<?>> classPathClasses() {
        ClassLoader loader = ClassCatalog.class.getClassLoader();
        Set<Class<?>> result = new LinkedHashSet<>();
        try {
            var indexes = loader.getResources(INDEX);
            boolean indexed = indexes.hasMoreElements();
            while (indexes.hasMoreElements()) {
                try (InputStream stream = indexes.nextElement().openStream()) {
                    result.addAll(readIndex(stream, loader));
                }
            }
            if (indexed) return List.copyOf(result);
        } catch (IOException error) { throw new UncheckedIOException("Cannot read Codexus class index", error); }
        // Compatibility with externally supplied, unindexed Java plugins.
        for (String element : System.getProperty("java.class.path").split(File.pathSeparator))
            result.addAll(scan(Path.of(element), loader, true));
        return List.copyOf(result);
    }

    public static List<Class<?>> classes(Path source, ClassLoader loader) {
        return scan(source, loader, false);
    }

    private static List<Class<?>> readIndex(InputStream stream, ClassLoader loader) throws IOException {
        List<Class<?>> result = new ArrayList<>();
        for (String line : new String(stream.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
            String name = line.strip();
            if (name.isEmpty() || name.startsWith("#")) continue;
            try { result.add(Class.forName(name, false, loader)); }
            catch (ClassNotFoundException | LinkageError error) {
                throw new IllegalStateException("Indexed Codexus class cannot be loaded: " + name, error);
            }
        }
        return result;
    }

    private static List<Class<?>> scan(Path source, ClassLoader loader, boolean codexusOnly) {
        List<String> names = new ArrayList<>();
        try {
            if (Files.isDirectory(source)) {
                Path index = source.resolve(INDEX);
                if (Files.isRegularFile(index)) {
                    try (InputStream stream = Files.newInputStream(index)) { return readIndex(stream, loader); }
                }
                try (var files = Files.walk(source)) {
                    files.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".class"))
                            .forEach(path -> names.add(source.relativize(path).toString().replace('\\', '/')));
                }
            } else if (source.toString().endsWith(".jar") || source.toString().endsWith(".ug")) {
                try (JarFile jar = new JarFile(source.toFile())) {
                    var index = jar.getJarEntry(INDEX);
                    if (index != null) {
                        try (InputStream stream = jar.getInputStream(index)) { return readIndex(stream, loader); }
                    }
                    jar.stream().filter(entry -> entry.getSize() > 0).map(entry -> entry.getName())
                            .map(name -> name.endsWith(".class/") ? name.substring(0, name.length() - 1) : name)
                            .filter(name -> name.endsWith(".class") && !name.startsWith("META-INF/"))
                            .forEach(names::add);
                }
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
        List<Class<?>> result = new ArrayList<>();
        for (String entry : names) {
            String name = entry.substring(0, entry.length() - 6).replace('/', '.');
            if (name.endsWith("module-info") || name.endsWith("package-info") || codexusOnly && !name.startsWith("codexus.")) continue;
            try { result.add(Class.forName(name, false, loader)); }
            catch (ClassNotFoundException | LinkageError ignored) { }
        }
        return result;
    }
}
