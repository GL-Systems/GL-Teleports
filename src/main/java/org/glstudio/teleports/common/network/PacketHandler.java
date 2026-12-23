package org.glstudio.teleports.common.network;

import org.glstudio.nexus.concurrent.NexusExecutors;
import org.glstudio.nexus.network.PacketBus;
import org.glstudio.nexus.network.PacketDeduplicator;
import org.glstudio.nexus.utils.LoggerUtils;
import org.glstudio.teleports.common.config.MultiServerSettings;
import org.glstudio.teleports.common.network.packets.CacheInvalidatePacket;
import org.glstudio.teleports.common.network.packets.ServerPresencePacket;
import org.glstudio.teleports.common.network.packets.TeleportRequestPacket;
import org.glstudio.teleports.common.network.packets.TpaRequestPacket;
import org.glstudio.teleports.common.network.packets.TpaResponsePacket;
import org.glstudio.teleports.common.network.packets.TpaTravelPacket;
import org.glstudio.teleports.modules.manager.CrossServerManager;
import org.glstudio.teleports.modules.manager.TpaManager;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Publishes this server's packets and acts on the ones received.
 */
public class PacketHandler {
    private final PacketDeduplicator deduplicator = new PacketDeduplicator();

    private final MultiServerSettings settings;
    private final NexusExecutors executors;
    private final PacketBus<Packet> bus;

    private volatile CrossServerManager crossServerManager;

    /**
     * Creates the handler.
     */
    public PacketHandler(MultiServerSettings settings, NexusExecutors executors, PacketBus<Packet> bus) {
        this.settings = settings;
        this.executors = executors;
        this.bus = bus;
    }

    /**
     * Sets the cross server manager.
     */
    public void setCrossServerManager(CrossServerManager crossServerManager) {
        this.crossServerManager = crossServerManager;
    }

    /**
     * Publishes a packet, retrying as configured.
     */
    public CompletableFuture<Void> send(Packet packet) {
        return attemptSend(packet, 0);
    }

    private CompletableFuture<Void> attemptSend(Packet packet, int attemptNo) {
        return CompletableFuture.runAsync(() -> publish(packet), executors.io())
                .handle((result, error) -> error)
                .thenCompose(error -> {
                    if (error == null) {
                        return CompletableFuture.completedFuture(null);
                    }

                    int next = attemptNo + 1;
                    int max = settings.getRetryAttempts();
                    if (next >= max) {
                        LoggerUtils.logError("CRITICAL: failed to publish " + packet.getType()
                                + " after " + max + " attempts: " + error.getMessage());
                        return CompletableFuture.<Void>failedFuture(error);
                    }

                    long backoff = settings.getRetryBackoffMs() * next;
                    return CompletableFuture.supplyAsync(() -> null,
                                    executors.delayed(backoff, TimeUnit.MILLISECONDS))
                            .thenCompose(ignored -> attemptSend(packet, next));
                });
    }

    /**
     * Dispatches a received packet.
     */
    public void handle(Packet packet) {
        if (packet == null) {
            return;
        }

        if (!deduplicator.accept(packet)) {
            return;
        }

        try {
            switch (packet.getType()) {
                case TELEPORT_REQUEST -> handleTeleportRequest((TeleportRequestPacket) packet);
                case CACHE_INVALIDATE -> handleCacheInvalidate((CacheInvalidatePacket) packet);
                case SERVER_PRESENCE -> handleServerPresence((ServerPresencePacket) packet);
                case TPA_REQUEST -> handleTpaRequest((TpaRequestPacket) packet);
                case TPA_RESPONSE -> handleTpaResponse((TpaResponsePacket) packet);
                case TPA_TRAVEL -> handleTpaTravel((TpaTravelPacket) packet);
            }
        } catch (Exception e) {
            LoggerUtils.logException("PacketHandler#handle(" + packet.getType() + ")", e);
        }
    }

    private void handleTeleportRequest(TeleportRequestPacket packet) {
        if (packet.getSourceInstance() != null
                && packet.getSourceInstance().equals(settings.getInstanceId())) {
            return;
        }

        if (packet.getTargetServer() == null
                || !packet.getTargetServer().equalsIgnoreCase(settings.getServerName())) {
            return;
        }

        if (crossServerManager != null) {
            crossServerManager.handleIncoming(packet);
        }
    }

    private void handleCacheInvalidate(CacheInvalidatePacket packet) {
        if (packet.getSourceInstance() != null
                && packet.getSourceInstance().equals(settings.getInstanceId())) {
            return;
        }

        if (crossServerManager != null) {
            crossServerManager.handleInvalidation(packet);
        }
    }

    private void handleServerPresence(ServerPresencePacket packet) {
        if (packet.getSourceInstance() != null
                && packet.getSourceInstance().equals(settings.getInstanceId())) {
            return;
        }

        if (crossServerManager != null) {
            crossServerManager.handlePresence(packet);
        }
    }

    private void handleTpaRequest(TpaRequestPacket packet) {
        if (!addressedToUs(packet.getSourceInstance(), packet.getHandlerServer())) {
            return;
        }
        if (tpaManager() != null) {
            tpaManager().handleRemoteRequest(packet);
        }
    }

    private void handleTpaResponse(TpaResponsePacket packet) {
        if (!addressedToUs(packet.getSourceInstance(), packet.getHandlerServer())) {
            return;
        }
        if (tpaManager() != null) {
            tpaManager().handleRemoteResponse(packet);
        }
    }

    private void handleTpaTravel(TpaTravelPacket packet) {
        if (!addressedToUs(packet.getSourceInstance(), packet.getHandlerServer())) {
            return;
        }
        if (tpaManager() != null) {
            tpaManager().handleRemoteTravel(packet);
        }
    }

    private boolean addressedToUs(String sourceInstance, String handlerServer) {
        if (sourceInstance != null && sourceInstance.equals(settings.getInstanceId())) {
            return false;
        }
        return handlerServer != null && handlerServer.equalsIgnoreCase(settings.getServerName());
    }

    private TpaManager tpaManager() {
        return crossServerManager == null ? null : crossServerManager.getPlugin().getTpaManager();
    }

    /**
     * Handles a message of this server's own stream, where packets for one server are delivered.
     * Runs on the Redis receiver thread.
     *
     * @param message the signed packet
     */
    public void handleStreamMessage(String message) {
        Packet packet;
        try {
            packet = bus.codec().decode(message, settings.getSecret());
        } catch (SecurityException e) {
            LoggerUtils.logWarn("Rejected a Redis message on " + settings.getChannel() + ": " + e.getMessage());
            return;
        } catch (RuntimeException e) {
            LoggerUtils.logException("PacketHandler#handleStreamMessage(" + settings.getChannel() + ")", e);
            return;
        }
        handle(packet);
    }

    // A packet for one server goes to that server's stream, so it is delivered even if it is restarting.
    private void publish(Packet packet) {
        String destination = packet.destinationServer();
        if (destination != null) {
            bus.channel().sendTo(destination, bus.codec().encode(packet, settings.getSecret()));
            return;
        }
        bus.publish(packet);
    }
}
