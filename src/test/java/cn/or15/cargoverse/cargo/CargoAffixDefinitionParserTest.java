package cn.or15.cargoverse.cargo;
import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CargoAffixDefinitionParserTest {
    private CargoAffixDefinition parse(String json) {
        return CargoAffixDefinitionParser.parse(ResourceLocation.parse("test:profile"),CargoAffixSpec.fromJson(JsonParser.parseString(json).getAsJsonObject(),"test"));
    }
    @Test void fixedIntegerLossReplacesIntegrityDamage() {
        var definition=parse("{\"id\":\"cargoverse:fragile\",\"speed_delta_threshold\":3,\"loss_count\":10}");
        assertEquals(10,definition.paramAsInt("loss_count",0));
        assertEquals(3,definition.paramAsDouble("speed_delta_threshold",0));
        assertFalse(definition.params().has("damage_amount"));
    }
    @Test void timeLimitIsProtectionThenRepeatedItemLoss() {
        var definition=parse("{\"id\":\"cargoverse:time_limit\",\"protection_ticks\":200,\"loss_interval_ticks\":20,\"loss_count\":5}");
        assertEquals(200,definition.paramAsInt("protection_ticks",0));
        assertEquals(20,definition.paramAsInt("loss_interval_ticks",0));
    }
    @Test void rejectsRemovedIntegrityFieldsRatherThanMigratingThem() {
        assertThrows(IllegalArgumentException.class,()->parse("{\"id\":\"cargoverse:fragile\",\"damage_amount\":10}"));
        assertThrows(IllegalArgumentException.class,()->parse("{\"id\":\"cargoverse:time_limit\",\"time_tick\":20}"));
    }
}
