package me.jasperverbruggen.sneakkiss;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class SneakKiss implements ModInitializer {
    public static final String MOD_ID = "sneakkiss";


    // This logger is used to write text to the console and the log file.
    // It is considered best practice to use your mod id as the logger's name.
    // That way, it's clear which mod wrote info, warnings, and errors.
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final double LOOK_THRESHOLD = Math.cos(Math.toRadians(20));
    private static final int KISS_DURATION = 14;
    private static final int HEART_BURSTS = 3;
    private static final int BURST_INTERVAL = 6;
    private static final int LAST_BURST_TICK = KISS_DURATION + (HEART_BURSTS - 1) * BURST_INTERVAL;
    private static final double MAX_DISTANCE = 1.5;
    private static final int HEART_COUNT = 5;
    private static final double HEART_SPREAD = 0.20;
    private final Map<PlayerPair, Integer> kissTimers = new HashMap<>();
    private final Set<PlayerPair> kissedPairs = new HashSet<>();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        // This code runs as soon as Minecraft is in a mod-load-ready state.
        // However, some things (like resources) may still be uninitialized.
        // Proceed with mild caution.

        LOGGER.info("[Sneakkiss] Sneakkiss initialized");
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            kissedPairs.removeIf(pair -> {
                ServerPlayer first = server.getPlayerList().getPlayer(pair.first());
                ServerPlayer second = server.getPlayerList().getPlayer(pair.second());

                return first == null || second == null || !first.isShiftKeyDown() || !second.isShiftKeyDown();
            });
            Set<PlayerPair> activePairs = new HashSet<>();

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isShiftKeyDown()) {
                    List<ServerPlayer> nearbyPlayers = player.level().getEntitiesOfClass(ServerPlayer.class, player.getBoundingBox().inflate(MAX_DISTANCE), otherPlayer -> player.getUUID().compareTo(otherPlayer.getUUID()) < 0 && otherPlayer.isShiftKeyDown() && player.distanceToSqr(otherPlayer) <= 1.5 * 1.5);
                    for (ServerPlayer nearbyPlayer : nearbyPlayers) {
                        if (isLookingAt(player, nearbyPlayer) && isLookingAt(nearbyPlayer, player)) {

                            PlayerPair pair = new PlayerPair(player.getUUID(), nearbyPlayer.getUUID());
                            if (kissedPairs.contains(pair) && !kissTimers.containsKey(pair)) {
                                continue;
                            }
                            activePairs.add(pair);
                            int ticks = kissTimers.getOrDefault(pair, 0) + 1;
                            kissTimers.put(pair, ticks);

                            if (ticks == KISS_DURATION) {
                                LOGGER.info("{} kissed {}", player.getName().getString(), nearbyPlayer.getName().getString());

                                kissedPairs.add(pair);
                            }

                            if (ticks >= KISS_DURATION && (ticks - KISS_DURATION) % BURST_INTERVAL == 0) {
                                spawnHearts(player, nearbyPlayer);
                            }

                            if (ticks >= LAST_BURST_TICK) {
                                kissTimers.remove(pair);
                            }


                        }
                    }
                }
            }
            kissTimers.keySet().retainAll(activePairs);
        });
    }

    private boolean isLookingAt(ServerPlayer player, ServerPlayer target) {
        Vec3 lookDirection = player.getLookAngle();
        Vec3 targetDirection = target.getEyePosition().subtract(player.getEyePosition()).normalize();

        double dotProduct = lookDirection.dot(targetDirection);

        return dotProduct >= LOOK_THRESHOLD;
    }

    private void spawnHearts(ServerPlayer first, ServerPlayer second) {
        Vec3 midpoint = first.getEyePosition().add(second.getEyePosition()).scale(0.5);
        first.level().sendParticles(ParticleTypes.HEART, midpoint.x, midpoint.y + 0.1, midpoint.z, HEART_COUNT, HEART_SPREAD, HEART_SPREAD, HEART_SPREAD, 0.01);
    }

    private record PlayerPair(UUID first, UUID second) {
    }

}
