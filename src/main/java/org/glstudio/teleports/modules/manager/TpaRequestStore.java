package org.glstudio.teleports.modules.manager;

import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.teleports.GTeleports;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shares open teleport requests between servers.
 */
public class TpaRequestStore {
    private final GTeleports plugin;

    private final Set<UUID> localRequests = ConcurrentHashMap.newKeySet();

    /**
     * Creates the tpa request store.
     */
    public TpaRequestStore(GTeleports plugin) {
        this.plugin = plugin;
    }

    /**
     * Records a new request.
     */
    public void open(UUID requestId, int timeoutSeconds) {
        if (!shared()) {
            localRequests.add(requestId);
            return;
        }

        CompletableFuture.runAsync(
                        () -> plugin.getPacketBus().connector().set(key(requestId), "1", timeoutSeconds),
                        plugin.getExecutors().io())
                .exceptionally(error -> {
                    LoggerUtils.logWarn("Could not record teleport request " + requestId
                            + "; it will be resolved locally only: " + error.getMessage());
                    localRequests.add(requestId);
                    return null;
                });
    }

    /**
     * Takes a request, if nobody has.
     */
    public CompletableFuture<Boolean> claim(UUID requestId) {
        if (!shared()) {
            return CompletableFuture.completedFuture(localRequests.remove(requestId));
        }

        return CompletableFuture.supplyAsync(
                        () -> plugin.getPacketBus().connector().getAndDelete(key(requestId)) != null,
                        plugin.getExecutors().io())
                .exceptionally(error -> {
                    LoggerUtils.logWarn("Could not claim teleport request " + requestId
                            + ": " + error.getMessage());

                    return localRequests.remove(requestId);
                });
    }

    /**
     * Drops a request.
     */
    public void discard(UUID requestId) {
        localRequests.remove(requestId);

        if (!shared()) {
            return;
        }

        CompletableFuture.runAsync(() -> plugin.getPacketBus().connector().delete(key(requestId)),
                plugin.getExecutors().io()).exceptionally(error -> null);
    }

    private boolean shared() {
        return plugin.getCrossServerManager().isEnabled() && plugin.getPacketBus() != null;
    }

    private String key(UUID requestId) {
        return plugin.getMultiServerSettings().getChannel() + ":tpa:" + requestId;
    }
}
