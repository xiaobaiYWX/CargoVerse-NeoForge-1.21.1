package cn.or15.cargoverse.cargo.transport.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Bounded presentation tokens, never registered gameplay affixes or inputs to the evaluator. */
public final class TransportLabels {
    private TransportLabels() {}
    public static final int MAX_LABELS=16;
    private static final String PREFIX="cargoverse:transport/";
    private static final List<String> DIMENSIONS=List.of("containment","sealing","cushioning","insulation",
        "thermal_control","light_blocking");
    private static final java.util.Set<String> PROPERTY_KEYS=java.util.stream.Stream.concat(
        TransportPresentation.traitKeys(TransportPresentation.ALL_TRAITS).stream(),
        java.util.stream.Stream.of("temperature_sensitive","pressure_sensitive","perishable_refrigerate")
            .map(name->TransportPresentation.PREFIX+"property."+name)).collect(java.util.stream.Collectors.toUnmodifiableSet());

    public static List<String> properties(TransportProperties properties) {
        return TransportPresentation.compactTraitKeys(properties).stream()
            .map(key->PREFIX+"property/"+key.substring((TransportPresentation.PREFIX+"property.").length())).toList();
    }
    public static List<String> capabilities(TransportCapabilities capabilities,boolean includeZero) {
        if(capabilities.declarations()!=null) return capabilities.declarations().entries().stream()
            .filter(e->includeZero || !(e.parameters() instanceof TransportTypes.Level l) || l.value()>0)
            .map(TransportLabels::ability).toList();
        int[] levels={capabilities.containmentLevel(),capabilities.sealingLevel(),capabilities.cushioningLevel(),
            capabilities.insulationLevel(),capabilities.thermalControlLevel(),capabilities.lightBlockingLevel()};
        var out=new ArrayList<String>();
        for(int i=0;i<levels.length;i++) if(includeZero || levels[i]>0) out.add(PREFIX+"capability/"+DIMENSIONS.get(i)+"/"+levels[i]);
        return List.copyOf(out);
    }
    public static String ability(TransportTypes.Entry entry) {
        if(entry.type().side()!=TransportTypes.Side.ABILITY) throw new IllegalArgumentException("Not a carrier ability");
        var line=TransportTypes.explanation(entry,"");
        return PREFIX+"type/"+entry.type().name()+(line.arguments().isEmpty()?"":"/"+String.join("/",line.arguments()))
            +(entry.level()>1 && !(entry.parameters() instanceof TransportTypes.Level)?"/grade/"+entry.level():"");
    }
    public static TransportPresentation.Line description(String code) {
        if(code==null || !code.startsWith(PREFIX)) return null;
        String[] parts=code.substring(PREFIX.length()).split("/",-1);
        if(parts.length>=2 && parts[0].equals("type")) {
            int explicitGrade=1;
            if(parts.length>=4 && parts[parts.length-2].equals("grade")) {
                if(!parts[parts.length-1].matches("[1-3]")) return null;
                explicitGrade=Integer.parseInt(parts[parts.length-1]);
                parts=java.util.Arrays.copyOf(parts,parts.length-2);
            }
            String typeName=parts[1];
            var type=TransportTypes.ABILITIES.stream().filter(t->t.name().equals(typeName)).findFirst().orElse(null);
            if(type==null) return null;
            if(explicitGrade>1 && (typeName.equals("containment")||typeName.equals("sealing")||typeName.equals("light_blocking")
                || typeName.equals("internal_lighting")||typeName.equals("orientation_control"))) return null;
            int count=type.name().equals("orientation_control")?0:type.process()==TransportTypes.Process.CONTROL
                && !type.name().equals("internal_lighting")?3:1;
            if(parts.length!=count+2) return null;
            if((type.name().equals("containment")||type.name().equals("sealing")) && !parts[2].matches("[0-2]")) return null;
            for(int i=2;i<parts.length;i++) {
                if(parts[i].length()>24 || !parts[i].matches("-?[0-9]+(?:\\.[0-9]+)?")) return null;
                try { TransportProperties.finite(Double.parseDouble(parts[i])); } catch(IllegalArgumentException ex) { return null; }
            }
            return new TransportPresentation.Line(type.descriptionKey(),List.of(java.util.Arrays.copyOfRange(parts,2,parts.length)));
        }
        if(parts.length==2 && parts[0].equals("property")) {
            String key=TransportPresentation.PREFIX+"property."+parts[1];
            return PROPERTY_KEYS.contains(key)?TransportPresentation.Line.of("property."+parts[1]):null;
        }
        if(parts.length==3 && parts[0].equals("capability") && DIMENSIONS.contains(parts[1]) && parts[2].matches("[0-3]")) {
            int level=parts[2].charAt(0)-'0';
            if((parts[1].equals("containment") || parts[1].equals("sealing")) && level>2) return null;
            return parts[1].equals("containment") || parts[1].equals("sealing")
                ?TransportPresentation.Line.of("capability."+parts[1]+"."+level)
                :TransportPresentation.Line.of("capability."+parts[1],Integer.toString(level));
        }
        return null;
    }
    /** Shared icon hover text. Ability grades are independent of physical response parameters. */
    public static TransportPresentation.Line iconName(String code) {
        var description = description(code);
        if (description == null || code.startsWith(PREFIX + "property/")) return description;
        String[] parts = code.substring(PREFIX.length()).split("/", -1);
        String name = parts[1].equals("insulation") ? "vacuum_insulation" : parts[1];
        int grade = abilityGrade(parts);
        return new TransportPresentation.Line("transport.cargoverse.type.ability." + name + ".label",
            List.of(Integer.toString(grade)));
    }

