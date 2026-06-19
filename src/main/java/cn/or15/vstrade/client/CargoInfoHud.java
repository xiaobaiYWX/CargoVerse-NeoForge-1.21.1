package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.network.CargoInfoResponsePacket;
import cn.or15.vstrade.network.RequestCargoInfoPacket;
import cn.or15.vstrade.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, value = Dist.CLIENT)
public final class CargoInfoHud {
    private static final int DISPLAY_TTL_TICKS = 30;
    private static final int QUERY_INTERVAL_TICKS = 20;

    private static List<String> lines = List.of();
    private static int displayTicks = 0;
    private static int queryTicks = 0;
    private static BlockPos lastRequestedPos = null;

    private CargoInfoHud() {
    }

    public static void update(boolean found, List<String> newLines) {
        if (!found || newLines == null || newLines.isEmpty()) {
            clear();
            return;
        }
        lines = new ArrayList<>();
        for (String line : newLines) {
            lines.add(resolveLine(line));
        }
        displayTicks = DISPLAY_TTL_TICKS;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            clear();
            return;
        }
        if (!isHoldingCargoInfo(minecraft)) {
            clear();
            return;
        }
        if (minecraft.screen != null) {
            return;
        }

        queryLookedCargo(minecraft);

        if (displayTicks > 0) {
            displayTicks--;
        }
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || displayTicks <= 0 || lines.isEmpty()) {
            return;
        }
        if (!isHoldingCargoInfo(minecraft)) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = minecraft.font;
        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;
        int x = centerX + 12;
        int y = centerY - Math.min(42, lines.size() * 5);
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, font.width(line));
        }
        width = Math.min(width, 260);
        int height = lines.size() * 10 + 6;

        graphics.fill(x - 4, y - 4, x + width + 6, y + height, 0xAA101014);
        graphics.fill(x - 4, y - 4, x - 2, y + height, 0xFF5CB6FF);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (font.width(line) > 260) {
                line = font.plainSubstrByWidth(line, 256) + "...";
            }
            int color = i == 0 ? 0xFFDFAF5A : 0xFFE7E7E7;
            graphics.drawString(font, line, x, y + i * 10, color, false);
        }
    }

    private static boolean isHoldingCargoInfo(Minecraft minecraft) {
        ItemStack mainHand = minecraft.player.getMainHandItem();
        ItemStack offHand = minecraft.player.getOffhandItem();
        return mainHand.is(ModItems.CARGO_INFO.get()) || offHand.is(ModItems.CARGO_INFO.get());
    }

    private static void clear() {
        lines = List.of();
        displayTicks = 0;
        queryTicks = 0;
        lastRequestedPos = null;
    }

    private static void queryLookedCargo(Minecraft minecraft) {
        if (!(minecraft.hitResult instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) {
            lines = List.of();
            displayTicks = 0;
            lastRequestedPos = null;
            queryTicks = 0;
            return;
        }

        BlockPos pos = blockHit.getBlockPos();
        if (lastRequestedPos != null && !pos.equals(lastRequestedPos)) {
            lines = List.of();
            displayTicks = 0;
        }
        if (queryTicks > 0 && pos.equals(lastRequestedPos)) {
            queryTicks--;
            return;
        }

        PacketDistributor.sendToServer(new RequestCargoInfoPacket(pos));
        lastRequestedPos = pos;
        queryTicks = QUERY_INTERVAL_TICKS;
    }

    private static String resolveLine(String line) {
        if (CargoInfoResponsePacket.isTranslationListLine(line)) {
            String key = CargoInfoResponsePacket.translationKey(line);
            List<String> translatedItems = new ArrayList<>();
            for (String itemKey : CargoInfoResponsePacket.translationArgs(line)) {
                translatedItems.add(I18n.get(itemKey));
            }
            String separator = I18n.get("item.create_cargoverse.cargo_info.affix_separator");
            return I18n.get(key, String.join(separator, translatedItems));
        }
        if (CargoInfoResponsePacket.isTranslationLine(line)) {
            String key = CargoInfoResponsePacket.translationKey(line);
            List<String> args = CargoInfoResponsePacket.translationArgs(line);
            Object[] translatedArgs = new Object[args.size()];
            for (int i = 0; i < args.size(); i++) {
                String arg = args.get(i);
                translatedArgs[i] = CargoInfoResponsePacket.isArgKey(arg)
                    ? I18n.get(CargoInfoResponsePacket.argKeyValue(arg))
                    : arg;
            }
            return I18n.get(key, translatedArgs);
        }
        return line == null ? "" : line;
    }
}

