package dev.southside.netease;

import dev.southside.Southside;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Serializes SDK operations without sending control messages over a socket. */
public final class NelService {
    private static final NelService INSTANCE = new NelService();
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "NEL-SDK");
        thread.setDaemon(true);
        return thread;
    });
    private NelRuntime runtime;
    private volatile boolean stopped;
    private Consumer<String> progress = ignored -> { };

    private NelService() {
        worker.scheduleWithFixedDelay(() -> {
            if (runtime != null) {
                try { runtime.maintain(); }
                catch (RuntimeException error) { Southside.LOGGER.warn("NEL session maintenance failed", error); }
            }
        }, 1, 1, TimeUnit.MINUTES);
    }

    public static NelService getInstance() { return INSTANCE; }

    @FunctionalInterface public interface Operation<T> { T run(NelRuntime runtime) throws Exception; }

    public <T> CompletableFuture<T> submit(Operation<T> operation) { return submit(operation, ignored -> { }); }

    public <T> CompletableFuture<T> submit(Operation<T> operation, Consumer<String> updates) {
        var result = new CompletableFuture<T>();
        if (stopped) return CompletableFuture.failedFuture(new IOException("NEL 已关闭"));
        try {
            worker.execute(() -> {
                progress = updates;
                try {
                    if (stopped) throw new IOException("NEL 已关闭");
                    if (runtime == null) runtime = new NelRuntime(Southside.DIRECTORY.toPath().resolve("nel"), message -> progress.accept(message));
                    result.complete(operation.run(runtime));
                } catch (Exception | LinkageError error) { result.completeExceptionally(error); }
                finally { progress = ignored -> { }; }
            });
        } catch (RejectedExecutionException error) { result.completeExceptionally(error); }
        return result;
    }

    public synchronized void shutdown() {
        if (stopped) return;
        stopped = true;
        worker.execute(() -> { if (runtime != null) { runtime.close(); runtime = null; } });
        worker.shutdown();
    }
}