    private static int abilityGrade(String[] parts) {
        if (parts[0].equals("capability")) return Integer.parseInt(parts[2]);
        if (parts.length >= 4 && parts[parts.length - 2].equals("grade"))
            return Integer.parseInt(parts[parts.length - 1]);
        if (parts[1].equals("containment") || parts[1].equals("sealing")) return Integer.parseInt(parts[2]);
        return 1;
    }

    public static List<String> parse(String raw) {
        if(raw==null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split("[,\\s]+")).filter(code->description(code)!=null).distinct().limit(MAX_LABELS).toList();
    }
    /** UI artwork is shared by numeric and transitional display tokens, never by gameplay logic. */
    public static TransportTypes.Artwork artwork(String code) {
        if(description(code)==null) return null;
        String[] parts=code.substring(PREFIX.length()).split("/",-1);
        if(parts[0].equals("type")) {
            var type=TransportTypes.require(TransportTypes.Side.ABILITY,"cargoverse:"+parts[1]);
            int grade=abilityGrade(parts);
            if(grade==0)return null;
            return type.artwork(grade);
        }
        if(parts[0].equals("capability") && parts[2].equals("0")) return null;
        String name=parts[0].equals("capability")?switch(parts[1]) {
            case "insulation"->"vacuum_insulation";
            default->parts[1];
        }:switch(parts[1]) {
            case "perishable_refrigerate"->"perishable";
            case "low_pressure","high_pressure"->"pressure_sensitive";
            default->parts[1];
        };
        var types=parts[0].equals("capability")?TransportTypes.ABILITIES:TransportTypes.CONDITIONS;
        return types.stream().filter(t->t.name().equals(name))
            .map(t->parts[0].equals("capability")?t.artwork(Integer.parseInt(parts[2])):t.artwork()).findFirst().orElse(null);
    }
    /** Rotate complete lists through a fixed number of physical monitor slots, without losing hidden factors. */
    public static String visible(List<String> labels,int slot,int slots,long tick) {
        if(slot<0 || slot>=slots || tick<0 || labels.isEmpty()) return null;
        int pages=(labels.size()+slots-1)/slots;
        int index=(int)(Math.floorDiv(tick,60)%pages)*slots+slot;
        return index<labels.size()?labels.get(index):null;
    }
    /** Only condition artwork may select a warning decal; carrier abilities never do. */
    public static String decalArtwork(String code) {
        if(description(code)==null) return "";
        if(!code.startsWith(PREFIX+"property/")) return "";
        var picture=artwork(code);
        return TransportTypes.CONDITIONS.stream().filter(type->type.artwork().equals(picture))
            .map(TransportTypes.Type::name).findFirst().orElse("");
    }
}
