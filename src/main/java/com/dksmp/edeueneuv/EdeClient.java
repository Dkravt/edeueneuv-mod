package com.dksmp.edeueneuv;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Клиентская часть скилла "Возврат к нулю".
 *
 * Два режима работают сами:
 *  - Серверный: если на сервере (или в одиночке) есть мод, всё делает сервер.
 *  - Клиентский: если мода на сервере нет (например, Aternos), клиент сам ведёт тебя по записанному пути
 *    обычными шагами, а при здоровье меньше 3 очень быстро пробегает путь назад к песочным часам.
 */
public class EdeClient implements ClientModInitializer {

    private static final int MAX_PATH = 12000;
    /** Если здоровья меньше этого, возврат к точке. */
    private static final float HP_LIMIT = 3.0f;
    /** Шагов пути за тик: X = двойная скорость, здоровье = очень быстро. */
    private static final int NORMAL_STEPS = 2;
    private static final int EMERGENCY_STEPS = 30;
    /** Как часто в быстром возврате отправляем промежуточные пакеты (каждые N шагов, это ~3 блока). */
    private static final int PACKET_EVERY = 15;
    /** Скачок позиции больше этого за тик считается телепортом: путь начинается заново. */
    private static final double JUMP_LIMIT = 8.0;

    private static KeyBinding skillKey;

