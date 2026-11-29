package com.dksmp.edeueneuv;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Клиентская часть: кнопка, приём точки от сервера, запись пути для призраков, отрисовка. */
public class EdeClient implements ClientModInitializer {

    private static final int MAX_PATH = 12000;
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

    private static void onPoint(PointPayload p) {
        ClientState.path.clear();
        ClientState.rewindShown = false;
        ClientState.showIndex = 0;
        if (p.set()) {
            ClientState.hasPoint = true;
            ClientState.block = new BlockPos(p.x(), p.y(), p.z());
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

    private static void onTick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            ClientState.reset();
            return;
        }

        while (skillKey.wasPressed()) {
            if (isShiftDown(client)) {
                if (!ClientPlayNetworking.canSend(SetPointPayload.ID)) {
                    player.sendMessage(Text.literal("Мод EDEUENEUV должен стоять и на сервере"), true);
                } else {
                    ClientPlayNetworking.send(SetPointPayload.INSTANCE);
                }
            } else if (ClientState.hasPoint && ClientState.path.size() > 1 && !ClientState.rewindShown) {
                if (!ClientPlayNetworking.canSend(RewindPayload.ID)) {
                    player.sendMessage(Text.literal("Мод EDEUENEUV должен стоять и на сервере"), true);
                } else {
                    ClientPlayNetworking.send(RewindPayload.INSTANCE);
                    ClientState.rewindShown = true;
                    ClientState.showIndex = ClientState.path.size();
                }
            }
        }

        boolean sameDimension = ClientState.hasPoint
                && client.world.getRegistryKey().getValue().toString().equals(ClientState.dimension);

        // Пишем путь от точки (так же, как сервер: только когда сдвинулись)
        if (sameDimension && !ClientState.rewindShown) {
            Vec3d pos = player.getPos();
            boolean add = ClientState.path.isEmpty()
                    || ClientState.path.get(ClientState.path.size() - 1).pos().squaredDistanceTo(pos) >= 0.01;
            if (add) {
                ClientState.path.add(new ClientState.PathSample(pos, player.bodyYaw));
                if (ClientState.path.size() > MAX_PATH) {
                    ClientState.path.remove(0);
                }
            }
        }

        // Показ пути призраками: исчезают по мере того, как проходишь путь назад (2 шага за тик, как на сервере)
        if (ClientState.rewindShown) {
            ClientState.showIndex -= 2;
            if (ClientState.showIndex <= 0) {
                ClientState.rewindShown = false;
                ClientState.path.clear();
            }
        }
    }
}
