package cn.or15.cargoverse.client.screen;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.CargoGoodNames;
import cn.or15.cargoverse.client.gui.CargoAffixIcon;
import cn.or15.cargoverse.client.gui.CargoClassIcon;
import cn.or15.cargoverse.client.preview.CargoStructurePreview;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoContainerData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Locale;

/** One cargo-container archive sheet rendered on either book page. */
final class PlayerShippingProfileCargoArchivePage {
    private static final String LANG =
        "screen.cargoverse.player_shipping_profile.cargo_containers.";
    private static final int COLOR = 0xFF70451F;
    private static final float FIELD_SCALE = 0.42F;
    private static final float NAME_SCALE = 0.55F;
    private static final float PREVIEW_SCALE = 1.05F;
    private static final int VALUE_X = 53;
    private static final int TRAITS_OFFSET_Y = -3;
    private static final ResourceLocation DELETE_BUTTON =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "textures/gui/player_shipping_profile/delete_button.png");
    private static final int DELETE_X = 86;
    private static final int DELETE_Y = -6;
    private static final int DELETE_WIDTH = 21;
    private static final int DELETE_HEIGHT = 25;
    private static final int DELETE_HOVER_COLOR = 0xFFE05A4F;

    private PlayerShippingProfileCargoArchivePage() {
    }

    static void render(PlayerShippingProfileContent.PageCanvas canvas,
                       PlayerShippingProfileViewData profile,
                       int containerIndex) {
        if (containerIndex < 0
            || containerIndex >= profile.cargoContainers().size()) return;
        PlayerShippingProfileCargoContainerData container =
            profile.cargoContainers().get(containerIndex);
        renderContainer(canvas, container, "information");
    }

    static void renderStarter(PlayerShippingProfileContent.PageCanvas canvas,
                              PlayerShippingProfileViewData profile) {
        if (profile.starterContainer() != null) {
            renderContainer(canvas, profile.starterContainer(), "starter_information");
        } else {
            canvas.drawCentered(Component.translatable(LANG + "starter_information"), 111, COLOR);
            canvas.drawScaledCenteredAt(Component.translatable(LANG + (profile.registered()
                ? "starter_claim_hint" : "starter_register_hint")), 65, 132, 0.5F, COLOR);
        }
    }

    private static void renderContainer(PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileCargoContainerData container, String titleKey) {
        renderPreview(canvas, container);
        renderDeleteButton(canvas);
        canvas.drawCentered(Component.translatable(LANG + titleKey),
            111, COLOR);
        field(canvas, "gps", location(container), 123);
        field(canvas, "dispatch_points",
            Component.literal(Integer.toString(container.dispatchPoints())),
            128);
        field(canvas, "condition", cargoIntegrity(container), 133);
        field(canvas, "current_load", Component.literal(
            container.cargoUnits() + "/" + container.capacity()), 138);
        field(canvas, "registered_cargo", container.cargoUnits() <= 0
            ? Component.translatable(LANG + "none")
            : CargoGoodNames.name(container.cargoGoodId()), 143);
        field(canvas, "empty_mass", mass(container.emptyMass()), 148);
        field(canvas, "weighed_mass", mass(container.totalMass()), 153);
        affixRow(canvas, "special_designs", container.specialDesigns(),
            164 + TRAITS_OFFSET_Y);
        affixRow(canvas, "design_defects", container.designDefects(),
            172 + TRAITS_OFFSET_Y);
        label(canvas, "allowed_cargo", 10, 184 + TRAITS_OFFSET_Y);
        CargoClassIcon.renderGrid(canvas.graphics(),
            container.allowedCargoClasses(), canvas.screenX(VALUE_X),
            canvas.screenY(180 + TRAITS_OFFSET_Y),
            canvas.width() - VALUE_X, 8, 2);
    }

    private static Component cargoIntegrity(
        PlayerShippingProfileCargoContainerData container) {
        if (container.cargoUnits() <= 0
            || container.maximumCargoIntegrity() <= 0.0D) {
            return Component.translatable(LANG + "none");
        }
        return Component.literal(number(container.cargoIntegrity()) + "/"
            + number(container.maximumCargoIntegrity()));
    }

    static int deleteContainerAt(double mouseX, double mouseY, int bookLeft,
                                 int bookTop,
                                 PlayerShippingProfileViewData profile,
                                 int subPageIndex) {
        if (subPageIndex <= 0) return -1;
        int firstIndex = (subPageIndex - 1) * 2;
        if (firstIndex < profile.cargoContainers().size()
            && isDeleteButtonAt(mouseX, mouseY, bookLeft, bookTop,
                PlayerShippingProfileLayout.LEFT_PAGE)) return firstIndex;
        int secondIndex = firstIndex + 1;
        if (secondIndex < profile.cargoContainers().size()
            && isDeleteButtonAt(mouseX, mouseY, bookLeft, bookTop,
                PlayerShippingProfileLayout.RIGHT_PAGE)) return secondIndex;
        return -1;
    }

    static boolean isDeleteButtonAt(
        double mouseX, double mouseY, int bookLeft, int bookTop,
        PlayerShippingProfileLayout.PageRegion region) {
        int x = region.screenX(bookLeft, DELETE_X);
        int y = region.screenY(bookTop, DELETE_Y);
        return mouseX >= x && mouseX < x + DELETE_WIDTH
            && mouseY >= y && mouseY < y + DELETE_HEIGHT;
    }

    private static void renderDeleteButton(
        PlayerShippingProfileContent.PageCanvas canvas) {
        canvas.graphics().blit(DELETE_BUTTON, canvas.screenX(DELETE_X),
            canvas.screenY(DELETE_Y), DELETE_WIDTH, DELETE_HEIGHT,
            0.0F, 0.0F, DELETE_WIDTH, DELETE_HEIGHT,
            DELETE_WIDTH, DELETE_HEIGHT);
        if (canvas.isMouseOver(DELETE_X, DELETE_Y, DELETE_WIDTH,
            DELETE_HEIGHT)) {
            canvas.graphics().renderOutline(canvas.screenX(DELETE_X),
                canvas.screenY(DELETE_Y), DELETE_WIDTH, DELETE_HEIGHT,
                DELETE_HOVER_COLOR);
        }
    }

    private static void renderPreview(
        PlayerShippingProfileContent.PageCanvas canvas,
        PlayerShippingProfileCargoContainerData container) {
        int previewX = canvas.screenX(18);
        int previewY = canvas.screenY(4);
        CargoStructurePreview.draw(canvas.graphics(), canvas.font(),
            container.preview(), canvas.screenX(15), canvas.screenY(-4),
            94, 74, COLOR, Component.translatable(
                LANG + "preview_unavailable").getString(), PREVIEW_SCALE,
            previewX, previewY, 94, 74);
        Component name = Component.literal(container.displayName());
        float scale = Math.min(NAME_SCALE,
            114.0F / Math.max(1, canvas.font().width(name)));
        canvas.drawScaledCenteredAt(name, 62, 86, scale, COLOR);
    }

    private static void field(PlayerShippingProfileContent.PageCanvas canvas,
                              String key, Component value, int y) {
        label(canvas, key, 10, y);
        canvas.drawScaled(value, VALUE_X, y, FIELD_SCALE, COLOR);
    }

    private static void affixRow(
        PlayerShippingProfileContent.PageCanvas canvas, String key,
        List<String> affixIds, int y) {
        label(canvas, key, 10, y);
        if (affixIds.isEmpty()) {
            canvas.drawScaled(Component.translatable(LANG + "none"),
                VALUE_X, y, FIELD_SCALE, COLOR);
            return;
        }
        List<Component> tooltips = affixIds.stream()
            .map(PlayerShippingProfileCargoArchivePage::affixName)
            .toList();
        CargoAffixIcon.renderGrid(canvas.graphics(), affixIds, tooltips,
            canvas.screenX(VALUE_X), canvas.screenY(y - 2),
            canvas.width() - VALUE_X, 8, 2);
    }

    private static void label(PlayerShippingProfileContent.PageCanvas canvas,
                              String key, int x, int y) {
        canvas.drawScaled(Component.translatable(LANG + key), x, y,
            FIELD_SCALE, COLOR);
    }

    private static Component location(
        PlayerShippingProfileCargoContainerData container) {
        if (!container.located()) {
            return Component.translatable(LANG + "not_located");
        }
        return Component.literal(container.position().getX() + "/"
            + container.position().getY() + "/"
            + container.position().getZ());
    }

    private static Component mass(double value) {
        return Component.literal(number(value) + " Kpg");
    }

    private static String number(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.0001D) {
            return String.format(Locale.ROOT, "%.0f", value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static Component affixName(String rawId) {
        ResourceLocation id = ResourceLocation.tryParse(rawId);
        return id == null ? Component.literal(rawId)
            : Component.translatable("affix." + id.getNamespace() + "."
                + id.getPath() + ".name");
    }
}
