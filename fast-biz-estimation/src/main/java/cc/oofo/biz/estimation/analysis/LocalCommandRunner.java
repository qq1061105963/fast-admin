package cc.oofo.biz.estimation.analysis;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@FunctionalInterface
interface LocalCommandRunner {
    CommandResult run(List<String> command, byte[] input, Duration timeout, int maxOutputBytes) throws Exception;

    record CommandResult(int exitCode, byte[] stdout, byte[] stderr, boolean timedOut) {
    }
}

final class ProcessLocalCommandRunner implements LocalCommandRunner {
    @Override
    public CommandResult run(List<String> command, byte[] input, Duration timeout,
            int maxOutputBytes) throws Exception {
        Process process = new ProcessBuilder(command).start();
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<byte[]> stdout = executor.submit(() -> readLimited(process.getInputStream(), maxOutputBytes));
            Future<byte[]> stderr = executor.submit(() -> readLimited(process.getErrorStream(), maxOutputBytes));
            try (var processInput = process.getOutputStream()) {
                if (input != null && input.length > 0) processInput.write(input);
            }
            boolean finished = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
            }
            return new CommandResult(finished ? process.exitValue() : -1,
                    stdout.get(5, TimeUnit.SECONDS), stderr.get(5, TimeUnit.SECONDS), !finished);
        } finally {
            if (process.isAlive()) process.destroyForcibly();
        }
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        byte[] bytes = input.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("本地OCR进程输出超过限制");
        return bytes;
    }
}
