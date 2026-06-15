package cn.or15.vstrade.client.preview;

import cn.or15.vstrade.cargo.CargoDefinition;
import cn.or15.vstrade.menu.CargoStructurePreviewSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class CargoStructurePreview {
    private static final int MAX_PREVIEW_BLOCKS = 2048;
    private static final Map<ResourceLocation, PreviewData> CACHE = new HashMap<>();

    private CargoStructurePreview() {
    }

    public static void draw(GuiGraphics graphics, Font font, CargoDefinition definition, int x, int y, int width, int height, int textColor, String unavailableText) {
        draw(graphics, font, definition, CargoStructurePreviewSnapshot.EMPTY, x, y, width, height, textColor, unavailableText);
    }

    public static void draw(GuiGraphics graphics, Font font, CargoDefinition definition, CargoStructurePreviewSnapshot snapshot, int x, int y, int width, int height, int textColor, String unavailableText) {
        if (snapshot != null && !snapshot.isEmpty()) {
            drawSnapshot(graphics, snapshot, x, y, width, height);
            return;
        }

        if (definition == null || definition.template() == null) {
            drawUnavailable(graphics, font, x, y, width, height, textColor, unavailableText);
            return;
        }

        PreviewData data = load(definition.template());
        if (data == null || data.blocks().isEmpty()) {
            drawUnavailable(graphics, font, x, y, width, height, textColor, unavailableText);
            return;
        }

        drawBlocks(graphics, data, x, y, width, height);
    }

    private static void drawSnapshot(GuiGraphics graphics, CargoStructurePreviewSnapshot snapshot, int x, int y, int width, int height) {
        int minIsoX = -snapshot.sizeZ() * 6;
        int maxIsoX = snapshot.sizeX() * 6;
        int minIsoY = -snapshot.sizeY() * 7;
        int maxIsoY = (snapshot.sizeX() + snapshot.sizeZ()) * 3;
        int spanX = Math.max(1, maxIsoX - minIsoX);
        int spanY = Math.max(1, maxIsoY - minIsoY);
        double scale = Math.min((width - 24) / (double) spanX, (height - 38) / (double) spanY);
        scale = Math.max(0.75D, Math.min(4.0D, scale));
        int blockW = Math.max(2, (int) Math.round(6 * scale));
        int blockH = Math.max(2, (int) Math.round(5 * scale));
        int centerX = x + width / 2;
        int baseY = y + height / 2 + (int) Math.round(spanY * scale / 2.0D) - 8;

        for (CargoStructurePreviewSnapshot.Block block : snapshot.blocks()) {
            int isoX = (int) Math.round((block.x() - block.z()) * 6 * scale);
            int isoY = (int) Math.round((block.x() + block.z()) * 3 * scale - block.y() * 7 * scale);
            int sx = centerX + isoX;
            int sy = baseY + isoY;
            drawVoxel(graphics, sx, sy, blockW, blockH, block.color());
        }
    }

    private static PreviewData load(ResourceLocation templateId) {
        if (CACHE.containsKey(templateId)) {
            return CACHE.get(templateId);
        }

        PreviewData data = read(templateId);
        CACHE.put(templateId, data);
        return data;
    }

    private static PreviewData read(ResourceLocation templateId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return null;
        }

        ResourceLocation resourceId = ResourceLocation.fromNamespaceAndPath(
            templateId.getNamespace(),
            "structure/" + templateId.getPath() + ".nbt"
        );
        Optional<Resource> resource = minecraft.getResourceManager().getResource(resourceId);
        if (resource.isEmpty()) {
            return null;
        }

        try (InputStream input = resource.get().open()) {
            CompoundTag root = NbtIo.readCompressed(input, NbtAccounter.create(4L * 1024L * 1024L));
            ListTag sizeTag = root.getList("size", Tag.TAG_INT);
            int sizeX = sizeTag.size() > 0 ? sizeTag.getInt(0) : 1;
            int sizeY = sizeTag.size() > 1 ? sizeTag.getInt(1) : 1;
            int sizeZ = sizeTag.size() > 2 ? sizeTag.getInt(2) : 1;
            ListTag palette = root.getList("palette", Tag.TAG_COMPOUND);
            ListTag blocks = root.getList("blocks", Tag.TAG_COMPOUND);
            List<PreviewBlock> out = new ArrayList<>();
            for (int i = 0; i < blocks.size() && out.size() < MAX_PREVIEW_BLOCKS; i++) {
                CompoundTag block = blocks.getCompound(i);
                int stateIndex = block.getInt("state");
                String blockName = blockName(palette, stateIndex);
                if (isHiddenBlock(blockName)) {
                    continue;
                }
                ListTag pos = block.getList("pos", Tag.TAG_INT);
                if (pos.size() < 3) {
                    continue;
                }
                out.add(new PreviewBlock(pos.getInt(0), pos.getInt(1), pos.getInt(2), colorFor(blockName)));
            }
            out.sort(Comparator.comparingInt((PreviewBlock block) -> block.x() + block.z()).thenComparingInt(PreviewBlock::y));
            return new PreviewData(Math.max(1, sizeX), Math.max(1, sizeY), Math.max(1, sizeZ), out);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String blockName(ListTag palette, int stateIndex) {
        if (stateIndex < 0 || stateIndex >= palette.size()) {
            return "minecraft:air";
        }
        return palette.getCompound(stateIndex).getString("Name");
    }

    private static boolean isHiddenBlock(String blockName) {
        return blockName == null
            || blockName.isBlank()
            || "minecraft:air".equals(blockName)
            || "minecraft:cave_air".equals(blockName)
            || "minecraft:void_air".equals(blockName)
            || "minecraft:structure_void".equals(blockName);
    }

    private static int colorFor(String blockName) {
        int hash = blockName == null ? 0 : blockName.hashCode();
        int r = 90 + Math.floorMod(hash, 120);
        int g = 90 + Math.floorMod(hash >> 8, 120);
        int b = 90 + Math.floorMod(hash >> 16, 120);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void drawBlocks(GuiGraphics graphics, PreviewData data, int x, int y, int width, int height) {
        int minIsoX = -data.sizeZ() * 6;
        int maxIsoX = data.sizeX() * 6;
        int minIsoY = -data.sizeY() * 7;
        int maxIsoY = (data.sizeX() + data.sizeZ()) * 3;
        int spanX = Math.max(1, maxIsoX - minIsoX);
        int spanY = Math.max(1, maxIsoY - minIsoY);
        double scale = Math.min((width - 24) / (double) spanX, (height - 38) / (double) spanY);
        scale = Math.max(0.75D, Math.min(4.0D, scale));
        int blockW = Math.max(2, (int) Math.round(6 * scale));
        int blockH = Math.max(2, (int) Math.round(5 * scale));
        int centerX = x + width / 2;
        int baseY = y + height / 2 + (int) Math.round(spanY * scale / 2.0D) - 8;

        for (PreviewBlock block : data.blocks()) {
            int isoX = (int) Math.round((block.x() - block.z()) * 6 * scale);
            int isoY = (int) Math.round((block.x() + block.z()) * 3 * scale - block.y() * 7 * scale);
            int sx = centerX + isoX;
            int sy = baseY + isoY;
            drawVoxel(graphics, sx, sy, blockW, blockH, block.color());
        }
    }

    private static void drawUnavailable(GuiGraphics graphics, Font font, int x, int y, int width, int height, int color, String text) {
        String safeText = text == null || text.isBlank() ? "-" : text;
        int textX = x + Math.max(0, (width - font.width(safeText)) / 2);
        int textY = y + Math.max(0, (height - 8) / 2);
        graphics.drawString(font, safeText, textX, textY, color, false);
    }

    private static void drawVoxel(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        int shade = shade(color, -35);
        int light = shade(color, 25);
        graphics.fill(x - width / 2, y - height / 2, x + width / 2, y + height / 2, color);
        graphics.fill(x - width / 2, y + height / 2, x + width / 2, y + height / 2 + Math.max(1, height / 3), shade);
        graphics.fill(x + width / 2 - Math.max(1, width / 4), y - height / 2, x + width / 2, y + height / 2, light);
    }

    private static int shade(int argb, int amount) {
        int r = clamp(((argb >> 16) & 0xFF) + amount);
        int g = clamp(((argb >> 8) & 0xFF) + amount);
        int b = clamp((argb & 0xFF) + amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }

    private record PreviewData(int sizeX, int sizeY, int sizeZ, List<PreviewBlock> blocks) {
    }

    private record PreviewBlock(int x, int y, int z, int color) {
    }
}
