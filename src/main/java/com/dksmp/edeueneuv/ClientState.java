package com.dksmp.edeueneuv;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Что клиент знает про точку возврата и пройденный путь (для отрисовки). */
public final class ClientState {

    /** Один шаг пути для призраков. */
    public record PathSample(Vec3d pos, float bodyYaw) {}

    public static boolean hasPoint = false;
    public static BlockPos block = BlockPos.ORIGIN;
    public static String dimension = "";
    public static final List<PathSample> path = new ArrayList<>();
    /** Идёт ли показ пути призраками (во время возврата). */
    public static boolean rewindShown = false;
    public static int showIndex = 0;

    public static void reset() {
        hasPoint = false;
        block = BlockPos.ORIGIN;
        dimension = "";
        path.clear();
        rewindShown = false;
        showIndex = 0;
    }

    private ClientState() {}
}
