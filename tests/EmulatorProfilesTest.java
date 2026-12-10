package com.zimahub.launcher;
public final class EmulatorProfilesTest {
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);System.out.println("PASS "+label);}
    public static void main(String[] args){
        check(EmulatorProfiles.sameFamily("", "org.ppsspp.ppssppgold"),"automatic PSP and Gold count as same family");
        check(!EmulatorProfiles.sameFamily("", "org.dolphinemu.dolphinemu"),"PSP and Dolphin distinct");
        check(!EmulatorProfiles.nameAllowed("Dolphin","org.ppsspp.ppsspp")&&!EmulatorProfiles.nameAllowed("PSP","org.dolphinemu.dolphinemu"),"reserved names reject swapped emulators");
        check(EmulatorProfiles.restrictExtensions("org.dolphinemu.dolphinemu","iso,pbp,cso,gcm").equals("iso,gcm"),"Dolphin extension restrictions");
        check(EmulatorProfiles.restrictExtensions("","iso,gcm,pbp").equals("iso,pbp"),"PSP extension restrictions");
        check(EmulatorProfiles.normalize(".ISO, chd; iso PBP .bad-ext").equals("iso,chd,pbp"),"extensions normalized and deduplicated");
        check(EmulatorProfiles.matches("Example.CHD","iso,chd")&&!EmulatorProfiles.matches("Example.chd.zip","iso,chd"),"case insensitive final extension");
        check(!EmulatorProfiles.matches("README","iso,chd"),"extensionless files ignored");
        check(EmulatorProfiles.forPackage("org.ppsspp.ppssppgold").data,"PPSSPP Gold uses data URI");
        check(EmulatorProfiles.forPackage("org.dolphinemu.dolphinemu").extra.equals("AutoStartFile"),"Dolphin adapter");
        check(EmulatorProfiles.forPackage("com.github.stenzek.duckstation").extra.equals("bootPath"),"DuckStation adapter");
        check(EmulatorProfiles.forPackage("xyz.aethersx2.android").extra.equals("bootPath"),"AetherSX2 / NetherSX2 adapter");
        check(EmulatorProfiles.forPackage("xyz.aethersx2.tturnip").activity.equals("xyz.aethersx2.android.EmulationActivity"),"Turnip adapter component");
        check(EmulatorProfiles.forPackage("io.recompiled.redream").data&&EmulatorProfiles.forPackage("com.flycast.emulator").data,"Redream / Flycast URI adapters");
        check(EmulatorProfiles.complex("org.vita3k.emulator")&&EmulatorProfiles.complex("org.scummvm.scummvm")&&EmulatorProfiles.complex("com.retroarch.aarch64"),"special integrations excluded");
        check(EmulatorProfiles.forPackage("example.unknown")==null&&!EmulatorProfiles.complex("example.unknown"),"unknown uses generic intent discovery");
    }
}
