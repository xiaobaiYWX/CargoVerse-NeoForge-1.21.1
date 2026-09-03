package cn.or15.cargoverse.architecture;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TradePointUnboundTerminalArchitectureTest {
    private static final Path JAVA = Path.of("src/main/java/cn/or15/cargoverse");

    @Test
    void manuallyPlacedTerminalsKeepAnExplicitEmptyBinding() throws Exception {
        assertEmptyBinding("blockentity/TradePointInformationCabinetBlockEntity.java",
            "private String tradePointDefinitionId = \"\";");
        assertEmptyBinding("blockentity/WarehouseInformationCabinetBlockEntity.java",
            "private String tradePointId = \"\";");
        assertEmptyBinding("blockentity/ProductionLineTerminalBlockEntity.java",
            "private String tradePointId = \"\";");
        assertEmptyBinding("blockentity/ContainerLoaderBlockEntity.java",
            "private String tradePointId = \"\";");
        assertEmptyBinding("blockentity/AbstractShipSensorBlockEntity.java",
            "protected String tradePointId = \"\";");
        assertEmptyBinding("blockentity/ItemVendingMachineBlockEntity.java",
            "private String tradePointId = \"\";");
        assertEmptyBinding("blockentity/CargoManufacturingPlatformBlockEntity.java",
            "private String tradePointId = \"\";");
    }

    @Test
    void unboundSurfaceTerminalsKeepTheirInstrumentsVisible() throws Exception {
        assertRendererKeepsWorldUi(
            "client/renderer/TradePointInformationCabinetRenderer.java",
            "cabinet.hasTradePointDefinition()",
            "if (!cabinet.hasTradePointDefinition()) return;");
        assertRendererKeepsWorldUi(
            "client/renderer/WarehouseInformationCabinetRenderer.java",
            "cabinet.hasTradePointBinding()",
            "if (!cabinet.hasTradePointBinding()) return;");
        assertRendererKeepsWorldUi(
            "client/renderer/ProductionLineTerminalRenderer.java",
            "terminal.hasTradePointBinding()",
            "if (!terminal.hasTradePointBinding()) return;");
        assertRendererKeepsWorldUi(
            "client/renderer/ContainerLoaderRenderer.java",
            "loader.hasTradePointBinding()",
            "if (!loader.hasTradePointBinding()) return;");
        assertRendererKeepsWorldUi(
            "client/renderer/CargoUnloaderRenderer.java",
            "unloader.hasTradePointBinding()",
            "if (!unloader.hasTradePointBinding()) return;");
    }

    @Test
    void unboundInstrumentContentUsesAnExplicitViewState() throws Exception {
        assertUnboundDisplay("client/gui/terminal/TradePointInformationCabinetDisplay.java");
        assertUnboundDisplay("client/gui/terminal/WarehouseInformationCabinetDisplay.java");
        assertUnboundDisplay("client/gui/terminal/ProductionLineTerminalMainDisplay.java");
        assertUnboundDisplay("client/gui/terminal/ContainerLoaderDisplay.java");
        assertUnboundDisplay("client/gui/terminal/CargoUnloaderDisplay.java");

        String slots = Files.readString(JAVA.resolve(
            "client/gui/terminal/ProductionLineTerminalSlotDisplay.java"));
        assertTrue(slots.contains("state.bound()"));

        String text = Files.readString(JAVA.resolve(
            "client/gui/terminal/TerminalDisplayText.java"));
        assertTrue(text.contains("display.cargoverse.trade_point.unbound"));
    }

    @Test
    void runtimeResolutionHasNoDefaultDefinitionFallback() throws Exception {
        String ids = Files.readString(JAVA.resolve("trade/TradePointIds.java"));
        String resolver = Files.readString(JAVA.resolve(
            "trade/TradePointDefinitionResolver.java"));
        String snapshot = Files.readString(JAVA.resolve(
            "trade/TradePointSnapshotFactory.java"));
        assertFalse(ids.substring(ids.indexOf("public static String effective"))
            .contains("? DEFAULT"));
        assertTrue(resolver.contains("if (registered.isBlank()) return Optional.empty();"));
        assertFalse(resolver.contains("TradePointIds.DEFAULT"));
        assertTrue(snapshot.contains("TradePointSnapshot.empty(\"\", 0, 0.0D)"));
    }

    private static void assertEmptyBinding(String relative, String declaration)
        throws Exception {
        String source = Files.readString(JAVA.resolve(relative));
        assertTrue(source.contains(declaration), relative);
        assertFalse(source.contains("= TradePointIds.DEFAULT"), relative);
    }

    private static void assertRendererKeepsWorldUi(String relative,
                                                    String bindingExpression,
                                                    String obsoleteGate)
        throws Exception {
        String source = Files.readString(JAVA.resolve(relative));
        assertTrue(source.contains(bindingExpression), relative);
        assertFalse(source.contains(obsoleteGate), relative);
        assertTrue(source.contains("WorldUiWorldRenderer.render"), relative);
    }

    private static void assertUnboundDisplay(String relative) throws Exception {
        String source = Files.readString(JAVA.resolve(relative));
        assertTrue(source.contains("state.bound()"), relative);
        assertTrue(source.contains("renderUnbound"), relative);
        assertTrue(source.contains("TerminalDisplayText.unbound()"), relative);
    }
}
