package com.dksmp.edeueneuv;

import net.minecraft.client.input.Input;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Состояние скилла "Возврат к нулю": точка, путь и ход возврата. */
public final class ClientState {

    /** Один шаг пути: где ты был и куда смотрел. */
    public record PathSample(Vec3d pos, float bodyYaw, float yaw, float pitch) {}

    public static boolean hasPoint = false;
    public static BlockPos block = BlockPos.ORIGIN;
    public static Vec3d pointPos = Vec3d.ZERO;
    public static String dimension = "";
    public static final List<PathSample> path = new ArrayList<>();
    /** С какого шага путь непрерывный (после телепорта путь начинается заново). */
    public static int pathStart = 0;
    /** Идёт ли показ пути призраками (во время возврата). */
    public static boolean rewindShown = false;
    public static int showIndex = 0;

    /** Телепорт по здоровью включается, только когда здоровье уже было не ниже лимита. */
    public static boolean armed = false;
    public static boolean rewinding = false;
    /** Быстрый возврат из-за здоровья (а не по кнопке X). */
    public static boolean emergency = false;
    public static int rewindIndex = 0;
    /** Настоящее управление, пока мы сами ведём тебя по пути. */
    public static Input savedInput = null;
    /** Сколько тиков ещё горит тёмно-зелёная обводка экрана. */
    public static int flashTicks = 0;

    public static void reset() {
        hasPoint = false;
        block = BlockPos.ORIGIN;
        pointPos = Vec3d.ZERO;
        dimension = "";
        path.clear();
        pathStart = 0;
        rewindShown = false;
        showIndex = 0;
        armed = false;
        rewinding = false;
        emergency = false;
        rewindIndex = 0;
        savedInput = null;
        flashTicks = 0;
    }

    private ClientState() {}
}
