package cn.or15.cargoverse.player;

import cn.or15.cargoverse.cargo.transport.model.TransportLabels;
import cn.or15.cargoverse.cargo.transport.model.TransportCapabilities;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PlayerShippingProfileCargoContainerDataTest {
    @Test void archivesKeepAllSevenCapabilitiesSeparatelyFromCargoProperties() {
        var levels=TransportLabels.capabilities(new TransportCapabilities(2,2,3,3,3,3),true);
        var traits=List.of("cargoverse:transport/property/fragile");
        var row=new PlayerShippingProfileCargoContainerData(1,"Box","S","minecraft:glass",true,"minecraft:overworld",
            null,1,5,50,20,20.5,levels,traits,List.of("solid"),CargoStructurePreviewSnapshot.EMPTY);
        assertEquals(levels,row.protectionLevels());
        assertEquals(traits,row.cargoProperties());
        assertEquals("pcs",row.cargoUnit());
    }
    @Test void emptyArchiveUsesEquipmentMediumInsteadOfGuessingFromTheMissingCargo() {
        for(var kind:cn.or15.cargoverse.cargo.content.CargoKind.values()) {
            var row=new PlayerShippingProfileCargoContainerData(1,"Box","S","none",false,"",null,1,0,120000,
                20,20,List.of(),List.of(),List.of(kind.id()),CargoStructurePreviewSnapshot.EMPTY);
            assertEquals(kind==cn.or15.cargoverse.cargo.content.CargoKind.SOLID?"stack":kind.unit(),row.cargoUnit());
        }
    }
}