    @Override
    public void onInitializeClient() {
        // X: возврат по пути. Shift+X: поставить точку. (меняется в настройках управления)
        skillKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.skill1", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.edeueneuv"));

        ClientPlayNetworking.registerGlobalReceiver(PointPayload.ID, (payload, context) -> onPoint(payload));
        ClientTickEvents.END_CLIENT_TICK.register(EdeClient::onTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.reset());
        PointRenderer.register();
    }

    /** Точка пришла от сервера (серверный режим). */
    private static void onPoint(PointPayload p) {
        ClientState.path.clear();
        ClientState.pathStart = 0;
        ClientState.rewindShown = false;
        ClientState.showIndex = 0;
        ClientState.localMode = false;
        if (p.set()) {
            ClientState.hasPoint = true;
            ClientState.block = new BlockPos(p.x(), p.y(), p.z());
            ClientState.pointPos = new Vec3d(p.x() + 0.5, p.y() + 1.0, p.z() + 0.5);
            ClientState.dimension = p.dimension();
        } else {
            ClientState.hasPoint = false;
        }
    }

    private static boolean isShiftDown(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        return InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private static void msg(ClientPlayerEntity player, String text) {
        player.sendMessage(Text.literal(text), true);
    }

    // ===================== КАЖДЫЙ ТИК =====================

    private static void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            ClientState.reset();
            return;
        }

        while (skillKey.wasPressed()) {
            handleKey(client, player);
        }

        boolean sameDimension = ClientState.hasPoint
                && client.world.getRegistryKey().getValue().toString().equals(ClientState.dimension);

        // Ушёл в другое измерение во время возврата: прерываем
        if (ClientState.rewinding && !sameDimension) {
            finishLocalRewind(player, false);
        }

        if (sameDimension) {
            if (ClientState.rewinding) {
                stepLocalRewind(client, player);
            } else if (!ClientState.rewindShown) {
                recordPath(player);
            }

            // Клиентский режим: здоровье меньше 3, быстро возвращаемся к точке
            if (ClientState.localMode && !ClientState.rewinding) {
                float hp = player.getHealth();
                if (hp >= HP_LIMIT) {
                    ClientState.armed = true;
                } else if (ClientState.armed && player.isAlive()) {
                    ClientState.armed = false;
                    startLocalRewind(player, true);
                }
            }
        }

        // Серверный режим: призраки пути исчезают по мере возврата (2 шага за тик, как на сервере)
        if (!ClientState.localMode && ClientState.rewindShown) {
            ClientState.showIndex -= 2;
            if (ClientState.showIndex <= 0) {
                ClientState.rewindShown = false;
                ClientState.path.clear();
            }
        }
    }

    private static void handleKey(MinecraftClient client, ClientPlayerEntity player) {
        boolean serverMode = ClientPlayNetworking.canSend(SetPointPayload.ID);

        if (isShiftDown(client)) {
            if (ClientState.rewinding) return;
            if (serverMode) {
                ClientPlayNetworking.send(SetPointPayload.INSTANCE);
            } else {
                setLocalPoint(client, player);
            }
            return;
        }

        if (!ClientState.hasPoint || ClientState.rewinding || ClientState.rewindShown) return;
        if (ClientState.localMode) {
            startLocalRewind(player, false);
        } else if (ClientState.path.size() > 1 && ClientPlayNetworking.canSend(RewindPayload.ID)) {
            ClientPlayNetworking.send(RewindPayload.INSTANCE);
            ClientState.rewindShown = true;
            ClientState.showIndex = ClientState.path.size();
        }
    }

    /** Пишем путь от точки: новый шаг только когда сдвинулись. */
    private static void recordPath(ClientPlayerEntity player) {
        Vec3d pos = player.getPos();
        ClientState.PathSample last = ClientState.path.isEmpty()
                ? null : ClientState.path.get(ClientState.path.size() - 1);
        if (last != null) {
            double dist = last.pos().distanceTo(pos);
            if (dist * dist < 0.01) return; // стоим на месте
            if (dist > JUMP_LIMIT) {
                ClientState.pathStart = ClientState.path.size(); // телепорт: путь начинается заново
            }
        }
        ClientState.path.add(new ClientState.PathSample(pos, player.bodyYaw, player.getYaw(), player.getPitch()));
        if (ClientState.path.size() > MAX_PATH) {
            ClientState.path.remove(0);
            ClientState.pathStart = Math.max(0, ClientState.pathStart - 1);
        }
    }

    // ===================== КЛИЕНТСКИЙ РЕЖИМ =====================

    private static void setLocalPoint(MinecraftClient client, ClientPlayerEntity player) {
        BlockPos below = BlockPos.ofFloored(player.getX(), player.getY() - 0.1, player.getZ());
        if (!player.isOnGround() || client.world.getBlockState(below).isAir()) {
            msg(player, "Встань на блок, чтобы поставить точку возврата");
            return;
        }

        ClientState.hasPoint = true;
        ClientState.localMode = true;
        ClientState.block = below.toImmutable();
        ClientState.pointPos = new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5);
        ClientState.dimension = client.world.getRegistryKey().getValue().toString();
        ClientState.path.clear();
        ClientState.pathStart = 0;
        ClientState.rewindShown = false;
        ClientState.showIndex = 0;
        ClientState.armed = player.getHealth() >= HP_LIMIT;
        msg(player, "Точка возврата установлена (клиентский режим)");
    }

    private static void startLocalRewind(ClientPlayerEntity player, boolean emergency) {
        if (ClientState.path.size() - 1 <= ClientState.pathStart) {
            if (!emergency) msg(player, "Пути от точки ещё нет");
            return;
        }

        ClientState.rewinding = true;
        ClientState.emergency = emergency;
        ClientState.rewindIndex = ClientState.path.size() - 1;
        ClientState.rewindShown = true;
        ClientState.showIndex = ClientState.path.size();

        // Пока ведём тебя по пути, кнопки движения не работают
        ClientState.savedInput = player.input;
        player.input = new Input();
        player.setNoGravity(true);

        msg(player, emergency ? "Возврат к нулю: здоровье на исходе" : "Возврат к нулю");
    }

    private static void stepLocalRewind(MinecraftClient client, ClientPlayerEntity player) {
        int steps = ClientState.emergency ? EMERGENCY_STEPS : NORMAL_STEPS;
        ClientState.PathSample last = null;

        for (int i = 0; i < steps && ClientState.rewindIndex > ClientState.pathStart; i++) {
            ClientState.rewindIndex--;
            last = ClientState.path.get(ClientState.rewindIndex);
            // В быстром возврате отправляем серверу промежуточные точки пути, чтобы он принимал перемещение
            if (ClientState.emergency && i % PACKET_EVERY == PACKET_EVERY - 1
                    && ClientState.rewindIndex > ClientState.pathStart) {
                sendMove(client, last);
            }
        }

        if (last != null) {
            player.setPosition(last.pos());
            player.setVelocity(Vec3d.ZERO);
            player.setYaw(last.yaw());
            player.setPitch(last.pitch());
            player.fallDistance = 0f;
            sendMove(client, last);
        }
        ClientState.showIndex = ClientState.rewindIndex + 1;

        if (ClientState.rewindIndex <= ClientState.pathStart) {
            finishLocalRewind(player, true);
        }
    }

    private static void sendMove(MinecraftClient client, ClientState.PathSample s) {
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) return;
        handler.sendPacket(new PlayerMoveC2SPacket.Full(
                s.pos().x, s.pos().y, s.pos().z, s.yaw(), s.pitch(), true));
    }

    private static void finishLocalRewind(ClientPlayerEntity player, boolean reached) {
        if (ClientState.savedInput != null) {
            player.input = ClientState.savedInput;
            ClientState.savedInput = null;
        }
        player.setNoGravity(false);
        player.setVelocity(Vec3d.ZERO);

        boolean fromEmergency = ClientState.emergency;
        boolean fullPath = ClientState.pathStart == 0;
        ClientState.rewinding = false;
        ClientState.emergency = false;
        ClientState.rewindShown = false;
        ClientState.showIndex = 0;
        ClientState.path.clear();
        ClientState.pathStart = 0;

        if (reached && fullPath) {
            if (fromEmergency) {
                // Точка сгорает
                ClientState.hasPoint = false;
                msg(player, "Возврат к нулю: ты вернулся к песочным часам");
            }
            // По кнопке X точка остаётся, путь начинается заново (запись пойдёт со следующего тика)
        } else {
            ClientState.armed = false;
            msg(player, "Путь прервался: до точки не дойти");
        }
    }
}
