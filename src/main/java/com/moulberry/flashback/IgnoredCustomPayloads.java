package com.moulberry.flashback;

import net.minecraft.resources.Identifier;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class IgnoredCustomPayloads {

    private static final Set<String> DEFAULT_IGNORED_NAMESPACES = Set.of(
        "fabric-screen-handler-api"
    );
    private static final Set<Identifier> DEFAULT_IGNORED_IDENTIFIERS = Set.of(
        Identifier.fromNamespaceAndPath("fabric", "recipe_sync")
    );
    private static final Set<Identifier> LIVE_SESSION_IDENTIFIERS = Set.of(
        Identifier.fromNamespaceAndPath("authback", "fallback_auth_v1"),
        Identifier.fromNamespaceAndPath("authback", "sync_s2c_v1"),
        Identifier.fromNamespaceAndPath("authback", "sync_c2s_v1")
    );
    private static final Set<Identifier> FORCE_ALLOWED_IDENTIFIERS = Set.of(
        Identifier.fromNamespaceAndPath("do_a_barrel_roll", "roll_sync"),
        Identifier.fromNamespaceAndPath("do_a_barrel_roll", "config_sync"),
        Identifier.fromNamespaceAndPath("do_a_barrel_roll", "config_update_ack")
    );

    private final HashSet<String> ignoredNamespaces = new HashSet<>(DEFAULT_IGNORED_NAMESPACES);
    private final HashSet<Identifier> ignoredIdentifiers = new HashSet<>(DEFAULT_IGNORED_IDENTIFIERS);
    private String lastConfigString = null;

    public void setFromConfigString(String configString) {
        if (Objects.equals(configString, this.lastConfigString)) {
            return;
        }
        this.lastConfigString = configString;

        this.ignoredNamespaces.clear();
        this.ignoredNamespaces.addAll(DEFAULT_IGNORED_NAMESPACES);
        this.ignoredIdentifiers.clear();
        this.ignoredIdentifiers.addAll(DEFAULT_IGNORED_IDENTIFIERS);

        configString = configString.trim();
        for (String line : configString.split("\n")) {
            line = line.trim();

            boolean reallow = line.startsWith("+");
            if (reallow) {
                line = line.substring(1);
            }

            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.endsWith(":*")) {
                String namespace = line.substring(0, line.length()-2);
                if (namespace.isBlank()) {
                    continue;
                }
                if (reallow) {
                    this.ignoredNamespaces.remove(namespace);
                } else {
                    this.ignoredNamespaces.add(namespace);
                }
            } else {
                try {
                    Identifier identifier = Identifier.parse(line);
                    if (reallow) {
                        this.ignoredIdentifiers.remove(identifier);
                    } else {
                        this.ignoredIdentifiers.add(identifier);
                    }
                } catch (Exception e) {
                    Flashback.LOGGER.error("Invalid identifier for ignored custom payload: {}", line);
                }
            }
        }
    }

    public static boolean isLiveSessionOnly(Identifier identifier) {
        return LIVE_SESSION_IDENTIFIERS.contains(identifier) || identifier.getNamespace().equals("voxyseedgen");
    }

    public boolean isIgnored(Identifier identifier) {
        if (isLiveSessionOnly(identifier)) {
            return true;
        }
        if (FORCE_ALLOWED_IDENTIFIERS.contains(identifier)) {
            return false;
        }
        return ignoredNamespaces.contains(identifier.getNamespace()) || ignoredIdentifiers.contains(identifier);
    }

}
