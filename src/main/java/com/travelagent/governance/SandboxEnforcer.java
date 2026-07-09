package com.travelagent.governance;

import com.travelagent.config.GovernanceConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class SandboxEnforcer {

    private final GovernanceConfig governanceConfig;
    private final ExecutorService executorService = Executors.newCachedThreadPool();

    public <T> T executeInSandbox(Callable<T> task, String taskName) throws Exception {
        if (!governanceConfig.getSandbox().isEnabled()) {
            log.debug("Sandbox disabled, executing {} without restrictions", taskName);
            return task.call();
        }

        log.debug("Executing {} in sandbox with timeout {}s", 
                taskName, governanceConfig.getSandbox().getTimeoutSeconds());

        Future<T> future = executorService.submit(() -> {
            Thread currentThread = Thread.currentThread();
            String originalName = currentThread.getName();
            try {
                currentThread.setName("sandbox-" + taskName);
                
                long startMemory = getUsedMemory();
                T result = task.call();
                long endMemory = getUsedMemory();
                long usedMemoryMb = (endMemory - startMemory) / (1024 * 1024);

                if (usedMemoryMb > governanceConfig.getSandbox().getMaxMemoryMb()) {
                    log.warn("Task {} exceeded memory limit: {}MB > {}MB", 
                            taskName, usedMemoryMb, governanceConfig.getSandbox().getMaxMemoryMb());
                }

                return result;
            } finally {
                currentThread.setName(originalName);
            }
        });

        try {
            return future.get(governanceConfig.getSandbox().getTimeoutSeconds(), TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.error("Task {} exceeded sandbox timeout of {}s", 
                    taskName, governanceConfig.getSandbox().getTimeoutSeconds());
            throw new SandboxException("Task exceeded timeout limit", e);
        } catch (ExecutionException e) {
            log.error("Task {} failed in sandbox: {}", taskName, e.getMessage());
            throw new SandboxException("Task execution failed", e.getCause());
        }
    }

    public boolean isOperationAllowed(String operation) {
        if (!governanceConfig.getSandbox().isEnabled()) {
            return true;
        }

        boolean blocked = governanceConfig.getSandbox().getBlockedOperations().contains(operation);
        if (blocked) {
            log.warn("Blocked operation attempted: {}", operation);
        }
        return !blocked;
    }

    private long getUsedMemory() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    public static class SandboxException extends Exception {
        public SandboxException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
