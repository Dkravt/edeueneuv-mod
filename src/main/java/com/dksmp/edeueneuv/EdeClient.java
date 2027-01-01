package com.dksmp.edeueneuv;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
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
 * EDEUENEUV: целиком клиентский мод.
 *
 * Скилл 1 "Возврат к нулю": точка, запись пути и возврат по нему.
 * Пассивный скилл: зелёная стрела-глаз.
 * Скилл 2: Сандевистан.
 * Скилл 3: Time Stop (G).
 */
public class EdeClient implements ClientModInitializer {

    private static final int MAX_PATH = 12000;
    private static final float HP_LIMIT = 3.0f;
    private static final int NORMAL_STEPS = 2;
    private static final int EMERGENCY_STEPS = 30;
    private static final int PACKET_EVERY = 15;
    private static final double JUMP_LIMIT = 8.0;
    private static final int FLASH_TICKS = 20;

    private static KeyBinding skillKey;
    private static KeyBinding dodgeKey;

    @Override
    public void onInitializeClient() {
        EdeConfig.load();

        skillKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.skill1", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, "category.edeueneuv"));

        dodgeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.edeueneuv.dodge", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.edeueneuv"));

        Sandevistan.registerKey();
        WorldTeleport.registerKey();
        TargetLock.registerKey();
        TimeStop.registerKey();
        Clairvoyance.registerKey();
        ModeWheel.registerKey();
        FlagFlight.registerKey();
        D4CRealityBlink.registerKey();
        D4CCloneRenderer.register();

        ClientTickEvents.START_CLIENT_TICK.register(Sandevistan::startTick);
        ClientTickEvents.END_CLIENT_TICK.register(EdeClient::onTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ClientState.reset();
            EyeArrow.reset();
            Sandevistan.reset();
            TargetLock.reset();
            TimeStop.onDisconnect(client);
            PassiveDodge.reset();
            Clairvoyance.reset();
            FlagFlight.reset(client);
            D4CRealityBlink.reset(client);
            D4CCloneManager.reset(null);
            D4CBlink.reset();
        });
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> onHud(drawContext));
        PointRenderer.register();
        EyeRenderer.register();
        SandRenderer.register();
        Clairvoyance.registerRenderer();
        FlagFlightRenderer.register();
    }

    private static boolean isShiftDown(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        return InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || InputUtil.isKeyPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private static void msg(ClientPlayerEntity player, String text) {
        player.sendMessage(Text.literal(text), true);
    }

    private static void onTick(MinecraftClient client) {
        ModeWheel.tick(client);
        FlagFlight.tick(client);
        D4CRealityBlink.tick(client);
        D4CCloneManager.tick(client);
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null) {
            ClientState.reset();
            EyeArrow.reset();
            Sandevistan.reset();
            TargetLock.reset();
            TimeStop.reset();
            PassiveDodge.reset();
            Clairvoyance.reset();
            FlagFlight.reset(client);
            D4CRealityBlink.reset(client);
            D4CCloneManager.reset(null);
            D4CBlink.reset();
            return;
        }

        EdeSounds.tick(client);
        TargetLock.tick(client);
        TimeStop.tick(client);
        WorldTeleport.tick(client);
        Clairvoyance.tick(client);

        while (dodgeKey != null && dodgeKey.wasPressed()) {
            PassiveDodge.toggle(client, player);
        }

        if (ClientState.flashTicks > 0) ClientState.flashTicks--;

        while (skillKey.wasPressed()) {
            handleKey(client, player);
        }

        boolean sameDimension = ClientState.hasPoint
                && client.world.getRegistryKey().getValue().toString().equals(ClientState.dimension);

        if (ClientState.rewinding && !sameDimension) {
            finishRewind(player, false);
        }

        if (sameDimension) {
            if (ClientState.rewinding) {
                stepRewind(client, player);
            } else if (!ClientState.rewindShown) {
                recordPath(player);
            }

            if (!ClientState.rewinding) {
                float hp = player.getHealth();
                if (hp >= HP_LIMIT) {
                    ClientState.armed = true;
                } else if (ClientState.armed && player.isAlive() && !EyeArrow.flying) {
                    ClientState.armed = false;
                    if (startRewind(player, true)) {
                        EdeSounds.play(client, EdeSounds.REWIND);
                        ClientState.flashTicks = FLASH_TICKS;
                    }
                }
            }
        }

        EyeArrow.tick(client, player);
        Sandevistan.endTick(client, player);
        PassiveDodge.tickVisuals(client, player);
        PassiveDodge.tick(client, player);
    }

    private static void handleKey(MinecraftClient client, ClientPlayerEntity player) {
        if (ClientState.rewinding || EyeArrow.flying) return;

        if (EdeConfig.selectedBuild == 0) {
            if (isShiftDown(client)) D4CCloneManager.travelNext(client, player);
            else D4CCloneManager.create(client, player);
            return;
        }

        if (isShiftDown(client)) {
            setPoint(client, player);
            return;
        }

        if (!ClientState.hasPoint) return;
        if (startRewind(player, false)) {
            EdeConfig.rewindUses++;
            EdeConfig.save();
            EdeSounds.play(client, EdeConfig.rewindUses % 30 == 0 ? EdeSounds.random30() : EdeSounds.REWIND);
            ClientState.flashTicks = FLASH_TICKS;
        }
    }

    private static void recordPath(ClientPlayerEntity player) {
        Vec3d pos = player.getPos();
        ClientState.PathSample last = ClientState.path.isEmpty()
                ? null : ClientState.path.get(ClientState.path.size() - 1);
        if (last != null) {
            double dist = last.pos().distanceTo(pos);
            if (dist * dist < 0.01) return;
            if (dist > JUMP_LIMIT) {
                ClientState.pathStart = ClientState.path.size();
            }
        }
        ClientState.path.add(new ClientState.PathSample(pos, player.bodyYaw, player.getYaw(), player.getPitch()));
        if (ClientState.path.size() > MAX_PATH) {
            ClientState.path.remove(0);
            ClientState.pathStart = Math.max(0, ClientState.pathStart - 1);
        }
    }

    private static void setPoint(MinecraftClient client, ClientPlayerEntity player) {
        BlockPos below = BlockPos.ofFloored(player.getX(), player.getY() - 0.1, player.getZ());
        if (!player.isOnGround() || client.world.getBlockState(below).isAir()) {
            msg(player, "Встань на блок, чтобы поставить точку возврата");
            return;
        }

        ClientState.hasPoint = true;
        ClientState.block = below.toImmutable();
        ClientState.pointPos = new Vec3d(below.getX() + 0.5, below.getY() + 1.0, below.getZ() + 0.5);
        ClientState.dimension = client.world.getRegistryKey().getValue().toString();
        ClientState.path.clear();
        ClientState.pathStart = 0;
        ClientState.rewindShown = false;
        ClientState.showIndex = 0;
        ClientState.armed = player.getHealth() >= HP_LIMIT;

        EdeSounds.play(client, EdeSounds.POINT);
        msg(player, "Точка возврата установлена");
    }

    private static boolean startRewind(ClientPlayerEntity player, boolean emergency) {
        if (ClientState.path.size() - 1 <= ClientState.pathStart) {
            if (!emergency) msg(player, "Пути от точки ещё нет");
            return false;
        }

        ClientState.rewinding = true;
        ClientState.emergency = emergency;
        ClientState.rewindIndex = ClientState.path.size() - 1;
        ClientState.rewindShown = true;
        ClientState.showIndex = ClientState.path.size();

        ClientState.savedInput = player.input;
        player.input = new Input();
        player.setNoGravity(true);

        msg(player, emergency ? "Возврат к нулю: здоровье на исходе" : "Возврат к нулю");
        return true;
    }

    private static void stepRewind(MinecraftClient client, ClientPlayerEntity player) {
        int steps = ClientState.emergency ? EMERGENCY_STEPS : NORMAL_STEPS;
        ClientState.PathSample last = null;

        for (int i = 0; i < steps && ClientState.rewindIndex > ClientState.pathStart; i++) {
            ClientState.rewindIndex--;
            last = ClientState.path.get(ClientState.rewindIndex);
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
            finishRewind(player, true);
        }
    }

    private static void sendMove(MinecraftClient client, ClientState.PathSample s) {
        ClientPlayNetworkHandler handler = client.getNetworkHandler();
        if (handler == null) return;
        handler.sendPacket(new PlayerMoveC2SPacket.Full(
                s.pos().x, s.pos().y, s.pos().z, s.yaw(), s.pitch(), true));
    }

    private static void finishRewind(ClientPlayerEntity player, boolean reached) {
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
                ClientState.hasPoint = false;
                msg(player, "Возврат к нулю: ты вернулся к песочным часам");
            }
        } else {
            ClientState.armed = false;
            msg(player, "Путь прервался: до точки не дойти");
        }
    }

    private static void onHud(DrawContext ctx) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();

        if (ClientState.flashTicks > 0) {
            Hud.edgeStrips(ctx, w, h, 0x0A5F2D, ClientState.flashTicks / (float) FLASH_TICKS);
        }

        Sandevistan.drawHud(ctx, client, w, h);
        EyeArrow.drawHud(ctx, client, w, h);
        TimeStop.drawHud(ctx, client, w, h);
        WorldTeleport.drawHud(ctx, client, w, h);
        PassiveDodge.drawHud(ctx, w, h);
        ModeWheel.drawHud(ctx, w, h);
        D4CRealityBlink.drawHud(ctx, w, h);
        FlagFlight.drawHud(ctx, w, h);
    }
}
