package com.moulberry.flashback.compat;

import com.moulberry.flashback.Flashback;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.opengl.GL20C;

public final class AtlasSamplerScope {
    private static final boolean ENABLED = FabricLoader.getInstance().getModContainer("pagesofatlas")
        .map(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("0.4.1-26.3")).orElse(false);
    private static final ThreadLocal<Boolean> SKIP_RESERVATION = new ThreadLocal<>();
    private static boolean logged;

    private AtlasSamplerScope() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    public static boolean enter(int program) {
        boolean previous = canSkipReservation();
        if (program > 0 && !samplesOverflowPages(program)) {
            SKIP_RESERVATION.set(true);
        } else {
            SKIP_RESERVATION.remove();
        }
        return previous;
    }

    public static boolean canSkipReservation() {
        return Boolean.TRUE.equals(SKIP_RESERVATION.get());
    }

    public static void restore(boolean previous) {
        if (previous) {
            SKIP_RESERVATION.set(true);
        } else {
            SKIP_RESERVATION.remove();
        }
    }

    private static boolean samplesOverflowPages(int program) {
        for (int page = 0; page < 4; page++) {
            if ((page > 0 && GL20C.glGetUniformLocation(program, "u_BlockTex" + page) >= 0)
                || GL20C.glGetUniformLocation(program, "u_BlockNormalTex" + page) >= 0
                || GL20C.glGetUniformLocation(program, "u_BlockSpecularTex" + page) >= 0) {
                return true;
            }
        }
        if (!logged) {
            logged = true;
            Flashback.LOGGER.info("Preserving Iris texture units for programs without Pages of Atlas samplers");
        }
        return false;
    }
}
